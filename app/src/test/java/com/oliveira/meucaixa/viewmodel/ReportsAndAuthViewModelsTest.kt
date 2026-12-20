package com.oliveira.meucaixa.viewmodel

import com.oliveira.meucaixa.daoMock
import com.oliveira.meucaixa.model.dao.ReportsDao
import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.dao.UserDao
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SoldItemAmounts
import com.oliveira.meucaixa.model.entity.User
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.ReportsRepository
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.repository.UserRepository
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.model.util.TimePeriod
import com.oliveira.meucaixa.viewmodel.auth.AuthViewModel
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.dashboard.DashboardViewModel
import com.oliveira.meucaixa.viewmodel.sales.PeriodReport
import com.oliveira.meucaixa.viewmodel.sales.ReportsData
import com.oliveira.meucaixa.viewmodel.sales.ReportsViewModel
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class ReportsAndAuthViewModelsTest : ViewModelTestBase() {

    private val userDao = daoMock<UserDao>()
    private val session = mock(SessionManager::class.java)
    private val day = TimePeriod.dayOf()
    private val month = TimePeriod.monthOf()

    private fun vendas(vararg totais: String) = flowOf(totais.map { Sale(totalPrice = BigDecimal(it)) })

    private fun saleDaoWith(daySales: Flow<List<Sale>>, monthSales: Flow<List<Sale>> = daySales) =
        daoMock<SaleDao>().also {
            `when`(it.getSalesForPeriod(USER, month.start, month.end)).thenReturn(monthSales)
            `when`(it.getSalesForPeriod(USER, day.start, day.end)).thenReturn(daySales)
        }

    private fun dashboard(sales: Flow<List<Sale>>) =
        DashboardViewModel(application, USER, SaleRepository(saleDaoWith(sales)))

    private fun auth() = AuthViewModel(application, session, UserRepository(userDao))

    @Test
    fun `dashboard soma as vendas do dia`() = runTest {
        val states = collectStates(dashboard(vendas("10.50", "0.10")).uiState)
        assertEquals(UiState.Success(SalesSummary(BigDecimal("10.60"), 2)), states.last())
    }

    @Test
    fun `dashboard sem vendas fica vazio e falha vira erro`() = runTest {
        assertEquals(UiState.Empty, collectStates(dashboard(vendas()).uiState).last())
        assertEquals(
            UiState.Error("Não foi possível carregar as vendas de hoje."),
            collectStates(dashboard(flow { throw IllegalStateException() }).uiState).last()
        )
    }

    @Test
    fun `relatorio separa dia e mes e a ponte devolve o mesmo lucro em BigDecimal`() = runTest {
        val reportsDao = daoMock<ReportsDao>()
        val item = SoldItemAmounts(BigDecimal("3.50"), BigDecimal("1.20"), 3.0)
        `when`(reportsDao.getSoldItemAmounts(USER, month.start, month.end)).thenReturn(flowOf(listOf(item, item)))
        `when`(reportsDao.getSoldItemAmounts(USER, day.start, day.end)).thenReturn(flowOf(listOf(item)))
        // No dia 1º o período do mês começa junto com o do dia, mas os fins continuam diferentes.
        val viewModel = ReportsViewModel(
            application, USER,
            SaleRepository(saleDaoWith(vendas("10.50"), vendas("10.50", "10.50"))), ReportsRepository(reportsDao)
        )

        assertEquals(
            UiState.Success(
                ReportsData(
                    day = PeriodReport(SalesSummary(BigDecimal("10.50"), 1), BigDecimal("6.90")),
                    month = PeriodReport(SalesSummary(BigDecimal("21.00"), 2), BigDecimal("13.80"))
                )
            ),
            collectStates(viewModel.uiState).last()
        )
        assertEquals(listOf(BigDecimal("6.90")), viewModel.getNetProfitForDay(day.start, day.end).observed())
    }

    @Test
    fun `login grava a sessao ou informa a falha`() = runTest {
        `when`(userDao.getLastUser()).thenReturn(flowOf(null))
        `when`(userDao.findUser("Ana", "01/01/2000")).thenReturn(User(id = 7))
        val certo = mock(AuthViewModel.LoginCallback::class.java)
        val errado = mock(AuthViewModel.LoginCallback::class.java)
        val viewModel = auth()

        viewModel.login("Ana", "01/01/2000", certo)
        viewModel.login("Ana", "02/02/2002", errado)

        verify(certo).onSuccess()
        verify(errado).onFailure()
        verify(session).saveLoggedInUserId(7)
        assertEquals(UiState.Empty, collectStates(viewModel.lastUserName).last())
    }

    @Test
    fun `cadastro grava a sessao e avisa a tela`() = runTest {
        `when`(userDao.getLastUser()).thenReturn(flowOf(User(fullName = "Ana")))
        val viewModel = auth()
        var avisado = false

        viewModel.signUp("Ana", "01/01/2000") { avisado = true }

        assertEquals(true, avisado)
        verify(session).saveLoggedInUserId(1)
        assertEquals(UiState.Success("Ana"), collectStates(viewModel.lastUserName).last())
    }
}
