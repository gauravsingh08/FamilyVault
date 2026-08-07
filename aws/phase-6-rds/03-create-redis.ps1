# Creates ElastiCache Redis for FamilyVault (needed so ECS apps can boot)
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase6State
$region = [string]$state.region
$vpcId = [string]$state.vpcId

# Prefer multi-AZ subnet selection (same as RDS)
$subJson = Invoke-Aws ec2 describe-subnets --region $region --filters "Name=vpc-id,Values=$vpcId" --output json
if ($LASTEXITCODE -ne 0) { throw "Failed describing subnets: $subJson" }
$allSubnets = @(($subJson | ConvertFrom-Json).Subnets)
$byAz = @($allSubnets | Group-Object -Property AvailabilityZone)
$subnetIds = @()
foreach ($group in ($byAz | Sort-Object Name)) {
    $subnetIds += [string]($group.Group | Select-Object -First 1).SubnetId
}
Write-Host "Redis subnets: $($subnetIds -join ', ')"

# ElastiCache service-linked role (one-time)
$slr = Invoke-Aws iam get-role --role-name AWSServiceRoleForElastiCache --output json
if ($LASTEXITCODE -eq 0) {
    Write-Host "ElastiCache service-linked role exists."
} else {
    Write-Host "Creating ElastiCache service-linked role ..."
    $createdSlr = Invoke-Aws iam create-service-linked-role --aws-service-name elasticache.amazonaws.com --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "WARN: Could not create SLR (may already exist or need admin): $createdSlr"
    } else {
        Write-Host "Created AWSServiceRoleForElastiCache. Waiting 15s ..."
        Start-Sleep -Seconds 15
    }
}

$check = Invoke-Aws elasticache describe-cache-subnet-groups --cache-subnet-group-name $script:RedisSubnetGroup --region $region --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "Creating Redis subnet group ..."
    $argList = @(
        "elasticache", "create-cache-subnet-group",
        "--cache-subnet-group-name", $script:RedisSubnetGroup,
        "--cache-subnet-group-description", "FamilyVault Redis subnets",
        "--region", $region,
        "--subnet-ids"
    ) + @($subnetIds) + @("--output", "json")
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = & python $script:AwsDriver @argList 2>&1
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prev
    $text = (@($out) | ForEach-Object { "$_" } | Where-Object { $_ -notmatch 'File association not found' }) -join "`n"
    if ($code -ne 0) { throw "Failed Redis subnet group: $text" }
} else {
    Write-Host "Redis subnet group exists."
}

$desc = Invoke-Aws elasticache describe-cache-clusters --cache-cluster-id $script:RedisClusterId --show-cache-node-info --region $region --output json
if ($LASTEXITCODE -eq 0) {
    Write-Host "Redis cluster already exists."
} else {
    $created = $false
    for ($attempt = 1; $attempt -le 5; $attempt++) {
        Write-Host "Creating Redis $($script:RedisClusterId) (attempt $attempt/5) ..."
        $create = Invoke-Aws elasticache create-cache-cluster `
            --cache-cluster-id $script:RedisClusterId `
            --cache-node-type cache.t3.micro `
            --engine redis `
            --engine-version "7.1" `
            --num-cache-nodes 1 `
            --cache-subnet-group-name $script:RedisSubnetGroup `
            --security-group-ids ([string]$state.redisSecurityGroupId) `
            --region $region `
            --output json
        if ($LASTEXITCODE -eq 0) {
            $created = $true
            break
        }
        Write-Host "Create failed: $create"
        if ($attempt -lt 5) {
            Write-Host "Waiting 30s before retry (InvalidCredentialsException is often transient) ..."
            Start-Sleep -Seconds 30
        }
    }
    if (-not $created) {
        Write-Host ""
        Write-Host "CLI create failed. Create Redis in Console, then re-run this script:"
        Write-Host "  ElastiCache -> Redis OSS caches -> Create"
        Write-Host "  Name: familyvault-redis"
        Write-Host "  Node type: cache.t3.micro"
        Write-Host "  Subnet group: familyvault-redis-subnet"
        Write-Host "  Security group: familyvault-redis-sg"
        throw "Failed creating Redis after retries."
    }
}

Write-Host "Waiting for Redis available ..."
for ($i = 0; $i -lt 40; $i++) {
    $desc = Invoke-Aws elasticache describe-cache-clusters --cache-cluster-id $script:RedisClusterId --show-cache-node-info --region $region --output json
    if ($LASTEXITCODE -eq 0) {
        $c = ($desc | ConvertFrom-Json).CacheClusters[0]
        $status = [string]$c.CacheClusterStatus
        $endpoint = $null
        $port = 6379
        if ($c.CacheNodes -and $c.CacheNodes[0].Endpoint) {
            $endpoint = [string]$c.CacheNodes[0].Endpoint.Address
            $port = [int]$c.CacheNodes[0].Endpoint.Port
        }
        Write-Host ("  [{0}/40] status={1} endpoint={2}" -f ($i + 1), $status, $endpoint)
        if ($status -eq "available" -and $endpoint) {
            $next = [ordered]@{
                region = [string]$state.region
                vpcId = [string]$state.vpcId
                ecsSecurityGroupId = [string]$state.ecsSecurityGroupId
                rdsSecurityGroupId = [string]$state.rdsSecurityGroupId
                redisSecurityGroupId = [string]$state.redisSecurityGroupId
                subnetIds = @($subnetIds)
                clusterName = [string]$state.clusterName
                namespaceName = [string]$state.namespaceName
                dbInstanceId = [string]$state.dbInstanceId
                dbEndpoint = [string]$state.dbEndpoint
                dbPort = 5432
                redisClusterId = $script:RedisClusterId
                redisEndpoint = $endpoint
                redisPort = $port
            }
            Write-JsonNoBom (Get-Phase6StatePath) $next
            Write-Host "Redis available: ${endpoint}:$port"
            return
        }
    }
    Start-Sleep -Seconds 30
}
throw "Timed out waiting for Redis. Re-run 03-create-redis.ps1 later."
