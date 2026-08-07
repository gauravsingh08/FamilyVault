# Creates IAM roles required by ECS Fargate tasks
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-Phase5Region
$accountId = Get-AwsAccountId
Write-Host "Account: $accountId  Region: $region"

$ecsAssume = @'
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": { "Service": "ecs-tasks.amazonaws.com" },
      "Action": "sts:AssumeRole"
    }
  ]
}
'@

$trustPath = Join-Path $env:TEMP "familyvault-ecs-trust.json"
Set-Content -Path $trustPath -Value $ecsAssume -Encoding ascii

function Ensure-Role([string]$RoleName, [string]$Description) {
    $arn = Get-RoleArn $RoleName
    if ($arn) {
        Write-Host "Role exists: $RoleName"
        return $arn
    }
    $out = Invoke-Aws iam create-role `
        --role-name $RoleName `
        --assume-role-policy-document "file://$trustPath" `
        --description $Description `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating role $RoleName : $out" }
    Write-Host "Created role: $RoleName"
    return ($out | ConvertFrom-Json).Role.Arn
}

function Test-ExecutionPolicyAttached {
    $json = Invoke-Aws iam list-attached-role-policies --role-name $script:ExecutionRoleName --output json
    if ($LASTEXITCODE -ne 0) { return $false }
    $arns = @(($json | ConvertFrom-Json).AttachedPolicies | ForEach-Object { $_.PolicyArn })
    return $arns -contains "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
}

$execArn = Ensure-Role $script:ExecutionRoleName "Pull ECR images and write ECS logs for FamilyVault"

if (Test-ExecutionPolicyAttached) {
    Write-Host "Execution policy already attached."
} else {
    $null = Invoke-Aws iam attach-role-policy `
        --role-name $script:ExecutionRoleName `
        --policy-arn "arn:aws:iam::aws:policy/service-role/AmazonECSTaskExecutionRolePolicy"
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Attached AmazonECSTaskExecutionRolePolicy."
    } else {
        Write-Host "WARN: Could not attach execution policy via CLI (AccessDenied is OK)."
        Write-Host "      Confirm in Console: IAM -> Roles -> familyvault-ecsTaskExecutionRole"
        Write-Host "      has policy AmazonECSTaskExecutionRolePolicy. Then continue with 02."
    }
}

$taskArn = Ensure-Role $script:TaskRoleName "Task role for FamilyVault app containers (Phase 5 minimal)"
if (-not $taskArn) {
    Write-Host "WARN: familyvault-ecsTaskRole missing. Create it in Console (no policies needed)."
}

Write-Host "Execution role ARN: $execArn"
Write-Host "Task role ARN:      $(Get-RoleArn $script:TaskRoleName)"
Write-Host "IAM roles step complete."
