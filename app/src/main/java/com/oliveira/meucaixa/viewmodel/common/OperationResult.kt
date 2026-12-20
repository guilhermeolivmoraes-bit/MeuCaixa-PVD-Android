package com.oliveira.meucaixa.viewmodel.common

import android.util.Log
import com.oliveira.meucaixa.model.service.BusinessRuleException
import kotlinx.coroutines.CancellationException

/** Resultado de uma gravação, com a mensagem a exibir ao operador (RNF01). */
sealed interface OperationResult {
    val message: String

    data class Success(override val message: String) : OperationResult
    data class Error(override val message: String) : OperationResult
}

/**
 * Executa [block] e traduz o desfecho. Regras de negócio violadas mostram a própria mensagem;
 * qualquer outra falha mostra [errorMessage], sem expor detalhes técnicos.
 */
internal suspend fun runOperation(
    successMessage: String,
    errorMessage: String,
    block: suspend () -> Unit
): OperationResult = try {
    block()
    OperationResult.Success(successMessage)
} catch (e: CancellationException) {
    throw e
} catch (e: BusinessRuleException) {
    OperationResult.Error(e.message)
} catch (e: Exception) {
    Log.e("OperationResult", errorMessage, e)
    OperationResult.Error(errorMessage)
}
