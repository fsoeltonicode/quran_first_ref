# P2.1 Production Reuse / Refactor / Rebuild Matrix

**Status:** Evidence-based recommendation; not a code-promotion approval  
**Snapshot:** 2 January 2027  
**Sources:** `feat/android-focus-prototype` / `baseline/focus-v1.0.0` at `70d03ebb3ef55b4309e943637613d9b0ccaac468`; `feat/tilawa-quran-integration` at `31321b1311769375fa49c2a5fb87202b27c61b3e`.

## 1. Classification meanings

- **REUSE:** retain the concept/contract and consider source reuse only after line-by-line review, tests, and architecture compliance.
- **REFACTOR:** retain the behavior or useful implementation idea, but change its boundary, lifecycle, schema, or failure semantics before production.
- **REBUILD:** implement a clean production version from approved requirements; prototype code is not the production foundation.
- **HOLD:** do not enable or ship until a named decision/evidence gate is closed.
- **REJECT:** do not carry the prototype behavior into the product.

A classification is not permission to copy code or merge a branch.

## 2. Focus prototype matrix

| Component / capability | Classification | Rationale and required action |
|---|---|---|
| Focus state-machine concept | REUSE | Single owner and explicit states are sound. Reconcile states/transitions with normative Document 05 and add transition/property tests. |
| Focus Session Controller | REFACTOR | Retain sole ownership of access grants/timer/overlay transitions; formalize idempotent operations, confirmed vs requested platform state, uncertainty, cancellation and recovery contracts. |
| Selected-app catalog and multi-select concept | REFACTOR | Retain user-mediated selection; replace broad discovery assumptions with the narrowest approved package-visibility mechanism (DEC-002). |
| Foreground observation via UsageStatsManager | REFACTOR / HOLD | Keep behind a platform port. Revalidate API/OEM/background limits and policy before selecting production execution model (DEC-003). |
| `TYPE_APPLICATION_OVERLAY` host | REFACTOR / HOLD | Retain only as a best-effort adapter. Test attach/draw/detach, touch/system navigation, permission loss, process death and truthful unknown states (DEC-001/004). |
| Encrypted Room/SQLCipher checkpoint concept | REFACTOR | Do not copy schema blindly. Decide DB/encryption/key lifecycle, migrations, transaction semantics and recovery under DEC-014/015. |
| Android Keystore key wrapping | REFACTOR | Preserve as a candidate, not a final security design. Threat model key invalidation, reinstall, backup/restore, device lock and recovery. |
| Same-boot/reboot recovery behavior | REBUILD | Define persisted intent/deadline and reconciliation first. A receiver alone is insufficient; test process death, reboot/unlock, clock changes, explicit stop and permission loss. |
| Stop-suppression semantics | REUSE / REFACTOR | Preserve explicit user-stop behavior; specify Task Manager Stop, force-stop, restart and reboot edge cases in a deterministic lifecycle contract. |
| Local minimized diagnostics | REUSE / REFACTOR | Keep local and minimized; redact package names, personal content and stable identifiers. Export must be user-initiated and reviewed. |
| Manual overlay host/debug timer/test UI | REJECT | Prototype/debug affordances are not production UX or security evidence. |
| Focus service/boot receiver wiring | HOLD | No production service type or background execution strategy is approved. Requires DEC-003/005 and platform/policy review. |
| Claims of unbypassable blocking | REJECT | Contradicts Android user control and prototype capability. Product wording must say best-effort screen-level barrier. |

## 3. Tilawa and Quran integration matrix

| Component / capability | Classification | Rationale and required action |
|---|---|---|
| Native Kotlin modular-monolith direction | REUSE | Aligns with normative architecture; keep package/module boundaries explicit and avoid premature microservices. |
| Tilawa SDK 3.1.0 selection | REUSE | Product owner selected it as canonical recitation engine under ADR-0013/DEC-010. Experimental status and rights/release gates remain. |
| App-owned Tilawa adapter boundary | REFACTOR | Make adapter the only vendor-SDK import boundary; expose stable typed contracts and capability registry. |
| SDK capability coverage | REUSE / REFACTOR | Preserve the capability matrix. Implement all relevant/permitted public capabilities through app-owned contracts; unknown/future events must remain inspectable and non-fatal. |
| Quran corpus repository and structural validation | REUSE / REFACTOR | Retain explicit keys/count/sequence validation. Add full source provenance, checksums, versioning, update/rights and corruption tests. |
| MSI Arabic and Kemenag translation snapshots | HOLD | Technical presence is not rights clearance. DEC-006 and attribution/caching/redistribution terms must be resolved before release. |
| Quran Reader UI and navigation | REFACTOR | Rework against P2.2 user journey, accessibility, content attribution and approved page/ayah navigation. |
| `QuranWordAligner` normalization/edit-distance approach | REFACTOR | Retain as a candidate fail-closed mapper. Build a versioned exhaustive mapping and challenge corpus for repeated words, orthographic variants, basmala and ayah boundaries; no arbitrary highlight on ambiguity. |
| Microphone capture adapter | REFACTOR | Preserve explicit user-start and visible recording state. Specify permission, interruption, buffer lifetime, device routing and cleanup tests. |
| Activity/silence detector | REUSE / REFACTOR | Retain tested deterministic signal-processing concepts; tune only with evidence and keep thresholds configurable/tested. |
| Tilawa event adapter semantics | REFACTOR | Formalize event ordering, raw JSON retention, unknown event mapping, terminal events, dedupe, exceptions, cancellation and session lifecycle. |
| Audio stream contract | REFACTOR | Explicit mono 16 kHz Float32 format, ordered suspendable pushes, bounded buffering, backpressure and explicit end reason. |
| Live provisional feedback | REUSE / REFACTOR | Keep visibly provisional and reversible. Never present provisional events as terminal qualification. |
| Terminal qualification policy | REBUILD / HOLD | Implement only after DEC-011/012 approval and qualified Quran review; SDK result alone cannot qualify. |
| Tajwid/pronunciation product grading | HOLD | Keep disabled until DEC-013 per-class evidence and qualified approval. |
| Empty-event/no-error success inference | REJECT | Missing evidence is not a positive assessment. Maintain fail-closed uncertainty. |
| App orchestration between Tilawa and Focus | REBUILD | Build around normative ownership: verifier returns assessment; approved policy decides qualification; only Focus controller changes access; progress updates through approved policy. |
| Focus integration inside Tilawa prototype | REFACTOR | Keep modules independently testable. No SDK callback or reader component may directly show/hide overlay or start timer. |
| Room persistence and encrypted key handling | REFACTOR | Verify active composition wiring. Decide local storage, encryption, migrations, retention, deletion and export before production (DEC-014/015). |
| Progress/history model | REBUILD | Keep activity history separate from verified progress; tilawah and memorization separate; define journey cursor independently from last-qualified passage. |
| Diagnostics/export | REFACTOR / HOLD | No remote reporting. Keep minimized local diagnostics; user export only after privacy and data-minimization review. |
| SDK model/verifier/reference/runtime assets | REFACTOR / HOLD FOR RELEASE | Pin full identity and checksums; verify integrity, compatibility and on-device inference. The designated release owner handles distribution-rights clearance; it is not an engineering engine-selection task and must not be described as already legally verified (DEC-010). |
| Cloud AI inference, audio/user-data upload, telemetry, remote crash reporting and advertising | REJECT | AI inference must remain on-device; user-linked inference data must not be uploaded. Non-AI network use is not categorically prohibited, but each path requires explicit purpose, data-flow review and approval under DEC-017. |

## 4. Cross-cutting production boundaries

1. **Presentation** renders state and forwards actions; it does not own qualification, persistence, permissions or Android platform calls.
2. **Application orchestration** coordinates Quran activity, assessment policy, Focus request and progress update.
3. **Domain** owns app-level rules and typed contracts, not Android, SDK or database types.
4. **Tilawa adapter** is the only vendor SDK boundary.
5. **Focus Session Controller** is the only owner of access grant, timer and overlay state transitions.
6. **Local repositories** implement app-owned persistence contracts.
7. **Progress** accepts only approved qualified activity; history may record attempts without marking them verified.
8. **AI inference stays on-device.** Do not upload audio or user-linked inference data; keep the DEC-017 prohibitions on analytics, remote crash reporting, advertising and telemetry. Approved non-AI network functions may be added through explicit, reviewed data-source boundaries.

## 5. Promotion checklist for any selected source component

Before copying/adapting source code into a production implementation branch:

- [ ] Exact source file, commit SHA and license/provenance are recorded.
- [ ] Component maps to a product requirement and architecture owner.
- [ ] Vendor/platform types are kept behind app-owned interfaces.
- [ ] Failure, cancellation, uncertainty and lifecycle semantics are explicit.
- [ ] Unit/contract tests cover normal, boundary and failure paths.
- [ ] Privacy/data-flow impact is reviewed; no audio or user-linked inference data egress is introduced. Any non-AI network path has an explicit approved purpose.
- [ ] Asset/dependency versions and checksums are pinned where relevant.
- [ ] Required Decision Register items are DECIDED or explicitly gated.
- [ ] Owner approves the selected implementation scope.
- [ ] Focused PR describes differences from the prototype and regression evidence.

**Bottom line:** reuse proven concepts and narrow contracts; refactor adapters and lifecycle behavior; rebuild production orchestration, qualification and progress policy; hold anything gated by rights, legal, policy, device or qualified-review evidence.
