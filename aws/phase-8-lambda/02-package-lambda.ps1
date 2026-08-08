# Phase 8 — Package Lambda zip with Linux-compatible Pillow using Docker
. "$PSScriptRoot\common.ps1"

$src = Join-Path $PSScriptRoot "lambda\profile_image_thumbnail"
$outDir = Join-Path $PSScriptRoot "build"
$zipPath = Join-Path $outDir "profile_image_thumbnail.zip"

if (-not (Test-Path $src)) { throw "Missing Lambda source at $src" }
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
if (Test-Path $zipPath) { Remove-Item $zipPath -Force }

Write-Host "Packaging Lambda with amazon/aws-lambda-python:3.12 ..."
$dockerBin = "D:\ProgramsOrToolsMemory\Docker\resources\bin"
if (Test-Path "$dockerBin\docker.exe") {
    $env:Path = "$dockerBin;C:\Program Files\Docker\cli-plugins;$env:Path"
}

$mountSrc = ($src -replace '\\', '/')
$mountOut = ($outDir -replace '\\', '/')

$cmd = @(
    "run", "--rm",
    "-v", "${mountSrc}:/var/task",
    "-v", "${mountOut}:/out",
    "--entrypoint", "/bin/bash",
    "public.ecr.aws/lambda/python:3.12",
    "-lc",
    "pip install -q -r /var/task/requirements.txt -t /tmp/pkg && cp /var/task/handler.py /tmp/pkg/ && cd /tmp/pkg && zip -qr /out/profile_image_thumbnail.zip ."
)

& docker @cmd
if ($LASTEXITCODE -ne 0) { throw "Docker packaging failed" }
if (-not (Test-Path $zipPath)) { throw "Zip not created: $zipPath" }

Write-Host "Created $zipPath"
Write-Host "02-package-lambda complete."
