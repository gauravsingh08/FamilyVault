# Shared helpers for FamilyVault AWS Phase 6.1 (Frontend on ECS)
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
$script:ImageRepo = "familyvault-frontend"
$script:ContainerName = "familyvault-frontend"
$script:ContainerPort = 80
$script:TaskFamily = "familyvault-frontend"
$script:ServiceName = "familyvault-frontend-svc"
$script:DiscoveryName = "frontend"
$script:Cpu = "256"
$script:Memory = "512"

function Assert-AwsCli {
    if (-not (Test-Path $script:AwsCliRoot)) { throw "AWS CLI package not found at $script:AwsCliRoot" }
    if (-not (Test-Path $script:AwsDriver)) { throw "AWS driver not found at $script:AwsDriver" }
    $env:PYTHONPATH = "$script:AwsCliRoot;$env:PYTHONPATH"
}

function Invoke-Aws {
    [CmdletBinding()]
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$AwsArgs)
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
    $global:LASTEXITCODE = $code
    return ($lines -join "`n")
}

function Get-Phase61Region { return $script:Region }

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0) { throw "Unable to resolve AWS account" }
    return ($json | ConvertFrom-Json).Account
}

function Get-Phase5State {
    $path = Join-Path (Split-Path $PSScriptRoot -Parent) "phase-5-ecs\phase5-state.json"
    if (-not (Test-Path $path)) { throw "Missing phase-5-ecs/phase5-state.json" }
    return (Get-Content $path -Raw | ConvertFrom-Json)
}

function Get-RoleArn([string]$RoleName) {
    $json = Invoke-Aws iam get-role --role-name $RoleName --output json
    if ($LASTEXITCODE -ne 0) { return $null }
    return ($json | ConvertFrom-Json).Role.Arn
}

function Get-EcrImageUri {
    $accountId = Get-AwsAccountId
    $region = Get-Phase61Region
    return "$accountId.dkr.ecr.$region.amazonaws.com/$($script:ImageRepo):latest"
}

function Write-JsonNoBom([string]$Path, $Object) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($Path, ($Object | ConvertTo-Json -Depth 20), $utf8NoBom)
}

function Assert-Docker {
    $dockerBin = "D:\ProgramsOrToolsMemory\Docker\resources\bin"
    if (Test-Path "$dockerBin\docker.exe") {
        $env:Path = "$dockerBin;C:\Program Files\Docker\cli-plugins;$env:Path"
    }
    docker info 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Docker Desktop must be running." }
}
