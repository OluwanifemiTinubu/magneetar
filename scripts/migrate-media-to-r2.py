#!/usr/bin/env python3
"""Copy the local media directory into Cloudflare R2.

Run inside the server container after MT_R2_* variables are set:

    docker exec -i magneetar-server python3 - < scripts/migrate-media-to-r2.py

Add --delete-local to remove each file from local disk after a successful
upload (only do this after checking a few files open from the dashboard).
Existing R2 objects are skipped, so the script is safe to run again.
"""

import argparse
import mimetypes
import os
import sys

import media_store
import r2_storage

MEDIA_EXTS = {
    ".jpg",
    ".jpeg",
    ".png",
    ".webp",
    ".m4a",
    ".mp3",
    ".aac",
    ".ogg",
    ".wav",
    ".amr",
    ".mp4",
    ".3gp",
    ".webm",
}
SKIP_DIRS = {"exports"}


def main() -> int:
    parser = argparse.ArgumentParser(description="Copy local evidence media to R2")
    parser.add_argument("--delete-local", action="store_true")
    args = parser.parse_args()

    if not r2_storage.is_configured():
        print(
            "R2 is not configured. Set MT_R2_ACCOUNT_ID, MT_R2_ACCESS_KEY_ID, "
            "MT_R2_SECRET_ACCESS_KEY and MT_R2_BUCKET first.",
            file=sys.stderr,
        )
        return 2

    root = os.path.realpath(media_store.get_media_dir())
    copied = skipped = failed = 0
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            if os.path.splitext(name)[1].lower() not in MEDIA_EXTS:
                continue
            full = os.path.join(dirpath, name)
            rel = os.path.relpath(full, root).replace(os.sep, "/")
            try:
                if r2_storage.head_object(rel) is not None:
                    skipped += 1
                    continue
                with open(full, "rb") as f:
                    data = f.read()
                content_type = mimetypes.guess_type(full)[0] or "application/octet-stream"
                r2_storage.put_object(rel, data, content_type)
                copied += 1
                if args.delete_local:
                    os.remove(full)
            except Exception as exc:  # keep going; report at the end
                failed += 1
                print(f"FAILED {rel}: {exc}", file=sys.stderr)

    print(f"R2 migration: copied={copied} skipped={skipped} failed={failed}")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
