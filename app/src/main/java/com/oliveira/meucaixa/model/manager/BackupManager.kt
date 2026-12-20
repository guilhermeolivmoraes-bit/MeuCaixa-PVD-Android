package com.oliveira.meucaixa.model.manager

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.room.withTransaction
import com.oliveira.meucaixa.model.repository.AppDatabase
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Exporta o banco para um único arquivo, escolhido pelo usuário (RF16). */
class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val databaseName: String = AppDatabase.DATABASE_NAME
) {

    /**
     * Grava em [destination] uma cópia íntegra do banco. Uma vez iniciada, termina mesmo que a
     * tela seja fechada, para não deixar um arquivo pela metade.
     *
     * @throws Exception se a cópia não puder ser gravada ou conferida; o destino é removido.
     */
    suspend fun export(destination: Uri): Unit = withContext(Dispatchers.IO + NonCancellable) {
        val workDir = File(context.cacheDir, "backup").apply { deleteRecursively() }
        try {
            if (!workDir.mkdirs()) throw IOException("Pasta temporária indisponível")
            val copy = File(workDir, "backup.sqlite")
            copyDatabase(copy)
            consolidate(copy)
            write(copy, destination)
        } finally {
            workDir.deleteRecursively()
        }
    }

    /** A transação impede gravações durante a cópia, então o banco e o WAL saem do mesmo instante. */
    private suspend fun copyDatabase(copy: File) = db.withTransaction {
        val source = context.getDatabasePath(databaseName)
        source.copyTo(copy)
        val wal = File(source.path + WAL_SUFFIX)
        if (wal.exists()) wal.copyTo(File(copy.path + WAL_SUFFIX))
    }

    /** Incorpora o WAL ao arquivo principal da cópia e confere a integridade. */
    private fun consolidate(copy: File) {
        val expectedVersion = db.openHelper.readableDatabase.version
        SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
            database.pragma("wal_checkpoint(TRUNCATE)")
            database.pragma("journal_mode=DELETE")
            val integrity = database.pragma("integrity_check")
            if (integrity != "ok" || database.version != expectedVersion) {
                throw IOException("Cópia inválida: $integrity, versão ${database.version}")
            }
        }
        val wal = File(copy.path + WAL_SUFFIX)
        if (wal.length() > 0) throw IOException("O WAL não foi incorporado à cópia")
    }

    private fun SQLiteDatabase.pragma(command: String): String =
        rawQuery("PRAGMA $command", null).use { if (it.moveToFirst()) it.getString(0) else "" }

    private fun write(copy: File, destination: Uri) {
        val resolver = context.contentResolver
        try {
            val output = resolver.openOutputStream(destination, "wt") ?: throw IOException("Destino indisponível")
            output.use { target -> copy.inputStream().use { it.copyTo(target) } }

            val written = resolver.openInputStream(destination) ?: throw IOException("Destino ilegível")
            if (!written.sha256().contentEquals(copy.inputStream().sha256())) {
                throw IOException("O arquivo gravado difere da cópia")
            }
        } catch (e: Exception) {
            deleteIncomplete(destination)
            throw e
        }
    }

    private fun InputStream.sha256(): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        DigestInputStream(this, digest).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (input.read(buffer) >= 0) Unit
        }
        return digest.digest()
    }

    /** Um arquivo incompleto poderia ser confundido com um backup válido. */
    private fun deleteIncomplete(destination: Uri) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, destination)
        } catch (e: Exception) {
            Log.w("BackupManager", "Não foi possível remover o backup incompleto", e)
        }
    }

    private companion object {
        const val WAL_SUFFIX = "-wal"
    }
}
