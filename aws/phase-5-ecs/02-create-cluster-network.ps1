# Creates ECS cluster, security group, CloudWatch log groups, Cloud Map namespace
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-Phase5Region
$accountId = Get-AwsAccountId
$vpcId = Get-DefaultVpcId
$subnetIds = Get-DefaultSubnetIds $vpcId

Write-Host "Account: $accountId"
Write-Host "Region:  $region"
Write-Host "VPC:     $vpcId"
Write-Host "Subnets: $($subnetIds -join ', ')"

# --- ECS service-linked role (one-time per account) ---
$slr = Invoke-Aws iam get-role --role-name AWSServiceRoleForECS --output json
if ($LASTEXITCODE -eq 0) {
    Write-Host "ECS service-linked role exists: AWSServiceRoleForECS"
} else {
    Write-Host "Creating ECS service-linked role AWSServiceRoleForECS ..."
    $createdSlr = Invoke-Aws iam create-service-linked-role --aws-service-name ecs.amazonaws.com --output json
    if ($LASTEXITCODE -ne 0) {
        Write-Host "WARN: Could not create service-linked role via this user."
        Write-Host "      As admin/root run either:"
        Write-Host "        aws iam create-service-linked-role --aws-service-name ecs.amazonaws.com"
        Write-Host "      Or Console: IAM -> Roles -> Create role -> AWS service ->"
        Write-Host "        Elastic Container Service -> Elastic Container Service"
        Write-Host "        (creates AWSServiceRoleForECS), then re-run this script."
        throw "ECS service-linked role missing: $createdSlr"
    }
    Write-Host "Created AWSServiceRoleForECS. Waiting 10s for IAM propagation..."
    Start-Sleep -Seconds 10
}

# --- Cluster ---
$existing = Invoke-Aws ecs describe-clusters --clusters $script:ClusterName --region $region --output json
$clusterStatus = $null
if ($LASTEXITCODE -eq 0) {
    $clusterStatus = (($existing | ConvertFrom-Json).clusters | Select-Object -First 1).status
}
if ($clusterStatus -eq "ACTIVE") {
    Write-Host "Cluster exists: $script:ClusterName"
} else {
    $out = Invoke-Aws ecs create-cluster --cluster-name $script:ClusterName --region $region --capacity-providers FARGATE --default-capacity-provider-strategy "capacityProvider=FARGATE,weight=1" --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating cluster: $out" }
    Write-Host "Created cluster: $script:ClusterName"
}

# --- Security group ---
$sgJson = Invoke-Aws ec2 describe-security-groups --region $region --filters "Name=vpc-id,Values=$vpcId" "Name=group-name,Values=$script:SecurityGroupName" --output json
$sgId = $null
if ($LASTEXITCODE -eq 0) {
    $sgId = (($sgJson | ConvertFrom-Json).SecurityGroups | Select-Object -First 1).GroupId
}
if ($sgId) {
    Write-Host "Security group exists: $sgId"
} else {
    $createSg = Invoke-Aws ec2 create-security-group `
        --region $region `
        --group-name $script:SecurityGroupName `
        --description "FamilyVault ECS Fargate services (Phase 5)" `
        --vpc-id $vpcId `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating SG: $createSg" }
    $sgId = ($createSg | ConvertFrom-Json).GroupId
    Write-Host "Created security group: $sgId"

    foreach ($port in @(8080, 8081, 8082)) {
        $null = Invoke-Aws ec2 authorize-security-group-ingress `
            --region $region `
            --group-id $sgId `
            --protocol tcp `
            --port $port `
            --cidr "0.0.0.0/0"
    }
    # Allow tasks to talk to each other inside the SG (service discovery)
    $null = Invoke-Aws ec2 authorize-security-group-ingress `
        --region $region `
        --group-id $sgId `
        --protocol tcp `
        --port "8080-8082" `
        --source-group $sgId
}

# --- Log groups (required by awslogs driver; full monitoring is Phase 9) ---
foreach ($svc in $script:AppServices) {
    $logGroup = "$($script:LogPrefix)-$($svc.Name)"
    $null = Invoke-Aws logs create-log-group --log-group-name $logGroup --region $region
    if ($LASTEXITCODE -eq 0) {
        Write-Host "Created log group: $logGroup"
    } else {
        Write-Host "Log group ready: $logGroup"
    }
}

# --- Cloud Map private DNS namespace for service-to-service URLs ---
$nsList = Invoke-Aws servicediscovery list-namespaces --region $region --output json
$namespaceId = $null
if ($LASTEXITCODE -eq 0) {
    $namespaceId = [string](($nsList | ConvertFrom-Json).Namespaces |
        Where-Object { $_.Name -eq $script:NamespaceName } |
        Select-Object -ExpandProperty Id -First 1)
}
if ($namespaceId) {
    Write-Host "Cloud Map namespace exists: $script:NamespaceName ($namespaceId)"
} else {
    $op = Invoke-Aws servicediscovery create-private-dns-namespace `
        --region $region `
        --name $script:NamespaceName `
        --vpc $vpcId `
        --description "FamilyVault ECS service discovery" `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed creating namespace: $op" }
    $opId = ($op | ConvertFrom-Json).OperationId
    Write-Host "Creating namespace $script:NamespaceName (operation $opId) ..."
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 3
        $st = Invoke-Aws servicediscovery get-operation --operation-id $opId --region $region --output json
        $status = ($st | ConvertFrom-Json).Operation.Status
        if ($status -eq "SUCCESS") { break }
        if ($status -eq "FAIL") { throw "Namespace create failed: $st" }
    }
    $nsList = Invoke-Aws servicediscovery list-namespaces --region $region --output json
    $namespaceId = [string](($nsList | ConvertFrom-Json).Namespaces |
        Where-Object { $_.Name -eq $script:NamespaceName } |
        Select-Object -ExpandProperty Id -First 1)
    Write-Host "Created Cloud Map namespace: $namespaceId"
}

# Normalize in case older runs stored namespaceId as a JSON array
if ($namespaceId -is [System.Array]) {
    $namespaceId = [string]$namespaceId[0]
}
$namespaceId = [string]$namespaceId

# Persist networking for later scripts
$state = [ordered]@{
    region      = $region
    accountId   = $accountId
    vpcId       = $vpcId
    subnetIds   = @($subnetIds)
    securityGroupId = [string]$sgId
    clusterName = $script:ClusterName
    namespaceId = [string]$namespaceId
    namespaceName = $script:NamespaceName
}
$statePath = Join-Path $PSScriptRoot "phase5-state.json"
$utf8NoBom = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllText($statePath, ($state | ConvertTo-Json -Depth 5), $utf8NoBom)
Write-Host "Wrote $statePath"
Write-Host "Cluster networking ready."
