package com.quranfirst.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@Database(
    entities = [
        FocusSessionEntity::class,
        FocusSessionTargetEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class QuranFirstDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao

    companion object {
        const val DATABASE_NAME = "quran_first_focus.db"
        private val nativeLibraryLoaded = AtomicBoolean(false)

        fun open(
            context: Context,
            passphraseProvider: DatabasePassphraseProvider,
        ): QuranFirstDatabase {
            val appContext = context.applicationContext
            val databaseFile: File = appContext.getDatabasePath(DATABASE_NAME)
            val passphrase = passphraseProvider.loadOrCreate(databaseFile)
            try {
                if (nativeLibraryLoaded.compareAndSet(false, true)) {
                    try {
                        System.loadLibrary("sqlcipher")
                    } catch (failure: Throwable) {
                        nativeLibraryLoaded.set(false)
                        throw failure
                    }
                }
                val factory = SupportOpenHelperFactory(passphrase.copyOf(), null, true)
                return Room.databaseBuilder(
                    appContext,
                    QuranFirstDatabase::class.java,
                    databaseFile.absolutePath,
                )
                    .openHelperFactory(factory)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
            } finally {
                passphrase.fill(0)
            }
        }
    }
}
