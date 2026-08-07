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
├── aws/phase-4-ecr/          # Amazon ECR build/push scripts
└── docker-compose.yml
```

### AWS Phase 4 (ECR)

See [`aws/phase-4-ecr/README.md`](aws/phase-4-ecr/README.md).

### AWS Phase 5 (ECS Fargate)

See [`aws/phase-5-ecs/README.md`](aws/phase-5-ecs/README.md).

### AWS Phase 6 (RDS + Redis)

See [`aws/phase-6-rds/README.md`](aws/phase-6-rds/README.md).

### AWS Phase 6.1 (Frontend online)

See [`aws/phase-6.1-frontend/README.md`](aws/phase-6.1-frontend/README.md).
