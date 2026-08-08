# Phase 7 — Inject S3 env into auth ECS task definition and force redeploy
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase7State
$region = [string]$state.region
$bucket = [string]$state.bucketName
$prefix = if ($state.profilePrefix) { [string]$state.profilePrefix } else { "profiles" }
$cluster = if ($state.clusterName) { [string]$state.clusterName } else { $script:ClusterName }

Write-Host "Describing current $($script:AuthTaskFamily) task definition ..."
$desc = Invoke-Aws ecs describe-task-definition --task-definition $script:AuthTaskFamily --region $region --output json
if ($LASTEXITCODE -ne 0) { throw "describe-task-definition failed: $desc" }
$td = ($desc | ConvertFrom-Json).taskDefinition

function Upsert-Env($envList, [string]$Name, [string]$Value) {
    $found = $false
    foreach ($item in @($envList)) {
        if ($item.name -eq $Name) {
            $item.value = $Value
            $found = $true
            break
        }
    }
    if (-not $found) {
        $envList += @{ name = $Name; value = $Value }
    }
    return @($envList)
}

$containers = @()
foreach ($c in @($td.containerDefinitions)) {
    $env = @($c.environment)
    if (-not $env) { $env = @() }
    if ($c.name -eq $script:AuthContainerName) {
        $env = Upsert-Env $env "AWS_REGION" $region
        $env = Upsert-Env $env "AWS_S3_BUCKET" $bucket
        $env = Upsert-Env $env "AWS_S3_PROFILE_PREFIX" $prefix
    }
    $container = [ordered]@{
        name = $c.name
        image = $c.image
        essential = $c.essential
        portMappings = $c.portMappings
        environment = @($env)
        logConfiguration = $c.logConfiguration
    }
    if ($c.healthCheck) { $container.healthCheck = $c.healthCheck }
    if ($c.secrets) { $container.secrets = $c.secrets }
    if ($c.mountPoints) { $container.mountPoints = $c.mountPoints }
    if ($c.volumesFrom) { $container.volumesFrom = $c.volumesFrom }
    if ($c.dependsOn) { $container.dependsOn = $c.dependsOn }
    $containers += $container
}

$newTd = [ordered]@{
    family = $td.family
    networkMode = $td.networkMode
    requiresCompatibilities = $td.requiresCompatibilities
    cpu = $td.cpu
    memory = $td.memory
    executionRoleArn = $td.executionRoleArn
    taskRoleArn = $td.taskRoleArn
    containerDefinitions = $containers
}
if ($td.runtimePlatform) { $newTd.runtimePlatform = $td.runtimePlatform }
if ($td.volumes) { $newTd.volumes = $td.volumes }

$outFile = Join-Path $PSScriptRoot "taskdef-auth.json"
Write-JsonNoBom $outFile $newTd
$fileUri = "file://" + ($outFile -replace '\\', '/')

Write-Host "Registering updated auth task definition with S3 env ..."
$reg = Invoke-Aws ecs register-task-definition --region $region --cli-input-json $fileUri --output json
if ($LASTEXITCODE -ne 0) { throw "register-task-definition failed: $reg" }
$rev = ($reg | ConvertFrom-Json).taskDefinition.revision
Write-Host "Registered $($script:AuthTaskFamily):$rev"

$upd = Invoke-Aws ecs update-service `
    --cluster $cluster `
    --service $script:AuthServiceName `
    --task-definition $script:AuthTaskFamily `
    --force-new-deployment `
    --region $region `
    --output json
if ($LASTEXITCODE -ne 0) { throw "update-service failed: $upd" }

$state | Add-Member -NotePropertyName clusterName -NotePropertyValue $cluster -Force
$state | Add-Member -NotePropertyName authTaskRevision -NotePropertyValue $rev -Force
$state | Add-Member -NotePropertyName updatedAt -NotePropertyValue ((Get-Date).ToUniversalTime().ToString("o")) -Force
Write-Phase7State $state

Write-Host "Auth service redeploying with AWS_S3_BUCKET=$bucket"
Write-Host "03-update-auth-taskdef complete. Wait for RUNNING, then run 04-verify.ps1"
