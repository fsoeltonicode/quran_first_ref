package com.quranfirst.app.data.verification

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.security.MessageDigest
import org.json.JSONObject

/**
 * Copies the pinned model/reference files from packaged Android assets into a
 * private local directory. The SDK receives only a file:// asset base.
 *
 * The pinned binary assets are packaged in both DEBUG and RELEASE variants.
 * Existing private copies are re-hashed before reuse; missing or corrupt copies
 * are rebuilt from the packaged assets and verified before being exposed.
 */
internal class TilawaLocalAssetBundle(
    private val context: Context,
) {
    private val sourceRoot = File(context.noBackupFilesDir, "tilawa-v6-assets")
    private val sdkCacheRoot = File(context.noBackupFilesDir, "tilawa")
    private val referenceAyahs: Map<Long, List<String>> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        loadReferenceAyahs()
    }

    /** Exact 1-based word list from the same pinned reference that the SDK evaluates. */
    fun referenceWords(surah: Int, ayah: Int): List<String> {
        require(surah in 1..114 && ayah >= 1)
        return referenceAyahs[referenceKey(surah, ayah)]
            ?: throw IOException("Ayah is missing from the pinned Tilawa reference: $surah:$ayah")
    }

    fun referenceWordCount(surah: Int, ayah: Int): Int = referenceWords(surah, ayah).size

    private fun loadReferenceAyahs(): Map<Long, List<String>> {
        val path = "$ASSET_DIRECTORY/reference/ref-v6-45.json"
        val bytes = context.assets.open(path).use { input -> input.readBytes() }
        val actualSha = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
        if (actualSha != REFERENCE_SHA256) {
            throw IOException("Packaged Tilawa reference failed SHA-256 verification.")
        }
        val reference = JSONObject(String(bytes, Charsets.UTF_8))
        if (reference.optString("version") != "ref-v6-45") {
            throw IOException("Unexpected Tilawa reference version.")
        }
        val packedAyahs = reference.optJSONArray("packedAyahs")
            ?: throw IOException("Tilawa reference has no packed ayah index.")
        // ref-v6-45 stores "dict" as a positional JSON array. The packed
        // ayah rows contain integer indexes into this array; it is not an
        // object keyed by string IDs.
        val dictionary = reference.optJSONArray("dict")
            ?: throw IOException("Tilawa reference has no word dictionary array.")
        val ayahs = HashMap<Long, List<String>>(packedAyahs.length())
        for (index in 0 until packedAyahs.length()) {
            val row = packedAyahs.getJSONArray(index)
            val surah = row.getInt(0)
            val ayah = row.getInt(1)
            val wordIds = row.getJSONArray(2)
            val words = buildList(wordIds.length()) {
                for (wordIndex in 0 until wordIds.length()) {
                    val dictionaryId = wordIds.getInt(wordIndex)
                    if (dictionaryId !in 0 until dictionary.length()) {
                        throw IOException("Tilawa word dictionary index is out of range: $dictionaryId")
                    }
                    val dictionaryEntry = dictionary.optJSONArray(dictionaryId)
                        ?: throw IOException("Missing Tilawa word dictionary entry: $dictionaryId")
                    val word = dictionaryEntry.optString(0)
                    if (word.isBlank()) throw IOException("Blank Tilawa word in reference dictionary.")
                    add(word)
                }
            }
            if (words.isEmpty() || ayahs.put(referenceKey(surah, ayah), words) != null) {
                throw IOException("Invalid or duplicate ayah in the Tilawa reference.")
            }
        }
        if (ayahs.size != 6_236) throw IOException("Tilawa reference must contain 6,236 ayahs.")
        return ayahs
    }

    private fun referenceKey(surah: Int, ayah: Int): Long = surah.toLong() * 1_000L + ayah.toLong()

    fun prepare(): String {
        if (!sourceRoot.exists() && !sourceRoot.mkdirs()) {
            throw IOException("Unable to create local Tilawa asset directory.")
        }
        PINNED_ASSETS.forEach(::copyAndVerifyPackagedAsset)
        // The SDK cache is verified once after Tilawa.create() has populated it.
        // Rechecking an optional cache here would hash the same 41.7 MB twice.
        return sourceRoot.toURI().toString()
    }

    fun verifySdkCache(requireAll: Boolean) {
        PINNED_ASSETS.forEach { pin ->
            val cached = File(sdkCacheRoot, pin.cachePath)
            if (!cached.exists()) {
                if (requireAll) throw IOException("Missing cached Tilawa asset: ${pin.cachePath}")
                return@forEach
            }
            verifyFile(cached, pin.bytes, pin.sha256)
        }
    }

    private fun copyAndVerifyPackagedAsset(pin: PinnedAsset) {
        val destination = File(sourceRoot, pin.urlPath)
        // Verify the private copy first. A valid copy is safe to reuse and does
        // not need another 41.7 MB read/write cycle from APK assets.
        if (isVerifiedFile(destination, pin.bytes, pin.sha256)) return

        destination.parentFile?.let {
            if (!it.exists() && !it.mkdirs()) throw IOException("Unable to create Tilawa asset subdirectory.")
        }

        val temporary = File(destination.parentFile, destination.name + ".part")
        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        try {
            // Only rebuild from the APK when the private copy is missing or fails
            // its pinned size/SHA-256 check. The temporary file is verified before
            // it replaces the previous copy.
            context.assets.open("${ASSET_DIRECTORY}/${pin.urlPath}").use { input ->
                temporary.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        count += read
                        if (count > pin.bytes) throw IOException("Packaged Tilawa asset exceeds its pinned size.")
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val actualSha = digest.digest().toHex()
            if (count != pin.bytes || actualSha != pin.sha256) {
                throw IOException("Packaged Tilawa asset failed size/SHA-256 verification: ${pin.urlPath}")
            }
            if (destination.exists() && !destination.delete()) {
                throw IOException("Unable to replace local Tilawa asset: ${pin.urlPath}")
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("Unable to finalize packaged Tilawa asset: ${pin.urlPath}")
            }
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
    }

    private fun verifyFile(file: File, expectedBytes: Long, expectedSha: String) {
        if (!isVerifiedFile(file, expectedBytes, expectedSha)) {
            throw IOException("Tilawa asset failed size/SHA-256 verification: ${file.path}")
        }
    }

    private fun isVerifiedFile(file: File, expectedBytes: Long, expectedSha: String): Boolean {
        if (!file.isFile || file.length() != expectedBytes) return false
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex() == expectedSha
    }

    internal data class PinnedAsset(
        val urlPath: String,
        val cachePath: String,
        val bytes: Long,
        val sha256: String,
    )

    internal companion object {
        const val ASSET_DIRECTORY = "tilawa/v6"
        const val MODEL_SHA256 = "fa3afec750979740f4477cee9837f9fbe07290eea239e11743baddb06f19d8a0"
        const val VERIFIER_SHA256 = "292b3eb01361e3d6c43b4ab07f68770026708e74abd0f9b0a91fc95057299a2a"
        const val REFERENCE_SHA256 = "09d628ac59dde4dd5f2c6cb159a3019f1ac95761c012d2eea347991aadc8ee08"

        val PINNED_ASSETS = listOf(
            PinnedAsset(
                urlPath = "models/tilawa-v6-lite-int8/2/model.onnx",
                cachePath = "tilawa-v6-lite-int8@2/model.onnx",
                bytes = 25_730_001,
                sha256 = MODEL_SHA256,
            ),
            PinnedAsset(
                urlPath = "models/tilawa-v6-verifier-int8/2/verifier.onnx",
                cachePath = "tilawa-v6-verifier-int8@2/verifier.onnx",
                bytes = 13_692_713,
                sha256 = VERIFIER_SHA256,
            ),
            PinnedAsset(
                urlPath = "reference/ref-v6-45.json",
                cachePath = "reference/ref-v6-45.json",
                bytes = 2_274_422,
                sha256 = REFERENCE_SHA256,
            ),
        )
    }
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }
