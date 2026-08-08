# FamilyVault one-shot AWS deploy

Daily deploy script: **build → push ECR → force-redeploy ECS → Cloud Map HEALTHY → verify**.

Does **not** create infra (Phase 4/5/6) and does **not** re-register task definitions (keeps RDS/Redis env from Phase 6).

## Prerequisites

- Docker Desktop running
- AWS CLI package at `D:\ProgramsOrToolsMemory\awscli` + driver `aws/phase-4-ecr/aws_driver.py`
- `aws/phase-5-ecs/phase5-state.json` present (cluster + Cloud Map namespace)
- ECS services already created and pointing at ECR `:latest`

## Usage

From the repo root (PowerShell):

```powershell
# All services (default)
.\aws\deploy.ps1

# Subset
.\aws\deploy.ps1 -Services gateway,frontend
.\aws\deploy.ps1 -Services auth,vault
.\aws\deploy.ps1 -Services frontend

# Aliases work
.\aws\deploy.ps1 -Services familyvault-gateway,ui
```

Region: `AWS_REGION` / `AWS_DEFAULT_REGION`, else `phase5-state.json`, else `ap-south-1`.

## Deploy order (avoids nginx 502)

1. Build selected images (`linux/amd64`)
   - Backends → `familyvault-<svc>:latest`
   - Frontend → `familyvault-frontend:aws` with `--build-arg VITE_API_BASE_URL=` (empty; same-origin `/api`)
2. Push to ECR as `:latest` (never push local-compose frontend with localhost:8080)
3. Force-redeploy selected backends (`auth` → `vault` → `gateway`), wait RUNNING
4. Mark Cloud Map instances HEALTHY for those services
5. If frontend selected **or** gateway was redeployed: force-redeploy `familyvault-frontend-svc` **last** (rebuild only if frontend was in `-Services`), wait RUNNING, mark HEALTHY
6. Print frontend public IP; `curl` `/health` and `/api/auth/ping`

## After deploy

If your domain A record points at an old IP, update DNS (e.g. GoDaddy) to the printed frontend public IP.

## Phase 7 / 8 (S3 + Lambda)

One-shot deploy pushes **application images** only. S3 bucket, IAM, and Lambda are separate:

- Learning + steps: [`phase-7-s3/README.md`](phase-7-s3/README.md)
- Lambda deploy: [`phase-8-lambda/README.md`](phase-8-lambda/README.md)

After Phase 7 scripts, include `auth` + `gateway` (+ `frontend` for UI) in deploy so `/api/users/**` and profile UI ship. Then run `phase-7-s3/03-update-auth-taskdef.ps1` so the auth task gets `AWS_S3_BUCKET`.
