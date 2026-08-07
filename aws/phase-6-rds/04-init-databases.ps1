# Creates familyvault_auth and familyvault_vault databases on RDS
. "$PSScriptRoot\common.ps1"
Assert-AwsCli
Ensure-Docker

$state = Read-Phase6State
$secrets = Read-Phase6Secrets
if (-not $state.dbEndpoint) { throw "dbEndpoint missing. Run 02-create-rds.ps1 first." }

$hostName = [string]$state.dbEndpoint
$user = [string]$secrets.dbUsername
$pass = [string]$secrets.dbPassword

Write-Host "Initializing databases on $hostName (SSL required) ..."

function Invoke-PsqlOnPostgres([string]$Sql) {
    docker run --rm `
        -e "PGPASSWORD=$pass" `
        -e "PGSSLMODE=require" `
        postgres:16-alpine `
        psql -h $hostName -U $user -d postgres -v ON_ERROR_STOP=1 -c $Sql
    if ($LASTEXITCODE -ne 0) { throw "psql failed for: $Sql" }
}

function Test-DatabaseExists([string]$DbName) {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = docker run --rm `
        -e "PGPASSWORD=$pass" `
        -e "PGSSLMODE=require" `
        postgres:16-alpine `
        psql -h $hostName -U $user -d postgres -tAc "SELECT datname FROM pg_database WHERE datname='$DbName'" 2>&1
    $ErrorActionPreference = $prev
    $text = (@($out) | ForEach-Object { "$_".Trim() }) -join "`n"
    Write-Host "  check $DbName => '$text'"
    return ($text -match "(?m)^$DbName$")
}

foreach ($db in @("familyvault_auth", "familyvault_vault")) {
    if (Test-DatabaseExists $db) {
        Write-Host "Database $db already exists"
    } else {
        Invoke-PsqlOnPostgres "CREATE DATABASE $db;"
        Write-Host "Created database $db"
        if (-not (Test-DatabaseExists $db)) {
            throw "Database $db still missing after CREATE"
        }
    }
}

Write-Host "Database init complete. Flyway will create tables when ECS tasks start."
Write-Host "If auth/vault are crashing, force a new deployment:"
Write-Host "  .\aws\phase-6-rds\05-update-ecs-and-redeploy.ps1"
