package com.quranfirst.app.platform.tilawa

import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TilawaAssetBootstrapTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val payload = "pinned-model-fixture".toByteArray()
    private val spec by lazy {
        TilawaAssetBootstrap.PinnedAsset(
            cacheKey = "fixture/model.bin",
            assetPath = "fixture/model.bin",
            expectedBytes = payload.size.toLong(),
            expectedSha256 = sha256(payload),
        )
    }

    @Test
    fun installsVerifiedAssetAtSdkCacheKey() {
        val root = temporaryFolder.newFolder("cache")

        TilawaAssetBootstrap.installOne(root, spec) { ByteArrayInputStream(payload) }

        val installed = File(root, spec.cacheKey)
        assertArrayEquals(payload, installed.readBytes())
    }

    @Test
    fun repairsSameLengthCorruptCacheFile() {
        val root = temporaryFolder.newFolder("cache")
        val target = File(root, spec.cacheKey).apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(payload.size) { 0x41 })
        }

        TilawaAssetBootstrap.installOne(root, spec) { ByteArrayInputStream(payload) }

        assertArrayEquals(payload, target.readBytes())
    }

    @Test
    fun rejectsAssetWithWrongDigestAndLeavesNoPartialFile() {
        val root = temporaryFolder.newFolder("cache")
        val wrong = "different-fixture".toByteArray()

        assertThrows(Exception::class.java) {
            TilawaAssetBootstrap.installOne(root, spec) { ByteArrayInputStream(wrong) }
        }

        assertFalse(File(root, spec.cacheKey).exists())
        assertFalse(File(root, spec.cacheKey + ".quran-first.part").exists())
    }

    @Test
    fun skipsCopyOnlyAfterVerifyingExistingDigest() {
        val root = temporaryFolder.newFolder("cache")
        TilawaAssetBootstrap.installOne(root, spec) { ByteArrayInputStream(payload) }

        TilawaAssetBootstrap.installOne(root, spec) {
            throw AssertionError("Verified cache should not be recopied")
        }

        assertEquals(payload.size.toLong(), File(root, spec.cacheKey).length())
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
}
