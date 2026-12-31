# Tilawa v6 pinned local assets

The runtime adapter expects these files under this directory:

- `models/tilawa-v6-lite-int8/2/model.onnx` — 25,730,001 bytes, SHA-256 `fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0`
- `models/tilawa-v6-verifier-int8/2/verifier.onnx` — 13,692,713 bytes, SHA-256 `292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a`
- `reference/ref-v6-45.json` — 2,274,422 bytes, SHA-256 `09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08`

The binary files are not committed to Git. To fetch and verify them for a local DEBUG build only:

```bash
gradle --no-daemon clean assembleDebug -PtilawaExperimentalAssets=true
```

The Gradle task downloads from the official Tilawa v6 asset origin and checks exact byte length and SHA-256 before packaging generated DEBUG assets. RELEASE variants never receive these assets. The installed app uses the packaged files through a local `file://` asset base; it does not download model files at runtime.

See [the local feasibility test plan](../../../../../../docs/TILAWA-V6-LOCAL-TEST.md) for the device test and verdict criteria.

Distribution/notice review remains a separate gate. Do not replace these pins with other models or silently update them.
