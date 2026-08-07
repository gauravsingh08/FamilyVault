# AWS Phase 6.1 — Frontend online (ECS Fargate)

Deploy the React UI to ECS and open the full app on the internet using the frontend **public IP**.

Browser → `http://FRONTEND_IP` → nginx proxies `/api/*` → `gateway.familyvault.local:8080` → Auth/Vault → RDS/Redis.

## Exact resources

| Resource | Name |
|----------|------|
| Task definition | `familyvault-frontend` |
| ECS service | `familyvault-frontend-svc` |
| Cloud Map | `frontend` in `familyvault.local` |
| Log group | `/ecs/familyvault-frontend` |
| Container port | **80** |
| CPU / Memory | **256 / 512** |
| Public IP | **ENABLED** |
| Image | ECR `familyvault-frontend:latest` (rebuilt with empty `VITE_API_BASE_URL`) |

## How API wiring works

1. Frontend JS calls relative URLs (`/api/auth/...`, `/api/vault/...`).
2. nginx in the UI container proxies `/api/` to the gateway via Cloud Map.
3. No ALB / Route53 yet (Phase 11).

## Commands (you run)

Docker Desktop must be running for image build.

```powershell
$env:PYTHONPATH = "D:\ProgramsOrToolsMemory\awscli"
$env:Path = "D:\ProgramsOrToolsMemory\awscli\bin;$env:Path"

.\aws\phase-6.1-frontend\01-open-http-port.ps1
.\aws\phase-6.1-frontend\02-build-and-push-frontend.ps1
.\aws\phase-6.1-frontend\03-deploy-frontend.ps1
# wait 1-2 minutes
.\aws\phase-6.1-frontend\04-verify.ps1
```

Open the printed `http://PUBLIC_IP` in your browser. Register/login and use the vault.

## Verification checklist

- [ ] SG allows TCP 80 from `0.0.0.0/0`
- [ ] New frontend image in ECR
- [ ] `familyvault-frontend-svc` 1/1 RUNNING
- [ ] `http://FRONTEND_IP/health` returns OK
- [ ] UI loads; login/register works against cloud auth
- [ ] Credentials work against cloud vault

**STOP after Phase 6.1.** Phase 7 (S3) only when you ask.
