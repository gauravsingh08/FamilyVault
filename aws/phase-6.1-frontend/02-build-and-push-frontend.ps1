# Builds frontend for AWS (same-origin /api via nginx) and pushes to ECR
. "$PSScriptRoot\common.ps1"
Assert-AwsCli
Assert-Docker

$region = Get-Phase61Region
$accountId = Get-AwsAccountId
$registry = "$accountId.dkr.ecr.$region.amazonaws.com"
$localTag = "familyvault-frontend:aws"
$remoteTag = "$(Get-EcrImageUri)"
$repoRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent

Write-Host "Building $localTag with empty VITE_API_BASE_URL (nginx proxies /api) ..."
Set-Location $repoRoot
docker build --platform linux/amd64 `
    --build-arg VITE_API_BASE_URL= `
    -t $localTag `
    "./familyvault-frontend"
if ($LASTEXITCODE -ne 0) { throw "Frontend docker build failed" }

Write-Host "ECR login ..."
$password = Invoke-Aws ecr get-login-password --region $region
if ($LASTEXITCODE -ne 0 -or -not $password) { throw "ECR login password failed" }
$password | docker login --username AWS --password-stdin $registry
if ($LASTEXITCODE -ne 0) { throw "docker login failed" }

Write-Host "Pushing $remoteTag ..."
docker tag $localTag $remoteTag
docker push $remoteTag
if ($LASTEXITCODE -ne 0) { throw "docker push failed" }

Write-Host "Frontend image pushed: $remoteTag"
