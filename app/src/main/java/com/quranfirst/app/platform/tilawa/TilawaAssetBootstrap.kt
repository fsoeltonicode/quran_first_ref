package com.quranfirst.app.platform.tilawa

import android.content.Context
import java.io.File
import java.io.InputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/**
 * Installs the exact v3.1.0 cache keys expected by the Tilawa Android SDK.
 *
 * The SDK itself accepts a same-length cache hit without re-hashing it. We therefore
 * verify every bundled asset ourselves on every app initialization before Tilawa.create.
 */
internal object TilawaAssetBootstrap {
    internal data class PinnedAsset(
        val cacheKey: String,
        val assetPath: String,
        val expectedBytes: Long,
        val expectedSha256: String,
    )

    internal val assets = listOf(
        PinnedAsset(
            cacheKey = "tilawa-v6-lite-int8@2/model.onnx",
            assetPath = "tilawa/v6/tilawa-v6-lite-int8@2/model.onnx",
            expectedBytes = 25_730_001L,
            expectedSha256 = "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0",
        ),
        PinnedAsset(
            cacheKey = "tilawa-v6-verifier-int8@2/verifier.onnx",
            assetPath = "tilawa/v6/tilawa-v6-verifier-int8@2/verifier.onnx",
            expectedBytes = 13_692_713L,
            expectedSha256 = "292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a",
        ),
        PinnedAsset(
            cacheKey = "reference/ref-v6-45.json",
            assetPath = "tilawa/v6/reference/ref-v6-45.json",
            expectedBytes = 2_274_422L,
            expectedSha256 = "09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08",
        ),
    )

    @Synchronized
    fun install(context: Context) {
        val app = context.applicationContext
        val cacheRoot = File(app.noBackupFilesDir, "tilawa")
        assets.forEach { spec ->
            installOne(cacheRoot, spec) { app.assets.open(spec.assetPath) }
        }
    }

    internal fun installOne(
        cacheRoot: File,
        spec: PinnedAsset,
        openAsset: () -> InputStream,
    ) {
        val root = cacheRoot.canonicalFile
        val target = File(root, spec.cacheKey).canonicalFile
        require(target.path.startsWith(root.path + File.separator)) {
            "Invalid Tilawa cache key: ${spec.cacheKey}"
        }
        target.parentFile?.let {
            if (!it.exists() && !it.mkdirs()) throw IOException("Cannot create Tilawa cache directory")
        }

        if (target.isFile &&
            target.length() == spec.expectedBytes &&
            sha256(target) == spec.expectedSha256
        ) {
            return
        }

        val part = File(target.parentFile, target.name + ".quran-first.part")
        if (part.exists() && !part.delete()) throw IOException("Cannot clear incomplete Tilawa asset")
        var copied = 0L
        val digest = MessageDigest.getInstance("SHA-256")

        try {
            openAsset().buffered().use { input ->
                part.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        if (copied > spec.expectedBytes) {
                            throw IOException("Tilawa asset exceeds pinned size: ${spec.cacheKey}")
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }

            val actualSha256 = digest.digest().toHex()
            if (copied != spec.expectedBytes || actualSha256 != spec.expectedSha256) {
                throw IOException(
                    "Tilawa asset verification failed for ${spec.cacheKey}: " +
                        "bytes=$copied sha256=$actualSha256",
                )
            }

            try {
                Files.move(
                    part.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (error: Throwable) {
            part.delete()
            throw error
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(Locale.ROOT, it) }
}
