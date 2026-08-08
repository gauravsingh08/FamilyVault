# Phase 8 — Create/update Lambda function
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase8State
$p7 = Get-Phase7State
$region = [string]$state.region
$roleArn = [string]$state.roleArn
$bucket = [string]$p7.bucketName
$zipPath = Join-Path $PSScriptRoot "build\profile_image_thumbnail.zip"
if (-not (Test-Path $zipPath)) { throw "Missing $zipPath. Run 02-package-lambda.ps1 first." }

$envVars = "Variables={BUCKET_NAME=$bucket,PROFILE_PREFIX=profiles,THUMB_PREFIX=thumbnails,THUMB_MAX_SIZE=256}"
$zipUri = "fileb://" + ($zipPath -replace '\\', '/')

$existing = Invoke-Aws lambda get-function --function-name $script:FunctionName --region $region --output json
if ($LASTEXITCODE -eq 0) {
    Write-Host "Updating function code ..."
    $upd = Invoke-Aws lambda update-function-code `
        --function-name $script:FunctionName `
        --zip-file $zipUri `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "update-function-code failed: $upd" }

    Start-Sleep -Seconds 3
    $cfg = Invoke-Aws lambda update-function-configuration `
        --function-name $script:FunctionName `
        --runtime $script:Runtime `
        --handler $script:Handler `
        --role $roleArn `
        --timeout $script:TimeoutSeconds `
        --memory-size $script:MemoryMb `
        --environment $envVars `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "update-function-configuration failed: $cfg" }
    $fnArn = ($cfg | ConvertFrom-Json).FunctionArn
} else {
    Write-Host "Creating function $($script:FunctionName) ..."
    $create = Invoke-Aws lambda create-function `
        --function-name $script:FunctionName `
        --runtime $script:Runtime `
        --role $roleArn `
        --handler $script:Handler `
        --zip-file $zipUri `
        --timeout $script:TimeoutSeconds `
        --memory-size $script:MemoryMb `
        --environment $envVars `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "create-function failed: $create" }
    $fnArn = ($create | ConvertFrom-Json).FunctionArn
}

$state | Add-Member -NotePropertyName functionArn -NotePropertyValue $fnArn -Force
$state | Add-Member -NotePropertyName updatedAt -NotePropertyValue ((Get-Date).ToUniversalTime().ToString("o")) -Force
Write-Phase8State $state
Write-Host "Function ARN: $fnArn"
Write-Host "03-create-or-update-lambda complete."
