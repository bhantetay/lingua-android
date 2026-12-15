"""Confirm AAPT retained both compressed pronunciation assets at their runtime paths."""
from pathlib import Path
import sys
import zipfile


def check(path):
    root = Path(__file__).resolve().parents[1] / "app/src/main/assets"
    with zipfile.ZipFile(path) as apk:
        for lang in ("th", "en"):
            name = f"readings/{lang}.gzip"
            if apk.read("assets/" + name) != (root / name).read_bytes():
                raise ValueError(f"Modified reading data for {lang}")
        if not apk.read("com/anyascii/00e"):
            raise ValueError("Missing Thai fallback table")
    print("APK includes both offline pronunciation datasets and the fallback table")


if __name__ == "__main__":
    check(sys.argv[1])
