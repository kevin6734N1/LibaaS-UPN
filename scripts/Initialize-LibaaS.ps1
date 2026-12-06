param([string]$DbName = '', [switch]$SeedTestShops, [switch]$Demo)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $projectRoot
$config = @{}
foreach ($line in Get-Content -LiteralPath '.env') {
    if ($line -match '^([A-Z_]+)=(.*)$') { $config[$Matches[1]]=$Matches[2].Trim().Trim('"').Trim("'") }
}
if (!$DbName) { $DbName = $config['DB_NAME']; if (!$DbName) {$DbName='libaas_upn'} }
if ($DbName -notmatch '^[a-zA-Z0-9_]+$') {throw 'Nombre de esquema inválido'}
if ($SeedTestShops -and $DbName -ne 'libaas_upn_test') {throw 'Las tiendas de fixtures solo se permiten en libaas_upn_test'}
if ($SeedTestShops -and $Demo) {throw 'No combines los fixtures de pruebas con la demo'}
$dbUser=$config['DB_USER'];if (!$dbUser) {$dbUser='libaas_app'}
if ($dbUser -notmatch '^[a-zA-Z0-9_]+$') {throw 'Usuario de BD inválido'}
$docker = (Get-Command docker -ErrorAction SilentlyContinue).Source
if (!$docker) {$docker=Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\resources\bin\docker.exe'}
function Invoke-Docker {param([string[]]$Arguments) & $docker @Arguments; if($LASTEXITCODE -ne 0) {throw 'Falló Docker; revisa que el motor esté iniciado'} }
Invoke-Docker @('compose','up','-d','db')
$ready=$false
for($attempt=0;$attempt -lt 30;$attempt++) {
    $health=& $docker inspect --format '{{.State.Health.Status}}' libaas-upn-mysql
    if($health -eq 'healthy') {$ready=$true;break}
    Start-Sleep -Seconds 1
}
if(!$ready) {throw 'MySQL todavía no está saludable. Consulta docker compose logs db y reintenta.'}
Invoke-Docker @('exec','libaas-upn-mysql','sh','-c','MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -e "CREATE DATABASE IF NOT EXISTS $1 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"','sh',$DbName)
$tables=& $docker exec libaas-upn-mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot -Nse "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=''$1''"' sh $DbName
if($LASTEXITCODE -ne 0) {throw 'No se pudo inspeccionar el esquema'}
function Apply-Sql {param([string]$Sql)
    $tempFile=Join-Path $projectRoot 'database/private/migration-working.sql'
    New-Item -ItemType Directory -Path (Split-Path $tempFile -Parent) -Force | Out-Null
    [IO.File]::WriteAllText($tempFile,$Sql,[Text.UTF8Encoding]::new($false))
    Invoke-Docker @('cp',$tempFile,'libaas-upn-mysql:/tmp/libaas-init.sql')
    Invoke-Docker @('exec','libaas-upn-mysql','sh','-c','MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot "$1" < /tmp/libaas-init.sql','sh',$DbName)
}
if([int]$tables -eq 0) {
    if($Demo) {
        Apply-Sql ([IO.File]::ReadAllText((Join-Path $projectRoot 'database/libaas_upn.sql')))
    } else {
        Apply-Sql ([IO.File]::ReadAllText((Join-Path $projectRoot 'database/schema_multitenant.sql')))
        if($SeedTestShops) {
            Apply-Sql "INSERT INTO tenants (id,slug,nombre,plan,serie,ultimo_correlativo,fecha_vencimiento_plan) VALUES (1,'brenda','Librería Brenda','MAX','A001',8,DATE_ADD(NOW(),INTERVAL 30 DAY)),(2,'manuel','Librería Manuel','BASICO','B001',0,DATE_ADD(NOW(),INTERVAL 30 DAY)); INSERT INTO series_historial (serie) VALUES ('A001'),('B001');"
        }
    }
} else {
    if($Demo) {throw 'La demo solo se importa en un esquema sin tablas; los datos existentes se conservaron'}
    Write-Host "El esquema $DbName ya tiene $tables tablas; no se importó nada."
}
Apply-Sql "GRANT ALL PRIVILEGES ON ``$DbName``.* TO '$dbUser'@'%';"
Remove-Item -LiteralPath (Join-Path $projectRoot 'database/private/migration-working.sql') -ErrorAction SilentlyContinue
Write-Host "Esquema listo: $DbName. No se crearon ni modificaron credenciales."
