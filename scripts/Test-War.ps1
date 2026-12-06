param([string]$Path = 'target/LibaaS.war')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archivoWar = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Path).Path)
try {
    $driversMysql = @($archivoWar.Entries | Where-Object {$_.FullName -match '^WEB-INF/lib/mysql-connector-j-.*\.jar$'})
    if($driversMysql.Count -ne 1) {throw "El WAR debe incluir un solo driver MySQL; contiene $($driversMysql.Count)"}
    [xml]$pomActual = Get-Content -LiteralPath (Join-Path (Split-Path $PSScriptRoot -Parent) 'pom.xml')
    $versionMysql = $pomActual.project.properties.'mysql.connector.version'
    if($driversMysql[0].Name -ne "mysql-connector-j-$versionMysql.jar") {throw 'El driver empaquetado no coincide con pom.xml'}
    Write-Host "WAR verificado: un único driver JDBC MySQL $versionMysql."
} finally {$archivoWar.Dispose()}
