# Tilawa v6 pinned local assets

The runtime adapter expects these files under this directory:

- `models/tilawa-v6-lite-int8/2/model.onnx` — 25,730,001 bytes, SHA-256 `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0`
- `models/tilawa-v6-verifier-int8/2/verifier.onnx` — 13,692,713 bytes, SHA-256 `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a`
- `reference/ref-v6-45.json` — 2,274,422 bytes, SHA-256 `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08`

The files are intentionally not included yet. DEC-029 distribution/legal clearance remains unresolved. Do not replace these pins, download assets at runtime, or fall back to the vendor HTTPS asset base. The adapter fails closed until the exact files and required license/notice material are supplied.
