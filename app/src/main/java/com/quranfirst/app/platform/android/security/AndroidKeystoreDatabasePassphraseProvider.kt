package com.quranfirst.app.platform.android.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.quranfirst.app.data.local.DatabasePassphraseProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Wraps a random SQLCipher passphrase with an app-scoped Android Keystore
 * AES-256-GCM key. Both the wrapped key and database are excluded from backup.
 *
 * Existing database/key inconsistencies are terminal storage errors: this
 * provider never replaces a missing key or silently creates an empty database.
 */
class AndroidKeystoreDatabasePassphraseProvider(
    context: Context,
) : DatabasePassphraseProvider {
    private val appContext = context.applicationContext
    private val wrappedKeyFile = File(appContext.noBackupFilesDir, WRAPPED_KEY_FILE)
    private val secureRandom = SecureRandom()

    override fun loadOrCreate(databaseFile: File): ByteArray {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val aliasExists = keyStore.containsAlias(KEY_ALIAS)
        val databaseExists = databaseFile.exists()
        val wrappedKeyExists = wrappedKeyFile.exists()

        if (databaseExists && !wrappedKeyExists) {
            throw DatabaseKeyUnavailableException("Kunci database tidak tersedia.")
        }
        if (!databaseExists && wrappedKeyExists) {
            throw DatabaseKeyUnavailableException("File database tidak tersedia; pemulihan otomatis ditolak.")
        }
        if (aliasExists && !databaseExists && !wrappedKeyExists) {
            throw DatabaseKeyUnavailableException("Status kunci database tidak konsisten.")
        }

        if (databaseExists || wrappedKeyExists) {
            if (!databaseExists || !wrappedKeyExists || !aliasExists) {
                throw DatabaseKeyUnavailableException("Kunci dan database tidak dapat dipasangkan.")
            }
            return unwrapPassphrase(keyStore)
        }

        return createAndWrapPassphrase(keyStore)
    }

    private fun createAndWrapPassphrase(keyStore: KeyStore): ByteArray {
        var createdAlias = false
        val passphrase = ByteArray(PASSPHRASE_BYTES).also(secureRandom::nextBytes)
        try {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEY_STORE,
            )
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            val key = generator.generateKey()
            createdAlias = true
            val wrapped = encrypt(passphrase, key)
            writeAtomically(wrapped)
            return passphrase
        } catch (failure: Exception) {
            passphrase.fill(0)
            if (createdAlias) runCatching {
                KeyStore.getInstance(ANDROID_KEY_STORE).apply {
                    load(null)
                    deleteEntry(KEY_ALIAS)
                }
            }
            throw DatabaseKeyUnavailableException("Pembuatan kunci database gagal.", failure)
        }
    }

    private fun unwrapPassphrase(keyStore: KeyStore): ByteArray {
        try {
            val key = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw DatabaseKeyUnavailableException("Kunci Keystore tidak ditemukan.")
            val fileLength = wrappedKeyFile.length()
            if (fileLength !in MIN_WRAPPED_FILE_BYTES..MAX_WRAPPED_FILE_BYTES) {
                throw DatabaseKeyUnavailableException("Ukuran file kunci database tidak valid.")
            }
            val bytes = wrappedKeyFile.readBytes()
            val input = DataInputStream(ByteArrayInputStream(bytes))
            val magic = ByteArray(MAGIC.size).also(input::readFully)
            if (!magic.contentEquals(MAGIC)) {
                throw DatabaseKeyUnavailableException("Format kunci database tidak dikenal.")
            }
            val version = input.readInt()
            if (version != FORMAT_VERSION) {
                throw DatabaseKeyUnavailableException("Versi kunci database tidak didukung.")
            }
            val nonceLength = input.readInt()
            if (nonceLength != GCM_NONCE_BYTES) {
                throw DatabaseKeyUnavailableException("Metadata kunci database tidak valid.")
            }
            val nonce = ByteArray(nonceLength).also(input::readFully)
            val cipherLength = input.readInt()
            if (cipherLength != PASSPHRASE_BYTES + GCM_TAG_BYTES || cipherLength > MAX_CIPHERTEXT_BYTES) {
                throw DatabaseKeyUnavailableException("Data kunci database tidak valid.")
            }
            val ciphertext = ByteArray(cipherLength).also(input::readFully)
            if (input.available() != 0) {
                throw DatabaseKeyUnavailableException("Data tambahan pada file kunci ditolak.")
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(associatedData())
            return cipher.doFinal(ciphertext).also { passphrase ->
                if (passphrase.size != PASSPHRASE_BYTES) {
                    passphrase.fill(0)
                    throw DatabaseKeyUnavailableException("Panjang passphrase database tidak valid.")
                }
            }
        } catch (failure: DatabaseKeyUnavailableException) {
            throw failure
        } catch (failure: Exception) {
            throw DatabaseKeyUnavailableException("Kunci database tidak dapat dibuka; data tidak direset.", failure)
        }
    }

    private fun encrypt(passphrase: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(associatedData())
        val ciphertext = cipher.doFinal(passphrase)
        val nonce = cipher.iv ?: throw IOException("Nonce AES-GCM tidak tersedia.")
        return ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.write(MAGIC)
                output.writeInt(FORMAT_VERSION)
                output.writeInt(nonce.size)
                output.write(nonce)
                output.writeInt(ciphertext.size)
                output.write(ciphertext)
            }
            bytes.toByteArray()
        }
    }

    private fun writeAtomically(contents: ByteArray) {
        val parent = wrappedKeyFile.parentFile
            ?: throw IOException("Direktori kunci tidak tersedia.")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Direktori kunci tidak dapat dibuat.")
        }
        if (wrappedKeyFile.exists()) {
            throw DatabaseKeyUnavailableException("File kunci sudah ada; penimpaan ditolak.")
        }
        val temporary = File(parent, "$WRAPPED_KEY_FILE.tmp")
        try {
            FileOutputStream(temporary).use { stream ->
                stream.write(contents)
                stream.fd.sync()
            }
            if (!temporary.renameTo(wrappedKeyFile)) {
                throw IOException("Penyimpanan atomik kunci gagal.")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun associatedData(): ByteArray =
        "${appContext.packageName}|$DATABASE_NAME|$FORMAT_VERSION".toByteArray(Charsets.UTF_8)

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "quran_first_database_aes_gcm_v1"
        private const val WRAPPED_KEY_FILE = "quran_first_database_key_v1.bin"
        private const val DATABASE_NAME = "quran_first_focus.db"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION = 1
        private const val PASSPHRASE_BYTES = 32
        private const val GCM_NONCE_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val MAX_CIPHERTEXT_BYTES = 64
        private const val MIN_WRAPPED_FILE_BYTES = 76L
        private const val MAX_WRAPPED_FILE_BYTES = 128L
        private val MAGIC = byteArrayOf(0x51, 0x46, 0x44, 0x42)
    }
}

class DatabaseKeyUnavailableException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)
