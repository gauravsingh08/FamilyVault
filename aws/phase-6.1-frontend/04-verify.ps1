# Verifies frontend ECS service and prints the public URL
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$p5 = Get-Phase5State
$region = Get-Phase61Region
$cluster = [string]$p5.clusterName

$desc = Invoke-Aws ecs describe-services --cluster $cluster --services $script:ServiceName --region $region --output json
if ($LASTEXITCODE -ne 0) { throw "describe-services failed: $desc" }
$svc = ($desc | ConvertFrom-Json).services | Select-Object -First 1
Write-Host ("{0} status={1} desired={2} running={3} pending={4}" -f `
    $svc.serviceName, $svc.status, $svc.desiredCount, $svc.runningCount, $svc.pendingCount)

$tasksJson = Invoke-Aws ecs list-tasks --cluster $cluster --service-name $script:ServiceName --desired-status RUNNING --region $region --output json
$arns = @(($tasksJson | ConvertFrom-Json).taskArns)
if ($arns.Count -eq 0) {
    Write-Host "No RUNNING frontend tasks yet. Wait and re-run."
    return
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
    Write-Host ("  task lastStatus={0} publicIp={1}" -f $task.lastStatus, $ip)
    if ($ip -ne "-") {
        Write-Host ""
        Write-Host "Open the app:"
        Write-Host "  http://$ip"
        Write-Host "Health:"
        Write-Host "  curl.exe http://$ip/health"
        Write-Host "API via UI proxy:"
        Write-Host "  curl.exe http://$ip/api/auth/roles"
        Write-Host "  (roles needs auth; register/login from the UI)"
    }
}
