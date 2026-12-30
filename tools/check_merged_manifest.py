#!/usr/bin/env python3
"""Fail if any Gradle-merged Android manifest retains INTERNET."""

from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
MERGED_MARKERS = {"merged_manifest", "merged_manifests"}


def main() -> int:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("app/build/intermediates")
    manifests = [
        path for path in root.rglob("AndroidManifest.xml")
        if any(part in MERGED_MARKERS for part in path.parts)
    ]
    if not manifests:
        print(f"No merged Android manifests found beneath {root}")
        return 1

    violations: list[str] = []
    for manifest in manifests:
        try:
            document = ET.parse(manifest).getroot()
        except ET.ParseError as error:
            violations.append(f"{manifest}: invalid XML ({error})")
            continue
        for permission in document.findall("uses-permission"):
            if permission.attrib.get(ANDROID_NS + "name") == "android.permission.INTERNET":
                violations.append(str(manifest))

    if violations:
        print("MERGED MANIFEST PRIVACY CHECK: FAILED")
        for violation in violations:
            print(f"- INTERNET permission present: {violation}")
        return 1

    print(f"MERGED MANIFEST PRIVACY CHECK: PASS ({len(manifests)} manifest(s), no INTERNET)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
