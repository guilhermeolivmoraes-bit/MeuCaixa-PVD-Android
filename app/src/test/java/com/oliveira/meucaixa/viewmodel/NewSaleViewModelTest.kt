package com.oliveira.meucaixa.viewmodel

import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.repository.TransactionRunner
import com.oliveira.meucaixa.model.service.SaleService
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel.CheckoutState
import java.math.BigDecimal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.`when`

class NewSaleViewModelTest : ViewModelTestBase() {

    private val pao = Product(id = 1, name = "Pão", price = BigDecimal("3.50"), stock = 2.0)

    private fun viewModel() = NewSaleViewModel(application, USER, productService, saleService)

    private suspend fun cadastrarPao() {
        `when`(productDao.findById(1, USER)).thenReturn(pao)
        `when`(recipeDao.findIngredientsForProduct(1)).thenReturn(emptyList())
    }

    @Test
    fun `ponte da mensagem de erro vem preenchida sem observador`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        assertNull(viewModel.checkoutErrorMessage.value)
        viewModel.addItemToCart(pao, 5.0)

        // Reproduz o NewSaleFragment: lê a mensagem com getValue() dentro do observador de estado.
        val lidas = mutableListOf<String?>()
        viewModel.checkoutState.observeForever {
            if (it == CheckoutState.ERROR) {
                lidas += viewModel.checkoutErrorMessage.value
                viewModel.resetCheckoutState()
            }
        }
        viewModel.saveCompleteSale(BigDecimal.TEN, BigDecimal.ZERO)

        assertEquals(listOf<String?>("Estoque insuficiente para o produto: Pão"), lidas)
        assertNull(viewModel.checkoutErrorMessage.value)
        assertEquals(CheckoutState.IDLE, viewModel.checkoutState.value)
    }

    @Test
    fun `erro preserva o carrinho`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        viewModel.addItemToCart(pao, 5.0)

        viewModel.checkout()

        assertTrue(viewModel.checkout.value is UiState.Error)
        assertEquals(5.0, viewModel.getCartItemsAsList().single().quantity, 0.0)
    }

    @Test
    fun `falha tecnica mostra mensagem em portugues`() = runTest {
        `when`(productDao.findById(1, USER)).thenThrow(RuntimeException("SQLITE_IOERR"))
        val viewModel = viewModel()
        viewModel.addItemToCart(pao, 1.0)

        viewModel.checkout()

        assertEquals(
            UiState.Error("Não foi possível concluir a venda. Nada foi gravado."),
            viewModel.checkout.value
        )
    }

    @Test
    fun `sucesso limpa o carrinho e ignora o total enviado pela tela`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        val estados = viewModel.checkoutState.observed()
        viewModel.addItemToCart(pao, 1.0)
        viewModel.addItemToCart(pao, 1.0)

        viewModel.saveCompleteSale(BigDecimal("999"), BigDecimal.ZERO)

        assertEquals(CheckoutState.SUCCESS, estados.last())
        assertTrue(viewModel.getCartItemsAsList().isEmpty())
        assertEquals(BigDecimal("7.00"), callsTo(saleDao, "insertSale").single().getArgument<Sale>(0).totalPrice)
    }

    @Test
    fun `toque repetido durante o fechamento nao duplica a venda`() = runTest {
        val liberar = CompletableDeferred<Unit>()
        cadastrarPao()
        val viewModel = NewSaleViewModel(
            application, USER, productService,
            SaleService(
                object : TransactionRunner {
                    override suspend fun <T> run(block: suspend () -> T): T {
                        liberar.await()
                        return block()
                    }
                },
                SaleRepository(saleDao),
                productDao, ingredientDao, recipeDao
            )
        )
        viewModel.addItemToCart(pao, 1.0)

        viewModel.checkout()
        assertEquals(UiState.Loading, viewModel.checkout.value)
        viewModel.checkout()
        liberar.complete(Unit)

        assertEquals(1, callsTo(saleDao, "insertSale").size)
    }

    @Test
    fun `ponte entrega o produto uma unica vez`() = runTest {
        cadastrarPao()
        assertEquals(listOf<Product?>(pao), viewModel().getProductById(1).observed())
        assertTrue(callsTo(productDao, "getById").isEmpty())
    }

    @Test
    fun `busca passa por carregando resultado vazio e erro`() = runTest {
        `when`(productDao.getAvailable(USER)).thenReturn(flowOf(listOf(pao)))
        `when`(productDao.searchAvailableByName(USER, "%x%")).thenReturn(flowOf(emptyList()))
        `when`(productDao.searchAvailableByName(USER, "%!%")).thenReturn(flow { throw IllegalStateException("falha") })
        val viewModel = viewModel()
        val estados = collectStates(viewModel.searchState)

        listOf("", "x", "!").forEach(viewModel::setSearchQuery)

        assertEquals(
            listOf(
                UiState.Loading, UiState.Success(listOf(pao)), UiState.Empty,
                UiState.Error("Não foi possível buscar os produtos.")
            ),
            estados
        )
        assertTrue("A venda não usa a lista que inclui zerados", callsTo(productDao, "getAll").isEmpty())
    }
}
