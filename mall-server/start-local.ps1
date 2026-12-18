param(
    [switch]$WithOss,
    [string]$Region = $env:OSS_REGION,
    [string]$Bucket = $env:OSS_BUCKET
)
$ErrorActionPreference = 'Stop'
$Host.UI.RawUI.WindowTitle = 'AndroidShop - MySQL 3306 / Web 8080'
$java = 'D:\java\jdk17\jdk-17.0.11\bin\java.exe'
if (!(Test-Path $java)) { $java = (Get-Command java.exe).Source }
$jar = 'target/mall-server-0.1.0-SNAPSHOT.jar'
if (!(Test-Path (Join-Path $PSScriptRoot $jar))) { throw 'Run mvn package in mall-server first.' }
if ([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners().Port -contains 8080) {
    throw 'Port 8080 is in use. Stop the previous server first.'
}

function Read-ShopSecret([string]$Label) {
    do { $value = Read-Host $Label -AsSecureString } until ($value.Length -gt 0)
    return [Net.NetworkCredential]::new('', $value).Password
}

$start = New-Object System.Diagnostics.ProcessStartInfo
$start.FileName = $java
$start.WorkingDirectory = $PSScriptRoot
$start.UseShellExecute = $false
$start.Arguments = @(
    '-Dfile.encoding=UTF-8', '-jar', $jar,
    '--spring.profiles.active=mysql', '--spring.jpa.hibernate.ddl-auto=validate',
    '--spring.sql.init.mode=always', '--spring.sql.init.schema-locations=file:./sql/init.sql',
    '--spring.sql.init.encoding=UTF-8', '--mall.seed=false',
    '--server.address=127.0.0.1', '--server.port=8080',
    '--logging.file.name=target/local-server.log'
) -join ' '
$vars = $start.EnvironmentVariables
$vars['DB_URL'] = 'jdbc:mysql://localhost:3306/mall?serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true'
$vars['DB_USER'] = 'root'
Write-Host 'Local test only. Passwords stay in memory for this run.'
$vars['DB_PASSWORD'] = Read-ShopSecret '1. Local MySQL root password'
$vars['MALL_ADMIN_KEY'] = Read-ShopSecret '2. Choose a separate Web admin key (letters and numbers)'
if ($WithOss) {
    $configPath = Join-Path $PSScriptRoot 'oss.local.json'
    if ((!$Bucket -or !$Region) -and (Test-Path -LiteralPath $configPath)) {
        $localOss = Get-Content -LiteralPath $configPath -Raw -Encoding UTF8 | ConvertFrom-Json
        if (!$Bucket) { $Bucket = $localOss.Bucket }
        if (!$Region) { $Region = $localOss.Region }
    }
    if (!$Bucket) { $Bucket = Read-Host 'OSS bucket' }
    if (!$Region) { $Region = Read-Host 'OSS region' }
    if (!$Bucket -or !$Region) { throw 'OSS bucket and region are required.' }
    $vars['OSS_REGION'] = $Region
    $vars['OSS_BUCKET'] = $Bucket
    $vars['OSS_ACCESS_KEY_ID'] = Read-ShopSecret '3. RAM AccessKey ID'
    $vars['OSS_ACCESS_KEY_SECRET'] = Read-ShopSecret '4. RAM AccessKey Secret'
}
Write-Host 'Starting http://localhost:8080/admin.html - keep this window open. Ctrl+C to stop.'
$server = [System.Diagnostics.Process]::Start($start)
$vars.Clear()
$server.WaitForExit()
if ($server.ExitCode -ne 0) { throw 'Startup failed. See mall-server/target/local-server.log.' }
