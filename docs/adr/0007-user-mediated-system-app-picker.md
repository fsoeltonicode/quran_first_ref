# ADR-0007: User-Mediated System Picker for Broad App Selection

- **Status:** PROPOSED — product-owner approval required before implementation
- **Date:** 28 December 2026
- **Decision owner:** Product owner + Android lead; Google Play policy reviewer for distribution
- **Related decisions:** DEC-002, DEC-003, DEC-017, DEC-021, DEC-026

## Context

The product owner clarified that Quran First should let each user choose any app that can normally be opened from the device's app drawer/home screen. A fixed catalog limited to WhatsApp and Shopee does not meet that product requirement.

Android 11 and later filter package visibility. A package-manager query for every launcher activity, or an intent signature that reveals a broad set of launcher apps, may expose an installed-app inventory. Google Play classifies app inventory as sensitive and explicitly restricts not only `QUERY_ALL_PACKAGES`, but also alternative methods used to approximate broad visibility. Quran First must not assume that avoiding the permission makes a broad in-app checklist automatically acceptable.

Android publicly documents `Intent.ACTION_PICK_ACTIVITY`. The caller supplies an `Intent.EXTRA_INTENT` describing the activities that the user may pick; Android returns the selected activity's class/component. AOSP Settings source for Android 14, 15 and 16 contains an exported `ActivityPicker` for this action. In the Android 15 AOSP implementation, the system picker performs the package-manager lookup itself, presents candidate activities, then returns an explicit component for the one user choice. This is a potentially narrower flow because Quran First receives the chosen component rather than directly receiving a full app list.

## Options considered

1. **Keep the finite catalog (ADR-0006).** Lowest package-visibility scope and already useful for validating overlay mechanics, but fails the product requirement for free selection.
2. **In-app checklist using `<queries><intent>` with `ACTION_MAIN` + `CATEGORY_LAUNCHER`.** Most familiar selection UI and potentially returns a broad list of launchable activities to Quran First. This may approximate broad package visibility and therefore carries material Play-policy risk. Not recommended as the first implementation.
3. **Request `QUERY_ALL_PACKAGES`.** Provides the broadest inventory. Google Play restricts it to specific use cases such as device search, antivirus, file managers and browsers; no evidence currently demonstrates that Quran First qualifies. Not recommended absent written policy guidance and a valid declaration.
4. **System-mediated `ACTION_PICK_ACTIVITY`.** System shows matching launcher activities; the user selects one; Quran First receives one explicit component/package at a time. Best initial privacy-minimizing experiment, subject to OEM support, metadata and policy testing.

## Proposed direction

Prototype `ACTION_PICK_ACTIVITY` with an input intent containing `ACTION_MAIN` and `CATEGORY_LAUNCHER`. Use the returned explicit component to extract the package identifier selected by the user. Allow the user to repeat the flow to add further apps, and deduplicate selections by package identifier.

Quran First must not call `queryIntentActivities()`, `getInstalledApplications()`, or `getInstalledPackages()` to collect an all-app list as part of this experiment. Do not add `QUERY_ALL_PACKAGES` or a broad `<queries><intent>` declaration. If the system picker cannot be opened, fail safely and retain the current selection; do not silently fall back to broad enumeration.

The selected set remains in local process memory for the feasibility prototype. No selected package IDs or foreground observations may enter logs, exported diagnostics, CI artifacts, network requests or analytics. Focus session code should receive only the package IDs the user explicitly selected.

## Known limitations and unresolved questions

- `ACTION_PICK_ACTIVITY` availability is not guaranteed on every OEM build. AOSP Settings includes it in Android 14, 15 and 16, but Samsung, Xiaomi/Redmi, OPPO, vivo and realme must be tested.
- The picker returns a selected activity/component, not a guaranteed app display label or icon. A package-manager lookup for friendly metadata may still be filtered under package visibility. This must be tested for a single user-selected package without adding broad visibility.
- The system picker lists activities, not necessarily unique apps. One app may expose multiple launcher activities; the app must deduplicate by package.
- The user selects one entry per system-picker interaction; this is less convenient than an in-app multi-select checklist.
- It may still be assessed by Google Play as a method that approximates broad app visibility. System mediation and user choice improve data minimization but do not constitute Play approval.
- This only covers apps with a normal launcher entry, not every installed background package or hidden system component.
- The focus overlay itself remains a best-effort visual barrier and may not reliably appear over every selected target across devices.

## Validation required before accepting this ADR

1. Product owner accepts the one-at-a-time system picker trade-off for a prototype.
2. On Samsung Galaxy A52 / Android 14, verify the action launches, lists the expected launcher activities, returns a component and does not launch the chosen app.
3. Test Android 14, 15 and 16 emulators/AOSP and representative Samsung, Xiaomi/Redmi, OPPO, vivo and realme devices.
4. Verify package identifier extraction, app label/icon lookup, duplicate launcher activity handling, selection cancellation, uninstall and re-selection.
5. Prove that Quran First itself does not enumerate the device's app inventory and that only the selected package IDs reach the Focus Session Controller.
6. Test selected vs unselected app overlay behavior for multiple categories of apps, and record limitations.
7. Obtain a documented Play policy assessment of the user's app-management use case. Do not claim distribution approval until the required Play Console review/declaration is completed.

## Consequences

If approved and the device experiment succeeds, users may add any launchable app offered by the system picker, one at a time, while Quran First receives only the selected package component. If the system picker or friendly metadata is unavailable on supported devices, the UX/product trade-off must return to the product owner; no broad query fallback is implicitly authorized.

## Official references

- [Android Intent.ACTION_PICK_ACTIVITY](https://developer.android.com/reference/android/content/Intent#ACTION_PICK_ACTIVITY)
- [Android package visibility](https://developer.android.com/training/package-visibility)
- [Google Play QUERY_ALL_PACKAGES policy](https://support.google.com/googleplay/android-developer/answer/10158779)
- [Google Play sensitive permissions and APIs](https://support.google.com/googleplay/android-developer/answer/16558241)
- [AOSP Android 14 ActivityPicker manifest](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android14-release/AndroidManifest.xml)
- [AOSP Android 15 ActivityPicker source](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android15-release/src/com/android/settings/ActivityPicker.java)
- [AOSP Android 16 ActivityPicker manifest](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android16-release/AndroidManifest.xml)
