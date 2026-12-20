package com.oliveira.meucaixa.model.manager

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BackupManager {

    private const val TAG = "BackupManager"
    private const val DATABASE_NAME = "meu_caixa_database"

    // Arquivos do Write-Ahead Logging, que podem conter dados ainda não gravados no arquivo principal.
    private val WAL_SUFFIXES = listOf("-wal", "-shm")

    /** Copia o banco para a pasta de documentos do app. Retorna false se a cópia falhar. */
    suspend fun exportDatabase(context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val dbFile = context.getDatabasePath(DATABASE_NAME)
            if (!dbFile.exists()) {
                Log.e(TAG, "Arquivo do banco não existe.")
                return@withContext false
            }

            val exportDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "MeuCaixaBackups"
            )
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val backupFile = File(exportDir, "backup_$timestamp.sqlite")

            dbFile.copyTo(backupFile, overwrite = true)
            WAL_SUFFIXES.forEach { suffix ->
                val source = File(dbFile.path + suffix)
                if (source.exists()) {
                    source.copyTo(File(backupFile.path + suffix), overwrite = true)
                }
            }

            Log.d(TAG, "Backup criado em: ${backupFile.absolutePath}")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Erro ao exportar o banco", e)
            false
        } catch (e: SecurityException) {
            Log.e(TAG, "Sem permissão para exportar o banco", e)
            false
        }
    }
}
