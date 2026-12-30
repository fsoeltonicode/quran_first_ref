package com.quranfirst.app.data.local

import java.io.File

/**
 * Supplies the SQLCipher passphrase without exposing key-management details
 * to the Room database adapter.
 */
interface DatabasePassphraseProvider {
    fun loadOrCreate(databaseFile: File): ByteArray
}
