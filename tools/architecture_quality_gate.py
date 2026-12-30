#!/usr/bin/env python3
"""Dependency-free architecture and privacy checks for the Android prototype."""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA_ROOT = ROOT / "app" / "src" / "main" / "java" / "com" / "quranfirst" / "app"
MANIFEST = ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
BACKUP_RULES = ROOT / "app" / "src" / "main" / "res" / "xml" / "data_extraction_rules.xml"
APP_GRADLE = ROOT / "app" / "build.gradle.kts"
ROOT_GRADLE = ROOT / "build.gradle.kts"
SETTINGS = ROOT / "settings.gradle.kts"
WORKFLOW = ROOT / ".github" / "workflows" / "android-ci.yml"
ERRORS: list[str] = []


def fail(message: str) -> None:
    ERRORS.append(message)


def kotlin_files(directory: Path) -> list[Path]:
    return sorted(directory.rglob("*.kt")) if directory.exists() else []


def imports_in(path: Path) -> list[str]:
    return re.findall(
        r"^\s*import\s+([\w.]+)",
        path.read_text(encoding="utf-8"),
        re.MULTILINE,
    )


def check_import_boundary(
    directory: Path,
    forbidden_prefixes: tuple[str, ...],
    layer_name: str,
) -> None:
    for path in kotlin_files(directory):
        for imported in imports_in(path):
            if any(
                imported == prefix or imported.startswith(prefix + ".")
                for prefix in forbidden_prefixes
            ):
                fail(
                    f"{layer_name} dependency violation: "
                    f"{path.relative_to(ROOT)} imports {imported}"
                )


def main() -> int:
    domain = JAVA_ROOT / "domain"
    application = JAVA_ROOT / "application"
    presentation = JAVA_ROOT / "presentation"
    platform_android = JAVA_ROOT / "platform" / "android"

    # Domain is Kotlin-only and must not depend outward on Android or app layers.
    check_import_boundary(
        domain,
        (
            "android",
            "androidx",
            "com.quranfirst.app.application",
            "com.quranfirst.app.data",
            "com.quranfirst.app.diagnostics",
            "com.quranfirst.app.platform",
            "com.quranfirst.app.presentation",
            "com.quranfirst.app.ui",
        ),
        "domain",
    )
    # Application may depend on domain contracts, but never on Android/UI/adapters.
    check_import_boundary(
        application,
        (
            "android",
            "androidx",
            "com.quranfirst.app.data",
            "com.quranfirst.app.platform",
            "com.quranfirst.app.presentation",
            "com.quranfirst.app.ui",
        ),
        "application",
    )
    # Presentation renders application state; it must not reach platform adapters
    # or call low-level package, usage-stat, or window APIs.
    check_import_boundary(
        presentation,
        (
            "com.quranfirst.app.platform",
            "android.app.usage",
            "android.content.pm",
            "android.view.WindowManager",
        ),
        "presentation",
    )
    # Platform adapters execute Android operations; app and domain policies stay inward.
    check_import_boundary(
        platform_android,
        (
            "com.quranfirst.app.domain",
            "com.quranfirst.app.presentation",
            "com.quranfirst.app.ui",
        ),
        "Android platform adapter",
    )

    manifest = MANIFEST.read_text(encoding="utf-8")
    for forbidden in (
        "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.INTERNET",
    ):
        if forbidden in manifest:
            fail(f"Manifest contains prohibited prototype permission: {forbidden}")
    if 'android:allowBackup="false"' not in manifest:
        fail("Android backup must remain disabled for this prototype.")
    if 'android:fullBackupContent="false"' not in manifest:
        fail("Legacy full-backup content must remain disabled.")
    if 'android:dataExtractionRules="@xml/data_extraction_rules"' not in manifest:
        fail("Android 12+ cloud/device-transfer exclusion rules must be referenced.")
    if not BACKUP_RULES.exists():
        fail("Explicit Android data-extraction rules are missing.")
    else:
        try:
            rules_root = ET.parse(BACKUP_RULES).getroot()
            if rules_root.tag != "data-extraction-rules":
                fail("Data-extraction rules have an invalid root element.")
            required_domains = {
                "cloud-backup": {"root", "file", "database", "sharedpref", "external"},
                "device-transfer": {
                    "root", "file", "database", "sharedpref", "external",
                    "device_root", "device_file", "device_database", "device_sharedpref",
                },
                "cross-platform-transfer": {
                    "root", "file", "database", "sharedpref", "external",
                    "device_root", "device_file", "device_database", "device_sharedpref",
                },
            }
            for section_name, domains in required_domains.items():
                section = rules_root.find(section_name)
                if section is None:
                    fail(f"Backup section is missing: {section_name}")
                    continue
                excluded = {
                    element.attrib.get("domain")
                    for element in section.findall("exclude")
                    if element.attrib.get("path") == "."
                }
                missing = domains - excluded
                if missing:
                    fail(
                        f"Backup section {section_name} does not exclude all data domains: "
                        + ", ".join(sorted(missing))
                    )
        except ET.ParseError as error:
            fail(f"Data-extraction rules XML is invalid: {error}")

    source_text = "\n".join(
        path.read_text(encoding="utf-8") for path in kotlin_files(JAVA_ROOT)
    )
    for forbidden_call in ("getInstalledApplications(", "getInstalledPackages("):
        if forbidden_call in source_text:
            fail(f"Broad installed-app enumeration is prohibited: {forbidden_call}")

    gradle_text = "\n".join(
        path.read_text(encoding="utf-8")
        for path in (APP_GRADLE, ROOT_GRADLE, SETTINGS)
        if path.exists()
    )
    if re.search(r"""["'][^"']*:[^"']*\+["']""", gradle_text):
        fail("Dynamic dependency versions ('+') are not permitted.")
    forbidden_sdk_tokens = (
        "firebase-analytics",
        "firebase-crashlytics",
        "com.google.android.gms:play-services-ads",
        "sentry-android",
        "bugsnag-android",
        "mixpanel-android",
        "amplitude-android",
    )
    for token in forbidden_sdk_tokens:
        if token in gradle_text.lower():
            fail(f"Unapproved analytics/telemetry dependency detected: {token}")

    required_storage_pins = (
        'id("com.google.devtools.ksp") version "2.2.10-2.0.2"',
        'androidx.room:room-runtime:2.8.5',
        'androidx.room:room-ktx:2.8.5',
        'androidx.room:room-compiler:2.8.5',
        'androidx.datastore:datastore-preferences:1.3.0',
        'net.zetetic:sqlcipher-android:4.22.0@aar',
        'androidx.sqlite:sqlite:2.7.0',
    )
    for dependency in required_storage_pins:
        if dependency not in gradle_text:
            fail(f"Approved local encrypted-storage dependency pin is missing: {dependency}")
    gradle_properties = ROOT / "gradle.properties"
    gradle_properties_text = gradle_properties.read_text(encoding="utf-8") if gradle_properties.exists() else ""
    if "android.builtInKotlin=false" not in gradle_properties_text or "android.newDsl=false" not in gradle_properties_text:
        fail("AGP 9 KSP compatibility opt-out must disable built-in Kotlin and the new DSL together.")
    if "net.zetetic:android-database-sqlcipher" in gradle_text:
        fail("The legacy SQLCipher Android artifact is prohibited.")
    if "allowMainThreadQueries()" in source_text:
        fail("Room main-thread queries are prohibited.")

    key_provider = platform_android / "security" / "AndroidKeystoreDatabasePassphraseProvider.kt"
    if not key_provider.exists():
        fail("Android Keystore database passphrase provider is missing.")
    else:
        key_source = key_provider.read_text(encoding="utf-8")
        for required_key_rule in (
            "AndroidKeyStore",
            'AES/GCM/NoPadding',
            "noBackupFilesDir",
            "setKeySize(256)",
            "DatabaseKeyUnavailableException",
            "databaseExists && !wrappedKeyExists",
        ):
            if required_key_rule not in key_source:
                fail(f"Database key lifecycle is missing required control: {required_key_rule}")
        if "SharedPreferences" in key_source or "DataStore" in key_source:
            fail("Database passphrases must not be stored in preferences.")

    database_source = (JAVA_ROOT / "data" / "local" / "QuranFirstDatabase.kt")
    if not database_source.exists():
        fail("Encrypted Room database adapter is missing.")
    else:
        database_text = database_source.read_text(encoding="utf-8")
        if 'System.loadLibrary("sqlcipher")' not in database_text or "SupportOpenHelperFactory" not in database_text:
            fail("Room must open through the SQLCipher native library and supported helper factory.")

    workflow = WORKFLOW.read_text(encoding="utf-8")
    if "app/build/outputs/apk/debug/output-metadata.json" not in workflow:
        fail("APK version metadata must come from Android Gradle Plugin output.")
    if "version_name=0.2.9" in workflow or "version_code=11" in workflow:
        fail("Workflow still contains stale hard-coded APK version metadata.")

    service = (
        platform_android / "focus" / "FocusSessionService.kt"
    ).read_text(encoding="utf-8")
    if "FocusPhase" in service or "com.quranfirst.app.domain" in service:
        fail("Android Focus service must not inspect domain state directly.")
    if "controller.isOverlayCommandCurrent(" not in service:
        fail("Android Focus service must validate queued overlay commands through the controller.")

    recovery_rules = (
        "return START_STICKY",
        "ACTION_RECOVER_AFTER_REBOOT",
        "controller.restoreActiveSession(",
        "reconcileForegroundAfterRecovery()",
        "currentBootCount()",
        "controller.stop(clearPersistedSession = true)",
    )
    for rule in recovery_rules:
        if rule not in service:
            fail(f"Focus service recovery lifecycle is missing required rule: {rule}")
    for rule in (
        "ForegroundRecoveryReconciler.reconcile(",
        "if (!foregroundObservation.canResumeMonitoring)",
        "ForegroundRecoveryResult.TARGET_FOREGROUND",
        "ForegroundRecoveryResult.NON_TARGET_FOREGROUND",
        "manager.queryEvents(sessionStarted, now)",
    ):
        if rule not in service:
            fail(f"Focus recovery foreground verification is missing required rule: {rule}")
    foreground_reconciler = platform_android / "focus" / "ForegroundRecoveryReconciler.kt"
    foreground_tests = ROOT / "app" / "src" / "test" / "java" / "com" / "quranfirst" / "app" / "platform" / "android" / "focus" / "ForegroundRecoveryReconcilerTest.kt"
    if not foreground_reconciler.exists() or not foreground_tests.exists():
        fail("Foreground recovery reconciler and its JVM regression tests are required.")
    else:
        reconciler_text = foreground_reconciler.read_text(encoding="utf-8")
        for required in ("TARGET_FOREGROUND", "NON_TARGET_FOREGROUND", "UNKNOWN", "readEvents()", "catch (_: Exception)"):
            if required not in reconciler_text:
                fail(f"Foreground recovery reconciler is missing fail-closed rule: {required}")
        foreground_test_text = foreground_tests.read_text(encoding="utf-8")
        for required in ("emptyEventStreamIsUnknown", "nullEventQueryIsUnknown", "exceptionWhileQueryingEventsIsUnknown", "blankForegroundPackageAfterTargetEventIsUnknown", "eventStreamWithoutUsableForegroundTransitionIsUnknown", "unknownForegroundMustNeverPermitRunningRecovery"):
            if required not in foreground_test_text:
                fail(f"Foreground recovery regression coverage is missing: {required}")
    if "START_NOT_STICKY" in service:
        fail("Focus service must support best-effort system process-death recovery.")
    boot_receiver = platform_android / "focus" / "FocusBootReceiver.kt"
    if not boot_receiver.exists():
        fail("Narrow BOOT_COMPLETED recovery receiver is missing.")
    else:
        boot_source = boot_receiver.read_text(encoding="utf-8")
        for required in ("Intent.ACTION_BOOT_COMPLETED", "recoverySuppressed", "FocusSessionService.requestRecovery"):
            if required not in boot_source:
                fail(f"Boot recovery receiver is missing required guard: {required}")
        if "LOCKED_BOOT_COMPLETED" in boot_source:
            fail("Direct Boot recovery is not authorized.")
    if "android.permission.RECEIVE_BOOT_COMPLETED" not in manifest or "FocusBootReceiver" not in manifest:
        fail("Manifest must register only the post-unlock boot recovery receiver.")
    application_root = (platform_android / "QuranFirstApplication.kt").read_text(encoding="utf-8")
    for required in (
        "ApplicationExitInfo.REASON_USER_REQUESTED",
        "FocusRecoveryAdmissionPolicy",
        "setRecoverySuppressed(true)",
        "deleteActiveSessionAndTargets()",
    ):
        if required not in application_root:
            fail(f"User-stop recovery suppression is missing required control: {required}")

    checkpoint_contract = application / "focus" / "FocusSessionCheckpoint.kt"
    repository_impl = JAVA_ROOT / "data" / "local" / "RoomFocusSessionRepository.kt"
    dao_source = JAVA_ROOT / "data" / "local" / "FocusSessionDao.kt"
    if not checkpoint_contract.exists() or not repository_impl.exists() or not dao_source.exists():
        fail("Focus checkpoint contract, Room repository and DAO must all exist.")
    else:
        repository_text = repository_impl.read_text(encoding="utf-8")
        dao_text = dao_source.read_text(encoding="utf-8")
        for required in ("saveActiveSession", "loadActiveSession", "deleteActiveSession"):
            if required not in repository_text:
                fail(f"Room Focus repository is missing operation: {required}")
        if "@Transaction" not in dao_text or "updateSession(session)" not in dao_text:
            fail("Room Focus checkpoint writes must be transactional and update existing rows.")
        controller_source = (application / "focus" / "FocusSessionController.kt").read_text(encoding="utf-8")
        for required in (
            "repository?.saveActiveSession",
            "repository?.deleteActiveSession",
            "FocusAccessRecovery.recover(",
            "grantId = UUID.randomUUID().toString()",
            "engine.restoreSession(",
            "restoreAccessDurationMinutes(",
            "invalidateActiveSession()",
        ):
            if required not in controller_source:
                fail(f"Focus controller recovery invariant is missing: {required}")
        if "recoveryGeneration++" not in service or "recoveryInProgress = false" not in service:
            fail("Explicit Stop must cancel any in-flight asynchronous recovery callback.")
    recovery_tests = ROOT / "app" / "src" / "test" / "java" / "com" / "quranfirst" / "app" / "application" / "focus" / "FocusSessionRecoveryIntegrationTest.kt"
    room_tests = ROOT / "app" / "src" / "androidTest" / "java" / "com" / "quranfirst" / "app" / "data" / "local" / "RoomFocusSessionRepositoryTest.kt"
    if not recovery_tests.exists():
        fail("Process-death/reboot/Force Stop recovery policy tests are missing.")
    if not room_tests.exists():
        fail("Encrypted Room repository instrumentation test is missing.")

    timer_domain = domain / "focus" / "FocusAccessTimer.kt"
    if not timer_domain.exists():
        fail("Pure Kotlin Focus access timer domain component is missing.")
    else:
        timer_imports = imports_in(timer_domain)
        if any(imported == "android" or imported.startswith(("android.", "androidx.")) for imported in timer_imports):
            fail("Focus access timer domain must not depend on Android APIs.")
        timer_source = timer_domain.read_text(encoding="utf-8")
        if "System.currentTimeMillis" in timer_source or "SystemClock" in timer_source:
            fail("The timer domain must receive monotonic time as an input, not call platform clocks.")
        if "deadlineElapsedRealtimeMillis" not in timer_source or "FocusAccessTimerStatus.INTERRUPTED" not in timer_source:
            fail("Timer domain must expose a deadline and an explicit interrupted state.")
        if "Math.subtractExact" not in timer_source or "remainingMillis <= durationMillis" not in timer_source:
            fail("Restored active timer must reject overflow and remaining time beyond the configured grant.")

    controller_source = (application / "focus" / "FocusSessionController.kt").read_text(encoding="utf-8")
    for required_timer_rule in (
        "FocusSessionRuntimeStatus.RUNNING",
        "FocusPhase.FOCUSING",
        "BlockingOverlayRuntimeStatus.NOT_ATTACHED",
        "startTemporaryAccess(",
        "reconcileAccessTimer(",
    ):
        if required_timer_rule not in controller_source:
            fail(f"Focus Session Controller is missing timer guard/reconciliation: {required_timer_rule}")

    if "SystemClock.elapsedRealtime()" not in service or "reconcileTemporaryAccessTimer()" not in service:
        fail("Android service must reconcile the domain deadline using elapsed realtime.")
    if "ACTION_START_ACCESS_TIMER_TEST" not in service:
        fail("Debug timer exercise must be routed through the existing Focus service.")
    if "if (!BuildConfig.DEBUG)" not in service or "check(BuildConfig.DEBUG)" not in service:
        fail("Android Focus service entry points must reject timer simulation in non-debug builds.")

    coordinator_source = (application / "focus" / "FocusPrototypeCoordinator.kt").read_text(encoding="utf-8")
    if "private val allowTimerTest: Boolean = false" not in coordinator_source:
        fail("Timer simulation must be disabled by default at the application coordinator.")
    application_root = (JAVA_ROOT / "platform" / "android" / "QuranFirstApplication.kt").read_text(encoding="utf-8")
    if "allowTimerTest = BuildConfig.DEBUG" not in application_root:
        fail("Timer simulation must be enabled only from the Android debug build configuration.")
    main_activity = (JAVA_ROOT / "MainActivity.kt").read_text(encoding="utf-8")
    if "showTimerTestControls = BuildConfig.DEBUG" not in main_activity:
        fail("Timer simulation UI must be hidden outside debug builds.")

    if ERRORS:
        print("ARCHITECTURE QUALITY GATE: FAILED")
        for error in ERRORS:
            print(f"- {error}")
        return 1

    print("ARCHITECTURE QUALITY GATE: PASS")
    print("- Domain/application dependency direction")
    print("- Presentation/platform boundaries")
    print("- Android platform/domain isolation")
    print("- Local-only permissions, app-inventory restrictions and explicit backup/transfer exclusions")
    print("- Pinned dependencies and telemetry SDK prohibition")
    print("- APK version metadata derived from Android build output")
    print("- Focus commands validated through the application controller")
    print("- Monotonic timer domain, controller release guards and debug-only test control")
    return 0


if __name__ == "__main__":
    sys.exit(main())
