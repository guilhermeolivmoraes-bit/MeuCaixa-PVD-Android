package com.oliveira.meucaixa.model.manager

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.room.RoomDatabase.JournalMode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oliveira.meucaixa.model.entity.User
import com.oliveira.meucaixa.model.repository.AppDatabase
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Usa um banco em arquivo só do teste; não toca no banco do app. */
@RunWith(AndroidJUnit4::class)
class BackupManagerTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val destination = File(context.cacheDir, "teste_backup_destino.sqlite")
    private lateinit var db: AppDatabase

    @Before
    fun setUp(): Unit = runBlocking {
        context.deleteDatabase(DB_NAME)
        db = Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
            .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
            .build()
        db.userDao().insert(User(fullName = "Ana", birthDate = "01/01/2000"))
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(DB_NAME)
        destination.delete()
    }

    @Test
    fun backupAbreSozinhoComOsDadosQueAindaEstavamNoWal() = runBlocking {
        val wal = File(context.getDatabasePath(DB_NAME).path + "-wal")
        assertTrue("O cenário exige dados pendentes no WAL", wal.length() > 0)

        BackupManager(context, db, DB_NAME).export(Uri.fromFile(destination))

        SQLiteDatabase.openDatabase(destination.path, null, SQLiteDatabase.OPEN_READONLY).use { backup ->
            assertEquals(12, backup.version)
            assertEquals("Ana", backup.text("SELECT full_name FROM users"))
            assertEquals("ok", backup.text("PRAGMA integrity_check"))
            assertEquals(
                "b3752ac1c8baecc6b71bb28d45752e0a", backup.text("SELECT identity_hash FROM room_master_table")
            )
        }
        assertFalse("A pasta temporária deve ser removida", File(context.cacheDir, "backup").exists())

        // O banco original continua utilizável.
        assertEquals(2L, db.userDao().insert(User(fullName = "Bia", birthDate = "02/02/2002")))
    }

    @Test
    fun destinoInacessivelFalhaEmVezDeConfirmar() = runBlocking {
        val invalid = Uri.fromFile(File(context.cacheDir, "pasta_inexistente/backup.sqlite"))
        assertTrue(runCatching { BackupManager(context, db, DB_NAME).export(invalid) }.isFailure)
    }

    private fun SQLiteDatabase.text(sql: String): String =
        rawQuery(sql, null).use { it.moveToFirst(); it.getString(0) }

    private companion object {
        const val DB_NAME = "teste_backup"
    }
}
