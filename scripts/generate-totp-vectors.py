#!/usr/bin/env python3
"""Independent synthetic wire-compatibility vectors; Python stdlib only, no APK input.

RFC 6238 supplies the time counter and RFC 4226 dynamic truncation. The bank
adapter's ASCII/hex key normalization is explicit below, separate from TOTP.
These fixtures test our implementation, not acceptance by the bank's server.
"""
import base64
import hashlib
import hmac
import json
from pathlib import Path


def code(secret, algorithm, encoding_present, epoch):
    key = bytes(secret) if encoding_present else bytes(byte & 127 for byte in secret)
    minimum = hashlib.new(algorithm).digest_size
    encoded_length = len(key) * (2 if encoding_present else 1)
    if encoded_length < minimum:
        key = (key * (minimum - encoded_length))[:minimum]
    digest = hmac.digest(key, (epoch // 30).to_bytes(8, "big"), algorithm)
    offset = digest[-1] & 15
    number = int.from_bytes(digest[offset:offset + 4], "big") & 0x7fffffff
    return f"{number % 1_000_000:06d}"


def vectors():
    rows = []
    for algorithm in ("sha1", "sha256", "sha512"):
        for length in (16, 19, 20, 32, 64):
            for encoding_present in (False, True):
                for high_bits in (False, True):
                    secret = bytes(i % 26 + 97 + (128 if high_bits else 0) for i in range(length))
                    parameters = dict(secretB32=base64.b32encode(secret).decode().rstrip("="),
                                      algorithm=algorithm, digits=6, step=30)
                    if encoding_present:
                        parameters["encoding"] = "ascii"
                    rows.append(dict(parameters=parameters, epochSeconds=1234567890,
                                     expected=code(secret, algorithm, encoding_present, 1234567890)))
    return rows


if __name__ == "__main__":
    output = Path(__file__).resolve().parents[1] / "app/src/test/resources/totp/independent-vectors.json"
    output.write_text(json.dumps(vectors(), indent=2) + "\n")
    print("Generated 60 synthetic vectors using Python hashlib/hmac; no original-app code or assets.")
