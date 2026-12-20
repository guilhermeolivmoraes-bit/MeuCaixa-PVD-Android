package com.oliveira.meucaixa

import com.oliveira.meucaixa.model.repository.TransactionRunner

/** Executa o bloco diretamente; o rollback real é verificado no teste instrumentado. */
class ImmediateTransactionRunner : TransactionRunner {
    override suspend fun <T> run(block: suspend () -> T): T = block()
}
