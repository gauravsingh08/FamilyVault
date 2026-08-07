# AWS Phase 4 — Amazon ECR

Push FamilyVault Docker images to Amazon ECR. **Stop here** — do not create ECS/RDS/ALB yet.

## Exact resource names

| Local service | ECR repository name |
|---------------|---------------------|
| familyvault-gateway | `familyvault-gateway` |
| familyvault-auth | `familyvault-auth` |
| familyvault-vault | `familyvault-vault` |
| familyvault-frontend | `familyvault-frontend` |

Image tags: `latest` (Phase 4). Later phases can add version tags.

Suggested region: `ap-south-1` (Mumbai). Change `AWS_REGION` if your account uses another region.

## Prerequisites

1. AWS account
2. IAM user/role with ECR permissions (`AmazonEC2ContainerRegistryFullAccess` is enough for this phase)
3. AWS CLI on Drive D (already prepared via pip for this machine):

```powershell
$env:PYTHONPATH = "D:\ProgramsOrToolsMemory\awscli"
$env:Path = "D:\ProgramsOrToolsMemory\awscli\bin;$env:Path"
aws --version
```

Scripts under `aws/phase-4-ecr` add this path automatically.

4. Docker Desktop running
5. Configure credentials once (do **not** paste keys into chat):

```powershell
aws configure
```

Enter:

| Prompt | Value |
|--------|--------|
| AWS Access Key ID | your key |
| AWS Secret Access Key | your secret |
| Default region name | `ap-south-1` (or your choice) |
| Default output format | `json` |

Do **not** paste keys into chat.

## Option A — AWS Console (create repositories)

1. Sign in → region dropdown (top right) → **Asia Pacific (Mumbai) ap-south-1** (or your region).
2. Search **ECR** → **Amazon Elastic Container Registry** → **Repositories**.
3. Click **Create repository** four times with these settings:

| Setting | Value | Keep default? |
|---------|--------|----------------|
| Visibility | **Private** | Change from default only if UI shows Public — must be Private |
| Repository name | `familyvault-gateway` (then auth / vault / frontend) | Must set exactly |
| Tag immutability | Disabled | Keep default |
| Scan on push | Disabled (optional: enable later) | Keep default for Phase 4 |
| Encryption | AES-256 | Keep default |
| KMS | off | Keep default |

4. After create, open each repo → note **URI**  
   Example: `123456789012.dkr.ecr.ap-south-1.amazonaws.com/familyvault-auth`

Push still needs CLI (Console does not build/push from your PC). Use Option B scripts after repos exist, or let the script create repos for you.

## Option B — CLI scripts (recommended)

From repo root `D:\Projects\gaurav\FamilyVault`:

```powershell
# Optional overrides
$env:AWS_REGION = "ap-south-1"

# 1) Build linux/amd64 images (ECS-ready)
.\aws\phase-4-ecr\01-build-images.ps1

# 2) Create four private ECR repositories (skips if already exist)
.\aws\phase-4-ecr\02-create-ecr-repos.ps1

# 3) Login, tag, push all four images
.\aws\phase-4-ecr\03-push-images.ps1

# 4) Verify images exist in ECR
.\aws\phase-4-ecr\04-verify-images.ps1
```

### Expected outputs

**02-create-ecr-repos.ps1**

```text
Created or exists: familyvault-gateway
Created or exists: familyvault-auth
Created or exists: familyvault-vault
Created or exists: familyvault-frontend
```

**03-push-images.ps1**

```text
Login Succeeded
Pushing .../familyvault-gateway:latest
Pushing .../familyvault-auth:latest
Pushing .../familyvault-vault:latest
Pushing .../familyvault-frontend:latest
Done.
```

**04-verify-images.ps1**

```text
OK familyvault-gateway  imageCount=1
OK familyvault-auth     imageCount=1
OK familyvault-vault    imageCount=1
OK familyvault-frontend imageCount=1
```

Console verify: **ECR → Repositories →** open each repo → **Images** tab → tag `latest` present.

## Out of scope (later phases)

- ECS / Fargate (Phase 5)
- RDS (Phase 6)
- S3 / Lambda / CloudWatch / SQS / SNS / ALB / Route53 (Phases 7–11)
