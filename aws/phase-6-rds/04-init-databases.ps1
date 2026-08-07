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

Write-Host "Initializing databases on $hostName ..."
$env:PGPASSWORD = $pass

function Invoke-Psql([string]$Sql) {
    docker run --rm `
        -e "PGPASSWORD=$pass" `
        postgres:16-alpine `
        psql -h $hostName -U $user -d postgres -v ON_ERROR_STOP=1 -c $Sql
    if ($LASTEXITCODE -ne 0) { throw "psql failed for: $Sql" }
}

# CREATE DATABASE cannot run inside a transaction; ignore "already exists"
docker run --rm -e "PGPASSWORD=$pass" postgres:16-alpine `
    psql -h $hostName -U $user -d postgres -c "SELECT 1 FROM pg_database WHERE datname='familyvault_auth'" | Out-Null

$checkAuth = docker run --rm -e "PGPASSWORD=$pass" postgres:16-alpine `
    psql -h $hostName -U $user -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='familyvault_auth'"
if ($checkAuth -notmatch "1") {
    Invoke-Psql "CREATE DATABASE familyvault_auth;"
    Write-Host "Created database familyvault_auth"
} else {
    Write-Host "Database familyvault_auth already exists"
}

$checkVault = docker run --rm -e "PGPASSWORD=$pass" postgres:16-alpine `
    psql -h $hostName -U $user -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='familyvault_vault'"
if ($checkVault -notmatch "1") {
    Invoke-Psql "CREATE DATABASE familyvault_vault;"
    Write-Host "Created database familyvault_vault"
} else {
    Write-Host "Database familyvault_vault already exists"
}

Write-Host "Database init complete. Flyway will create tables when ECS tasks start."
