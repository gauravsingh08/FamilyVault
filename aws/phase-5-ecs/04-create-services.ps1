# Creates ECS Fargate services with public IP + Cloud Map discovery
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$statePath = Join-Path $PSScriptRoot "phase5-state.json"
if (-not (Test-Path $statePath)) { throw "Missing phase5-state.json. Run 02-create-cluster-network.ps1 first." }
$state = Get-Content $statePath -Raw | ConvertFrom-Json
$region = $state.region
$sgId = [string]$state.securityGroupId
$subnetCsv = (@($state.subnetIds) -join ",")
$namespaceId = $state.namespaceId
if ($namespaceId -is [System.Array]) { $namespaceId = $namespaceId[0] }
$namespaceId = [string]$namespaceId

Write-Host "Cluster: $($state.clusterName)"
Write-Host "SG:      $sgId"
Write-Host "Subnets: $subnetCsv"
Write-Host "NamespaceId: $namespaceId"

foreach ($svc in $script:AppServices) {
    # Ensure Cloud Map service exists
    $list = Invoke-Aws servicediscovery list-services --region $region --filters "Name=NAMESPACE_ID,Values=$namespaceId" --output json
    $sdServiceId = $null
    if ($LASTEXITCODE -eq 0) {
        $sdServiceId = [string](($list | ConvertFrom-Json).Services |
            Where-Object { $_.Name -eq $svc.DiscoveryName } |
            Select-Object -ExpandProperty Id -First 1)
        if ([string]::IsNullOrWhiteSpace($sdServiceId)) { $sdServiceId = $null }
    }
    if (-not $sdServiceId) {
        $sdBody = [ordered]@{
            Name = $svc.DiscoveryName
            NamespaceId = $namespaceId
            DnsConfig = [ordered]@{
                NamespaceId = $namespaceId
                RoutingPolicy = "MULTIVALUE"
                DnsRecords = @(@{ Type = "A"; TTL = 10 })
            }
            HealthCheckCustomConfig = @{ FailureThreshold = 1 }
        }
        $sdFile = Join-Path $env:TEMP ("fv-sd-{0}.json" -f $svc.DiscoveryName)
        $utf8NoBom = New-Object System.Text.UTF8Encoding $false
        [System.IO.File]::WriteAllText($sdFile, ($sdBody | ConvertTo-Json -Depth 10), $utf8NoBom)
        $fileUri = "file://" + ($sdFile -replace '\\', '/')
        $created = Invoke-Aws servicediscovery create-service --cli-input-json $fileUri --region $region --output json
        if ($LASTEXITCODE -ne 0) { throw "Cloud Map service create failed for $($svc.DiscoveryName): $created" }
        $sdServiceId = [string]($created | ConvertFrom-Json).Service.Id
        Write-Host "Created Cloud Map service: $($svc.DiscoveryName) ($sdServiceId)"
    } else {
        Write-Host "Cloud Map service exists: $($svc.DiscoveryName)"
    }

    $sdServiceArn = Invoke-Aws servicediscovery get-service --id $sdServiceId --region $region --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed get-service: $sdServiceArn" }
    $registryArn = ($sdServiceArn | ConvertFrom-Json).Service.Arn

    $existing = Invoke-Aws ecs describe-services --cluster $state.clusterName --services $svc.ServiceName --region $region --output json
    $active = $false
    if ($LASTEXITCODE -eq 0) {
        $svcObj = ($existing | ConvertFrom-Json).services | Select-Object -First 1
        if ($svcObj -and $svcObj.status -eq "ACTIVE") { $active = $true }
    }

    if ($active) {
        Write-Host "ECS service exists: $($svc.ServiceName) - updating to latest task def"
        $upd = Invoke-Aws ecs update-service `
            --cluster $state.clusterName `
            --service $svc.ServiceName `
            --task-definition $svc.TaskFamily `
            --force-new-deployment `
            --region $region `
            --output json
        if ($LASTEXITCODE -ne 0) { throw "update-service failed: $upd" }
        continue
    }

    $networkConfig = "awsvpcConfiguration={subnets=[$subnetCsv],securityGroups=[$sgId],assignPublicIp=ENABLED}"
    # A-record Cloud Map registries must NOT include containerPort
    $registry = "registryArn=$registryArn,containerName=$($svc.ContainerName)"

    Write-Host "Creating ECS service $($svc.ServiceName) ..."
    $create = Invoke-Aws ecs create-service `
        --cluster $state.clusterName `
        --service-name $svc.ServiceName `
        --task-definition $svc.TaskFamily `
        --desired-count 1 `
        --launch-type FARGATE `
        --platform-version LATEST `
        --network-configuration $networkConfig `
        --service-registries $registry `
        --scheduling-strategy REPLICA `
        --region $region `
        --output json

    if ($LASTEXITCODE -ne 0) { throw "create-service failed for $($svc.ServiceName): $create" }
    Write-Host "Created ECS service: $($svc.ServiceName)"
}

Write-Host "ECS services requested. Tasks may restart until Postgres/Redis exist (Phase 6)."
Write-Host "Run 05-verify-ecs.ps1 to inspect status and public IPs."
