# Builds linux/amd64 images tagged familyvault-<service>:latest
. "$PSScriptRoot\common.ps1"
Assert-Docker

$root = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
Set-Location $root

foreach ($svc in $Services) {
    $tag = "$($svc.Name):latest"
    Write-Host "Building $tag ..."
    docker build --platform linux/amd64 -t $tag "./$($svc.Context)"
    if ($LASTEXITCODE -ne 0) { throw "Build failed for $($svc.Name)" }
}

Write-Host "Build complete."
docker images --format "table {{.Repository}}\t{{.Tag}}\t{{.Size}}" | Select-String "familyvault-"
