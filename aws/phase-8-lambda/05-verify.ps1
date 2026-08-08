# Phase 8 — Verify Lambda, IAM, and S3 notification wiring
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase8State
$p7 = Get-Phase7State
$region = [string]$state.region
$bucket = [string]$p7.bucketName
$ok = $true

$fn = Invoke-Aws lambda get-function --function-name $script:FunctionName --region $region --output json
if ($LASTEXITCODE -ne 0) { Write-Host "FAIL: function missing"; $ok = $false } else { Write-Host "OK: function exists" }

$role = Get-RoleArn $script:LambdaRoleName
if (-not $role) { Write-Host "FAIL: lambda role missing"; $ok = $false } else { Write-Host "OK: role $role" }

$pol = Invoke-Aws iam get-role-policy --role-name $script:LambdaRoleName --policy-name $script:LambdaPolicyName --output json
if ($LASTEXITCODE -ne 0) { Write-Host "FAIL: lambda policy missing"; $ok = $false } else { Write-Host "OK: lambda inline policy present" }

$notif = Invoke-Aws s3api get-bucket-notification-configuration --bucket $bucket --region $region --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "FAIL: cannot read bucket notification"
    $ok = $false
} else {
    $cfg = $notif | ConvertFrom-Json
    $match = @($cfg.LambdaFunctionConfigurations) | Where-Object { $_.Id -eq "familyvault-profile-image-created" }
    if ($match) {
        Write-Host "OK: S3 notification wired to Lambda"
    } else {
        Write-Host "FAIL: expected notification not found: $notif"
        $ok = $false
    }
}

Write-Host ""
Write-Host "Manual integration check:"
Write-Host "  1. Upload a profile image via the app (POST /api/users/me/profile-image)"
Write-Host "  2. Wait a few seconds"
Write-Host "  3. aws s3 ls s3://$bucket/thumbnails/ --recursive"
Write-Host "  4. CloudWatch logs: /aws/lambda/$($script:FunctionName)"

if (-not $ok) { throw "Phase 8 verification failed." }
Write-Host "05-verify complete."
