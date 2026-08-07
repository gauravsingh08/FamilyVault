# AWS Phase 5 — Amazon ECS (Fargate)

Deploy **Gateway**, **Auth**, and **Vault** on ECS Fargate.

**Out of scope (do not create in this phase):** EC2, ALB, Route53, frontend service, RDS (Phase 6).

## Exact resource names

| Resource | Name |
|----------|------|
| ECS cluster | `familyvault-cluster` |
| Security group | `familyvault-ecs-sg` |
| IAM execution role | `familyvault-ecsTaskExecutionRole` |
| IAM task role | `familyvault-ecsTaskRole` |
| Task definition families | `familyvault-gateway`, `familyvault-auth`, `familyvault-vault` |
| ECS services | `familyvault-gateway-svc`, `familyvault-auth-svc`, `familyvault-vault-svc` |
| Cloud Map namespace | `familyvault.local` |
| Cloud Map services | `gateway`, `auth`, `vault` |
| Log groups | `/ecs/familyvault-gateway`, `/ecs/familyvault-auth`, `/ecs/familyvault-vault` |

Images come from Phase 4 ECR (`:latest`) in `ap-south-1`.

## Exact Fargate settings (per service)

| Setting | Value | Keep default? |
|---------|--------|----------------|
| Launch type | **FARGATE** | Must set (no EC2) |
| Platform version | LATEST | Keep default |
| OS / Arch | Linux / X86_64 | Must match Phase 4 images |
| Task CPU | **512** (0.5 vCPU) | Change from 256 - Spring needs RAM/CPU |
| Task memory | **1024** MB | Change - pair with 512 CPU |
| Network mode | **awsvpc** | Required for Fargate |
| Desired count | **1** | Change from 0 |
| Assign public IP | **ENABLED** | Must change - no ALB in Phase 5 |
| Container ports | gateway **8080**, auth **8081**, vault **8082** | Must set |
| Subnets | Default VPC public subnets | Keep default VPC for Phase 5 |
| Security group | `familyvault-ecs-sg` | Must create/use this SG |

### Security group rules (`familyvault-ecs-sg`)

| Type | Port | Source | Why |
|------|------|--------|-----|
| TCP | 8080 | 0.0.0.0/0 | Hit gateway via public IP |
| TCP | 8081 | 0.0.0.0/0 | Hit auth via public IP (debug) |
| TCP | 8082 | 0.0.0.0/0 | Hit vault via public IP (debug) |
| TCP | 8080-8082 | same SG | Service discovery traffic |

### Gateway service discovery URLs

| Env var | Value |
|---------|--------|
| `AUTH_SERVICE_URL` | `http://auth.familyvault.local:8081` |
| `VAULT_SERVICE_URL` | `http://vault.familyvault.local:8082` |

## IAM permission warning

Phase 4 user `familyvault-RegistryFullAccess` is **ECR-only**. Phase 5 needs extra permissions (or a new IAM user/role), for example:

- `AmazonECS_FullAccess`
- `AmazonEC2FullAccess` (SG / ENI / VPC describe) - or tighter custom policy
- `CloudWatchLogsFullAccess` (or logs create/put only)
- `AWSCloudMapFullAccess` (or create namespace/service only)
- Ability to create/pass IAM roles for ECS task execution (`iam:PassRole`, `iam:CreateRole`, attach `AmazonECSTaskExecutionRolePolicy`)

Do not paste access keys into chat.

## Important: Postgres + Redis

Auth and Vault **require** PostgreSQL and Redis. RDS is **Phase 6**.

For Phase 5 you can:

1. Register task defs / create services with placeholders (`CHANGE_ME_RDS_HOST`, `CHANGE_ME_REDIS_HOST`) - tasks may stop until Phase 6, **or**
2. Temporarily export real hosts before `03-register-task-defs.ps1`:

```powershell
$env:FAMILYVAULT_DB_HOST = "your-temp-host"
$env:FAMILYVAULT_DB_USER = "familyvault"
$env:FAMILYVAULT_DB_PASSWORD = "your-password"
$env:FAMILYVAULT_REDIS_HOST = "your-redis-host"
```

Phase 5 success criteria: cluster, task definitions, and services exist; public IPs appear when tasks run.

## Option A — AWS Console (high level)

1. Region **ap-south-1**.
2. **IAM** -> create roles `familyvault-ecsTaskExecutionRole` / `familyvault-ecsTaskRole` trusted by `ecs-tasks.amazonaws.com`. Attach `AmazonECSTaskExecutionRolePolicy` to the execution role.
3. **VPC** -> Security Groups -> create `familyvault-ecs-sg` in default VPC with ports above.
4. **CloudWatch** -> Log groups -> create the three `/ecs/familyvault-*` groups.
5. **Cloud Map** -> create private DNS namespace `familyvault.local` in default VPC; services `gateway`, `auth`, `vault` (A record, Multivalue).
6. **ECS** -> Clusters -> create `familyvault-cluster` (Fargate).
7. **ECS** -> Task definitions -> create three Fargate task defs using ECR image URIs and settings table above.
8. **ECS** -> cluster -> Services -> create three services, launch type Fargate, public IP **ENABLED**, SG `familyvault-ecs-sg`, service discovery names as above.

Prefer Option B scripts for exact repeatability.

## Option B — CLI scripts (recommended)

From `D:\Projects\gaurav\FamilyVault`:

```powershell
$env:PYTHONPATH = "D:\ProgramsOrToolsMemory\awscli"
$env:Path = "D:\ProgramsOrToolsMemory\awscli\bin;$env:Path"

.\aws\phase-5-ecs\01-create-iam-roles.ps1
.\aws\phase-5-ecs\02-create-cluster-network.ps1
.\aws\phase-5-ecs\03-register-task-defs.ps1
.\aws\phase-5-ecs\04-create-services.ps1
.\aws\phase-5-ecs\05-verify-ecs.ps1
```

### Expected outputs

**01** - roles created/exist  
**02** - cluster + SG + log groups + Cloud Map namespace; writes `phase5-state.json`  
**03** - three task definition revisions registered; writes `taskdef-*.json`  
**04** - three ECS services created/updated  
**05** - shows desired/running/pending and public IPs when RUNNING

### Verify in console

**ECS -> Clusters -> familyvault-cluster -> Services**  
Each service: `familyvault-*-svc`. Open a running task -> Network -> Public IP ->  

```text
curl http://PUBLIC_IP:8080/actuator/health
```

## Verification checklist

- [ ] IAM execution + task roles exist
- [ ] Cluster `familyvault-cluster` ACTIVE
- [ ] SG `familyvault-ecs-sg` with ports 8080/8081/8082
- [ ] Task definitions registered for gateway/auth/vault
- [ ] Services created with launch type Fargate, public IP ENABLED
- [ ] `05-verify-ecs.ps1` runs without script errors
- [ ] (Optional until Phase 6) tasks RUNNING and health endpoints respond

**STOP after Phase 5.** Do not create RDS/ALB until you ask for the next phase.
