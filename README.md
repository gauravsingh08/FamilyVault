# FamilyVault

Secure family credential and subscription manager.

## Local stack (Phase 1)

Everything runs via Docker Compose. No local PostgreSQL or Redis install required.

### Start

```bash
docker compose up --build
```

### Services

| Service | URL |
|---------|-----|
| Frontend | http://localhost:3000 |
| Gateway | http://localhost:8080 |
| Auth | http://localhost:8081 |
| Vault | http://localhost:8082 |
| PostgreSQL | localhost:5432 |
| Redis | localhost:6379 |

### Health checks

```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
```

Expected: `"status":"UP"` for each.

### Stop

```bash
docker compose down
```

### Project layout

```text
FamilyVault/
├── familyvault-frontend/
├── familyvault-gateway/
├── familyvault-auth/
├── familyvault-vault/
├── aws/                      # Deploy scripts (deploy.ps1) + phase docs
└── docker-compose.yml
```

## Business features

| Feature | Notes |
|---------|--------|
| Family invitations | OWNER/ADMIN invite by email; accept via `/invite/{token}` or register with token |
| Password history | Encrypted history on every password change; restore by OWNER/creator |
| Favorites | Per-user favorites with dashboard section + filter |
| Soft delete (Trash) | Delete → trash → restore or permanent delete (OWNER/ADMIN) |
| Password health | Weak / duplicate / reused analysis without exporting passwords |
| Password expiration | Optional `expiresAt` + `remindBeforeDays`; dashboard cards |
| QR codes | WiFi payload, URL-only, or temporary secure-share token (revocable) |
| Profile images | Private S3 storage + pre-signed GET; Lambda thumbnails (Phases 7–8) |

### Invitation flow (quick test)

1. As OWNER/ADMIN open **Members** → invite an email.
2. Copy the invite link (`/invite/{token}`).
3. If the user exists: sign in and accept. If not: register from the invite link (no new family is created).

### ER overview (new tables)

```text
auth DB:
  family_invitations (family, email, role, token, status, expires_at)
  auth_audit_logs (INVITATION_* / PROFILE_IMAGE_*)
  user_profile_images (object_key + metadata; bytes in S3)

vault DB:
  vault_items += deleted, deleted_at, deleted_by, expires_at, remind_before_days
  vault_favorites (user_id, vault_item_id)
  password_history (vault_item_id, encrypted_password, changed_by, changed_at)
  vault_qr_tokens (token, qr_type, expires_at, max_uses, use_count, revoked)
```

### AWS Phase 4 (ECR)

See [`aws/phase-4-ecr/README.md`](aws/phase-4-ecr/README.md).

### AWS Phase 5 (ECS Fargate)

See [`aws/phase-5-ecs/README.md`](aws/phase-5-ecs/README.md).

### AWS Phase 6 (RDS + Redis)

See [`aws/phase-6-rds/README.md`](aws/phase-6-rds/README.md).

### AWS Phase 6.1 (Frontend online)

See [`aws/phase-6.1-frontend/README.md`](aws/phase-6.1-frontend/README.md).

### AWS Phase 7 + 8 (S3 + Lambda)

Learning guide (S3 design, IAM, pre-signed URLs, Lambda trigger): [`aws/phase-7-s3/README.md`](aws/phase-7-s3/README.md).  
Lambda deploy steps: [`aws/phase-8-lambda/README.md`](aws/phase-8-lambda/README.md).

### One-command AWS deploy

See [`aws/deploy.README.md`](aws/deploy.README.md) and `aws/deploy.ps1`.
