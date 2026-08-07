# Shared helpers for FamilyVault AWS Phase 4 (ECR)
$ErrorActionPreference = "Stop"

$script:Services = @(
    @{ Name = "familyvault-gateway";  Context = "familyvault-gateway" },
    @{ Name = "familyvault-auth";     Context = "familyvault-auth" },
    @{ Name = "familyvault-vault";    Context = "familyvault-vault" },
    @{ Name = "familyvault-frontend"; Context = "familyvault-frontend" }
)

$script:AwsCliRoot = "D:\ProgramsOrToolsMemory\awscli"
$script:AwsDriver = Join-Path $PSScriptRoot "aws_driver.py"

function Assert-AwsCli {
    if (-not (Test-Path $script:AwsCliRoot)) {
        throw "AWS CLI package not found at $script:AwsCliRoot. See aws/phase-4-ecr/README.md."
    }
    if (-not (Get-Command python -ErrorAction SilentlyContinue)) {
        throw "Python is required to run the pip-installed AWS CLI."
    }
    $env:PYTHONPATH = "$script:AwsCliRoot;$env:PYTHONPATH"
    $env:Path = "$script:AwsCliRoot\bin;$script:AwsCliRoot\Scripts;$env:Path"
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
    # Call via Python driver to avoid aws.cmd stderr: "File association not found for extension .py"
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
    if ($code -ne 0) {
        $global:LASTEXITCODE = $code
        # Caller decides whether failure is fatal; keep stderr available via return value.
        return $textOut
    }

    $global:LASTEXITCODE = 0
    if ($textOut) {
        return $textOut
    }
    return ""
}

function Get-AwsRegion {
    if ($env:AWS_REGION) { return $env:AWS_REGION }
    if ($env:AWS_DEFAULT_REGION) { return $env:AWS_DEFAULT_REGION }
    $configured = Invoke-Aws configure get region
    if ($LASTEXITCODE -eq 0 -and $configured) { return $configured.Trim() }
    return "ap-south-1"
}

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0 -or -not $json) {
        throw "Unable to resolve AWS account. Run 'aws configure' first."
    }
    return ($json | ConvertFrom-Json).Account
}

function Get-EcrRegistry([string]$AccountId, [string]$Region) {
    return "$AccountId.dkr.ecr.$Region.amazonaws.com"
}

function Assert-Docker {
    $dockerBin = "D:\ProgramsOrToolsMemory\Docker\resources\bin"
    if (Test-Path "$dockerBin\docker.exe") {
        $env:Path = "$dockerBin;C:\Program Files\Docker\cli-plugins;$env:Path"
    }
    docker info 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Docker is not running. Start Docker Desktop and retry."
    }
}
