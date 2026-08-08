# Phase 8 — Create Lambda execution role with least-privilege S3 + logs
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$p7 = Get-Phase7State
$region = if ($p7.region) { [string]$p7.region } else { Get-Phase8Region }
$bucket = [string]$p7.bucketName
$accountId = Get-AwsAccountId

$trust = @'
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": { "Service": "lambda.amazonaws.com" },
      "Action": "sts:AssumeRole"
    }
  ]
}
'@
$trustPath = Join-Path $env:TEMP "familyvault-lambda-trust.json"
Set-Content -Path $trustPath -Value $trust -Encoding ascii
$trustUri = "file://" + ($trustPath -replace '\\', '/')

$roleArn = Get-RoleArn $script:LambdaRoleName
if ($roleArn) {
    Write-Host "Role exists: $($script:LambdaRoleName)"
} else {
    $create = Invoke-Aws iam create-role `
        --role-name $script:LambdaRoleName `
        --assume-role-policy-document $trustUri `
        --description "FamilyVault profile thumbnail Lambda" `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "create-role failed: $create" }
    $roleArn = ($create | ConvertFrom-Json).Role.Arn
    Write-Host "Created role: $roleArn"
}

$policy = @"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "CloudWatchLogs",
      "Effect": "Allow",
      "Action": [
        "logs:CreateLogGroup",
        "logs:CreateLogStream",
        "logs:PutLogEvents"
      ],
      "Resource": "arn:aws:logs:${region}:${accountId}:log-group:/aws/lambda/$($script:FunctionName):*"
    },
    {
      "Sid": "ReadProfiles",
      "Effect": "Allow",
      "Action": ["s3:GetObject"],
      "Resource": ["arn:aws:s3:::${bucket}/profiles/*"]
    },
    {
      "Sid": "WriteThumbnails",
      "Effect": "Allow",
      "Action": ["s3:PutObject"],
      "Resource": ["arn:aws:s3:::${bucket}/thumbnails/*"]
    }
  ]
}
"@
$policyPath = Join-Path $env:TEMP "familyvault-lambda-s3.json"
Set-Content -Path $policyPath -Value $policy -Encoding ascii
$policyUri = "file://" + ($policyPath -replace '\\', '/')

$put = Invoke-Aws iam put-role-policy `
    --role-name $script:LambdaRoleName `
    --policy-name $script:LambdaPolicyName `
    --policy-document $policyUri
if ($LASTEXITCODE -ne 0) { throw "put-role-policy failed: $put" }

$state = [ordered]@{
    region = $region
    accountId = $accountId
    bucketName = $bucket
    roleName = $script:LambdaRoleName
    roleArn = $roleArn
    functionName = $script:FunctionName
    updatedAt = (Get-Date).ToUniversalTime().ToString("o")
}
Write-Phase8State $state
Write-Host "01-create-lambda-role complete. Wait ~10s for IAM propagation before 03."
