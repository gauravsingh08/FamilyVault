# Tags local images and pushes them to ECR
. "$PSScriptRoot\common.ps1"
Assert-AwsCli
Assert-Docker

$region = Get-AwsRegion
$accountId = Get-AwsAccountId
$registry = Get-EcrRegistry -AccountId $accountId -Region $region

Write-Host "Account: $accountId"
Write-Host "Region:  $region"
Write-Host "Registry: $registry"

$password = Invoke-Aws ecr get-login-password --region $region
if ($LASTEXITCODE -ne 0 -or -not $password) {
    throw "ECR docker login failed (could not get login password)"
}

$password | docker login --username AWS --password-stdin $registry
if ($LASTEXITCODE -ne 0) { throw "ECR docker login failed" }

foreach ($svc in $Services) {
    $local = "$($svc.Name):latest"
    $remote = "$registry/$($svc.Name):latest"

    docker image inspect $local 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Local image missing: $local - run 01-build-images.ps1 first"
    }

    Write-Host "Pushing $remote ..."
    docker tag $local $remote
    docker push $remote
    if ($LASTEXITCODE -ne 0) { throw "Push failed for $($svc.Name)" }
}

Write-Host "Done."
