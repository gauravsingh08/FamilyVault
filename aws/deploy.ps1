#Requires -Version 5.1
<#
.SYNOPSIS
  One-shot FamilyVault AWS deploy: build, push ECR, force-redeploy ECS (no task-def rewrite).

.DESCRIPTION
  Replaces the daily multi-step Phase 4 / 6.1 chain.
  Does NOT create infra or re-register task definitions (RDS/Redis env stays intact).

.PARAMETER Services
  all (default) or subset: gateway, auth, vault, frontend.
  Aliases: familyvault-gateway, gateway-svc, etc.

.EXAMPLE
  .\aws\deploy.ps1
  .\aws\deploy.ps1 -Services gateway,frontend
  .\aws\deploy.ps1 -Services auth
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string[]]$Services = @("all")
)

$ErrorActionPreference = "Stop"

# ---------------------------------------------------------------------------
# Paths / constants
# ---------------------------------------------------------------------------
$script:AwsCliRoot = "D:\ProgramsOrToolsMemory\awscli"
$script:AwsDriver = Join-Path $PSScriptRoot "phase-4-ecr\aws_driver.py"
$script:Phase5StatePath = Join-Path $PSScriptRoot "phase-5-ecs\phase5-state.json"
$script:RepoRoot = Split-Path $PSScriptRoot -Parent
$script:DefaultRegion = "ap-south-1"
$script:WaitTimeoutSec = 600
$script:WaitPollSec = 15

$script:Catalog = @(
    @{
        Key           = "gateway"
        ImageRepo     = "familyvault-gateway"
        Context       = "familyvault-gateway"
        LocalTag      = "familyvault-gateway:latest"
        EcsService    = "familyvault-gateway-svc"
        DiscoveryName = "gateway"
        IsFrontend    = $false
        Aliases       = @("gateway", "familyvault-gateway", "gateway-svc", "familyvault-gateway-svc")
    },
    @{
        Key           = "auth"
        ImageRepo     = "familyvault-auth"
        Context       = "familyvault-auth"
        LocalTag      = "familyvault-auth:latest"
        EcsService    = "familyvault-auth-svc"
        DiscoveryName = "auth"
        IsFrontend    = $false
        Aliases       = @("auth", "familyvault-auth", "auth-svc", "familyvault-auth-svc")
    },
    @{
        Key           = "vault"
        ImageRepo     = "familyvault-vault"
        Context       = "familyvault-vault"
        LocalTag      = "familyvault-vault:latest"
        EcsService    = "familyvault-vault-svc"
        DiscoveryName = "vault"
        IsFrontend    = $false
        Aliases       = @("vault", "familyvault-vault", "vault-svc", "familyvault-vault-svc")
    },
    @{
        Key           = "frontend"
        ImageRepo     = "familyvault-frontend"
        Context       = "familyvault-frontend"
        LocalTag      = "familyvault-frontend:aws"
        EcsService    = "familyvault-frontend-svc"
        DiscoveryName = "frontend"
        IsFrontend    = $true
        Aliases       = @("frontend", "familyvault-frontend", "frontend-svc", "familyvault-frontend-svc", "ui")
    }
)

# ---------------------------------------------------------------------------
# Helpers (same patterns as phase-4-ecr / phase-6.1 common.ps1)
# ---------------------------------------------------------------------------
function Write-Step([string]$Label) {
    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Cyan
    Write-Host $Label -ForegroundColor Cyan
    Write-Host "============================================================" -ForegroundColor Cyan
}

function Assert-AwsCli {
    if (-not (Test-Path $script:AwsCliRoot)) {
        throw "AWS CLI package not found at $($script:AwsCliRoot). Install/unpack under D:\ProgramsOrToolsMemory\awscli."
    }
    if (-not (Test-Path $script:AwsDriver)) {
        throw "AWS driver not found at $($script:AwsDriver)."
    }
    if (-not (Get-Command python -ErrorAction SilentlyContinue)) {
        throw "Python is required to run the pip-installed AWS CLI (aws_driver.py)."
    }
    $env:PYTHONPATH = "$($script:AwsCliRoot);$env:PYTHONPATH"
    $env:Path = "$($script:AwsCliRoot)\bin;$($script:AwsCliRoot)\Scripts;$env:Path"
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

    $global:LASTEXITCODE = $code
    return ($lines -join "`n")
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

function Get-AwsRegion {
    if ($env:AWS_REGION) { return $env:AWS_REGION }
    if ($env:AWS_DEFAULT_REGION) { return $env:AWS_DEFAULT_REGION }
    $configured = Invoke-Aws configure get region
    if ($LASTEXITCODE -eq 0 -and $configured) { return $configured.Trim() }
    return $script:DefaultRegion
}

function Get-AwsAccountId {
    $json = Invoke-Aws sts get-caller-identity --output json
    if ($LASTEXITCODE -ne 0 -or -not $json) {
        throw "Unable to resolve AWS account. Configure credentials for the AWS CLI first."
    }
    return ($json | ConvertFrom-Json).Account
}

function Get-Phase5State {
    if (-not (Test-Path $script:Phase5StatePath)) {
        throw "Missing $($script:Phase5StatePath). Run Phase 5 infra scripts once before using deploy.ps1."
    }
    $state = Get-Content $script:Phase5StatePath -Raw | ConvertFrom-Json
    if (-not $state.clusterName) { throw "phase5-state.json missing clusterName." }
    if (-not $state.namespaceId) { throw "phase5-state.json missing namespaceId." }
    return $state
}

function Resolve-SelectedServices([string[]]$Raw) {
    $tokens = New-Object System.Collections.Generic.List[string]
    foreach ($chunk in @($Raw)) {
        if ([string]::IsNullOrWhiteSpace($chunk)) { continue }
        foreach ($part in ($chunk -split '[,;\s]+')) {
            $t = $part.Trim().ToLowerInvariant()
            if ($t) { [void]$tokens.Add($t) }
        }
    }
    if ($tokens.Count -eq 0) { [void]$tokens.Add("all") }

    $wantAll = $false
    foreach ($t in $tokens) {
        if ($t -eq "all" -or $t -eq "*") { $wantAll = $true; break }
    }
    if ($wantAll) {
        return @($script:Catalog)
    }

    $selected = New-Object System.Collections.Generic.List[object]
    $seen = @{}
    foreach ($t in $tokens) {
        $match = $null
        foreach ($svc in $script:Catalog) {
            if ($svc.Aliases -contains $t) { $match = $svc; break }
        }
        if (-not $match) {
            $valid = ($script:Catalog | ForEach-Object { $_.Key }) -join ", "
            throw "Unknown service '$t'. Use: all | $valid (aliases like familyvault-gateway ok)."
        }
        if (-not $seen.ContainsKey($match.Key)) {
            $seen[$match.Key] = $true
            [void]$selected.Add($match)
        }
    }
    return @($selected)
}

function Get-EcrRegistry([string]$AccountId, [string]$Region) {
    return "$AccountId.dkr.ecr.$Region.amazonaws.com"
}

function Get-CloudMapServiceIdMap([string]$NamespaceId, [string]$Region) {
    $nsId = $NamespaceId
    if ($nsId -is [System.Array]) { $nsId = $nsId[0] }
    $nsId = [string]$nsId

    $list = Invoke-Aws servicediscovery list-services --region $Region --filters "Name=NAMESPACE_ID,Values=$nsId" --output json
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to list Cloud Map services for namespace $nsId : $list"
    }
    $map = @{}
    foreach ($s in @(($list | ConvertFrom-Json).Services)) {
        $map[[string]$s.Name] = [string]$s.Id
    }
    return $map
}

function Set-CloudMapInstancesHealthy {
    param(
        [string]$DiscoveryName,
        [hashtable]$ServiceIdMap,
        [string]$Region
    )
    if (-not $ServiceIdMap.ContainsKey($DiscoveryName)) {
        Write-Host "  WARN: Cloud Map service '$DiscoveryName' not found; skip health mark." -ForegroundColor Yellow
        return
    }
    $sdId = $ServiceIdMap[$DiscoveryName]
    $instJson = Invoke-Aws servicediscovery list-instances --service-id $sdId --region $Region --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  WARN: list-instances failed for $DiscoveryName : $instJson" -ForegroundColor Yellow
        return
    }
    $instances = @(($instJson | ConvertFrom-Json).Instances)
    if ($instances.Count -eq 0) {
        Write-Host "  WARN: no Cloud Map instances for $DiscoveryName yet." -ForegroundColor Yellow
        return
    }
    foreach ($i in $instances) {
        $iid = [string]$i.Id
        $ipv4 = $null
        if ($i.Attributes -and $i.Attributes.AWS_INSTANCE_IPV4) {
            $ipv4 = [string]$i.Attributes.AWS_INSTANCE_IPV4
        }
        Write-Host "  $DiscoveryName instance=$iid ipv4=$ipv4 -> HEALTHY"
        $null = Invoke-Aws servicediscovery update-instance-custom-health-status `
            --service-id $sdId `
            --instance-id $iid `
            --status HEALTHY `
            --region $Region
        if ($LASTEXITCODE -ne 0) {
            throw "Failed to mark Cloud Map instance HEALTHY ($DiscoveryName / $iid)."
        }
    }
}

function Get-EcsPrimaryDeploymentId {
    param(
        [string]$Cluster,
        [string]$EcsService,
        [string]$Region
    )
    $desc = Invoke-Aws ecs describe-services --cluster $Cluster --services $EcsService --region $Region --output json
    if ($LASTEXITCODE -ne 0) {
        throw "describe-services failed for $EcsService : $desc"
    }
    $svc = ($desc | ConvertFrom-Json).services | Select-Object -First 1
    if (-not $svc) { throw "ECS service not found: $EcsService" }
    foreach ($d in @($svc.deployments)) {
        if ($d.status -eq "PRIMARY") { return [string]$d.id }
    }
    return $null
}

function Invoke-ForceNewDeployment {
    param(
        [string]$Cluster,
        [string]$EcsService,
        [string]$Region
    )
    $beforeId = Get-EcsPrimaryDeploymentId -Cluster $Cluster -EcsService $EcsService -Region $Region
    Write-Host "  force-new-deployment: $EcsService (previous primary=$beforeId)"
    $upd = Invoke-Aws ecs update-service `
        --cluster $Cluster `
        --service $EcsService `
        --force-new-deployment `
        --region $Region `
        --output json
    if ($LASTEXITCODE -ne 0) {
        throw "ecs update-service --force-new-deployment failed for $EcsService : $upd"
    }
    # Return prior PRIMARY id so waiter ignores stale COMPLETED rollouts.
    return $beforeId
}

function Wait-EcsServiceRunning {
    param(
        [string]$Cluster,
        [string]$EcsService,
        [string]$Region,
        [string]$PreviousPrimaryId = $null,
        [int]$TimeoutSec = 600,
        [int]$PollSec = 15
    )
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    Write-Host "  waiting for $EcsService new deployment RUNNING (timeout ${TimeoutSec}s)..."
    $sawNewPrimary = [string]::IsNullOrWhiteSpace($PreviousPrimaryId)
    while ((Get-Date) -lt $deadline) {
        $desc = Invoke-Aws ecs describe-services --cluster $Cluster --services $EcsService --region $Region --output json
        if ($LASTEXITCODE -ne 0) {
            throw "describe-services failed for $EcsService : $desc"
        }
        $svc = ($desc | ConvertFrom-Json).services | Select-Object -First 1
        if (-not $svc) { throw "ECS service not found: $EcsService" }

        $desired = [int]$svc.desiredCount
        $running = [int]$svc.runningCount
        $pending = [int]$svc.pendingCount

        $primary = $null
        foreach ($d in @($svc.deployments)) {
            if ($d.status -eq "PRIMARY") { $primary = $d; break }
        }
        $rollout = "?"
        $primRunning = 0
        $primPending = 0
        $primFailed = 0
        $primId = $null
        if ($primary) {
            $primId = [string]$primary.id
            if ($primary.rolloutState) { $rollout = [string]$primary.rolloutState }
            $primRunning = [int]$primary.runningCount
            $primPending = [int]$primary.pendingCount
            $primFailed = [int]$primary.failedTasks
        }

        if ($PreviousPrimaryId -and $primId -and ($primId -ne $PreviousPrimaryId)) {
            $sawNewPrimary = $true
        }

        Write-Host ("    desired={0} running={1} pending={2} primary={3} rollout={4} primRun={5} primPend={6} failed={7} sawNew={8}" -f `
            $desired, $running, $pending, $primId, $rollout, $primRunning, $primPending, $primFailed, $sawNewPrimary)

        if ($rollout -eq "FAILED") {
            throw "ECS deployment FAILED for $EcsService. Check CloudWatch /ecs/familyvault-* logs."
        }

        # Do not treat the pre-force PRIMARY COMPLETED state as success.
        if (-not $sawNewPrimary) {
            Start-Sleep -Seconds $PollSec
            continue
        }

        $stable = ($desired -gt 0) -and ($running -ge $desired) -and ($pending -eq 0) -and ($primPending -eq 0) -and ($primRunning -ge $desired)
        if ($rollout -eq "COMPLETED" -and $primRunning -ge $desired -and $desired -gt 0) {
            $stable = $true
        }

        if ($stable) {
            $tasksJson = Invoke-Aws ecs list-tasks --cluster $Cluster --service-name $EcsService --desired-status RUNNING --region $Region --output json
            $arns = @(($tasksJson | ConvertFrom-Json).taskArns)
            if ($arns.Count -ge $desired) {
                $ok = $true
                foreach ($arn in $arns) {
                    $td = Invoke-Aws ecs describe-tasks --cluster $Cluster --tasks $arn --region $Region --output json
                    $task = ($td | ConvertFrom-Json).tasks[0]
                    if ($task.lastStatus -ne "RUNNING") { $ok = $false; break }
                }
                if ($ok) {
                    Write-Host "  $EcsService is RUNNING on new deployment." -ForegroundColor Green
                    return
                }
            }
        }

        Start-Sleep -Seconds $PollSec
    }
    throw "Timed out waiting for $EcsService to become RUNNING after ${TimeoutSec}s."
}

function Get-FrontendPublicIp {
    param(
        [string]$Cluster,
        [string]$Region
    )
    $svcName = "familyvault-frontend-svc"
    $tasksJson = Invoke-Aws ecs list-tasks --cluster $Cluster --service-name $svcName --desired-status RUNNING --region $Region --output json
    if ($LASTEXITCODE -ne 0) { return $null }
    $arns = @(($tasksJson | ConvertFrom-Json).taskArns)
    if ($arns.Count -eq 0) { return $null }

    foreach ($arn in $arns) {
        $td = Invoke-Aws ecs describe-tasks --cluster $Cluster --tasks $arn --region $Region --output json
        $task = ($td | ConvertFrom-Json).tasks[0]
        $eni = $null
        foreach ($att in @($task.attachments)) {
            foreach ($d in @($att.details)) {
                if ($d.name -eq "networkInterfaceId") { $eni = $d.value }
            }
        }
        if (-not $eni) { continue }
        $eniJson = Invoke-Aws ec2 describe-network-interfaces --network-interface-ids $eni --region $Region --output json
        if ($LASTEXITCODE -ne 0) { continue }
        $ip = (($eniJson | ConvertFrom-Json).NetworkInterfaces[0]).Association.PublicIp
        if ($ip) { return [string]$ip }
    }
    return $null
}

# ---------------------------------------------------------------------------
# Parse selection
# ---------------------------------------------------------------------------
$selected = Resolve-SelectedServices -Raw $Services
$buildSet = @($selected)
$buildKeys = @{}
foreach ($s in $buildSet) { $buildKeys[$s.Key] = $true }

$backendsToRedeploy = @($buildSet | Where-Object { -not $_.IsFrontend })
$frontendInBuild = $buildKeys.ContainsKey("frontend")
$gatewayRedeployed = $buildKeys.ContainsKey("gateway")
# Always redeploy frontend last if it was selected OR gateway changed (nginx must re-resolve gateway.familyvault.local)
$mustRedeployFrontend = $frontendInBuild -or $gatewayRedeployed

$selectedNames = ($buildSet | ForEach-Object { $_.Key }) -join ", "
$backendNames = (($backendsToRedeploy | ForEach-Object { $_.Key }) -join ", ")
if (-not $backendNames) { $backendNames = "(none)" }

Write-Host "FamilyVault AWS one-shot deploy"
Write-Host "  Services to build/push: $selectedNames"
Write-Host "  Backend ECS redeploy:   $backendNames"
Write-Host "  Frontend ECS redeploy:  $mustRedeployFrontend (build image: $frontendInBuild)"

# Step count for headers
$totalSteps = 1  # preconditions
if ($buildSet.Count -gt 0) { $totalSteps += 2 }  # build + push
if ($backendsToRedeploy.Count -gt 0) { $totalSteps += 1 }  # backend redeploy + wait + healthy
if ($mustRedeployFrontend) { $totalSteps += 1 }  # frontend redeploy + wait + healthy
$totalSteps += 1  # verify
$script:step = 0
function Next-StepLabel([string]$Title) {
    $script:step++
    return "[$($script:step)/$totalSteps] $Title"
}

# ---------------------------------------------------------------------------
# Preconditions
# ---------------------------------------------------------------------------
Write-Step (Next-StepLabel "Preconditions")
Assert-Docker
Assert-AwsCli
$p5 = Get-Phase5State
$region = Get-AwsRegion
if ($p5.region) { $region = [string]$p5.region }
$accountId = Get-AwsAccountId
$registry = Get-EcrRegistry -AccountId $accountId -Region $region
$cluster = [string]$p5.clusterName
$namespaceId = $p5.namespaceId
if ($namespaceId -is [System.Array]) { $namespaceId = $namespaceId[0] }
$namespaceId = [string]$namespaceId

Write-Host "  Account:     $accountId"
Write-Host "  Region:      $region"
Write-Host "  Registry:    $registry"
Write-Host "  Cluster:     $cluster"
Write-Host "  NamespaceId: $namespaceId"
Write-Host "  Repo root:   $($script:RepoRoot)"

# ---------------------------------------------------------------------------
# Build
# ---------------------------------------------------------------------------
if ($buildSet.Count -gt 0) {
    Write-Step (Next-StepLabel "Build images (linux/amd64)")
    Set-Location $script:RepoRoot

    foreach ($svc in $buildSet) {
        $ctx = Join-Path $script:RepoRoot $svc.Context
        if (-not (Test-Path $ctx)) {
            throw "Docker build context missing: $ctx"
        }
        if ($svc.IsFrontend) {
            Write-Host "Building $($svc.LocalTag) with empty VITE_API_BASE_URL (same-origin /api via nginx)..."
            docker build --platform linux/amd64 `
                --build-arg VITE_API_BASE_URL= `
                -t $svc.LocalTag `
                $ctx
            if ($LASTEXITCODE -ne 0) { throw "Build failed for frontend ($($svc.LocalTag))." }
            Write-Host "  NOTE: local-compose tag familyvault-frontend:latest (localhost:8080) is NOT used for AWS." -ForegroundColor DarkYellow
        } else {
            Write-Host "Building $($svc.LocalTag) ..."
            docker build --platform linux/amd64 -t $svc.LocalTag $ctx
            if ($LASTEXITCODE -ne 0) { throw "Build failed for $($svc.Key)." }
        }
    }
}

# ---------------------------------------------------------------------------
# Push
# ---------------------------------------------------------------------------
if ($buildSet.Count -gt 0) {
    Write-Step (Next-StepLabel "Push images to ECR")

    $password = Invoke-Aws ecr get-login-password --region $region
    if ($LASTEXITCODE -ne 0 -or -not $password) {
        throw "ECR docker login failed (could not get login password)."
    }
    $password | docker login --username AWS --password-stdin $registry
    if ($LASTEXITCODE -ne 0) { throw "ECR docker login failed." }

    foreach ($svc in $buildSet) {
        $local = $svc.LocalTag
        $remote = "$registry/$($svc.ImageRepo):latest"

        docker image inspect $local 2>$null | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw "Local image missing: $local"
        }

        Write-Host "Pushing $remote (from $local) ..."
        docker tag $local $remote
        docker push $remote
        if ($LASTEXITCODE -ne 0) { throw "Push failed for $($svc.ImageRepo)." }
    }
}

# ---------------------------------------------------------------------------
# Redeploy backends (force only — no task-def rewrite)
# ---------------------------------------------------------------------------
if ($backendsToRedeploy.Count -gt 0) {
    Write-Step (Next-StepLabel "Redeploy backends + Cloud Map HEALTHY")

    # Prefer dependency-friendly order: auth, vault, then gateway
    $order = @("auth", "vault", "gateway")
    $orderedBackends = New-Object System.Collections.Generic.List[object]
    foreach ($k in $order) {
        foreach ($b in $backendsToRedeploy) {
            if ($b.Key -eq $k) { [void]$orderedBackends.Add($b) }
        }
    }

    $prevPrimary = @{}
    foreach ($b in $orderedBackends) {
        $prevPrimary[$b.EcsService] = Invoke-ForceNewDeployment -Cluster $cluster -EcsService $b.EcsService -Region $region
    }

    foreach ($b in $orderedBackends) {
        Wait-EcsServiceRunning -Cluster $cluster -EcsService $b.EcsService -Region $region `
            -PreviousPrimaryId $prevPrimary[$b.EcsService] `
            -TimeoutSec $script:WaitTimeoutSec -PollSec $script:WaitPollSec
    }

    # Brief settle so Cloud Map registers the new task ENIs
    Write-Host "  settling 20s for Cloud Map instance registration..."
    Start-Sleep -Seconds 20

    $sdMap = Get-CloudMapServiceIdMap -NamespaceId $namespaceId -Region $region
    foreach ($b in $orderedBackends) {
        Set-CloudMapInstancesHealthy -DiscoveryName $b.DiscoveryName -ServiceIdMap $sdMap -Region $region
    }
}

# ---------------------------------------------------------------------------
# Frontend LAST (rebuild only if selected; always force if gateway changed)
# ---------------------------------------------------------------------------
if ($mustRedeployFrontend) {
    $feTitle = "Redeploy frontend LAST + Cloud Map HEALTHY"
    if (-not $frontendInBuild) {
        $feTitle = "Redeploy frontend LAST (no rebuild; nginx re-resolves gateway) + Cloud Map HEALTHY"
    }
    Write-Step (Next-StepLabel $feTitle)

    $fePrev = Invoke-ForceNewDeployment -Cluster $cluster -EcsService "familyvault-frontend-svc" -Region $region
    Wait-EcsServiceRunning -Cluster $cluster -EcsService "familyvault-frontend-svc" -Region $region `
        -PreviousPrimaryId $fePrev `
        -TimeoutSec $script:WaitTimeoutSec -PollSec $script:WaitPollSec

    Write-Host "  settling 20s for Cloud Map instance registration..."
    Start-Sleep -Seconds 20

    $sdMapFe = Get-CloudMapServiceIdMap -NamespaceId $namespaceId -Region $region
    Set-CloudMapInstancesHealthy -DiscoveryName "frontend" -ServiceIdMap $sdMapFe -Region $region
}

# ---------------------------------------------------------------------------
# Verify
# ---------------------------------------------------------------------------
Write-Step (Next-StepLabel "Verification")

$publicIp = Get-FrontendPublicIp -Cluster $cluster -Region $region
if (-not $publicIp) {
    Write-Host "  WARN: could not resolve frontend public IP yet." -ForegroundColor Yellow
} else {
    Write-Host "  Frontend public IP: $publicIp" -ForegroundColor Green
    Write-Host "  App URL:           http://$publicIp"

    Write-Host ""
    Write-Host "  curl /health ..."
    $health = & curl.exe -s -S --max-time 15 "http://$publicIp/health" 2>&1
    Write-Host "    $health"

    Write-Host "  curl /api/auth/ping ..."
    $ping = & curl.exe -s -S --max-time 15 "http://$publicIp/api/auth/ping" 2>&1
    Write-Host "    $ping"
}

Write-Host ""
Write-Host "------------------------------------------------------------"
Write-Host "If your domain A record still points at an old Elastic IP,"
Write-Host "update GoDaddy (or your DNS) to the frontend public IP above."
Write-Host "------------------------------------------------------------"
Write-Host ""
Write-Host "Deploy complete." -ForegroundColor Green
