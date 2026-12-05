#!/usr/bin/env python3
"""Decode KEYSTORE_BASE64 env var to ~/.android/cherrygramnb.jks safely."""

import base64
import os
import re
import sys


JKS_MAGIC = b"\xfe\xed\xfe\xed"
PKCS12_MAGIC = b"\x30\x82"


def clean_b64_text(raw: str) -> str:
    # Remove UTF-8 BOM and non-base64 armor lines
    raw = raw.lstrip("\ufeff")
    lines = [
        ln.strip()
        for ln in raw.splitlines()
        if ln.strip() and not ln.strip().startswith("-----")
    ]
    joined = re.sub(r"\s+", "", "".join(lines))
    # Support urlsafe base64 if present
    joined = joined.replace("-", "+").replace("_", "/")
    pad = len(joined) % 4
    if pad:
        joined += "=" * (4 - pad)
    return joined


def try_decode_b64(text: str) -> bytes | None:
    try:
        cleaned = clean_b64_text(text)
        if not cleaned:
            return None
        return base64.b64decode(cleaned, validate=False)
    except Exception:
        return None


def main() -> int:
    raw = os.environ.get("KEYSTORE_BASE64", "")
    if not raw.strip():
        print("[!] KEYSTORE_BASE64 is empty.")
        return 1

    data = try_decode_b64(raw)
    if not data:
        print("[!] Failed to base64-decode KEYSTORE_BASE64.")
        return 1

    # Check if decoded data is actually double-encoded base64 (UTF-8 or UTF-16)
    if not (data.startswith(JKS_MAGIC) or data.startswith(PKCS12_MAGIC)):
        for enc in ("utf-8", "utf-16", "utf-16-le", "utf-16-be"):
            try:
                inner = data.decode(enc).strip("\x00\ufeff \r\n\t")
            except Exception:
                continue
            decoded2 = try_decode_b64(inner)
            if decoded2 and (decoded2.startswith(JKS_MAGIC) or decoded2.startswith(PKCS12_MAGIC)):
                data = decoded2
                break

    out_dir = os.path.expanduser("~/.android")
    os.makedirs(out_dir, exist_ok=True)
    out_path = os.path.join(out_dir, "cherrygramnb.jks")
    with open(out_path, "wb") as f:
        f.write(data)

    magic = data[:4].hex()
    print(f"[*] Decoded keystore size: {len(data)} bytes, magic: {magic}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
