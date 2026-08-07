# Shared helpers for FamilyVault AWS Phase 5 (ECS Fargate)
$ErrorActionPreference = "Stop"

$script:AwsCliRoot = "D:\ProgramsOrToolsMemory\awscli"
$script:AwsDriver = Join-Path (Split-Path $PSScriptRoot -Parent) "phase-4-ecr\aws_driver.py"
$script:Region = if ($env:AWS_REGION) { $env:AWS_REGION } elseif ($env:AWS_DEFAULT_REGION) { $env:AWS_DEFAULT_REGION } else { "ap-south-1" }

$script:ClusterName = "familyvault-cluster"
$script:SecurityGroupName = "familyvault-ecs-sg"
$script:ExecutionRoleName = "familyvault-ecsTaskExecutionRole"
$script:TaskRoleName = "familyvault-ecsTaskRole"
$script:LogPrefix = "/ecs/familyvault"
$script:NamespaceName = "familyvault.local"

$script:AppServices = @(
    @{
        Name          = "gateway"
        ImageRepo     = "familyvault-gateway"
        ContainerName = "familyvault-gateway"
        ContainerPort = 8080
        Cpu           = "512"
        Memory        = "1024"
        TaskFamily    = "familyvault-gateway"
        ServiceName   = "familyvault-gateway-svc"
        DiscoveryName = "gateway"
    },
    @{
        Name          = "auth"
        ImageRepo     = "familyvault-auth"
        ContainerName = "familyvault-auth"
        ContainerPort = 8081
        Cpu           = "512"
        Memory        = "1024"
        TaskFamily    = "familyvault-auth"
        ServiceName   = "familyvault-auth-svc"
        DiscoveryName = "auth"
    },
    @{
        Name          = "vault"
        ImageRepo     = "familyvault-vault"
        ContainerName = "familyvault-vault"
        ContainerPort = 8082
        Cpu           = "512"
        Memory        = "1024"
        TaskFamily    = "familyvault-vault"
        ServiceName   = "familyvault-vault-svc"
        DiscoveryName = "vault"
    }
)

function Assert-AwsCli {
    if (-not (Test-Path $script:AwsCliRoot)) {
        throw "AWS CLI package not found at $script:AwsCliRoot"
    }
    if (-not (Test-Path $script:AwsDriver)) {
        throw "AWS driver not found at $script:AwsDriver"
    }
    $env:PYTHONPATH = "$script:AwsCliRoot;$env:PYTHONPATH"
}

function Invoke-Aws {
    [CmdletBinding()]
    param(
        [Parameter(ValueFromRemainingArguments = $true)]
        [string[]]$AwsArgs
    )
    Assert-AwsCli
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $output = & python $script:AwsDriver @AwsArgs 2>&1
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prev

    $lines = New-Object System.Collections.Generic.List[string]
    foreach ($item in @($output)) {
        $text = if ($item -is [System.Management.Automation.ErrorRecord]) { $item.ToString() } else { "$item" }
        if ([string]::IsNullOrWhiteSpace($text)) { continue }
        if ($text -match 'File association not found for extension \.py') { continue }
        [void]$lines.Add($text)
    }

    $textOut = ($lines -join "`n")
    $global:LASTEXITCODE = $code
    return $textOut
}

function Get-Phase5Region { return $script:Region }

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0 -or -not $json) { throw "Unable to resolve AWS account. Run aws configure first." }
    return ($json | ConvertFrom-Json).Account
}

function Get-DefaultVpcId {
    $json = Invoke-Aws ec2 describe-vpcs --region (Get-Phase5Region) --filters "Name=isDefault,Values=true" --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed to describe VPCs: $json" }
    $vpc = ($json | ConvertFrom-Json).Vpcs | Select-Object -First 1
    if (-not $vpc) { throw "No default VPC in $((Get-Phase5Region))." }
    return $vpc.VpcId
}

function Get-DefaultSubnetIds([string]$VpcId) {
    $json = Invoke-Aws ec2 describe-subnets --region (Get-Phase5Region) --filters "Name=vpc-id,Values=$VpcId" --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed to describe subnets: $json" }
    $ids = @(($json | ConvertFrom-Json).Subnets | ForEach-Object { $_.SubnetId })
    if ($ids.Count -lt 1) { throw "No subnets in VPC $VpcId" }
    return $ids
}

function Get-EcrImageUri([string]$RepositoryName) {
    $accountId = Get-AwsAccountId
    $region = Get-Phase5Region
    return "$accountId.dkr.ecr.$region.amazonaws.com/${RepositoryName}:latest"
}

function Get-RoleArn([string]$RoleName) {
    $json = Invoke-Aws iam get-role --role-name $RoleName --output json
    if ($LASTEXITCODE -ne 0) { return $null }
    return ($json | ConvertFrom-Json).Role.Arn
}
