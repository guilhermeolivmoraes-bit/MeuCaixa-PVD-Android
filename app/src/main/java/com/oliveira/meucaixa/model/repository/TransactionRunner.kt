package com.oliveira.meucaixa.model.repository

import androidx.room.withTransaction

/** Executa um bloco de forma atômica. Abstrai o Room para permitir testes locais das regras. */
interface TransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}

/** Desfaz todas as gravações do bloco se ele lançar exceção. */
class RoomTransactionRunner(private val db: AppDatabase) : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction(block)
}
