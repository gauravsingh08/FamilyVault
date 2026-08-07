# Verifies ECS cluster, services, tasks, and prints public IPs when available
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$statePath = Join-Path $PSScriptRoot "phase5-state.json"
if (-not (Test-Path $statePath)) { throw "Missing phase5-state.json. Run 02-create-cluster-network.ps1 first." }
$state = Get-Content $statePath -Raw | ConvertFrom-Json
$region = $state.region
$cluster = $state.clusterName

Write-Host "Cluster: $cluster  Region: $region"
Write-Host ""

foreach ($svcMeta in $script:AppServices) {
    $serviceName = [string]$svcMeta.ServiceName
    $desc = Invoke-Aws ecs describe-services --cluster $cluster --services $serviceName --region $region --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "MISSING/ERROR service $serviceName"
        Write-Host "  $desc"
        continue
    }

    $svc = ($desc | ConvertFrom-Json).services | Select-Object -First 1
    if (-not $svc -or $svc.status -eq "MISSING") {
        Write-Host "MISSING service $serviceName"
        continue
    }

    Write-Host ("{0,-28} status={1,-8} desired={2} running={3} pending={4}" -f `
        $svc.serviceName, $svc.status, $svc.desiredCount, $svc.runningCount, $svc.pendingCount)

    $tasksJson = Invoke-Aws ecs list-tasks --cluster $cluster --service-name $serviceName --region $region --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  list-tasks failed"
        continue
    }

    $taskArns = @(($tasksJson | ConvertFrom-Json).taskArns)
    if ($taskArns.Count -eq 0) {
        Write-Host "  no tasks"
        continue
    }

    # Pass task ARNs one-by-one-safe: join as separate CLI args via repeated describe
    foreach ($taskArn in $taskArns) {
        $taskDesc = Invoke-Aws ecs describe-tasks --cluster $cluster --tasks $taskArn --region $region --output json
        if ($LASTEXITCODE -ne 0) {
            Write-Host "  describe-tasks failed for $taskArn"
            continue
        }
        foreach ($task in @(($taskDesc | ConvertFrom-Json).tasks)) {
            $eni = $null
            if ($task.attachments) {
                foreach ($att in @($task.attachments)) {
                    foreach ($detail in @($att.details)) {
                        if ($detail.name -eq "networkInterfaceId") { $eni = $detail.value }
                    }
                }
            }
            $publicIp = "-"
            if ($eni) {
                $eniJson = Invoke-Aws ec2 describe-network-interfaces --network-interface-ids $eni --region $region --output json
                if ($LASTEXITCODE -eq 0) {
                    $publicIp = (($eniJson | ConvertFrom-Json).NetworkInterfaces | Select-Object -First 1).Association.PublicIp
                    if (-not $publicIp) { $publicIp = "-" }
                }
            }
            $lastStatus = $task.lastStatus
            $stopped = $task.stoppedReason
            $shortId = ([string]$task.taskArn).Split('/')[-1]
            Write-Host ("  task {0} lastStatus={1} publicIp={2} port={3}" -f $shortId, $lastStatus, $publicIp, $svcMeta.ContainerPort)
            if ($stopped) { Write-Host "    stoppedReason: $stopped" }
            if ($publicIp -ne "-" -and $lastStatus -eq "RUNNING") {
                Write-Host ("    health curl: curl http://{0}:{1}/actuator/health" -f $publicIp, $svcMeta.ContainerPort)
            }
        }
    }
}

Write-Host ""
Write-Host "Console: ECS -> Clusters -> familyvault-cluster -> Services"
Write-Host "Note: Auth/Vault need Postgres (+ Redis). Full DB cutover is Phase 6."
