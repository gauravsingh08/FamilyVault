# Shared helpers for FamilyVault AWS Phase 7 (S3 profile images)
$ErrorActionPreference = "Stop"

$script:AwsCliRoot = "D:\ProgramsOrToolsMemory\awscli"
$script:AwsDriver = Join-Path (Split-Path $PSScriptRoot -Parent) "phase-4-ecr\aws_driver.py"
$script:Region = if ($env:AWS_REGION) { $env:AWS_REGION } elseif ($env:AWS_DEFAULT_REGION) { $env:AWS_DEFAULT_REGION } else { "ap-south-1" }

$script:ClusterName = "familyvault-cluster"
$script:TaskRoleName = "familyvault-ecsTaskRole"
$script:AuthTaskFamily = "familyvault-auth"
$script:AuthServiceName = "familyvault-auth-svc"
$script:AuthContainerName = "familyvault-auth"
$script:S3PolicyName = "familyvault-auth-s3"
$script:DefaultEnvironment = if ($env:FAMILYVAULT_ENV) { $env:FAMILYVAULT_ENV } else { "prod" }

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

function Get-Phase7Region { return $script:Region }

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0) { throw "Unable to resolve AWS account" }
    return ($json | ConvertFrom-Json).Account
}

function Get-Phase7StatePath { return (Join-Path $PSScriptRoot "phase7-state.json") }

function Read-Phase7State {
    $path = Get-Phase7StatePath
    if (-not (Test-Path $path)) { throw "Missing phase7-state.json. Run 01-create-bucket.ps1 first." }
    return (Get-Content $path -Raw | ConvertFrom-Json)
}

function Write-Phase7State($Object) {
    Write-JsonNoBom (Get-Phase7StatePath) $Object
}

function Write-JsonNoBom([string]$Path, $Object) {
    $utf8NoBom = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($Path, ($Object | ConvertTo-Json -Depth 20), $utf8NoBom)
}

function Get-RoleArn([string]$RoleName) {
    $json = Invoke-Aws iam get-role --role-name $RoleName --output json
    if ($LASTEXITCODE -ne 0) { return $null }
    return ($json | ConvertFrom-Json).Role.Arn
}

function Get-BucketName([string]$Environment = $script:DefaultEnvironment) {
    return "familyvault-$Environment-files"
}
