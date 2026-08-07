# Registers ECS task definitions for gateway, auth, vault
. "$PSScriptRoot\common.ps1"
Assert-AwsCli

$region = Get-Phase5Region
$accountId = Get-AwsAccountId
$execArn = Get-RoleArn $script:ExecutionRoleName
$taskArn = Get-RoleArn $script:TaskRoleName
if (-not $execArn) { throw "Missing execution role. Run 01-create-iam-roles.ps1 first." }
if (-not $taskArn) { throw "Missing task role. Run 01-create-iam-roles.ps1 first." }

# Optional: override DB/Redis for Phase 5 smoke tests. Phase 6 replaces Postgres with RDS.
# Without real endpoints, auth/vault tasks may exit - that is expected until Phase 6.
$dbHost = if ($env:FAMILYVAULT_DB_HOST) { $env:FAMILYVAULT_DB_HOST } else { "CHANGE_ME_RDS_HOST" }
$dbUser = if ($env:FAMILYVAULT_DB_USER) { $env:FAMILYVAULT_DB_USER } else { "familyvault" }
$dbPass = if ($env:FAMILYVAULT_DB_PASSWORD) { $env:FAMILYVAULT_DB_PASSWORD } else { "CHANGE_ME" }
$redisHost = if ($env:FAMILYVAULT_REDIS_HOST) { $env:FAMILYVAULT_REDIS_HOST } else { "CHANGE_ME_REDIS_HOST" }
$jwtSecret = if ($env:JWT_SECRET) { $env:JWT_SECRET } else { "familyvault-phase2-dev-secret-change-me-32chars!!" }
$encKey = if ($env:VAULT_ENCRYPTION_KEY) { $env:VAULT_ENCRYPTION_KEY } else { "familyvault-phase3-aes-key-32bytes!!" }

function New-Env([string]$Name, [string]$Value) {
    return @{ name = $Name; value = $Value }
}

foreach ($svc in $script:AppServices) {
    $image = Get-EcrImageUri $svc.ImageRepo
    $logGroup = "$($script:LogPrefix)-$($svc.Name)"

    $environment = @(
        (New-Env "SPRING_PROFILES_ACTIVE" "docker"),
        (New-Env "SERVER_PORT" "$($svc.ContainerPort)"),
        (New-Env "JWT_SECRET" $jwtSecret),
        (New-Env "SPRING_DATA_REDIS_HOST" $redisHost),
        (New-Env "SPRING_DATA_REDIS_PORT" "6379")
    )

    if ($svc.Name -eq "gateway") {
        $environment += @(
            (New-Env "AUTH_SERVICE_URL" "http://auth.$($script:NamespaceName):8081"),
            (New-Env "VAULT_SERVICE_URL" "http://vault.$($script:NamespaceName):8082")
        )
    }

    if ($svc.Name -eq "auth") {
        $environment += @(
            (New-Env "SPRING_DATASOURCE_URL" "jdbc:postgresql://${dbHost}:5432/familyvault_auth"),
            (New-Env "SPRING_DATASOURCE_USERNAME" $dbUser),
            (New-Env "SPRING_DATASOURCE_PASSWORD" $dbPass)
        )
    }

    if ($svc.Name -eq "vault") {
        $environment += @(
            (New-Env "SPRING_DATASOURCE_URL" "jdbc:postgresql://${dbHost}:5432/familyvault_vault"),
            (New-Env "SPRING_DATASOURCE_USERNAME" $dbUser),
            (New-Env "SPRING_DATASOURCE_PASSWORD" $dbPass),
            (New-Env "VAULT_ENCRYPTION_KEY" $encKey)
        )
    }

    $taskDef = [ordered]@{
        family                  = $svc.TaskFamily
        networkMode             = "awsvpc"
        requiresCompatibilities = @("FARGATE")
        cpu                     = $svc.Cpu
        memory                  = $svc.Memory
        executionRoleArn        = $execArn
        taskRoleArn             = $taskArn
        runtimePlatform         = @{
            operatingSystemFamily = "LINUX"
            cpuArchitecture       = "X86_64"
        }
        containerDefinitions    = @(
            [ordered]@{
                name             = $svc.ContainerName
                image            = $image
                essential        = $true
                portMappings     = @(
                    @{
                        containerPort = [int]$svc.ContainerPort
                        hostPort      = [int]$svc.ContainerPort
                        protocol      = "tcp"
                    }
                )
                environment      = $environment
                logConfiguration = @{
                    logDriver = "awslogs"
                    options   = @{
                        "awslogs-group"         = $logGroup
                        "awslogs-region"        = $region
                        "awslogs-stream-prefix" = "ecs"
                    }
                }
                healthCheck      = @{
                    command     = @("CMD-SHELL", "wget -qO- http://localhost:$($svc.ContainerPort)/actuator/health | grep -q UP || exit 1")
                    interval    = 30
                    timeout     = 5
                    retries     = 5
                    startPeriod = 120
                }
            }
        )
    }

    $outFile = Join-Path $PSScriptRoot ("taskdef-{0}.json" -f $svc.Name)
    $json = $taskDef | ConvertTo-Json -Depth 20
    $utf8NoBom = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($outFile, $json, $utf8NoBom)

    Write-Host "Registering $($svc.TaskFamily) from $outFile ..."
    # Windows path for file:// must use forward slashes for AWS CLI JSON loader reliability
    $fileUri = "file://" + ($outFile -replace '\\', '/')
    $reg = Invoke-Aws ecs register-task-definition --region $region --cli-input-json $fileUri --output json
    if ($LASTEXITCODE -ne 0) { throw "Failed registering $($svc.TaskFamily): $reg" }
    $rev = ($reg | ConvertFrom-Json).taskDefinition.revision
    Write-Host "Registered $($svc.TaskFamily):$rev  image=$image"
}

Write-Host "Task definitions ready."
