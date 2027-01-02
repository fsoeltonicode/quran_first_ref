import java.io.File
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
    id("com.android.application")
}

val tilawaAssetSpecs = listOf(
    Triple(
        "tilawa-v6-lite-int8@2/model.onnx",
        25_730_001L,
        "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0",
    ) to "https://tilawa.dev/v6/models/tilawa-v6-lite-int8/2/model.onnx",
    Triple(
        "tilawa-v6-verifier-int8@2/verifier.onnx",
        13_692_713L,
        "292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a",
    ) to "https://tilawa.dev/v6/models/tilawa-v6-verifier-int8/2/verifier.onnx",
    Triple(
        "reference/ref-v6-45.json",
        2_274_422L,
        "09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08",
    ) to "https://tilawa.dev/v6/reference/ref-v6-45.json",
)

val generatedTilawaAssets = layout.buildDirectory.dir("generated/tilawaAssets")
val prepareTilawaAssets = tasks.register("prepareTilawaAssets") {
    outputs.dir(generatedTilawaAssets)

    doLast {
        val outputRoot = generatedTilawaAssets.get().asFile
        tilawaAssetSpecs.forEach { (spec, url) ->
            val (key, expectedBytes, expectedSha256) = spec
            val target = outputRoot.resolve("tilawa/v6/$key")
            target.parentFile.mkdirs()

            fun sha256(file: File): String {
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().buffered().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                    }
                }
                return digest.digest().joinToString("") { "%02x".format(it) }
            }

            if (target.isFile && target.length() == expectedBytes && sha256(target) == expectedSha256) {
                logger.lifecycle("Verified cached Tilawa asset: $key")
                return@forEach
            }

            val part = File(target.parentFile, target.name + ".part")
            part.delete()
            val connection = URL(url).openConnection().apply {
                connectTimeout = 30_000
                readTimeout = 60_000
            }
            var received = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            try {
                connection.getInputStream().buffered().use { input ->
                    part.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            if (received > expectedBytes) {
                                throw GradleException("Tilawa asset $key exceeds its pinned size")
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                    }
                }
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (received != expectedBytes || actualSha256 != expectedSha256) {
                    throw GradleException(
                        "Tilawa asset verification failed for $key: bytes=$received sha256=$actualSha256",
                    )
                }
                Files.move(
                    part.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
                logger.lifecycle("Downloaded and verified Tilawa asset: $key")
            } catch (error: Throwable) {
                part.delete()
                throw error
            }
        }
    }
}

android {
    namespace = "com.quranfirst.app"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    sourceSets.getByName("main").assets.srcDir(generatedTilawaAssets.get().asFile)

    defaultConfig {
        applicationId = "com.quranfirst.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.named("preBuild").configure {
    dependsOn(prepareTilawaAssets)
}

dependencies {
    implementation("dev.tilawa:tilawa-android:3.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
