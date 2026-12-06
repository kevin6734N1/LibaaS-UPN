<# LibaaS: consistent local dump. Credentials stay inside the MySQL container. #>
param(
    [string]$BackupDir = "database/private",
    [string]$ContainerName = "libaas-mysql",
    [string]$DbName = "libaas_upn"
)
$ErrorActionPreference = "Stop"
if ($DbName -notmatch '^[a-zA-Z0-9_]+$') {throw 'Nombre de esquema inválido'}
$docker=(Get-Command docker -ErrorAction SilentlyContinue).Source
if(!$docker) {$docker=Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\resources\bin\docker.exe'}
New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
$timestamp=Get-Date -Format "yyyyMMdd_HHmmss"
$backupFile=Join-Path $BackupDir "libaas_backup_$timestamp.sql"
& $docker exec $ContainerName sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction --quick --no-tablespaces --routines --triggers --hex-blob "$1" > /tmp/libaas-backup.sql' sh $DbName
if($LASTEXITCODE -ne 0) {throw 'Falló mysqldump; no hay respaldo válido'}
& $docker cp "${ContainerName}:/tmp/libaas-backup.sql" $backupFile
if($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $backupFile) -or (Get-Item -LiteralPath $backupFile).Length -lt 100) {throw 'Falló la exportación del respaldo'}
Write-Host "Backup verificado: $backupFile ($((Get-Item -LiteralPath $backupFile).Length) bytes)"