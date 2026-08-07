# Verifies each ECR repository has at least one image
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-AwsRegion
$failed = $false

foreach ($svc in $Services) {
    $name = $svc.Name
    $json = Invoke-Aws ecr list-images --repository-name $name --region $region --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "MISSING $name  (list-images failed)"
        $failed = $true
        continue
    }
    $images = $json | ConvertFrom-Json
    $count = @($images.imageIds).Count
    if ($count -lt 1) {
        Write-Host "MISSING $name  imageCount=0"
        $failed = $true
    } else {
        Write-Host ("OK {0,-24} imageCount={1}" -f $name, $count)
    }
}

if ($failed) {
    throw "One or more repositories have no images. Re-run 03-push-images.ps1"
}

Write-Host "All ECR images verified."
