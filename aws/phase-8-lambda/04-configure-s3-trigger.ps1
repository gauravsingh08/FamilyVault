# Phase 8 — Allow S3 to invoke Lambda and attach ObjectCreated notification for profiles/
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase8State
$p7 = Get-Phase7State
$region = [string]$state.region
$bucket = [string]$p7.bucketName
$fnArn = [string]$state.functionArn
$accountId = [string]$state.accountId
if (-not $fnArn) { throw "Missing functionArn in phase8-state.json" }

$statementId = "AllowS3InvokeFromFamilyVaultFiles"
$sourceArn = "arn:aws:s3:::${bucket}"

Write-Host "Adding Lambda permission for S3 bucket $bucket ..."
# Idempotent: remove old statement if present, then add.
$null = Invoke-Aws lambda remove-permission --function-name $script:FunctionName --statement-id $statementId --region $region
$perm = Invoke-Aws lambda add-permission `
    --function-name $script:FunctionName `
    --statement-id $statementId `
    --action "lambda:InvokeFunction" `
    --principal s3.amazonaws.com `
    --source-arn $sourceArn `
    --source-account $accountId `
    --region $region `
    --output json
if ($LASTEXITCODE -ne 0) { throw "add-permission failed: $perm" }

$notification = @"
{
  "LambdaFunctionConfigurations": [
    {
      "Id": "familyvault-profile-image-created",
      "LambdaFunctionArn": "$fnArn",
      "Events": ["s3:ObjectCreated:*"],
      "Filter": {
        "Key": {
          "FilterRules": [
            { "Name": "prefix", "Value": "profiles/" }
          ]
        }
      }
    }
  ]
}
"@
$notifPath = Join-Path $env:TEMP "familyvault-s3-notification.json"
Set-Content -Path $notifPath -Value $notification -Encoding ascii
$notifUri = "file://" + ($notifPath -replace '\\', '/')

Write-Host "Configuring S3 event notification (prefix=profiles/ only) ..."
$put = Invoke-Aws s3api put-bucket-notification-configuration `
    --bucket $bucket `
    --notification-configuration $notifUri `
    --region $region
if ($LASTEXITCODE -ne 0) { throw "put-bucket-notification-configuration failed: $put" }

$state | Add-Member -NotePropertyName notificationId -NotePropertyValue "familyvault-profile-image-created" -Force
$state | Add-Member -NotePropertyName updatedAt -NotePropertyValue ((Get-Date).ToUniversalTime().ToString("o")) -Force
Write-Phase8State $state
Write-Host "04-configure-s3-trigger complete."
Write-Host "Thumbnail uploads under thumbnails/ will NOT re-invoke Lambda (prefix filter)."
