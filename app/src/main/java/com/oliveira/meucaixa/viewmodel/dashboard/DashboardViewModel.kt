package com.oliveira.meucaixa.viewmodel.dashboard

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.manager.BackupManager
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.model.util.TimePeriod
import com.oliveira.meucaixa.model.util.toSummary
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class DashboardViewModel(
    application: Application,
    private val userId: Long,
    private val saleRepository: SaleRepository,
    private val exportBackup: suspend (Uri) -> Unit
) : AndroidViewModel(application) {

    private constructor(application: Application, db: AppDatabase) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        SaleRepository(db.saleDao()),
        BackupManager(application, db)::export
    )

    constructor(application: Application) : this(application, AppDatabase.getDatabase(application))

    /** Vendas de hoje; o dia é recalculado sempre que a tela volta a observar. */
    val uiState: StateFlow<UiState<SalesSummary>> =
        flow { emitAll(saleRepository.observeSales(userId, TimePeriod.dayOf())) }
            .map { it.toSummary() }
            .stateInUi(viewModelScope, "Não foi possível carregar as vendas de hoje.") { it.count == 0 }

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val backupChannel = Channel<OperationResult>(Channel.BUFFERED)
    val backupResults: Flow<OperationResult> = backupChannel.receiveAsFlow()

    /** Grava a cópia de segurança no arquivo escolhido pelo usuário (RF16). */
    fun exportTo(destination: Uri) {
        if (_isExporting.value) return
        _isExporting.value = true
        viewModelScope.launch {
            val result = runOperation(
                "Backup salvo com sucesso!",
                "Não foi possível salvar o backup. Tente novamente ou escolha outro local."
            ) { exportBackup(destination) }
            _isExporting.value = false
            backupChannel.send(result)
        }
    }
}
