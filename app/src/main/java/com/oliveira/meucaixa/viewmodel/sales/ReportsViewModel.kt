package com.oliveira.meucaixa.viewmodel.sales

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.ReportsRepository
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.model.util.TimePeriod
import com.oliveira.meucaixa.model.util.toSummary
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

data class PeriodReport(val sales: SalesSummary, val netProfit: BigDecimal)

data class ReportsData(val day: PeriodReport, val month: PeriodReport)

class ReportsViewModel(
    application: Application,
    private val userId: Long,
    private val saleRepository: SaleRepository,
    private val reportsRepository: ReportsRepository
) : AndroidViewModel(application) {

    private constructor(application: Application, db: AppDatabase) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        SaleRepository(db.saleDao()),
        ReportsRepository(db.reportsDao())
    )

    constructor(application: Application) : this(application, AppDatabase.getDatabase(application))

    /** Dia e mês correntes, recalculados sempre que a tela volta a observar. */
    val uiState: StateFlow<UiState<ReportsData>> =
        flow {
            emitAll(combine(report(TimePeriod.dayOf()), report(TimePeriod.monthOf()), ::ReportsData))
        }.stateInUi(viewModelScope, "Não foi possível carregar os relatórios.") { it.month.sales.count == 0 }

    private fun report(period: TimePeriod): Flow<PeriodReport> = combine(
        saleRepository.observeSales(userId, period),
        reportsRepository.observeNetProfit(userId, period)
    ) { sales, profit -> PeriodReport(sales.toSummary(), profit) }

    // region TODO(Etapa 5): ponte para o Fragment em Java; remover e observar uiState.
    fun getSalesForDay(startOfDay: Long, endOfDay: Long): LiveData<List<Sale>> =
        saleRepository.observeSales(userId, TimePeriod(startOfDay, endOfDay)).asLiveData()

    fun getSalesForMonth(startOfMonth: Long, endOfMonth: Long): LiveData<List<Sale>> =
        saleRepository.observeSales(userId, TimePeriod(startOfMonth, endOfMonth)).asLiveData()

    fun getNetProfitForDay(startOfDay: Long, endOfDay: Long): LiveData<BigDecimal> =
        reportsRepository.observeNetProfit(userId, TimePeriod(startOfDay, endOfDay)).asLiveData()

    fun getNetProfitForMonth(startOfMonth: Long, endOfMonth: Long): LiveData<BigDecimal> =
        reportsRepository.observeNetProfit(userId, TimePeriod(startOfMonth, endOfMonth)).asLiveData()
    // endregion
}
