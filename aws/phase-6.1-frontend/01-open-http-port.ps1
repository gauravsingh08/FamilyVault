# Opens TCP 80 on the ECS security group for the public UI
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$p5 = Get-Phase5State
$region = Get-Phase61Region
$sgId = [string]$p5.securityGroupId

Write-Host "Authorizing TCP 80 on $sgId ..."
$null = Invoke-Aws ec2 authorize-security-group-ingress `
    --region $region `
    --group-id $sgId `
    --protocol tcp `
    --port 80 `
    --cidr "0.0.0.0/0"
Write-Host "Port 80 ready (duplicate rule errors are OK)."
