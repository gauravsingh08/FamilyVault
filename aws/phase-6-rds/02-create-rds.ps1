# Creates Amazon RDS PostgreSQL for FamilyVault
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase6State
$secrets = Read-Phase6Secrets
$region = [string]$state.region
$vpcId = [string]$state.vpcId

# RDS requires subnets in at least 2 Availability Zones
$subJson = Invoke-Aws ec2 describe-subnets --region $region --filters "Name=vpc-id,Values=$vpcId" --output json
if ($LASTEXITCODE -ne 0) { throw "Failed describing subnets: $subJson" }
$allSubnets = @(($subJson | ConvertFrom-Json).Subnets)
$byAz = @($allSubnets | Group-Object -Property AvailabilityZone)
if ($byAz.Count -lt 2) {
    throw "VPC $vpcId has subnets in fewer than 2 AZs. RDS needs >= 2 AZs."
}

$subnetIds = @()
Write-Host "Using subnets across AZs:"
foreach ($group in ($byAz | Sort-Object Name)) {
    $s = $group.Group | Select-Object -First 1
    $subnetIds += [string]$s.SubnetId
    Write-Host ("  {0} -> {1}" -f $s.AvailabilityZone, $s.SubnetId)
}

Assert-AwsCli
$check = Invoke-Aws rds describe-db-subnet-groups --db-subnet-group-name $script:DbSubnetGroup --region $region --output json
if ($LASTEXITCODE -ne 0) {
    Write-Host "Creating DB subnet group $($script:DbSubnetGroup) ..."
    $argList = @(
        "rds", "create-db-subnet-group",
        "--db-subnet-group-name", $script:DbSubnetGroup,
        "--db-subnet-group-description", "FamilyVault RDS subnets",
        "--region", $region,
        "--subnet-ids"
    ) + @($subnetIds) + @("--output", "json")

    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = & python $script:AwsDriver @argList 2>&1
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prev
    $text = (@($out) | ForEach-Object { "$_" } | Where-Object { $_ -notmatch 'File association not found' }) -join "`n"
    if ($code -ne 0) { throw "Failed DB subnet group: $text" }
    Write-Host "Created DB subnet group."
} else {
    Write-Host "DB subnet group exists."
}

function Save-StateWithEndpoint([string]$Endpoint) {
    $next = [ordered]@{
        region = [string]$state.region
        vpcId = [string]$state.vpcId
        ecsSecurityGroupId = [string]$state.ecsSecurityGroupId
        rdsSecurityGroupId = [string]$state.rdsSecurityGroupId
        redisSecurityGroupId = [string]$state.redisSecurityGroupId
        subnetIds = @($subnetIds)
        clusterName = [string]$state.clusterName
        namespaceName = [string]$state.namespaceName
        dbInstanceId = $script:DbInstanceId
        dbEndpoint = $Endpoint
        dbPort = 5432
    }
    if ($state.PSObject.Properties.Name -contains "redisEndpoint" -and $state.redisEndpoint) {
        $next.redisEndpoint = [string]$state.redisEndpoint
    }
    if ($state.PSObject.Properties.Name -contains "redisPort" -and $state.redisPort) {
        $next.redisPort = [int]$state.redisPort
    }
    Write-JsonNoBom (Get-Phase6StatePath) $next
}

$desc = Invoke-Aws rds describe-db-instances --db-instance-identifier $script:DbInstanceId --region $region --output json
if ($LASTEXITCODE -eq 0) {
    Write-Host "RDS instance already exists."
} else {
    Write-Host "Creating RDS instance $($script:DbInstanceId) (often 10-15 minutes) ..."
    $create = Invoke-Aws rds create-db-instance `
        --db-instance-identifier $script:DbInstanceId `
        --db-instance-class db.t3.micro `
        --engine postgres `
        --master-username $secrets.dbUsername `
        --master-user-password $secrets.dbPassword `
        --allocated-storage 20 `
        --storage-type gp2 `
        --vpc-security-group-ids ([string]$state.rdsSecurityGroupId) `
        --db-subnet-group-name $script:DbSubnetGroup `
        --publicly-accessible `
        --backup-retention-period 1 `
        --no-multi-az `
        --no-deletion-protection `
        --db-name postgres `
        --port 5432 `
        --region $region `
        --tags "Key=Project,Value=FamilyVault" "Key=Phase,Value=6" `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating RDS: $create" }
    Write-Host "RDS create requested."
}

Write-Host "Waiting for RDS available ..."
for ($i = 0; $i -lt 60; $i++) {
    $desc = Invoke-Aws rds describe-db-instances --db-instance-identifier $script:DbInstanceId --region $region --output json
    if ($LASTEXITCODE -eq 0) {
        $db = ($desc | ConvertFrom-Json).DBInstances[0]
        $status = [string]$db.DBInstanceStatus
        $endpoint = $null
        if ($db.Endpoint) { $endpoint = [string]$db.Endpoint.Address }
        Write-Host ("  [{0}/60] status={1} endpoint={2}" -f ($i + 1), $status, $endpoint)
        if ($status -eq "available" -and $endpoint) {
            Save-StateWithEndpoint $endpoint
            Write-Host "RDS available: $endpoint"
            return
        }
        if ($status -eq "failed") { throw "RDS failed" }
    }
    Start-Sleep -Seconds 30
}
throw "Timed out waiting for RDS. Re-run 02-create-rds.ps1 later."
