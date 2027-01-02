# Quran First — Decision Register

**Baseline date:** 2 January 2027  
**Status:** Working register for product-owner decision; recommendations are not approval until owner and evidence are recorded. AI inference is on-device; approved non-AI network functions may be used subject to the DEC-017 privacy boundary.  
**Rule:** An unresolved item remains OPEN. Do not implement a preferred option as if it were approved.

## Decision states

- **OPEN:** no binding decision has been approved.
- **RECOMMENDED:** a preferred path is proposed but still needs owner approval or evidence.
- **BLOCKED:** implementation or release must not proceed until the stated evidence is available.
- **DECIDED:** approved by the named owner and recorded with rationale/date.
- **DEFERRED:** intentionally excluded from the current release, with no dependency hidden.

## Register

| ID | Decision | Current recommendation | Owner(s) | Evidence / closure condition | Gate | Status |
|---|---|---|---|---|---|---|
| DEC-001 | Android focus-control feasibility | Keep Blocking Overlay as an experiment, not a promise. Proceed only if real-device and Play-policy evidence passes. | Product + Android | Physical-device results across agreed OEM/API matrix; user-flow and policy review. | Before full focus implementation | BLOCKED |
| DEC-002 | Installed-app selection | Use the narrowest supported package visibility or user-mediated selection. Do not assume QUERY_ALL_PACKAGES approval. | Android + Product + Play policy reviewer | App-picker prototype and written policy assessment; inventory minimization evidence. | Before app-picker implementation | OPEN |
| DEC-003 | Foreground observation / background execution | Prefer lifecycle- and user-visible, policy-compliant observation. Evaluate an FGS only if justified; specialUse is a hypothesis requiring declaration/review, not an entitlement. | Android + Play policy reviewer | Android 15/16 behavior tests; FGS type analysis; Play declaration outcome; no hidden continuous work. | Before persistent monitor | BLOCKED |
| DEC-004 | Overlay behavior and access-state evidence | Treat overlay statuses as app-level observations; never claim OS attestation or guarantee all target interactions. | Android + Product | Attach/remove/visible/unknown state tests and touch/system-navigation results. | Before focus MVP | OPEN |
| DEC-005 | Timer semantics and duration options | User selects one of five temporary-access durations: 5, 15, 30, 45 or 60 minutes; the default is 15 minutes. No custom-duration option. The selected duration is temporary access after a qualifying Quran task. Whether one setting applies to both Tilawah/Hafalan or can differ by activity, monotonic deadline, reboot/clock-change recovery and extension rules remain unresolved. | Product + Android | Owner-approved duration values and 15-minute default recorded 2 Jan 2027; deterministic state-machine tests; reboot and clock-change test evidence. | Before timer implementation | PARTLY DECIDED — 2 Jan 2027 (duration options + 15-minute default) |
| DEC-006 | Authoritative Quran text source | Prefer LPMQ Qur'an Kemenag API for MSI Usmani/Hafs, subject to written terms. No scraping undocumented endpoints. | Product + Quran content owner + Legal | Written confirmation of commercial use, API terms, fee, caching/offline, redistribution, attribution, update and access. | Before content integration | BLOCKED |
| DEC-007 | Page-to-ayah map | Enable page selection only when a verified, authorized MSI Usmani page map is obtained. | Quran content owner + Legal | Source, exact layout profile, rights, completeness tests, checksum, expert confirmation. | Before page selection | BLOCKED |
| DEC-008 | Sequential journey chunk/cursor | Separate last-qualified passage and sequential coverage/cursor per activity type; no fixed chunk size; cursor is first uncovered canonical ayah; fully qualified manual passages add coverage and may fill gaps; repeated ayat are deduplicated; completion requires qualifying coverage of every ayah in the selected edition for that activity type. | Product + Quran content owner | Product-owner approval recorded 2 Jan 2027. Before production progress build, DEC-011/012 qualification gates and canonical content integrity gates must pass. | Before sequential progress build | DECIDED — 2 Jan 2027 (product rules) |
| DEC-009 | Progress metrics and calendar | MVP includes: attempts by outcome in history; distinct QUALIFIED sessions; unique canonical ayah coverage per activity type, deduplicated across repeats; measured activity-duration totals; consecutive-day streaks; percentage progress against the selected Quran edition's canonical ayah total; and an SDK-native assessment summary/score only where the pinned Tilawa SDK explicitly exposes a documented, stable, user-meaningful value. The app MUST NOT invent a composite score, combine Tilawah and Hafalan into a new numeric grade, or expose raw confidence/diagnostic values as a user score. If the SDK does not provide a supported overall score, show the approved qualification outcome and SDK-supported mistake/checker summary instead; do not fabricate a numeric score. Duration must distinguish recorded activity time from processing/wait time and attempted from qualified activity. Streaks use captured local completion dates. Percentages must disclose their denominator and remain separate by activity type. Capture UTC completion instant and IANA timezone ID/offset; local completion date and Monday–Sunday ISO weeks; timezone changes do not move historical events; missing/corrupt history is unavailable, not zero. | Product | Product-owner approved inclusion of all listed metric families on 2 Jan 2027. SDK value availability/semantics must be confirmed against the pinned SDK and capability matrix; no app-generated composite score. Metric edge-case specifications and calendar boundary tests required before reports build. | Before reports build | DECIDED — 2 Jan 2027 (metric scope; calculation details pending) |
| DEC-010 | Canonical recitation engine | Adopt Tilawa Android SDK 3.1.0 as the fixed canonical recitation tracking/assessment engine behind a simple app-owned adapter. AI inference must run on-device; no cloud AI fallback. | Product + Android + ML; distribution clearance: designated release owner | Relevant SDK capability mapping; exact SDK/model/verifier/reference/runtime revisions and checksums; on-device inference and no-audio/user-data-egress evidence; physical-device performance and compatibility. Distribution-rights clearance is delegated to the designated release owner and remains a release sign-off, not an engineering engine-selection task. | Before public packaging/release | DECIDED — engine selection; technical/release evidence remains OPEN |
| DEC-011 | Qualification policy | Define separate Tilawa-backed tilawah and memorization policies with qualified Quran reviewers; SDK evidence is not itself qualification and uncertainty is not a pass. | Product + Qualified Quran reviewers | Approved rubric for completion, partial reading, accepted variants, waqf/resumption, retries, event-state handling and feedback categories. | Before automatic qualification | BLOCKED |
| DEC-012 | Tilawa quality threshold and challenge set | Pre-register false-qualified risk target, challenge-set size and statistical method for pinned Tilawa SDK/model/reference and app qualification policy. | ML + Product + Quran reviewers | Speaker/session-disjoint partitions; locked held-out challenge set; confidence intervals; subgroup and calibration reports; class-wise results; signed approval. | Before AI can affect access/progress | BLOCKED |
| DEC-013 | Tilawa pronunciation/tajwid enablement | Represent all SDK-supported pronunciation classes, but keep product use disabled/experimental until each class is separately validated and approved. | Quran reviewers + ML + Product | Per-class ground truth, calibration, false-flag/miss rates, accepted variants, subgroup/device evidence and approved user-facing wording. | Before each class is enabled | DEFERRED |
| DEC-014 | Local data store and encryption | Use app-private local storage; choose DB, encryption, Android Keystore lifecycle and recovery based on threat model. | Android + Security | ADR, threat model, key-loss tests, migration/corruption tests, storage review. | Before user data implementation | OPEN |
| DEC-015 | Backup, retention, deletion and export | Keep sensitive app data out of automatic backup/transfer until explicit design; implement transparent deletion/reset. | Product + Privacy + Android | Approved retention schedule, backup rules on supported APIs/OEMs, deletion and restore tests. | Before production | OPEN |
| DEC-016 | Controller, lawful basis and Indonesian privacy | Identify controller, lawful basis per purpose, privacy contact, rights process, DPIA need, breach response, and PP 33/2026 transition. | Legal/Privacy + Product | Indonesian legal review against official texts effective at release; signed DPIA decision; public notice. | Before beta/public release | BLOCKED |
| DEC-017 | Telemetry / third-party SDK policy | Baseline remains no remote analytics/crash reporting/ads; every SDK and model component must be network-audited. | Privacy + Security + Product | Release SBOM, data-flow review, network capture, manifest review, no prohibited egress. | Every build/release | DECIDED — baseline prohibition |
| DEC-018 | Minimum OS / device hardware | Set minSdk and hardware floor separately from targetSdk. Target API must be rechecked at submission. | Android + Product | Device matrix and model performance measurements on lowest supported device. | Before implementation freeze | OPEN |
| DEC-019 | iOS timing | Keep iOS as a later, separate feasibility assessment; do not assume Android permissions or enforcement transfer. | Product | Android decision and separate Family Controls entitlement/UX assessment. | Later platform | DEFERRED |
| DEC-020 | MVP monetization / price | Commercial distribution intent is assumed in model rights review but the exact price/subscription model is not decided here. | Product + Business | Product-owner decision; commercial use cannot be inferred as free. | Before public store listing | OPEN |
| DEC-021 | Architecture conformance for all AI agents and contributors | Make Document 05 the normative architecture source; require root AGENTS.md, inward dependency direction, local-only user data, and an approved ADR before any deviation or unresolved framework choice is implemented. | Product owner + Android lead | Root AGENTS.md and Document 05 updated; every implementation PR includes architecture compliance checklist. | Every implementation change | DECIDED — 27 Dec 2026 |
| DEC-022 | Focus-first product positioning and mandatory onboarding | Focus is the primary product experience and the core purpose is to interrupt doomscrolling. The user configures selected distracting apps and chooses from curated duration templates during mandatory first-run setup. Tilawah or Hafalan is the qualifying action required before temporary access to selected apps. Quran activity remains a distinct task, not the product's primary positioning. Mandatory onboarding means the setup journey cannot be silently skipped; system permissions remain user-controlled, and unsupported/denied capabilities must be disclosed without claiming Focus is active. | Product + Android + Privacy/Play policy | Owner-approved product loop and onboarding; Focus feasibility, permission, OEM/device and distribution evidence remain under DEC-001–005/018. | Before P2.3 UX/architecture freeze and Focus implementation | DECIDED — 2 Jan 2027 (product direction only) |
| DEC-023 | UI toolkit, navigation and dependency composition | Jetpack Compose + Material 3; Navigation Compose if P2.2 back-stack/process/state-restoration tests pass (otherwise narrow app-owned navigator); manual constructor injection in one AppCompositionRoot; one Gradle app module. | Product + Android | Owner direction approved 2 Jan 2027. Before implementation: Arabic/RTL, TalkBack, font scaling, touch-target/accessibility, navigation restoration, DEC-018 device-floor, exact-version/license and build-impact evidence. | Before production UI foundation | DECIDED — direction only; implementation evidence pending |

## Recorded P2.3 architecture approval — 2 January 2027

The product owner approved the P2.3 recommendations in ADR-0014 and ADR-0015, with every condition and evidence gate retained:

- **ADR-0014:** Compose + Material 3 selected as UI direction; Navigation Compose conditional on journey/back-stack/process/state-restoration tests, otherwise use a narrow app-owned navigator; manual constructor injection in one explicit `AppCompositionRoot`; retain one Gradle app module. No dependency versions or libraries may be added until accessibility, device-floor, license and build-impact evidence is reviewed.
- **ADR-0015:** Room preferred for relational local records and DataStore for small non-sensitive preferences. This is a direction only. Encryption/key lifecycle, threat model, backup/transfer, retention, deletion/export and security/privacy review remain required before implementation.
- DEC-023 is DECIDED for architecture direction only. DEC-014 and DEC-015 remain OPEN. DEC-016 remains BLOCKED. DEC-001–007, DEC-011/012 and DEC-018 retain their existing states. No technical, rights, qualification, privacy, legal, distribution or device evidence gate is closed by this approval.
- No production implementation, dependency addition, schema, manifest permission, workflow or runtime change is authorized by this approval.

## Recorded product-owner direction

**27 December 2026 — DEC-017 (local-data boundary):** The product owner confirms the product direction that user-generated and user-linked data must remain on the user's device. This includes recitation audio and temporary buffers, transcripts, phoneme/embedding representations, verification outcomes, Quran activity/progress history, selected-app identifiers, focus state, and usage observations. The baseline excludes cloud inference, remote analytics, crash reporting, advertising SDKs, and remote diagnostics. Any future proposal to transmit user data requires a new explicit product decision, threat-model review, and privacy/security assessment; it is not implicitly permitted by asset downloads or content updates.

This records product direction only. It is **not** a legal opinion, a regulatory sign-off, or evidence that a future build has been network-audited. DEC-016 remains BLOCKED until the release-stage obligations and applicable Indonesian legal requirements are reviewed by the responsible owner.

### Recorded architecture instruction

**27 December 2026 — DEC-021:** The product owner directs that every AI agent and contributor must follow the architecture defined in `docs/05-technical-architecture.md`. Root `AGENTS.md` is mandatory task guidance. Architectural deviations and unresolved framework/library selections require a documented ADR and owner approval before implementation.



**2 January 2027 — Product-owner decisions: DEC-008, DEC-009, DEC-005 duration choices, Hafalan text visibility, and Focus-first product direction.** The product owner approved the sequential journey coverage/cursor rules recorded under DEC-008; expanded DEC-009 to include duration totals, streaks and percentages in addition to attempts, qualified sessions and verified ayah coverage, with any displayed assessment score restricted to documented SDK-native values and no app-generated composite score; approved the Hafalan text interaction in Document 08 (show selected text during preparation; hide while recording; reveal after stop/submit; no show-text toggle during recording); and approved Focus as the primary product with mandatory first-run Focus setup and Tilawah/Hafalan as the qualifying actions required before temporary access to selected apps (DEC-022). These are binding product decisions for scope and specification. They do not approve automatic qualification, validate SDK performance, grant Focus access, or close Quran content, privacy, legal, device, distribution or technical evidence gates. DEC-005 now has owner-approved choices of 5, 15, 30, 45 and 60 minutes, with a 15-minute default. Per-activity overrides and timer/recovery semantics remain OPEN. DEC-009 does not authorize an app-generated score: the pinned SDK's documented supported outputs must be confirmed before deciding whether a numeric score can be shown. DEC-011 and DEC-012 remain BLOCKED; no production AI output may advance verified coverage or grant access until their gates pass.

## Approval record template

For each decision moved to DECIDED, record:

- Decision ID and final choice.
- Decision owner and approvers (including Quran reviewer / privacy / policy role where applicable).
- Date and version.
- Evidence links, test build, device/model matrix, or written permission.
- Rationale and rejected alternatives.
- Product, privacy, security, licensing and operational consequences.
- Conditions that would trigger reopening.

## Decision rule

Do not resolve a decision by convenience, model defaults, API availability, or an undocumented assumption. A decision that affects app blocking, Quran content integrity, automated qualification, personal data, or distribution requires evidence and the relevant human owner.

## Research references

- Android architecture recommendations: https://developer.android.com/topic/architecture/recommendations
- Android UsageStatsManager: https://developer.android.com/reference/android/app/usage/UsageStatsManager
- Android special permission request flow: https://developer.android.com/training/permissions/requesting-special
- Android 15 behavior changes: https://developer.android.com/about/versions/15/behavior-changes-15
- Android 16 behavior changes: https://developer.android.com/about/versions/16/behavior-changes-16
- Android foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types
- Google Play foreground service requirements: https://support.google.com/googleplay/android-developer/answer/13392821?hl=en
- Google Play QUERY_ALL_PACKAGES policy: https://support.google.com/googleplay/android-developer/answer/10158779
- LPMQ Qur'an Kemenag API portal: https://quran-api.lpmqkemenag.id/
- Indonesia UU PDP: https://peraturan.bpk.go.id/Details/229798/uu-no-27-tahun-2022
- Speaker/session-disjoint ASR evaluation: https://arxiv.org/abs/2208.12888
- On-device Quran recitation research: https://aclanthology.org/2026.arabicnlp-main.30.pdf
- Quranic pronunciation benchmark: https://www.isca-archive.org/interspeech_2025/elkheir25b_interspeech.pdf


**1 January 2027 — Product-owner decision: Tilawa is the canonical recitation engine (DEC-010).** Adopt `dev.tilawa:tilawa-android:3.1.0` as the fixed Android recitation-tracking and on-device assessment engine. Use a simple app-owned adapter and implement the relevant supported SDK capabilities without adding unnecessary plugin/runtime complexity. This supersedes the former undecided generic tiny/small primary engine comparison. See ADR-0013 and `docs/TILAWA-SDK-CAPABILITY-MATRIX.md`.

**2 January 2027 — Product-owner clarification: on-device AI and network scope.** AI inference must execute on-device; do not use paid cloud AI APIs or fall back to remote inference. The application is not required to be entirely offline: non-AI network functions may be used when their purpose and data flow are explicit and reviewed. Raw recitation audio and user-linked inference data remain on-device. The DEC-017 prohibitions on remote analytics, telemetry, remote crash reporting and advertising remain unchanged.

**2 January 2027 — Product-owner direction: distribution-rights ownership.** For engineering planning, distribution-rights investigation is delegated to the designated release owner and is not a task or selection blocker for the engineering team. This records responsibility allocation only; it does not assert that licenses or redistribution rights have been legally verified. The designated release owner remains responsible for completing the applicable clearance before public/commercial distribution.

DEC-011 and DEC-012 remain BLOCKED: engine adoption does not approve qualification policy or quality thresholds. DEC-013 remains DEFERRED: pronunciation/tajwid classes are represented but not product-enabled without per-class qualified review and evidence. No SDK result may directly grant Focus access or write verified progress.
