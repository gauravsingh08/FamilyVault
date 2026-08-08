# FamilyVault Phase 7 + 8 — S3 profile images and Lambda thumbnails

This README explains **what FamilyVault actually does** with Amazon S3 and Lambda in these phases — not a generic AWS tutorial. Read it top to bottom, then run the scripts in order.

---

## Why S3 (and not Postgres)?

Profile photos are binary blobs. Putting them in PostgreSQL:

- bloats backups and RDS storage
- makes every `SELECT` on users heavier
- mixes metadata (queryable) with file bytes (not)

**FamilyVault rule:** Postgres stores only **metadata** (object key, content type, size, timestamps). **S3 stores the bytes.**

The bucket is **private**. The browser never gets a permanent public URL. The auth service creates a **short-lived pre-signed GET URL** when the UI needs to display the image.

```text
Frontend
   │  multipart upload (JWT)
   ▼
Auth service (ECS)
   │  PutObject (task IAM role)
   ▼
S3 bucket  familyvault-<env>-files
   │  ObjectCreated (prefix profiles/)
   ▼
Lambda  familyvault-profile-image-thumbnail
   │  GetObject + PutObject thumbnail
   ▼
S3  thumbnails/{userId}/...
```

---

## Object key layout

| Prefix | Who writes | Example |
|--------|------------|---------|
| `profiles/` | Auth service | `profiles/{userId}/{uuid}-avatar.jpg` |
| `thumbnails/` | Lambda only | `thumbnails/{userId}/{uuid}-avatar-thumb.jpg` |

Rules:

- Never use the original filename alone as the key (collisions + overwrite risk).
- UUID in the key makes replacements safe.
- Lambda trigger is filtered to **`profiles/` only**, so writing under `thumbnails/` does **not** re-invoke Lambda (no recursion).

---

## Pre-signed URLs (Phase 7 retrieval)

1. User calls `GET /api/users/me/profile-image` with JWT.
2. Auth loads `object_key` from `user_profile_images`.
3. Auth asks AWS SDK `S3Presigner` for a GET URL valid ~15 minutes (`AWS_S3_PRESIGN_TTL_SECONDS`).
4. Frontend puts that URL in `<img src="...">`.
5. When it expires, call GET again.

The URL is a temporary capability. Anyone who has it can download until expiry — so we:

- never log the full signed URL in audit logs
- keep TTL short
- only issue URLs to the authenticated owner (`/me`)

---

## Environment variables

| Variable | Used by | Meaning |
|----------|---------|---------|
| `AWS_REGION` | Auth + scripts | e.g. `ap-south-1` |
| `AWS_S3_BUCKET` | Auth | Bucket name; empty = S3 features disabled locally |
| `AWS_S3_PROFILE_PREFIX` | Auth | Default `profiles` |
| `AWS_S3_MAX_FILE_SIZE_BYTES` | Auth | Default `5242880` (5 MB) |
| `AWS_S3_PRESIGN_TTL_SECONDS` | Auth | Default `900` |
| `FAMILYVAULT_ENV` | Scripts | Default `prod` → bucket `familyvault-prod-files` |
| `THUMB_MAX_SIZE` | Lambda | Max thumbnail edge (default 256) |
| `PROFILE_PREFIX` / `THUMB_PREFIX` | Lambda | Must stay `profiles` / `thumbnails` |

Local Docker does **not** set `AWS_S3_BUCKET`. Upload/delete return **503** with a clear message; the UI keeps initials fallback.

---

## Phase 7 scripts (`aws/phase-7-s3/`)

Run from a machine with your existing AWS CLI package (`D:\ProgramsOrToolsMemory\awscli`) and Docker Desktop when packaging Lambda later.

### Step 01 — `01-create-bucket.ps1`

**What it does**

1. Resolves bucket name: `familyvault-${FAMILYVAULT_ENV}-files` (default `familyvault-prod-files`).
2. `s3api create-bucket` if missing (idempotent `head-bucket` first).
3. **Block Public Access** — all four flags true. This is the safety net so a mistaken ACL/policy cannot expose files.
4. **BucketOwnerEnforced** ownership — disables object ACLs; bucket owner owns everything.
5. **Default encryption** AES256 (SSE-S3).
6. Enables **versioning** (helps recover accidental overwrites).
7. Writes `phase7-state.json`.

**Logic to learn:** S3 “security” is layered — Block Public Access + private objects + IAM, not “turn off one checkbox”.

### Step 02 — `02-iam-task-s3-policy.ps1`

**What it does**

Attaches inline policy `familyvault-auth-s3` to **`familyvault-ecsTaskRole`** (the role ECS tasks assume at runtime — not the execution role).

Permissions:

- `s3:ListBucket` on the bucket, only for prefixes `profiles/*` and `thumbnails/*`
- `s3:GetObject` / `PutObject` / `DeleteObject` on `profiles/*`
- `s3:GetObject` on `thumbnails/*` (read thumbs later if UI needs them)

**Logic to learn:** ECS has two roles:

| Role | Purpose |
|------|---------|
| `familyvault-ecsTaskExecutionRole` | Pull ECR images, write container logs |
| `familyvault-ecsTaskRole` | What **your app code** can call in AWS |

S3 access belongs on the **task role**. Least privilege = prefix-scoped ARNs, not `s3:*` on `*`.

### Step 03 — `03-update-auth-taskdef.ps1`

**What it does**

1. Describes the current `familyvault-auth` task definition (keeps RDS/Redis/JWT env from Phase 6).
2. Upserts `AWS_REGION`, `AWS_S3_BUCKET`, `AWS_S3_PROFILE_PREFIX`.
3. Registers a new revision and force-redeploys `familyvault-auth-svc`.

**Logic to learn:** Daily `aws/deploy.ps1` force-redeploys images but should **not** wipe task-def env. Phase 7 injects S3 env once; later deploys keep it if you follow the same “describe + upsert” pattern (this script does).

Also rebuild/push **auth** and **gateway** images (gateway gained `/api/users/**` route) via `.\aws\deploy.ps1 -Services auth,gateway,frontend` (or full deploy).

### Step 04 — `04-verify.ps1`

Checks: bucket exists, public access blocked, IAM policy present, auth task env set.

---

## Application APIs (Phase 7)

All require JWT. Only **the current user** can touch `/me`.

| Method | Path | Behavior |
|--------|------|----------|
| `POST` | `/api/users/me/profile-image` | Multipart field `file`; validate JPEG/PNG/WebP + size; PutObject; save metadata; audit |
| `GET` | `/api/users/me/profile-image` | Return `{ url, expiresAt }` pre-signed GET |
| `DELETE` | `/api/users/me/profile-image` | DeleteObject + clear row; audit |

Gateway routes `/api/users/**` → auth service (same as `/api/auth/**`).

Database (`familyvault_auth`):

```sql
user_profile_images (
  user_id PK → users,
  object_key, original_file_name, content_type, file_size, uploaded_at
)
```

Audit actions (auth): `PROFILE_IMAGE_UPLOADED`, `PROFILE_IMAGE_REPLACED`, `PROFILE_IMAGE_DELETED` — metadata only, never bytes or signed URLs.

---

## Phase 8 scripts (`aws/phase-8-lambda/`)

Requires Phase 7 state (`phase7-state.json`).

### Step 01 — Lambda IAM role

Creates `familyvault-profile-thumb-lambda-role` trusted by `lambda.amazonaws.com`.

Inline policy:

- CloudWatch Logs for this function only
- `s3:GetObject` on `profiles/*`
- `s3:PutObject` on `thumbnails/*`

**Separate from ECS task role** — Lambda should not inherit app-wide permissions.

### Step 02 — Package

Uses Docker image `public.ecr.aws/lambda/python:3.12` to `pip install` **Pillow** for Linux and zip with `handler.py`. Windows-native wheels would break on Lambda.

### Step 03 — Create/update function

- Runtime `python3.12`, handler `handler.handler`
- Memory 512 MB, timeout 30 s
- Env: bucket name + prefixes + thumb size

### Step 04 — S3 → Lambda permission + notification

1. `lambda add-permission` so principal `s3.amazonaws.com` can invoke, scoped to this bucket ARN + account.
2. `put-bucket-notification-configuration` with:
   - Event: `s3:ObjectCreated:*`
   - Filter prefix: `profiles/`

**Logic to learn:** Two permissions are required:

1. **Lambda resource policy** — “S3 is allowed to invoke me”
2. **Bucket notification** — “when this event happens, call that Lambda”

Missing either one = silent no-op or AccessDenied in CloudWatch.

### Step 05 — Verify

Confirms function, role, policy, and notification exist. Then do the manual flow below.

---

## How to test the complete flow

1. Finish Phase 7 scripts + deploy auth/gateway/frontend images.
2. Finish Phase 8 scripts.
3. Sign in to the UI → sidebar **Upload** a JPEG/PNG/WebP under 5 MB.
4. Confirm object appears:

```powershell
aws s3 ls s3://familyvault-prod-files/profiles/ --recursive
```

5. Within seconds, thumbnail should appear:

```powershell
aws s3 ls s3://familyvault-prod-files/thumbnails/ --recursive
```

6. CloudWatch → Log groups → `/aws/lambda/familyvault-profile-image-thumbnail`  
   Look for `s3_event` and `thumbnail_created` (no secrets).

7. UI: image shows via pre-signed URL; **Delete** clears S3 object + DB row (thumbnail may remain until you add cleanup later — Phase 8 intentionally only creates thumbs).

---

## Local development

- No LocalStack required.
- Leave `AWS_S3_BUCKET` empty.
- Auth starts normally; profile upload returns 503 with an explanatory message.
- Initials avatar remains the fallback.

---

## IAM summary

| Principal | Access |
|-----------|--------|
| ECS `familyvault-ecsTaskRole` | profiles R/W/D, thumbnails R |
| Lambda `familyvault-profile-thumb-lambda-role` | profiles R, thumbnails W, its log group |
| S3 service principal | `lambda:InvokeFunction` on the thumbnail function only |

Never: AdministratorAccess, hardcoded access keys in source, public bucket, or binaries in Postgres.

---

## Deploy command cheat sheet

```powershell
# Phase 7 infra
cd D:\Projects\gaurav\FamilyVault
.\aws\phase-7-s3\01-create-bucket.ps1
.\aws\phase-7-s3\02-iam-task-s3-policy.ps1
# Build/push code first so Flyway V5 + APIs exist:
.\aws\deploy.ps1 -Services auth,gateway,frontend
.\aws\phase-7-s3\03-update-auth-taskdef.ps1
.\aws\phase-7-s3\04-verify.ps1

# Phase 8
.\aws\phase-8-lambda\01-create-lambda-role.ps1
Start-Sleep -Seconds 10
.\aws\phase-8-lambda\02-package-lambda.ps1
.\aws\phase-8-lambda\03-create-or-update-lambda.ps1
.\aws\phase-8-lambda\04-configure-s3-trigger.ps1
.\aws\phase-8-lambda\05-verify.ps1
```

If the frontend public IP changes after deploy, update your DNS A record as in earlier phases.

---

## Console places to click while learning

1. **S3** → bucket → Permissions → Block public access / Encryption / Event notifications  
2. **IAM** → Roles → `familyvault-ecsTaskRole` / `familyvault-profile-thumb-lambda-role` → inline policies  
3. **Lambda** → function → Configuration → Triggers / Permissions / Environment  
4. **CloudWatch** → Log groups → `/aws/lambda/familyvault-profile-image-thumbnail`  
5. **ECS** → `familyvault-auth-svc` → task → Environment (confirm `AWS_S3_BUCKET`)
