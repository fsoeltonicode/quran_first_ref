# ADR-0008: In-App Launcher Catalog for Focus Target Selection

- **Status:** ACCEPTED FOR ANDROID DEVICE-FEASIBILITY PROTOTYPE ONLY — product-owner approval recorded 29 December 2026
- **Date:** 29 December 2026
- **Decision owner:** Product owner + Android lead; Google Play policy reviewer for distribution
- **Supersedes:** ADR-0007 as the active Android picker flow; ADR-0007 remains historical evidence for the system-mediated approach
- **Related decisions:** DEC-017, DEC-021, DEC-026, DEC-027

## Context

The Android system-mediated picker successfully returned a selected component on a Samsung Galaxy A52 running Android 14, but subsequent LauncherApps and exact PackageManager metadata lookups returned no friendly labels or icons for all tested selections. The product owner rejected asking users to type aliases as the solution because that would shift the metadata failure onto the user.

The product owner therefore approved a device-feasibility experiment that builds the target picker inside Quran First. Android package visibility remains filtered by default for apps targeting Android 11 / API 30 and later. A manifest intent signature can make apps matching a declared intent visible to the app. ACTION_MAIN + CATEGORY_LAUNCHER matches normal launcher entries. This approach can expose a broad set of launcher apps and must not be treated as automatically exempt from Google Play's app-inventory restrictions.

## Decision

For the Android device-feasibility prototype only:

1. Declare one scoped manifest query containing an intent signature for android.intent.action.MAIN and android.intent.category.LAUNCHER.
2. When the user explicitly opens Tambah aplikasi, the Android platform adapter calls PackageManager.queryIntentActivities(Intent(ACTION_MAIN).addCategory(CATEGORY_LAUNCHER), 0).
3. Read the friendly activity/application label and icon from the matching ResolveInfo; encode the icon locally for the Compose picker.
4. Exclude Quran First itself and deduplicate multiple launcher activities by package name.
5. Show a searchable multi-select catalog inside Quran First. Checking a row adds that exact catalog entry to the selected Focus targets; unchecking/removing it removes the selection.
6. Retain the catalog only in memory while the picker is open. Clear the full catalog when the picker is closed. The prototype continues to retain selected targets only in process memory.
7. Pass only explicitly selected targets to the Focus session service. The presentation layer must not call PackageManager directly.
8. Record only fixed diagnostic codes and aggregate selection counts. Do not log, export, persist, transmit or otherwise retain the full launcher catalog, package identifiers, app names or icon bytes beyond the in-memory UI/selection needs.
9. Do not declare QUERY_ALL_PACKAGES; do not call getInstalledApplications() or getInstalledPackages(); do not use network metadata services, remote analytics, cloud APIs or app-data synchronization.

## Policy and privacy boundary

A scoped `<queries><intent>` declaration is narrower than QUERY_ALL_PACKAGES in Android's package-visibility API, but a query that returns most launcher-visible applications can approximate broad app visibility. Google Play's current policy also restricts alternative methods used to approximate broad visibility. The prototype approval is not a policy determination, permission entitlement, legal opinion or Play distribution approval.

Before public distribution, obtain a written policy assessment explaining why managing selected distracting apps is core user-facing Focus functionality, why this visibility scope is necessary, what data is exposed, when the query occurs, how results are minimized, and why a narrower list would not satisfy the user-facing feature. If policy review rejects this method, do not attempt to evade the restriction with other query patterns.

App identities and icons remain on-device. The catalog is loaded only upon an explicit user action, remains transient in memory, is cleared when the dialog closes, and is not included in diagnostics or network requests. Only selected package identifiers are used by the current Focus prototype; selected-app persistence remains a separate decision.

## Consequences and limitations

- Users can search and select multiple apps in one in-app picker rather than repeating the Android system picker.
- Names and icons come from Android launcher metadata, not an internet catalogue or a hardcoded list.
- Apps without a normal launcher activity are not shown.
- Different launcher entries for the same package are deduplicated; the first matching launcher activity supplies the displayed metadata.
- OEM launchers, work profiles, disabled apps, private-space apps, and vendor filtering may affect which entries appear.
- The approach may be considered an alternative form of broad app visibility under Google Play policy. Device functionality and distribution eligibility must be assessed separately.
- Missing label or icon data remains a platform limitation; do not make the user type the missing brand metadata as the default remedy.
- The Focus overlay remains best-effort and is not OS-level app suspension.

## Validation required

1. Build, lint and run JVM unit tests through GitHub Actions on feat/android-focus-prototype.
2. Run optional Compose instrumentation on a GitHub-hosted emulator and record its actual status separately.
3. Install the exact CI APK on Samsung Galaxy A52 / Android 14. Verify the internal picker displays readable app labels and recognizable native icons.
4. Compare results on Android 14–16 and representative Samsung, Xiaomi/Redmi, OPPO, vivo and realme devices.
5. Verify search, multi-select, unselect, duplicate launcher activities, self-app exclusion, cancellation/dismissal, and removal from the selected list.
6. Verify that closing the picker clears the temporary catalog, that only selected apps reach the Focus service, and that unselected apps never trigger the overlay.
7. Review diagnostics, local export and network behavior to confirm no catalog/app identity is stored, logged, exported or transmitted.
8. Complete a written Google Play policy assessment before any Play release decision.

A successful CI run does not establish physical-device behavior or Play policy eligibility.

## References

- Android Developers, Declare package visibility needs: https://developer.android.com/training/package-visibility/declaring
- Android PackageManager.queryIntentActivities(): https://developer.android.com/reference/android/content/pm/PackageManager#queryIntentActivities(android.content.Intent,int)
- Google Play, Permissions and APIs that Access Sensitive Information: https://support.google.com/googleplay/android-developer/answer/16558241?hl=en
- Google Play, Use of the QUERY_ALL_PACKAGES permission: https://support.google.com/googleplay/android-developer/answer/10158779?hl=en
