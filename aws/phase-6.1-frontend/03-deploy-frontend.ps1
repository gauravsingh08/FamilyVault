# Registers frontend task definition and creates/updates ECS service
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$p5 = Get-Phase5State
$region = Get-Phase61Region
$accountId = Get-AwsAccountId
$execArn = Get-RoleArn $script:ExecutionRoleName
$taskArn = Get-RoleArn $script:TaskRoleName
if (-not $execArn -or -not $taskArn) { throw "ECS IAM roles missing" }

$sgId = [string]$p5.securityGroupId
$subnetCsv = (@($p5.subnetIds) -join ",")
$namespaceId = $p5.namespaceId
if ($namespaceId -is [System.Array]) { $namespaceId = $namespaceId[0] }
$namespaceId = [string]$namespaceId
$cluster = [string]$p5.clusterName
$image = Get-EcrImageUri
$logGroup = "$($script:LogPrefix)-frontend"

# Ensure log group
$null = Invoke-Aws logs create-log-group --log-group-name $logGroup --region $region
Write-Host "Log group ready: $logGroup"

# Cloud Map service
$list = Invoke-Aws servicediscovery list-services --region $region --filters "Name=NAMESPACE_ID,Values=$namespaceId" --output json
$sdServiceId = $null
if ($LASTEXITCODE -eq 0) {
    $sdServiceId = [string](($list | ConvertFrom-Json).Services |
        Where-Object { $_.Name -eq $script:DiscoveryName } |
        Select-Object -ExpandProperty Id -First 1)
    if ([string]::IsNullOrWhiteSpace($sdServiceId)) { $sdServiceId = $null }
}
if (-not $sdServiceId) {
    $sdBody = [ordered]@{
        Name = $script:DiscoveryName
        NamespaceId = $namespaceId
        DnsConfig = [ordered]@{
            NamespaceId = $namespaceId
            RoutingPolicy = "MULTIVALUE"
            DnsRecords = @(@{ Type = "A"; TTL = 10 })
        }
        HealthCheckCustomConfig = @{ FailureThreshold = 1 }
    }
    $sdFile = Join-Path $env:TEMP "fv-sd-frontend.json"
    Write-JsonNoBom $sdFile $sdBody
    $fileUri = "file://" + ($sdFile -replace '\\', '/')
    $created = Invoke-Aws servicediscovery create-service --cli-input-json $fileUri --region $region --output json
    if ($LASTEXITCODE -ne 0) { throw "Cloud Map create failed: $created" }
    $sdServiceId = [string]($created | ConvertFrom-Json).Service.Id
    Write-Host "Created Cloud Map service frontend ($sdServiceId)"
} else {
    Write-Host "Cloud Map service frontend exists"
}

$sdJson = Invoke-Aws servicediscovery get-service --id $sdServiceId --region $region --output json
$registryArn = [string]($sdJson | ConvertFrom-Json).Service.Arn

$taskDef = [ordered]@{
    family = $script:TaskFamily
    networkMode = "awsvpc"
    requiresCompatibilities = @("FARGATE")
    cpu = $script:Cpu
    memory = $script:Memory
    executionRoleArn = $execArn
    taskRoleArn = $taskArn
    runtimePlatform = @{ operatingSystemFamily = "LINUX"; cpuArchitecture = "X86_64" }
    containerDefinitions = @(
        [ordered]@{
            name = $script:ContainerName
            image = $image
            essential = $true
            portMappings = @(@{ containerPort = [int]$script:ContainerPort; hostPort = [int]$script:ContainerPort; protocol = "tcp" })
            logConfiguration = @{
                logDriver = "awslogs"
                options = @{
                    "awslogs-group" = $logGroup
                    "awslogs-region" = $region
                    "awslogs-stream-prefix" = "ecs"
                }
            }
            healthCheck = @{
                command = @("CMD-SHELL", "wget -q -O /dev/null http://127.0.0.1/health || exit 1")
                interval = 30
                timeout = 5
                retries = 3
                startPeriod = 20
            }
        }
    )
}

$outFile = Join-Path $PSScriptRoot "taskdef-frontend.json"
Write-JsonNoBom $outFile $taskDef
$fileUri = "file://" + ($outFile -replace '\\', '/')
Write-Host "Registering $($script:TaskFamily) ..."
$reg = Invoke-Aws ecs register-task-definition --region $region --cli-input-json $fileUri --output json
if ($LASTEXITCODE -ne 0) { throw "register-task-definition failed: $reg" }
$rev = ($reg | ConvertFrom-Json).taskDefinition.revision
Write-Host "Registered $($script:TaskFamily):$rev"

$existing = Invoke-Aws ecs describe-services --cluster $cluster --services $script:ServiceName --region $region --output json
$active = $false
if ($LASTEXITCODE -eq 0) {
    $svcObj = ($existing | ConvertFrom-Json).services | Select-Object -First 1
    if ($svcObj -and $svcObj.status -eq "ACTIVE") { $active = $true }
}

if ($active) {
    Write-Host "Updating existing service $($script:ServiceName) ..."
    $upd = Invoke-Aws ecs update-service `
        --cluster $cluster `
        --service $script:ServiceName `
        --task-definition $script:TaskFamily `
        --force-new-deployment `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "update-service failed: $upd" }
} else {
    $networkConfig = "awsvpcConfiguration={subnets=[$subnetCsv],securityGroups=[$sgId],assignPublicIp=ENABLED}"
    $registry = "registryArn=$registryArn,containerName=$($script:ContainerName)"
    Write-Host "Creating ECS service $($script:ServiceName) ..."
    $create = Invoke-Aws ecs create-service `
        --cluster $cluster `
        --service-name $script:ServiceName `
        --task-definition $script:TaskFamily `
        --desired-count 1 `
        --launch-type FARGATE `
        --platform-version LATEST `
        --network-configuration $networkConfig `
        --service-registries $registry `
        --scheduling-strategy REPLICA `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "create-service failed: $create" }
}

Write-Host "Frontend service requested. Wait 1-2 minutes, then run 04-verify.ps1"
