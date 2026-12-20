package com.oliveira.meucaixa.viewmodel.common

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data object Empty : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
}

/** Mantém a consulta ativa durante uma rotação de tela. */
private const val STOP_TIMEOUT_MS = 5_000L

/** Converte uma consulta observável em estado de tela; uma falha vira [UiState.Error]. */
internal fun <T> Flow<T>.stateInUi(
    scope: CoroutineScope,
    errorMessage: String,
    isEmpty: (T) -> Boolean
): StateFlow<UiState<T>> =
    map { if (isEmpty(it)) UiState.Empty else UiState.Success(it) }
        .catch { e ->
            Log.e("UiState", errorMessage, e)
            emit(UiState.Error(errorMessage))
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
