# Phase 7 — Verify S3 bucket security, IAM policy, and auth task env
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase7State
$region = [string]$state.region
$bucket = [string]$state.bucketName
$ok = $true

Write-Host "Checking bucket $bucket ..."
$null = Invoke-Aws s3api head-bucket --bucket $bucket --region $region
if ($LASTEXITCODE -ne 0) { Write-Host "FAIL: bucket missing"; $ok = $false } else { Write-Host "OK: bucket exists" }

$pab = Invoke-Aws s3api get-public-access-block --bucket $bucket --region $region --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "FAIL: cannot read public access block"
    $ok = $false
} else {
    $cfg = ($pab | ConvertFrom-Json).PublicAccessBlockConfiguration
    if ($cfg.BlockPublicAcls -and $cfg.IgnorePublicAcls -and $cfg.BlockPublicPolicy -and $cfg.RestrictPublicBuckets) {
        Write-Host "OK: Block Public Access all true"
    } else {
        Write-Host "FAIL: Block Public Access incomplete: $pab"
        $ok = $false
    }
}

$pol = Invoke-Aws iam get-role-policy --role-name $script:TaskRoleName --policy-name $script:S3PolicyName --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "FAIL: inline policy $($script:S3PolicyName) missing on $($script:TaskRoleName)"
    $ok = $false
} else {
    Write-Host "OK: IAM policy $($script:S3PolicyName) present"
}

$td = Invoke-Aws ecs describe-task-definition --task-definition $script:AuthTaskFamily --region $region --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "FAIL: cannot describe auth task definition"
    $ok = $false
} else {
    $container = (($td | ConvertFrom-Json).taskDefinition.containerDefinitions | Where-Object { $_.name -eq $script:AuthContainerName } | Select-Object -First 1)
    $envMap = @{}
    foreach ($e in @($container.environment)) { $envMap[$e.name] = $e.value }
    foreach ($required in @("AWS_REGION", "AWS_S3_BUCKET", "AWS_S3_PROFILE_PREFIX")) {
        if (-not $envMap.ContainsKey($required) -or [string]::IsNullOrWhiteSpace($envMap[$required])) {
            Write-Host "FAIL: auth task missing env $required"
            $ok = $false
        } else {
            Write-Host "OK: auth env $required=$($envMap[$required])"
        }
    }
    if ($envMap["AWS_S3_BUCKET"] -and $envMap["AWS_S3_BUCKET"] -ne $bucket) {
        Write-Host "WARN: task bucket $($envMap['AWS_S3_BUCKET']) != state bucket $bucket"
    }
}

if (-not $ok) { throw "Phase 7 verification failed." }
Write-Host "04-verify complete — Phase 7 infrastructure looks healthy."
