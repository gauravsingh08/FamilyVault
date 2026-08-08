# Phase 8 — S3 ObjectCreated → thumbnail Lambda

Deploy after Phase 7. Full S3/Lambda learning notes live in [`../phase-7-s3/README.md`](../phase-7-s3/README.md).

## Scripts (order)

1. `01-create-lambda-role.ps1` — execution role + least-privilege S3/logs policy  
2. `02-package-lambda.ps1` — Docker-build zip with Linux Pillow  
3. `03-create-or-update-lambda.ps1` — create/update `familyvault-profile-image-thumbnail`  
4. `04-configure-s3-trigger.ps1` — S3 invoke permission + `profiles/` notification  
5. `05-verify.ps1` — confirm wiring  

## Source

- Handler: [`lambda/profile_image_thumbnail/handler.py`](lambda/profile_image_thumbnail/handler.py)
- Tests: [`tests/test_handler.py`](tests/test_handler.py)

```powershell
pip install Pillow boto3
python -m unittest aws/phase-8-lambda/tests/test_handler.py
```

## Output convention

`profiles/{userId}/{uuid}-name.ext` → `thumbnails/{userId}/{uuid}-name-thumb.jpg`
