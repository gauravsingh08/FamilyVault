# AWS Phase 6 — Amazon RDS PostgreSQL (+ Redis cutover)

Replace Docker Postgres with **Amazon RDS**. Also create **ElastiCache Redis** so Gateway/Auth/Vault can boot (they require Redis; without it ECS will keep crashing even after RDS).

**Out of scope:** Frontend online (Phase **6.1** next), ALB/Route53 (Phase 11), S3 (Phase 7).

## Exact resource names

| Resource | Name |
|----------|------|
| DB subnet group | `familyvault-db-subnet` |
| RDS instance | `familyvault-postgres` |
| RDS security group | `familyvault-rds-sg` |
| Redis subnet group | `familyvault-redis-subnet` |
| Redis cluster | `familyvault-redis` |
| Redis security group | `familyvault-redis-sg` |
| Databases on RDS | `familyvault_auth`, `familyvault_vault` |
| Master username | `familyvault` |
| Password | auto-generated in `phase6-secrets.json` (**do not commit**) |

## RDS configuration

| Setting | Value | Keep default? |
|---------|--------|----------------|
| Engine | **PostgreSQL** | Must set |
| Engine version | latest Postgres 16.x AWS offers | Keep default minor if create without version pin |
| Instance class | **db.t3.micro** | Free Tier eligible (if account qualifies) |
| Storage | **20 GB gp2** | Free Tier-friendly |
| Multi-AZ | **No** | Change from Multi-AZ |
| Public access | **Yes** (Phase 6 lab; ECS + local init) | Change - tighten later |
| Port | **5432** | Keep default |
| Initial DB name | `postgres` | Keep; apps use separate DBs created in script 04 |
| Backup retention | **1 day** | OK for lab |
| Deletion protection | **Off** | Lab convenience |
| VPC / subnets | Same default VPC as ECS (Phase 5) | Must match |
| SG ingress | TCP 5432 from `familyvault-ecs-sg` (+ temporary 0.0.0.0/0 for init) | Must set |

## Redis configuration

| Setting | Value |
|---------|--------|
| Engine | Redis |
| Node type | `cache.t3.micro` |
| Nodes | 1 |
| Port | 6379 |
| SG | only from `familyvault-ecs-sg` |

## Extra IAM for your CLI user

Attach (if missing):

- `AmazonRDSFullAccess`
- `AmazonElastiCacheFullAccess`

(You already need ECS/EC2 from Phase 5.)

## Commands (you run)

Docker Desktop must be running for script **04**.

```powershell
$env:PYTHONPATH = "D:\ProgramsOrToolsMemory\awscli"
$env:Path = "D:\ProgramsOrToolsMemory\awscli\bin;$env:Path"

.\aws\phase-6-rds\01-create-data-security-groups.ps1
.\aws\phase-6-rds\02-create-rds.ps1
# waits until RDS available (10-15+ min)

.\aws\phase-6-rds\03-create-redis.ps1
# waits until Redis available

.\aws\phase-6-rds\04-init-databases.ps1
.\aws\phase-6-rds\05-update-ecs-and-redeploy.ps1
# wait 2-5 minutes

.\aws\phase-6-rds\06-verify.ps1
```

## Expected results

- RDS `familyvault-postgres` = **Available**
- Redis `familyvault-redis` = **available**
- DBs `familyvault_auth` / `familyvault_vault` exist
- ECS services redeployed; Flyway creates tables on first boot
- `06-verify` shows RUNNING tasks + public IPs; health curls return UP

## Verification checklist

- [ ] RDS available in Console
- [ ] Redis available in Console
- [ ] Both app databases created
- [ ] ECS task definitions updated with RDS/Redis env
- [ ] Auth/Vault/Gateway tasks RUNNING
- [ ] `/actuator/health` OK on public IPs
- [ ] `phase6-secrets.json` not committed to git

## After Phase 6 — Phase 6.1 (your plan)

Deploy **frontend** to ECS and make the app usable online (public IP or simple URL). Say **start Phase 6.1** when Phase 6 verify looks good.

**STOP after Phase 6.** Do not start S3 (Phase 7) until you ask.
