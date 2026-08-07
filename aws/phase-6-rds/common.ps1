# Shared helpers for FamilyVault AWS Phase 6 (RDS + Redis)
$ErrorActionPreference = "Stop"

$script:AwsCliRoot = "D:\ProgramsOrToolsMemory\awscli"
$script:AwsDriver = Join-Path (Split-Path $PSScriptRoot -Parent) "phase-4-ecr\aws_driver.py"
$script:Region = if ($env:AWS_REGION) { $env:AWS_REGION } elseif ($env:AWS_DEFAULT_REGION) { $env:AWS_DEFAULT_REGION } else { "ap-south-1" }

$script:DbInstanceId = "familyvault-postgres"
$script:DbSubnetGroup = "familyvault-db-subnet"
$script:DbSecurityGroupName = "familyvault-rds-sg"
$script:RedisSecurityGroupName = "familyvault-redis-sg"
$script:RedisSubnetGroup = "familyvault-redis-subnet"
$script:RedisClusterId = "familyvault-redis"
$script:DbMasterUser = "familyvault"
$script:ClusterName = "familyvault-cluster"
$script:ExecutionRoleName = "familyvault-ecsTaskExecutionRole"
$script:TaskRoleName = "familyvault-ecsTaskRole"
$script:LogPrefix = "/ecs/familyvault"
$script:NamespaceName = "familyvault.local"

$script:AppServices = @(
    @{ Name = "gateway"; ImageRepo = "familyvault-gateway"; ContainerName = "familyvault-gateway"; ContainerPort = 8080; Cpu = "512"; Memory = "1024"; TaskFamily = "familyvault-gateway"; ServiceName = "familyvault-gateway-svc" },
    @{ Name = "auth"; ImageRepo = "familyvault-auth"; ContainerName = "familyvault-auth"; ContainerPort = 8081; Cpu = "512"; Memory = "1024"; TaskFamily = "familyvault-auth"; ServiceName = "familyvault-auth-svc" },
    @{ Name = "vault"; ImageRepo = "familyvault-vault"; ContainerName = "familyvault-vault"; ContainerPort = 8082; Cpu = "512"; Memory = "1024"; TaskFamily = "familyvault-vault"; ServiceName = "familyvault-vault-svc" }
)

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

function Get-Phase6Region { return $script:Region }

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0) { throw "Unable to resolve AWS account" }
    return ($json | ConvertFrom-Json).Account
}

function Get-Phase5State {
    $path = Join-Path (Split-Path $PSScriptRoot -Parent) "phase-5-ecs\phase5-state.json"
    if (-not (Test-Path $path)) { throw "Missing phase-5-ecs/phase5-state.json. Finish Phase 5 first." }
    return (Get-Content $path -Raw | ConvertFrom-Json)
}

function Get-Phase6StatePath { return (Join-Path $PSScriptRoot "phase6-state.json") }
function Get-Phase6SecretsPath { return (Join-Path $PSScriptRoot "phase6-secrets.json") }

function Read-Phase6State {
    $path = Get-Phase6StatePath
    if (-not (Test-Path $path)) { throw "Missing phase6-state.json. Run earlier Phase 6 scripts first." }
    return (Get-Content $path -Raw | ConvertFrom-Json)
}

function Read-Phase6Secrets {
    $path = Get-Phase6SecretsPath
    if (-not (Test-Path $path)) { throw "Missing phase6-secrets.json." }
    return (Get-Content $path -Raw | ConvertFrom-Json)
}

function Write-JsonNoBom([string]$Path, $Object) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($Path, ($Object | ConvertTo-Json -Depth 10), $utf8NoBom)
}

function New-DbPassword {
    $chars = (48..57) + (65..90) + (97..122)
    -join (1..24 | ForEach-Object { [char]($chars | Get-Random) })
}

function Get-RoleArn([string]$RoleName) {
    $json = Invoke-Aws iam get-role --role-name $RoleName --output json
    if ($LASTEXITCODE -ne 0) { return $null }
    return ($json | ConvertFrom-Json).Role.Arn
}

function Get-EcrImageUri([string]$RepositoryName) {
    $accountId = Get-AwsAccountId
    $region = Get-Phase6Region
    return "$accountId.dkr.ecr.$region.amazonaws.com/${RepositoryName}:latest"
}

function Ensure-Docker {
    $dockerBin = "D:\ProgramsOrToolsMemory\Docker\resources\bin"
    if (Test-Path "$dockerBin\docker.exe") {
        $env:Path = "$dockerBin;C:\Program Files\Docker\cli-plugins;$env:Path"
    }
    docker info 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Docker Desktop must be running for DB init." }
}
