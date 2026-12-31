import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.net.URI
import java.security.MessageDigest
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val gitCommit = providers.environmentVariable("GITHUB_SHA").orElse("local").get()

// Generated corpus assets are registered through the AGP Variant API. Each
// variant gets its own output directory, while the app remains offline at runtime.
abstract class DownloadAndVerifyTilawaCorpusTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun downloadAndVerify() {
        val targetDir = outputDirectory.get().asFile.resolve("tilawa")
        targetDir.mkdirs()

        fun downloadVerified(url: String, expectedSha256: String, target: File) {
            val connection = URI(url).toURL().openConnection().apply {
                connectTimeout = 30_000
                readTimeout = 90_000
                setRequestProperty("User-Agent", "QuranFirst-Offline-Corpus-Build")
            }
            val bytes = connection.getInputStream().use { it.readBytes() }
            val actualSha256 = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
            check(actualSha256 == expectedSha256) {
                "Tilawa corpus checksum mismatch for " + target.name +
                    ". Expected " + expectedSha256 + " but received " + actualSha256 +
                    ". Review the upstream source and update the pin deliberately."
            }
            target.writeBytes(bytes)
        }

        val arabicFile = File(targetDir, "quran-kemenag-msi.json")
        val translationFile = File(targetDir, "translation-indonesian-kemenag.json")

        downloadVerified(
            "https://raw.githubusercontent.com/risan/quran-json/main/data/kemenag/quran.json",
            "01788dff3f4eeae066238f54a2f5ad111a088dd526fdd49fdbb780570c5d10c1",
            arabicFile,
        )
        downloadVerified(
            "https://raw.githubusercontent.com/risan/quran-json/main/data/quranenc/indonesian_affairs.json",
            "5990a1522965daef7fd721d21e4f9c3d7ac77404060cf1343a8fedc07cc72406",
            translationFile,
        )

        val arabicRoot = groovy.json.JsonSlurper().parse(arabicFile) as? Map<*, *>
            ?: error("Kemenag Arabic corpus root must be a JSON object.")
        val translationRoot = groovy.json.JsonSlurper().parse(translationFile) as? Map<*, *>
            ?: error("Indonesian translation root must be a JSON object.")
        val expectedChapters = (1..114).map { it.toString() }.toSet()
        check(arabicRoot.keys.map { it.toString() }.toSet() == expectedChapters) {
            "Kemenag Arabic corpus must contain exactly 114 surah keys."
        }
        check(translationRoot.keys.map { it.toString() }.toSet() == expectedChapters) {
            "Indonesian translation must contain exactly 114 surah keys."
        }

        var arabicTotal = 0
        var translationTotal = 0
        for (chapter in 1..114) {
            val chapterKey = chapter.toString()
            val arabicVerses = arabicRoot[chapterKey] as? List<*>
                ?: error("Missing Arabic verses for surah " + chapterKey)
            val translationVerses = translationRoot[chapterKey] as? List<*>
                ?: error("Missing translation verses for surah " + chapterKey)
            check(arabicVerses.size == translationVerses.size) {
                "Verse count mismatch in surah " + chapterKey
            }

            for (index in arabicVerses.indices) {
                val expectedVerse = index + 1
                val arabicVerse = arabicVerses[index] as? Map<*, *>
                    ?: error("Invalid Arabic verse object in surah " + chapterKey)
                val translationVerse = translationVerses[index] as? Map<*, *>
                    ?: error("Invalid translation verse object in surah " + chapterKey)

                check(arabicVerse["chapter"].toString().toInt() == chapter)
                check(translationVerse["chapter"].toString().toInt() == chapter)
                check(arabicVerse["verse"].toString().toInt() == expectedVerse)
                check(translationVerse["verse"].toString().toInt() == expectedVerse)
                check(arabicVerse["text"].toString().isNotBlank()) {
                    "Blank Arabic text at " + chapterKey + ":" + expectedVerse
                }
                check(translationVerse["text"].toString().isNotBlank()) {
                    "Blank Indonesian translation at " + chapterKey + ":" + expectedVerse
                }
            }
            arabicTotal += arabicVerses.size
            translationTotal += translationVerses.size
        }

        check(arabicTotal == 6236) {
            "Expected 6,236 MSI Arabic verses, found " + arabicTotal
        }
        check(translationTotal == 6236) {
            "Expected 6,236 Indonesian translation verses, found " + translationTotal
        }
        logger.lifecycle(
            "Tilawa corpus verified: 114 surahs, 6,236 aligned verses, SHA-256 pins matched."
        )
    }
}


/**
 * Downloads the exact pinned Tilawa v6 assets into generated DEBUG assets.
 *
 * DEBUG builds include the verified assets by default so Android Studio Run
 * works without a hidden Gradle property. Pass -PtilawaExperimentalAssets=false
 * only to intentionally omit the experimental model bundle. Release variants
 * never receive these generated assets. Runtime downloads remain prohibited;
 * the DEBUG APK contains the verified files and runs offline.
 */
abstract class DownloadAndVerifyTilawaV6AssetsTask : DefaultTask() {
    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun downloadAndVerify() {
        val root = outputDirectory.get().asFile.resolve("tilawa/v6")

        fun downloadVerified(
            relativePath: String,
            expectedBytes: Long,
            expectedSha256: String,
        ) {
            val target = root.resolve(relativePath)
            target.parentFile.mkdirs()
            val temporary = File(target.parentFile, target.name + ".part")
            val digest = MessageDigest.getInstance("SHA-256")
            var byteCount = 0L
            try {
                val url = "https://tilawa.dev/v6/" + relativePath
                val connection = URI(url).toURL().openConnection().apply {
                    connectTimeout = 30_000
                    readTimeout = 180_000
                    setRequestProperty("User-Agent", "QuranFirst-Tilawa-Feasibility")
                }
                connection.getInputStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(128 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            byteCount += read
                            check(byteCount <= expectedBytes) {
                                "Tilawa asset is larger than its pinned size: " + relativePath
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                    }
                }
                val actualSha256 = digest.digest()
                    .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
                check(byteCount == expectedBytes && actualSha256 == expectedSha256) {
                    "Tilawa asset integrity check failed for " + relativePath +
                        ". Expected " + expectedBytes + " bytes / " + expectedSha256 +
                        ", received " + byteCount + " bytes / " + actualSha256
                }
                if (target.exists()) check(target.delete()) {
                    "Unable to replace previous Tilawa asset: " + target
                }
                check(temporary.renameTo(target)) {
                    "Unable to finalize Tilawa asset: " + target
                }
                logger.lifecycle("Verified Tilawa v6 asset: " + relativePath)
            } catch (failure: Exception) {
                temporary.delete()
                throw failure
            }
        }

        downloadVerified(
            "models/tilawa-v6-lite-int8/2/model.onnx",
            25_730_001L,
            "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0",
        )
        downloadVerified(
            "models/tilawa-v6-verifier-int8/2/verifier.onnx",
            13_692_713L,
            "292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a",
        )
        downloadVerified(
            "reference/ref-v6-45.json",
            2_274_422L,
            "09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08",
        )
        logger.lifecycle("Tilawa v6 local test assets verified (41,697,136 bytes).")
    }
}

android {
    namespace = "com.quranfirst.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.quranfirst.app"
        // Prototype floor only; final minSdk remains a product decision.
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "0.3.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { animationsDisabled = true }
}

androidComponents {
    onVariants { variant ->
        val variantSuffix = variant.name.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase() else it.toString()
        }
        val corpusTask = tasks.register<DownloadAndVerifyTilawaCorpusTask>(
            "downloadAndVerify${variantSuffix}TilawaCorpus"
        ) {
            outputDirectory.set(
                layout.buildDirectory.dir("generated/assets/tilawa/${variant.name}")
            )
        }
        variant.sources.assets?.addGeneratedSourceDirectory(
            corpusTask,
            DownloadAndVerifyTilawaCorpusTask::outputDirectory,
        )

        // The model stack is fetched only for explicit local DEBUG experiments.
        // It is not added to release variants and is never fetched by the installed app.
        if (variant.buildType == "debug") {
            val modelAssetsTask = tasks.register<DownloadAndVerifyTilawaV6AssetsTask>(
                "downloadAndVerify${variantSuffix}TilawaV6Assets"
            ) {
                outputDirectory.set(
                    layout.buildDirectory.dir("generated/assets/tilawa-v6-models/${variant.name}")
                )
                onlyIf {
                    providers.gradleProperty("tilawaExperimentalAssets")
                        .orNull?.equals("false", ignoreCase = true) != true
                }
            }
            variant.sources.assets?.addGeneratedSourceDirectory(
                modelAssetsTask,
                DownloadAndVerifyTilawaV6AssetsTask::outputDirectory,
            )
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_17 }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
    implementation("androidx.sqlite:sqlite:2.7.0")

    // ADR-0012: exact pinned experimental SDK; local-only options are enforced by the adapter.
    implementation("dev.tilawa:tilawa-android:3.1.0")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
