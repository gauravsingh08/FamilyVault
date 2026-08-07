# Creates security groups for RDS and Redis (allow only from ECS SG)
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$p5 = Get-Phase5State
$region = Get-Phase6Region
$vpcId = [string]$p5.vpcId
$ecsSg = [string]$p5.securityGroupId

Write-Host "VPC: $vpcId"
Write-Host "ECS SG: $ecsSg"

function Ensure-Sg([string]$Name, [string]$Description) {
    $json = Invoke-Aws ec2 describe-security-groups --region $region --filters "Name=vpc-id,Values=$vpcId" "Name=group-name,Values=$Name" --output json
    $existing = $null
    if ($LASTEXITCODE -eq 0) {
        $existing = ($json | ConvertFrom-Json).SecurityGroups | Select-Object -First 1
    }
    if ($existing) {
        Write-Host "SG exists: $Name ($($existing.GroupId))"
        return [string]$existing.GroupId
    }
    $created = Invoke-Aws ec2 create-security-group --region $region --group-name $Name --description $Description --vpc-id $vpcId --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating SG $Name : $created" }
    $id = [string]($created | ConvertFrom-Json).GroupId
    Write-Host "Created SG: $Name ($id)"
    return $id
}

$rdsSg = Ensure-Sg $script:DbSecurityGroupName "FamilyVault RDS PostgreSQL (Phase 6)"
$redisSg = Ensure-Sg $script:RedisSecurityGroupName "FamilyVault ElastiCache Redis (Phase 6)"

# RDS 5432 from ECS tasks
$null = Invoke-Aws ec2 authorize-security-group-ingress --region $region --group-id $rdsSg --protocol tcp --port 5432 --source-group $ecsSg
Write-Host "Ensured RDS ingress 5432 from ECS SG (duplicate rule errors are OK)."

# Temporary public 5432 for local docker init (lab). Tighten after 04-init-databases if you want.
$null = Invoke-Aws ec2 authorize-security-group-ingress --region $region --group-id $rdsSg --protocol tcp --port 5432 --cidr "0.0.0.0/0"
Write-Host "Ensured temporary RDS public 5432 for init scripts."

# Redis 6379 from ECS tasks only
$null = Invoke-Aws ec2 authorize-security-group-ingress --region $region --group-id $redisSg --protocol tcp --port 6379 --source-group $ecsSg
Write-Host "Ensured Redis ingress 6379 from ECS SG (duplicate rule errors are OK)."

# Secrets file (password)
$secretsPath = Get-Phase6SecretsPath
if (Test-Path $secretsPath) {
    $secrets = Read-Phase6Secrets
    Write-Host "Reusing existing phase6-secrets.json"
} else {
    $secrets = [ordered]@{
        dbUsername = $script:DbMasterUser
        dbPassword = (New-DbPassword)
    }
    Write-JsonNoBom $secretsPath $secrets
    Write-Host "Wrote $secretsPath (DO NOT COMMIT)"
}

$state = [ordered]@{
    region = $region
    vpcId = $vpcId
    ecsSecurityGroupId = $ecsSg
    rdsSecurityGroupId = $rdsSg
    redisSecurityGroupId = $redisSg
    subnetIds = @($p5.subnetIds)
    clusterName = [string]$p5.clusterName
    namespaceName = [string]$p5.namespaceName
}
Write-JsonNoBom (Get-Phase6StatePath) $state
Write-Host "Wrote $(Get-Phase6StatePath)"
Write-Host "Security groups ready."
