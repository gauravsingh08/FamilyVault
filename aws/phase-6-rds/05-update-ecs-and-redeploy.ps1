# Re-register ECS task defs with RDS/Redis endpoints and force new deployment
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$state = Read-Phase6State
$secrets = Read-Phase6Secrets
$region = [string]$state.region
if (-not $state.dbEndpoint) { throw "Missing dbEndpoint" }
if (-not $state.redisEndpoint) { throw "Missing redisEndpoint. Run 03-create-redis.ps1 first." }

$execArn = Get-RoleArn $script:ExecutionRoleName
$taskArn = Get-RoleArn $script:TaskRoleName
if (-not $execArn -or -not $taskArn) { throw "ECS IAM roles missing from Phase 5." }

$dbHost = [string]$state.dbEndpoint
$redisHost = [string]$state.redisEndpoint
$redisPort = [string]$state.redisPort
$dbUser = [string]$secrets.dbUsername
$dbPass = [string]$secrets.dbPassword
$jwtSecret = if ($env:JWT_SECRET) { $env:JWT_SECRET } else { "familyvault-phase2-dev-secret-change-me-32chars!!" }
$encKey = if ($env:VAULT_ENCRYPTION_KEY) { $env:VAULT_ENCRYPTION_KEY } else { "familyvault-phase3-aes-key-32bytes!!" }
$ns = if ($state.namespaceName) { [string]$state.namespaceName } else { $script:NamespaceName }

function New-Env([string]$Name, [string]$Value) { @{ name = $Name; value = $Value } }

foreach ($svc in $script:AppServices) {
    $image = Get-EcrImageUri $svc.ImageRepo
    $logGroup = "$($script:LogPrefix)-$($svc.Name)"
    $environment = @(
        (New-Env "SPRING_PROFILES_ACTIVE" "docker"),
        (New-Env "SERVER_PORT" "$($svc.ContainerPort)"),
        (New-Env "JWT_SECRET" $jwtSecret),
        (New-Env "SPRING_DATA_REDIS_HOST" $redisHost),
        (New-Env "SPRING_DATA_REDIS_PORT" $redisPort)
    )
    if ($svc.Name -eq "gateway") {
        $environment += @(
            (New-Env "AUTH_SERVICE_URL" "http://auth.${ns}:8081"),
            (New-Env "VAULT_SERVICE_URL" "http://vault.${ns}:8082")
        )
    }
    if ($svc.Name -eq "auth") {
        $environment += @(
            (New-Env "SPRING_DATASOURCE_URL" "jdbc:postgresql://${dbHost}:5432/familyvault_auth?sslmode=require"),
            (New-Env "SPRING_DATASOURCE_USERNAME" $dbUser),
            (New-Env "SPRING_DATASOURCE_PASSWORD" $dbPass)
        )
    }
    if ($svc.Name -eq "vault") {
        $environment += @(
            (New-Env "SPRING_DATASOURCE_URL" "jdbc:postgresql://${dbHost}:5432/familyvault_vault?sslmode=require"),
            (New-Env "SPRING_DATASOURCE_USERNAME" $dbUser),
            (New-Env "SPRING_DATASOURCE_PASSWORD" $dbPass),
            (New-Env "VAULT_ENCRYPTION_KEY" $encKey)
        )
    }

    $taskDef = [ordered]@{
        family = $svc.TaskFamily
        networkMode = "awsvpc"
        requiresCompatibilities = @("FARGATE")
        cpu = $svc.Cpu
        memory = $svc.Memory
        executionRoleArn = $execArn
        taskRoleArn = $taskArn
        runtimePlatform = @{ operatingSystemFamily = "LINUX"; cpuArchitecture = "X86_64" }
        containerDefinitions = @(
            [ordered]@{
                name = $svc.ContainerName
                image = $image
                essential = $true
                portMappings = @(@{ containerPort = [int]$svc.ContainerPort; hostPort = [int]$svc.ContainerPort; protocol = "tcp" })
                environment = $environment
                logConfiguration = @{
                    logDriver = "awslogs"
                    options = @{
                        "awslogs-group" = $logGroup
                        "awslogs-region" = $region
                        "awslogs-stream-prefix" = "ecs"
                    }
                }
                healthCheck = @{
                    command = @("CMD-SHELL", "wget -qO- http://localhost:$($svc.ContainerPort)/actuator/health | grep -q UP || exit 1")
                    interval = 30
                    timeout = 5
                    retries = 5
                    startPeriod = 180
                }
            }
        )
    }

    $outFile = Join-Path $PSScriptRoot ("taskdef-{0}.json" -f $svc.Name)
    Write-JsonNoBom $outFile $taskDef
    $fileUri = "file://" + ($outFile -replace '\\', '/')
    Write-Host "Registering $($svc.TaskFamily) ..."
    $reg = Invoke-Aws ecs register-task-definition --region $region --cli-input-json $fileUri --output json
    if ($LASTEXITCODE -ne 0) { throw "register-task-definition failed: $reg" }
    $rev = ($reg | ConvertFrom-Json).taskDefinition.revision
    Write-Host "Registered $($svc.TaskFamily):$rev"

    $upd = Invoke-Aws ecs update-service `
        --cluster ([string]$state.clusterName) `
        --service $svc.ServiceName `
        --task-definition $svc.TaskFamily `
        --force-new-deployment `
        --region $region `
        --output json
    if ($LASTEXITCODE -ne 0) { throw "update-service failed for $($svc.ServiceName): $upd" }
    Write-Host "Redeploying $($svc.ServiceName)"
}

Write-Host "ECS services redeployed with RDS + Redis. Wait 2-5 minutes, then run 06-verify.ps1"
