import io
import sys
import types
import unittest
import urllib.parse
from pathlib import Path
from unittest.mock import MagicMock, patch

from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "lambda" / "profile_image_thumbnail"
sys.path.insert(0, str(ROOT))

import handler  # noqa: E402


def make_s3_event(key: str, bucket: str = "familyvault-prod-files", size: int = 123) -> dict:
    return {
        "Records": [
            {
                "eventName": "ObjectCreated:Put",
                "eventTime": "2026-08-08T00:00:00.000Z",
                "s3": {
                    "bucket": {"name": bucket},
                    "object": {"key": key, "size": size},
                },
            }
        ]
    }


def tiny_jpeg_bytes() -> bytes:
    img = Image.new("RGB", (32, 32), color=(20, 120, 200))
    buf = io.BytesIO()
    img.save(buf, format="JPEG")
    return buf.getvalue()


class ThumbnailHandlerTests(unittest.TestCase):
    def test_build_thumbnail_key(self):
        key = "profiles/11111111-1111-1111-1111-111111111111/abc-profile.jpg"
        thumb = handler.build_thumbnail_key(key)
        self.assertEqual(
            thumb,
            "thumbnails/11111111-1111-1111-1111-111111111111/abc-profile-thumb.jpg",
        )

    def test_url_encoded_key(self):
        encoded = urllib.parse.quote_plus(
            "profiles/11111111-1111-1111-1111-111111111111/my photo.jpg"
        )
        event = make_s3_event(encoded)
        with patch.object(handler, "download_object", return_value=tiny_jpeg_bytes()), patch.object(
            handler, "upload_thumbnail"
        ) as upload:
            result = handler.handler(event, None)
        self.assertEqual(result["processed"][0]["status"], "ok")
        upload.assert_called_once()
        args = upload.call_args.args
        self.assertIn("my photo-thumb.jpg", args[1])

    def test_skip_non_profile_prefix(self):
        event = make_s3_event("other/file.jpg")
        result = handler.handler(event, None)
        self.assertEqual(result["processed"][0]["status"], "skipped")

    def test_invalid_image(self):
        event = make_s3_event("profiles/u1/uuid-bad.jpg")
        with patch.object(handler, "download_object", return_value=b"not-an-image"):
            result = handler.handler(event, None)
        self.assertEqual(result["processed"][0]["status"], "error")

    def test_missing_object(self):
        event = make_s3_event("profiles/u1/uuid-missing.jpg")

        def boom(_bucket, _key):
            raise FileNotFoundError("missing")

        with patch.object(handler, "download_object", side_effect=boom):
            result = handler.handler(event, None)
        self.assertEqual(result["processed"][0]["status"], "error")

    def test_valid_flow(self):
        event = make_s3_event("profiles/u1/550e8400-e29b-41d4-a716-446655440000-profile.jpg")
        with patch.object(handler, "download_object", return_value=tiny_jpeg_bytes()), patch.object(
            handler, "upload_thumbnail"
        ) as upload:
            result = handler.handler(event, None)
        self.assertEqual(result["processed"][0]["status"], "ok")
        self.assertEqual(
            result["processed"][0]["thumbnailKey"],
            "thumbnails/u1/550e8400-e29b-41d4-a716-446655440000-profile-thumb.jpg",
        )
        upload.assert_called_once()


if __name__ == "__main__":
    unittest.main()
