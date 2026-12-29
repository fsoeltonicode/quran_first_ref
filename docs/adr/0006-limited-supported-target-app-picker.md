# ADR-0006: Finite Supported-App Picker for the Android Prototype

- **Status:** SUPERSEDED by [ADR-0007](0007-user-mediated-system-app-picker.md) on 28 December 2026, then [ADR-0008](0008-in-app-launcher-catalog-picker.md) on 29 December 2026. Retained as a historical record of the earlier finite-catalog experiment.
- **Date:** 28 December 2026
- **Decision owner:** Product owner + Android lead
- **Scope:** Let users choose one or more supported installed apps for a prototype focus session without enumerating the device's complete installed-app inventory.
- **Related decisions:** DEC-002, DEC-003, DEC-004, DEC-017, DEC-021

## Context

The initial Android feasibility build used a developer-only fixed test allowlist for WhatsApp and Shopee. The device test on Samsung Galaxy A52 / Android 14 confirmed the overlay scenario for those two targets, but the user could not choose which one to include in a session.

Android 11 and later filter package visibility by default. A finite list of exact package declarations in the manifest's `<queries>` element is a narrower option than `QUERY_ALL_PACKAGES`. Google Play treats installed-app inventory as sensitive information and restricts broad visibility. A scoped query is not, by itself, approval for the separate Usage Access, overlay, or foreground-service use cases.

## Historical decision (superseded by ADR-0007)

The finite-catalog approach below applied only to the earlier WhatsApp/Shopee experiment. It is retained for traceability and must not constrain current target selection.

1. Implement an app picker over a finite catalog of explicitly supported targets.
2. The initial prototype catalog contains only:
   - WhatsApp — `com.whatsapp`
   - Shopee — `com.shopee.id`
3. The catalog must be the single source for supported package IDs and fallback display labels. The Android manifest must declare only those exact package names in `<queries>`.
4. The Android adapter may query those specific package names and obtain their installed display labels. It must not enumerate `getInstalledApplications()`, approximate a full inventory through broad intent queries, or request `QUERY_ALL_PACKAGES`.
5. The application coordinator owns the user's in-session selection. Presentation renders the catalog and forwards selection actions; it does not call Android PackageManager.
6. The focus session starts only when at least one available catalog item is selected. The coordinator passes only the selected package set to the Android gateway; the gateway and non-exported service validate it against the supported catalog.
7. Selected package IDs stay in process memory for this prototype. They are not persisted because ADR-0002 (local persistence) remains proposed. They are not included in exported diagnostics, logs, analytics, or network requests. The user must select them again after the app process is restarted.
8. A currently active session cannot have its target selection mutated. The user must stop the session before starting a new one with a different selection.
9. Adding another supported target requires an exact `<queries>` entry, catalog update, unit tests, and physical-device validation for foreground detection and overlay behavior. A name appearing in the UI must not be interpreted as proof of reliable restriction on every device.
10. This decision does not approve a general picker for every installed app and does not approve Google Play distribution. The full-device inventory option remains open pending a separate product, privacy, and Play-policy assessment.

## Architecture boundaries

- **Presentation:** searchable list of the provided catalog, checkboxes, selected count, loading/empty/error states.
- **Application:** `SelectableTargetApp` presentation model, catalog refresh orchestration, selection validation, and start-session preconditions.
- **Domain:** receives the validated set of package identifiers through the existing focus controller; no Android framework dependency.
- **Android platform adapter:** resolves only the exact supported packages, provides display labels, revalidates availability, and sends the selected set to the service.
- **Service:** validates the received set against the same finite catalog and monitors only that set during the explicitly started session.

No database, DI framework, coroutine library, new permission, backend, telemetry SDK, or network endpoint is introduced by this ADR.

## Consequences and limitations

- The historical experiment allowed WhatsApp, Shopee, either one individually, or both, provided the app was installed.
- Other installed apps were not displayed under that superseded experiment; this is no longer the active product requirement.
- Selection currently lasts only for the active app process; persistence requires a separate accepted storage decision.
- A package becoming unavailable after selection is treated as a setup error; the app must not start a session using stale identifiers.
- This remains a side-loaded feasibility prototype. The `specialUse` foreground service, Usage Access, overlay, OEM behavior, and Play distribution gates remain independent and unresolved.
- The overlay remains a best-effort screen-level barrier, not Android package suspension or an unbypassable lock.

## Validation required

- Historical tests covered non-empty selection and forwarding only the selected package set; current tests must accept any valid component returned by Android and must not use an app allowlist.
- Instrumented UI test confirms the picker renders and supports selection controls.
- Historical physical-device tests selected WhatsApp and Shopee; current validation must cover varied user-selected launcher apps and verify unselected apps do not trigger the overlay.
- Confirm no `QUERY_ALL_PACKAGES` permission, no broad installed-app enumeration, and no selected-package identifiers in diagnostics or CI artifacts.
- Recheck the Play policy and current Android package-visibility guidance before any store-distributed release.

## Official references

- Android package visibility: https://developer.android.com/training/package-visibility
- Declare scoped package visibility: https://developer.android.com/training/package-visibility/declaring
- Google Play `QUERY_ALL_PACKAGES` policy: https://support.google.com/googleplay/android-developer/answer/10158779
- Google Play sensitive permissions and APIs: https://support.google.com/googleplay/android-developer/answer/16558241
