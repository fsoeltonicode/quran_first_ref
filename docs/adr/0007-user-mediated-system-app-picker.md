# ADR-0007: User-Mediated System Picker for Broad App Selection

- **Status:** ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE ONLY — product-owner approval recorded 28 December 2026
- **Date:** 28 December 2026
- **Decision owner:** Product owner + Android lead; Google Play policy reviewer for distribution
- **Related decisions:** DEC-002, DEC-003, DEC-017, DEC-021, DEC-026

## Context

The product owner clarified that Quran First should let each user choose any app that can normally be opened from the device's app drawer/home screen. A fixed catalog limited to WhatsApp and Shopee does not meet that product requirement.

Android 11 and later filter package visibility. A package-manager query for every launcher activity, or an intent signature that reveals a broad set of launcher apps, may expose an installed-app inventory. Google Play classifies app inventory as sensitive and restricts not only `QUERY_ALL_PACKAGES`, but also alternative methods used to approximate broad visibility. Quran First must not assume that avoiding the permission makes a broad in-app checklist automatically acceptable.

Android publicly documents `Intent.ACTION_PICK_ACTIVITY`. The caller supplies an `Intent.EXTRA_INTENT` describing the activities the user may pick; Android returns the chosen activity/component. AOSP Settings source for Android 14, 15 and 16 contains an `ActivityPicker` for this action. In Android 15 AOSP, the system picker performs the package lookup, presents candidate activities and returns an explicit component for the user's choice. This is a potentially narrower flow because Quran First receives the chosen component rather than directly receiving a complete app list.

## Options considered

1. **Keep the finite catalog (ADR-0006).** Lowest package-visibility scope and useful for overlay mechanics, but fails the product requirement for free selection.
2. **In-app checklist using `<queries><intent>` with `ACTION_MAIN` + `CATEGORY_LAUNCHER`.** Smooth checklist, but can expose a broad set of launchable apps to Quran First and may approximate broad package visibility. Material Play-policy risk; not selected.
3. **Request `QUERY_ALL_PACKAGES`.** Provides the broadest inventory. Google Play restricts it to specific use cases; no evidence currently demonstrates that Quran First qualifies. Not selected.
4. **System-mediated `ACTION_PICK_ACTIVITY`.** Android system displays matching launcher activities; user selects one; Quran First receives one explicit component/package at a time. Selected for the device-feasibility prototype.

## Accepted prototype decision

The product owner approved this approach on 28 December 2026 for a **device-feasibility prototype only**.

1. Launch `Intent.ACTION_PICK_ACTIVITY` with an `Intent.EXTRA_INTENT` containing `ACTION_MAIN` and `CATEGORY_LAUNCHER`.
2. Read the explicit component returned by Android. Do not start the selected activity.
3. Exclude Quran First itself and deduplicate selections by package identifier, because one app may expose multiple launcher activities.
4. Let the user repeat the system-picker flow to add more apps one at a time. Display the list of explicitly selected apps in Quran First and allow removal before a focus session starts.
5. Treat the exact `ComponentName` returned by Android as target identity. Metadata enrichment is best-effort and must never gate the user's selection. First call `LauncherApps.resolveActivity()` with an explicit `ACTION_MAIN` + `CATEGORY_LAUNCHER` intent and that selected component; if needed, call `getActivityList(selectedPackage, selectedUser)` and accept only an exact `componentName` match. Never fall back to the first activity in a package. Prefer the selected activity label/icon, then package-level metadata. If the label is hidden, invalid or unavailable, display `Nama aplikasi tidak tersedia` initially and let the user assign a local display name; retain the selected package identifier as secondary identity text. If the real icon cannot be loaded or encoded, derive a neutral initials icon from the readable label or user-entered display name, never a fabricated brand logo. User-entered labels exist only in process memory, are not target identity, and must not enter diagnostics, exports, CI artifacts or network requests. Keep the selected target active; probe/session eligibility depends on the user-selected identity and required permissions, not successful label/icon rendering. Never call `getActivityList(null, ...)`, because null requests launcher activities across installed packages.
6. Keep selected package identifiers and labels in process memory. The service receives only the selected set and monitors only those selected packages during the user-started session.
7. Do not enumerate installed applications. Quran First must not call `queryIntentActivities()`, `getInstalledApplications()`, or `getInstalledPackages()` to collect an app inventory.
8. Do not add `QUERY_ALL_PACKAGES` or broad `<queries>` declarations. If Android's system picker cannot be opened, explain the limitation and retain existing selections; never fall back to broad enumeration.
9. No selected package identifiers or foreground observations may enter logs, exported diagnostics, CI artifacts, network requests or analytics.

## Known limitations and unresolved release gates

- Android's system picker may be missing or behave differently on some OEM builds. AOSP evidence for Android 14, 15 and 16 is not proof of Samsung, Xiaomi/Redmi, OPPO, vivo or realme behavior.
- The picker lists launchable activities, not necessarily one row per app. Selections are deduplicated by package.
- Android returns a component, not a guaranteed app name or icon. Package visibility and OEM behavior can prevent later metadata lookup. The exact selected component remains a valid target identity when metadata is unavailable; let the user assign a local display name and generate a neutral initials icon instead of discarding the selection. The alias is transient and does not change the component/package identity.
- Users select one activity per picker interaction, not through a single multi-select checklist.
- System mediation and user choice improve data minimization but do not constitute Google Play approval. The use case may still be evaluated under policies covering broad app inventory or alternate methods.
- This covers apps with a normal launcher entry, not every installed background package or hidden system component.
- The overlay remains a best-effort screen-level barrier, not operating-system app suspension or an undefeatable lock.
- Selected apps are not remembered after process restart until a separate persistence decision is approved.

## Validation required before production or Play distribution

1. Verify picker launch, result component, cancellation and no-target-launch behavior on Samsung Galaxy A52 / Android 14.
2. Test Android 14, 15 and 16 emulators/AOSP and representative Samsung, Xiaomi/Redmi, OPPO, vivo and realme devices.
3. Verify package extraction, exact selected-component matching (including aliases), activity/application label fallback, missing-icon and encoding fallback, metadata lookup exceptions, duplicate launcher activities, removal, app uninstall/reinstall, and selection retention on cancel.
4. Confirm every LauncherApps metadata request has the explicitly selected package ID (never null), Quran First does not enumerate the device inventory, and only selected package IDs reach the focus service. Confirm unselected foreground events are represented only by a generic marker in transient state.
5. Test multiple selected and unselected apps and measure foreground-detection/overlay behavior separately for each device.
6. Obtain a documented Google Play policy assessment of the app-management use case. Do not claim distribution eligibility until the relevant declaration/review is completed.

## Consequences

The device prototype allows the user to add any launcher activity offered by the system picker, one at a time. Quran First keeps only the explicitly selected packages in local process memory. If the OEM does not offer the system picker or prevents label lookup, the prototype reports the limitation and does not broaden package visibility.

This decision approves an experiment, not a production architecture, permission entitlement, legal opinion or Google Play distribution.

## Device report received — Samsung Galaxy A52 / Android 14

On 29 December 2026, the tester reported that **all apps they selected** were added without a friendly name and icon on a Samsung Galaxy A52 running Android 14. This is a device observation, not yet an independently reproduced result and not proof of a Samsung-specific defect. The cause remains unknown until the individual lookup stages are observed on that device.

The resolver revision records package-free local outcomes for the picker component, LauncherApps service, exact resolveActivity, package-scoped getActivityList, exact PackageManager.getActivityInfo, selected-package getApplicationInfo, label loading, icon loading, and bounded PNG encoding. If launcher metadata is unavailable, the resolver tries exact PackageManager activity/application lookups for only the component/package the user selected. These targeted calls do not enumerate installed apps and do not add manifest visibility declarations. They may still be filtered by Android package-visibility rules; a fallback attempt is not a guarantee that Android will expose the metadata.

Only fixed stage/result codes are stored in the bounded in-memory event log and in the optional local diagnostic export. Package names, app labels, exception messages, full inventories and foreground app identities are excluded. Selection identity remains the exact component returned by Android even when metadata is incomplete.

**Specification note:** ADR-0007 currently prefers the selected activity label before package-level metadata, while a later paragraph in the Android feasibility plan describes package-level label first. This revision does not silently resolve that precedence conflict; the code continues to follow the accepted ADR-0007 sequence pending an explicit product decision.

### Samsung reference-device retest checklist

1. Install the exact debug APK produced from the new CI commit on the Galaxy A52 / Android 14.
2. Add one common app and one different app through Android's system picker. Confirm that both are added even if metadata remains unavailable.
3. Inspect the local UI diagnostic line or export a local JSON report, then review APP_METADATA_LOOKUP and APP_METADATA_PRESENTATION events.
4. Compare LAUNCHER_SERVICE, LAUNCHER_RESOLVE, LAUNCHER_LIST, PACKAGE_MANAGER_ACTIVITY, LAUNCHER_GET_APP_INFO, PACKAGE_MANAGER_APP_INFO, label, icon and encoding outcomes. Share only the sanitized report; do not send screenshots or logs containing unrelated personal information.
5. Repeat after restarting Quran First. The current test app keeps selections in process memory, so reselect the test apps after a process restart.
6. Separately verify that Usage Access and overlay permission readiness enable the foreground probe and session controls; metadata failure alone must not disable either function.

Do not mark Samsung compatibility as passed until this physical-device retest is completed. A green GitHub build or hosted emulator does not establish Galaxy A52 behavior.

## Official references

- [Android Intent.ACTION_PICK_ACTIVITY](https://developer.android.com/reference/android/content/Intent#ACTION_PICK_ACTIVITY)
- [Android package visibility](https://developer.android.com/training/package-visibility)
- [Android LauncherApps](https://developer.android.com/reference/android/content/pm/LauncherApps)
- [Android LauncherActivityInfo](https://developer.android.com/reference/android/content/pm/LauncherActivityInfo)
- [Google Play QUERY_ALL_PACKAGES policy](https://support.google.com/googleplay/android-developer/answer/10158779)
- [Google Play sensitive permissions and APIs](https://support.google.com/googleplay/android-developer/answer/16558241)
- [AOSP Android 14 ActivityPicker manifest](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android14-release/AndroidManifest.xml)
- [AOSP Android 15 ActivityPicker source](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android15-release/src/com/android/settings/ActivityPicker.java)
- [AOSP Android 16 ActivityPicker manifest](https://android.googlesource.com/platform/packages/apps/Settings/%2B/refs/heads/android16-release/AndroidManifest.xml)


## Follow-up decision — local display alias and initials fallback — 29 December 2026

After the Samsung Galaxy A52 / Android 14 report showed that the component could be selected but all metadata lookups returned no result, the product owner approved a privacy-preserving presentation fallback:

- Keep Android's system-mediated picker and exact selected `ComponentName` unchanged.
- Allow the user to enter or edit a display name for the selected app.
- Generate a neutral initials placeholder from that display name when the original icon is unavailable; do not synthesize or fetch a brand logo.
- Keep the alias in process memory only, consistent with the prototype's existing non-persistent selection behavior.
- Do not add package visibility declarations, broad queries, permissions, installed-app enumeration, diagnostics fields, or network transmission for this feature.

This resolves how a selection can be recognized in the prototype; it does not restore automatic retrieval of the original app label/icon or close OEM/device compatibility and Play-policy gates.
