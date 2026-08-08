# Phase 7.1 — Create private S3 bucket for FamilyVault profile files
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-Phase7Region
$accountId = Get-AwsAccountId
$environment = if ($args.Count -gt 0) { [string]$args[0] } elseif ($env:FAMILYVAULT_ENV) { $env:FAMILYVAULT_ENV } else { $script:DefaultEnvironment }
$bucket = Get-BucketName $environment

Write-Host "Account: $accountId  Region: $region  Environment: $environment"
Write-Host "Bucket:  $bucket"

$exists = Invoke-Aws s3api head-bucket --bucket $bucket --region $region 2>&1
if ($LASTEXITCODE -eq 0) {
    Write-Host "Bucket already exists: $bucket"
} else {
    if ($region -eq "us-east-1") {
        $create = Invoke-Aws s3api create-bucket --bucket $bucket --region $region --output json
    } else {
        $create = Invoke-Aws s3api create-bucket `
            --bucket $bucket `
            --region $region `
            --create-bucket-configuration "LocationConstraint=$region" `
            --output json
    }
    if ($LASTEXITCODE -ne 0) { throw "create-bucket failed: $create" }
    Write-Host "Created bucket: $bucket"
}

$pab = Invoke-Aws s3api put-public-access-block `
    --bucket $bucket `
    --public-access-block-configuration "BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true" `
    --region $region
if ($LASTEXITCODE -ne 0) { throw "put-public-access-block failed: $pab" }
Write-Host "Block Public Access enabled."

$own = Invoke-Aws s3api put-bucket-ownership-controls `
    --bucket $bucket `
    --ownership-controls "Rules=[{ObjectOwnership=BucketOwnerEnforced}]" `
    --region $region
if ($LASTEXITCODE -ne 0) { Write-Host "WARN: ownership controls: $own" } else { Write-Host "BucketOwnerEnforced ownership set." }

$enc = Invoke-Aws s3api put-bucket-encryption `
    --bucket $bucket `
    --server-side-encryption-configuration '{\"Rules\":[{\"ApplyServerSideEncryptionByDefault\":{\"SSEAlgorithm\":\"AES256\"}}]}' `
    --region $region
if ($LASTEXITCODE -ne 0) { throw "put-bucket-encryption failed: $enc" }
Write-Host "Default AES256 encryption enabled."

$versioning = Invoke-Aws s3api put-bucket-versioning `
    --bucket $bucket `
    --versioning-configuration Status=Enabled `
    --region $region
if ($LASTEXITCODE -ne 0) { Write-Host "WARN: versioning: $versioning" } else { Write-Host "Versioning enabled." }

$state = [ordered]@{
    environment = $environment
    region = $region
    accountId = $accountId
    bucketName = $bucket
    profilePrefix = "profiles"
    thumbnailPrefix = "thumbnails"
    updatedAt = (Get-Date).ToUniversalTime().ToString("o")
}
Write-Phase7State $state
Write-Host "Wrote phase7-state.json"
Write-Host "01-create-bucket complete."
