# ADR-0015: Local Persistence, Encryption and Key Lifecycle

- **Status:** ACCEPTED — storage architecture direction only (2 January 2027); implementation remains gated by DEC-014/015
- **Date:** 2 January 2027
- **Decision owner:** Product owner; Android + Security + Privacy are required reviewers
- **Scope:** Local persistence boundaries for Focus checkpoints, Quran activity/history, progress, preferences and content/asset manifests
- **Related:** DEC-014, DEC-015, DEC-016, DEC-017; GAP-005, GAP-016; Document 05 §§5.9, 9, 12B

## Context

Quran First's approved baseline is local-first and excludes user-data sync, cloud inference, remote diagnostics, telemetry, analytics, remote crash reporting and advertising. User-linked audio, transcripts, phoneme/embedding data, assessment details, progress/history, selected-app identifiers and usage observations must remain on-device.

The architecture needs atomic Focus checkpoint updates and deadline/idempotency records, appendable activity history, independently updated progress/cursors, user preferences and versioned content/asset manifests. The product owner prefers the simplest reliable local-first direction: Room for relational records and DataStore for small non-sensitive preferences, with no cloud sync and no raw audio storage by default. This does not claim Room is encrypted. Encryption/Keystore strategy, threat model, backup, retention, deletion and export details remain open under DEC-014/015. GAP-005 also records that prototype persistence classes do not prove durable checkpoint storage is wired into the active composition.

## Options considered

| Option | Advantages | Costs / risks |
|---|---|---|
| Room + DataStore | Room supports relational transactions, migrations and queryable activity/progress; DataStore suits small preferences; native Android/Kotlin ecosystem | Two persistence mechanisms; Room does not itself encrypt the database; schema and backup policy still require design |
| SQLite through app-owned DAO | Fewer abstraction layers and precise transaction control | More hand-written mapping, migration and query code; higher correctness burden |
| SQLDelight | Typed SQL and Kotlin-facing APIs; multiplatform potential | Additional build/plugin/runtime and generated-code complexity not currently justified by Android-only scope |

## Approved architecture direction

1. Prefer **Room for relational local records** (Focus operation journal/checkpoint, activity attempts, qualified activity, coverage/cursor, content and asset manifests) and **DataStore for small non-sensitive preferences**. This is a recommendation only; no dependency or schema is approved yet.
2. Keep all access behind app-owned repository interfaces. Domain and presentation never import Room, DataStore, SQLite or Android Keystore types.
3. Do not select SQLCipher or another database-encryption dependency by default. First produce a threat model identifying data categories, local attacker assumptions, backup/transfer exposure, rooted-device limits, key loss/invalidation and recovery consequences. Encryption-at-rest requirements and key strategy require security/privacy review.
4. Exclude sensitive user data from Android backup/device transfer by default until DEC-015 defines explicit behavior. Any future backup must be user-visible, purpose-limited and separately reviewed.
5. Provide explicit deletion/reset behavior. Deletion must cover database rows, transient files/cache, model/user-derived artifacts and keys where applicable; define what can and cannot be recovered.
6. Use transactional repository operations for Focus state + operation journal + deadline and for qualified activity + progress updates. Do not let a partial write create an access grant or falsely advance progress.
7. Do not persist raw audio by default. Keep transient audio buffers in memory and clear them on stop, cancellation, interruption, failure and completion.

## Approval record — 2 January 2027

The product owner approves the following direction, subject to all security, privacy and data-lifecycle conditions below:

1. Prefer Room for relational local records and DataStore for small non-sensitive preferences.
2. Keep persistence behind app-owned repository interfaces; domain and presentation remain independent of storage and Keystore APIs.
3. Do not select or add SQLCipher or another encryption dependency yet. Encryption and key lifecycle require a threat model and security/privacy review.
4. Exclude sensitive data from automatic backup/device transfer by default until DEC-015 defines approved behavior.
5. Define explicit retention, deletion/reset and export behavior before production data implementation.
6. Do not persist raw audio by default; transient buffers must be cleared on all terminal paths.

This is an approved storage direction, not approval of a schema, dependency version, encryption design, key-management implementation or production persistence. DEC-014 remains OPEN; DEC-015 direction is approved but its lifecycle rules and evidence remain OPEN.

## Consequences

- The initial local data model can be tested behind repository fakes before a database is selected.
- Room/DataStore are a pragmatic Android-specific candidate but require explicit approval and pinned versions.
- Encryption, key wrapping, backup exclusion, deletion and retention are independent security/privacy decisions; this ADR does not claim a complete threat model or legal review.
- No remote database, account service, cloud backup, analytics or telemetry is introduced.

## Required evidence before implementation

- Product-owner direction approval is recorded above; DEC-014/015 closure and security/privacy evidence remain mandatory.
- Security reviewer completes a threat model and recommends encryption/key lifecycle.
- Privacy/legal reviewer approves data inventory, retention, deletion and backup/transfer behavior under DEC-015/016.
- Migration, corruption, partial transaction, key invalidation, reinstall, restore and process-death tests are specified.
- Exact library versions, licenses, minSdk compatibility, transitive dependencies and SBOM impact are reviewed.
- Active Focus composition proves durable checkpoint persistence before the relevant Focus slice can pass GAP-005.

## Rejected shortcuts

- Do not infer that an existing Room/SQLCipher class or prototype checkpoint is production-ready.
- Do not store raw recordings or voice-derived diagnostics for convenience.
- Do not add cloud sync, remote backup or remote diagnostics.
- Do not promise that encryption prevents extraction on a compromised/rooted device.

## Revisit triggers

Reopen if the threat model requires a different storage/encryption strategy, if backup/restore requirements change, or if supported device/API constraints make the recommended libraries unsuitable.
