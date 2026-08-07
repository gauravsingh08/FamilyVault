# Verifies RDS, Redis, and ECS service health after Phase 6 cutover
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase6State
$region = [string]$state.region
$cluster = [string]$state.clusterName

Write-Host "RDS endpoint:   $($state.dbEndpoint)"
Write-Host "Redis endpoint: $($state.redisEndpoint):$($state.redisPort)"
Write-Host "Cluster:        $cluster"
Write-Host ""

foreach ($svc in $script:AppServices) {
    $serviceName = [string]$svc.ServiceName
    $desc = Invoke-Aws ecs describe-services --cluster $cluster --services $serviceName --region $region --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "ERROR $serviceName"
        continue
    }
    $s = ($desc | ConvertFrom-Json).services | Select-Object -First 1
    Write-Host ("{0,-28} desired={1} running={2} pending={3}" -f $serviceName, $s.desiredCount, $s.runningCount, $s.pendingCount)

    $tasksJson = Invoke-Aws ecs list-tasks --cluster $cluster --service-name $serviceName --desired-status RUNNING --region $region --output json
    $arns = @(($tasksJson | ConvertFrom-Json).taskArns)
    if ($arns.Count -eq 0) {
        Write-Host "  no RUNNING tasks yet"
        continue
    }
    foreach ($arn in $arns) {
        $td = Invoke-Aws ecs describe-tasks --cluster $cluster --tasks $arn --region $region --output json
        $task = ($td | ConvertFrom-Json).tasks[0]
        $eni = $null
        foreach ($att in @($task.attachments)) {
            foreach ($d in @($att.details)) {
                if ($d.name -eq "networkInterfaceId") { $eni = $d.value }
            }
        }
        $ip = "-"
        if ($eni) {
            $eniJson = Invoke-Aws ec2 describe-network-interfaces --network-interface-ids $eni --region $region --output json
            if ($LASTEXITCODE -eq 0) {
                $ip = (($eniJson | ConvertFrom-Json).NetworkInterfaces[0]).Association.PublicIp
                if (-not $ip) { $ip = "-" }
            }
        }
        Write-Host ("  RUNNING publicIp={0} port={1}" -f $ip, $svc.ContainerPort)
        if ($ip -ne "-") {
            Write-Host ("    curl http://{0}:{1}/actuator/health" -f $ip, $svc.ContainerPort)
        }
    }
}

Write-Host ""
Write-Host "Console checks:"
Write-Host "  RDS -> Databases -> familyvault-postgres -> Available"
Write-Host "  ElastiCache -> Redis -> familyvault-redis -> available"
Write-Host "  ECS -> familyvault-cluster -> services running"
Write-Host "  CloudWatch logs -> /ecs/familyvault-* for Flyway/startup errors"
