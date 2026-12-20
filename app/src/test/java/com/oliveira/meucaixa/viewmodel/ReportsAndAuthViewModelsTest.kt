package com.oliveira.meucaixa.viewmodel

import android.net.Uri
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
import com.oliveira.meucaixa.viewmodel.auth.AuthEvent
import com.oliveira.meucaixa.viewmodel.auth.AuthViewModel
import com.oliveira.meucaixa.viewmodel.auth.LoginMode
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.dashboard.DashboardViewModel
import com.oliveira.meucaixa.viewmodel.sales.PeriodReport
import com.oliveira.meucaixa.viewmodel.sales.ReportsData
import com.oliveira.meucaixa.viewmodel.sales.ReportsViewModel
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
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

    private fun dashboard(sales: Flow<List<Sale>> = vendas(), exportBackup: suspend (Uri) -> Unit = {}) =
        DashboardViewModel(application, USER, SaleRepository(saleDaoWith(sales)), exportBackup)

    init {
        `when`(userDao.getLastUser()).thenReturn(flowOf(null))
    }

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
    fun `backup informa sucesso ou falha e nao roda duas vezes`() = runTest {
        val liberar = CompletableDeferred<Unit>()
        var exportacoes = 0
        val viewModel = dashboard { exportacoes++; liberar.await() }
        val resultados = collectEvents(viewModel.backupResults)

        viewModel.exportTo(mock(Uri::class.java))
        viewModel.exportTo(mock(Uri::class.java))
        assertEquals(true, viewModel.isExporting.value)
        liberar.complete(Unit)

        assertEquals(1, exportacoes)
        assertEquals(false, viewModel.isExporting.value)
        assertEquals(listOf<OperationResult>(OperationResult.Success("Backup salvo com sucesso!")), resultados)

        val comErro = dashboard { throw IOException("ENOSPC") }
        comErro.exportTo(mock(Uri::class.java))
        assertEquals(
            listOf<OperationResult>(
                OperationResult.Error("Não foi possível salvar o backup. Tente novamente ou escolha outro local.")
            ),
            collectEvents(comErro.backupResults)
        )
    }

    @Test
    fun `relatorio separa dia e mes com lucro em BigDecimal`() = runTest {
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
    }

    @Test
    fun `login grava a sessao ou informa a falha`() = runTest {
        `when`(userDao.findUser("Ana", "01/01/2000")).thenReturn(User(id = 7))
        val viewModel = auth()
        val eventos = collectEvents(viewModel.events)

        viewModel.login("Ana", "02/02/2002")
        viewModel.login("Ana", "01/01/2000")

        assertEquals(
            listOf(AuthEvent.Failure("Usuário ou data de nascimento inválidos"), AuthEvent.LoggedIn), eventos
        )
        verify(session).saveLoggedInUserId(7)
    }

    @Test
    fun `cadastro grava a sessao e avisa a tela`() = runTest {
        val viewModel = auth()
        val eventos = collectEvents(viewModel.events)

        viewModel.signUp("Ana", "01/01/2000")

        assertEquals(listOf<AuthEvent>(AuthEvent.SignedUp("Ana")), eventos)
        verify(session).saveLoggedInUserId(1)
    }

    @Test
    fun `falha do banco no login e no cadastro vira aviso e libera o botao`() = runTest {
        `when`(userDao.findUser("Ana", "01/01/2000")).thenThrow(RuntimeException("SQLITE_IOERR"))
        val login = auth()
        val cadastro = AuthViewModel(application, session, UserRepository(failingInsert()))
        val eventos = collectEvents(login.events)
        val eventosCadastro = collectEvents(cadastro.events)

        login.login("Ana", "01/01/2000")
        cadastro.signUp("Ana", "01/01/2000")

        assertEquals(listOf<AuthEvent>(AuthEvent.Failure("Não foi possível entrar. Tente novamente.")), eventos)
        assertEquals(
            listOf<AuthEvent>(AuthEvent.Failure("Não foi possível concluir o cadastro. Tente novamente.")),
            eventosCadastro
        )
        assertEquals(false, login.isSubmitting.value || cadastro.isSubmitting.value)
        verifyNoInteractions(session)
    }

    private fun failingInsert() = object : UserDao {
        override suspend fun insert(user: User): Long = throw IllegalStateException("disco cheio")
        override suspend fun findUser(fullName: String?, birthDate: String?): User? = null
        override fun getLastUser(): Flow<User?> = flowOf(null)
    }

    @Test
    fun `toque repetido no cadastro cria um unico usuario`() = runTest {
        val liberar = CompletableDeferred<Unit>()
        var gravados = 0
        val dao = object : UserDao by failingInsert() {
            override suspend fun insert(user: User): Long {
                liberar.await()
                return (++gravados).toLong()
            }
        }
        val viewModel = AuthViewModel(application, session, UserRepository(dao))

        viewModel.signUp("Ana", "01/01/2000")
        assertEquals(true, viewModel.isSubmitting.value)
        viewModel.signUp("Ana", "01/01/2000")
        liberar.complete(Unit)

        assertEquals(1, gravados)
    }

    @Test
    fun `login sauda o ultimo usuario ate a pessoa trocar`() = runTest {
        `when`(userDao.getLastUser()).thenReturn(flowOf(User(fullName = "Ana")))
        val viewModel = auth()
        val modos = collectStates(viewModel.loginMode)

        viewModel.switchUser()

        assertEquals(
            listOf(
                UiState.Loading, UiState.Success(LoginMode.KnownUser("Ana")),
                UiState.Success(LoginMode.FullForm(showSignUpPrompt = false))
            ),
            modos
        )
    }

    @Test
    fun `sem usuario oferece cadastro e falha de leitura vira erro`() = runTest {
        `when`(userDao.getLastUser()).thenReturn(flowOf(null))
        assertEquals(
            UiState.Success(LoginMode.FullForm(showSignUpPrompt = true)), collectStates(auth().loginMode).last()
        )
        `when`(userDao.getLastUser()).thenReturn(flow { throw IllegalStateException() })
        assertEquals(
            UiState.Error("Não foi possível carregar o último usuário."), collectStates(auth().loginMode).last()
        )
    }
}
