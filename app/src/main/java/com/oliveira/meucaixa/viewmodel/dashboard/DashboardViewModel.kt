package com.oliveira.meucaixa.viewmodel.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.model.util.TimePeriod
import com.oliveira.meucaixa.model.util.toSummary
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class DashboardViewModel(
    application: Application,
    private val userId: Long,
    private val saleRepository: SaleRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        SaleRepository(AppDatabase.getDatabase(application).saleDao())
    )

    /** Vendas de hoje; o dia é recalculado sempre que a tela volta a observar. */
    val uiState: StateFlow<UiState<SalesSummary>> =
        flow { emitAll(saleRepository.observeSales(userId, TimePeriod.dayOf())) }
            .map { it.toSummary() }
            .stateInUi(viewModelScope, "Não foi possível carregar as vendas de hoje.") { it.count == 0 }

    // region TODO(Etapa 5): ponte para o Fragment em Java; remover e observar uiState.
    fun getSalesForDay(startOfDay: Long, endOfDay: Long): LiveData<List<Sale>> =
        saleRepository.observeSales(userId, TimePeriod(startOfDay, endOfDay)).asLiveData()
    // endregion
}
