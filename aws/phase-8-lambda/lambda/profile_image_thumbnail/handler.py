"""
FamilyVault Phase 8 — profile image thumbnail Lambda.

Triggered by S3 ObjectCreated on prefix profiles/.
Writes JPEG thumbnail under thumbnails/{userId}/...
"""

from __future__ import annotations

import io
import logging
import os
import urllib.parse
from typing import Any

import boto3
from botocore.exceptions import ClientError
from PIL import Image

logger = logging.getLogger()
logger.setLevel(logging.INFO)

s3 = boto3.client("s3")

THUMB_MAX_SIZE = int(os.environ.get("THUMB_MAX_SIZE", "256"))
THUMB_PREFIX = os.environ.get("THUMB_PREFIX", "thumbnails").strip("/")
PROFILE_PREFIX = os.environ.get("PROFILE_PREFIX", "profiles").strip("/")


def handler(event: dict[str, Any], _context: Any) -> dict[str, Any]:
    logger.info("invocation records=%s", len(event.get("Records", [])))
    results = []
    for record in event.get("Records", []):
        try:
            result = process_record(record)
            results.append(result)
        except Exception as exc:  # noqa: BLE001 - surface per-record failures in logs
            logger.exception("processing_failure: %s", exc)
            results.append({"status": "error", "error": str(exc)})
    return {"processed": results}


def process_record(record: dict[str, Any]) -> dict[str, Any]:
    event_name = record.get("eventName", "")
    event_time = record.get("eventTime", "")
    bucket = record["s3"]["bucket"]["name"]
    raw_key = record["s3"]["object"]["key"]
    size = record["s3"]["object"].get("size")
    key = urllib.parse.unquote_plus(raw_key)

    logger.info(
        "s3_event eventName=%s eventTime=%s bucket=%s key=%s size=%s",
        event_name,
        event_time,
        bucket,
        key,
        size,
    )

    if not key.startswith(f"{PROFILE_PREFIX}/"):
        logger.info("skip_non_profile_key key=%s", key)
        return {"status": "skipped", "reason": "not_profiles_prefix", "key": key}

    if key.startswith(f"{THUMB_PREFIX}/"):
        logger.info("skip_thumbnail_key key=%s", key)
        return {"status": "skipped", "reason": "thumbnail_prefix", "key": key}

    thumb_key = build_thumbnail_key(key)
    image_bytes = download_object(bucket, key)
    thumb_bytes = create_thumbnail(image_bytes)
    upload_thumbnail(bucket, thumb_key, thumb_bytes)

    logger.info("thumbnail_created source=%s destination=%s", key, thumb_key)
    return {"status": "ok", "sourceKey": key, "thumbnailKey": thumb_key}


def build_thumbnail_key(profile_key: str) -> str:
    # profiles/{userId}/{uuid}-name.ext -> thumbnails/{userId}/{uuid}-name-thumb.jpg
    parts = profile_key.split("/", 2)
    if len(parts) < 3:
        raise ValueError(f"unexpected profile key layout: {profile_key}")
    user_id = parts[1]
    filename = parts[2]
    stem = filename.rsplit(".", 1)[0]
    return f"{THUMB_PREFIX}/{user_id}/{stem}-thumb.jpg"


def download_object(bucket: str, key: str) -> bytes:
    try:
        obj = s3.get_object(Bucket=bucket, Key=key)
    except ClientError as exc:
        error_code = exc.response.get("Error", {}).get("Code")
        if error_code in {"404", "NoSuchKey", "NotFound"}:
            raise FileNotFoundError(f"missing object s3://{bucket}/{key}") from exc
        raise
    return obj["Body"].read()


def create_thumbnail(image_bytes: bytes) -> bytes:
    try:
        with Image.open(io.BytesIO(image_bytes)) as img:
            img = img.convert("RGB")
            img.thumbnail((THUMB_MAX_SIZE, THUMB_MAX_SIZE))
            out = io.BytesIO()
            img.save(out, format="JPEG", quality=85, optimize=True)
            return out.getvalue()
    except Exception as exc:  # noqa: BLE001
        raise ValueError(f"unsupported or corrupted image: {exc}") from exc


def upload_thumbnail(bucket: str, key: str, body: bytes) -> None:
    s3.put_object(
        Bucket=bucket,
        Key=key,
        Body=body,
        ContentType="image/jpeg",
    )
