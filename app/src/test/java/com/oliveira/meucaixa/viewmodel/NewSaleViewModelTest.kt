package com.oliveira.meucaixa.viewmodel

import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.repository.TransactionRunner
import com.oliveira.meucaixa.model.service.SaleService
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel
import java.math.BigDecimal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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

    private fun NewSaleViewModel.incluirPao(vezes: Int) = repeat(vezes) { addProduct(1) }

    @Test
    fun `erro mostra a regra e some quando a pessoa fecha o aviso`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        viewModel.incluirPao(3)
        viewModel.checkout()
        assertEquals(UiState.Error("Estoque insuficiente para o produto: Pão"), viewModel.checkout.value)

        viewModel.resetCheckoutState()
        assertEquals(UiState.Empty, viewModel.checkout.value)
    }

    @Test
    fun `erro preserva o carrinho`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        viewModel.incluirPao(5)

        viewModel.checkout()

        assertTrue(viewModel.checkout.value is UiState.Error)
        assertEquals(5.0, viewModel.cart.value.items.single().quantity, 0.0)
    }

    @Test
    fun `falha tecnica mostra mensagem em portugues`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        viewModel.addProduct(1)
        `when`(productDao.findById(1, USER)).thenThrow(RuntimeException("SQLITE_IOERR"))

        viewModel.checkout()

        assertEquals(
            UiState.Error("Não foi possível concluir a venda. Nada foi gravado."),
            viewModel.checkout.value
        )
    }

    @Test
    fun `sucesso limpa o carrinho e grava o total exibido`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        viewModel.incluirPao(2)
        val totalExibido = viewModel.cart.value.total

        viewModel.checkout()

        assertEquals(UiState.Success(Unit), viewModel.checkout.value)
        assertTrue(viewModel.cart.value.items.isEmpty())
        assertEquals(BigDecimal("7.00"), totalExibido)
        assertEquals(totalExibido, callsTo(saleDao, "insertSale").single().getArgument<Sale>(0).totalPrice)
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
        viewModel.addProduct(1)

        viewModel.checkout()
        assertEquals(UiState.Loading, viewModel.checkout.value)
        viewModel.checkout()
        liberar.complete(Unit)

        assertEquals(1, callsTo(saleDao, "insertSale").size)
    }

    @Test
    fun `carrinho publica cada mudanca com o total`() = runTest {
        cadastrarPao()
        val viewModel = viewModel()
        val totais = collectStates(viewModel.cart)

        viewModel.addProduct(1)
        viewModel.increaseQuantity(1)
        viewModel.decreaseQuantity(1)
        viewModel.decreaseQuantity(1)
        viewModel.addProduct(1)
        viewModel.removeFromCart(1)

        assertEquals(
            listOf("0.00", "3.50", "7.00", "3.50", "0.00", "3.50", "0.00"), totais.map { it.total.toPlainString() }
        )
    }

    @Test
    fun `produto zerado inexistente ou com falha avisa e nao entra no carrinho`() = runTest {
        `when`(productDao.findById(2, USER)).thenReturn(Product(id = 2, name = "Bolo", stock = 0.0))
        `when`(productDao.findById(3, USER)).thenThrow(RuntimeException("SQLITE_IOERR"))
        val viewModel = viewModel()
        val avisos = collectEvents(viewModel.messages)

        listOf(2L, 3L, 404L).forEach(viewModel::addProduct)

        val falha = "Não foi possível incluir o produto. Tente novamente."
        assertEquals(listOf("Produto sem estoque: Bolo", falha, falha), avisos)
        assertTrue(viewModel.cart.value.items.isEmpty())
    }

    @Test
    fun `carrinho vazio nao gera venda`() = runTest {
        val viewModel = viewModel()
        viewModel.checkout()
        assertEquals(UiState.Empty, viewModel.checkout.value)
        assertTrue(callsTo(saleDao, "insertSale").isEmpty())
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
