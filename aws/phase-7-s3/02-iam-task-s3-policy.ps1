# Phase 7.9 — Attach least-privilege S3 policy to ECS task role
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase7State
$region = [string]$state.region
$bucket = [string]$state.bucketName
$accountId = Get-AwsAccountId
$roleName = $script:TaskRoleName

$roleArn = Get-RoleArn $roleName
if (-not $roleArn) { throw "Missing IAM role $roleName. Finish Phase 5 first." }

$bucketArn = "arn:aws:s3:::${bucket}"
$profilesArn = "arn:aws:s3:::${bucket}/profiles/*"
$thumbsArn = "arn:aws:s3:::${bucket}/thumbnails/*"

$policy = @"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "ListBucketPrefixes",
      "Effect": "Allow",
      "Action": ["s3:ListBucket"],
      "Resource": ["$bucketArn"],
      "Condition": {
        "StringLike": {
          "s3:prefix": ["profiles/*", "thumbnails/*"]
        }
      }
    },
    {
      "Sid": "ObjectReadWriteProfiles",
      "Effect": "Allow",
      "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
      "Resource": ["$profilesArn"]
    },
    {
      "Sid": "ObjectReadThumbnails",
      "Effect": "Allow",
      "Action": ["s3:GetObject"],
      "Resource": ["$thumbsArn"]
    }
  ]
}
"@

$policyPath = Join-Path $env:TEMP "familyvault-auth-s3-policy.json"
Set-Content -Path $policyPath -Value $policy -Encoding ascii
$fileUri = "file://" + ($policyPath -replace '\\', '/')

Write-Host "Putting inline policy $($script:S3PolicyName) on $roleName ..."
$put = Invoke-Aws iam put-role-policy `
    --role-name $roleName `
    --policy-name $script:S3PolicyName `
    --policy-document $fileUri
if ($LASTEXITCODE -ne 0) { throw "put-role-policy failed: $put" }

$state | Add-Member -NotePropertyName taskRoleName -NotePropertyValue $roleName -Force
$state | Add-Member -NotePropertyName s3PolicyName -NotePropertyValue $script:S3PolicyName -Force
$state | Add-Member -NotePropertyName updatedAt -NotePropertyValue ((Get-Date).ToUniversalTime().ToString("o")) -Force
Write-Phase7State $state

Write-Host "IAM S3 policy attached to $roleName (account $accountId, region $region)."
Write-Host "02-iam-task-s3-policy complete."
