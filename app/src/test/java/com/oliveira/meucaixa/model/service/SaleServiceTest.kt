package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.ImmediateTransactionRunner
import com.oliveira.meucaixa.daoMock
import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.repository.SaleRepository
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class SaleServiceTest {

    private val saleDao = daoMock<SaleDao>()
    private val productDao = daoMock<ProductDao>()
    private val ingredientDao = daoMock<IngredientDao>()
    private val recipeDao = daoMock<ProductIngredientDao>()

    private fun service() = SaleService(
        ImmediateTransactionRunner(), SaleRepository(saleDao), productDao, ingredientDao, recipeDao
    )

    private suspend fun cadastrar(product: Product) =
        `when`(productDao.findById(product.id, USER)).thenReturn(product)

    private suspend fun cadastrarInsumo(ingredient: Ingredient, productId: Long, usado: Double) {
        `when`(ingredientDao.getIngredientById(ingredient.id)).thenReturn(ingredient)
        `when`(recipeDao.findIngredientsForProduct(productId))
            .thenReturn(listOf(ProductIngredient(productId, ingredient.id, usado)))
    }

    private fun item(quantidade: Double, produto: Long = 1) =
        SaleItem(0, produto, "Pão", BigDecimal("3.50"), BigDecimal.ZERO, quantidade)

    private suspend fun SaleService.vender(vararg items: SaleItem) =
        processCheckout(USER, items.toList())

    private suspend fun erroAoVender(service: SaleService, item: SaleItem): String {
        try {
            service.vender(item)
        } catch (e: IllegalStateException) {
            return e.message.orEmpty()
        }
        fail("A venda deveria ter sido cancelada")
        return ""
    }

    @Test
    fun `baixa exata de insumo chega a zero`() = runTest {
        cadastrar(Product(id = 1, stock = 3.0, isOwnProduction = true))
        val polvilho = Ingredient(id = 9, packagePrice = BigDecimal("12.00"), packageQuantity = 1.0, currentStock = 0.3)
        cadastrarInsumo(polvilho, productId = 1, usado = 0.1)

        service().vender(item(3.0))

        assertEquals(0.0, polvilho.currentStock, 0.0)
    }

    @Test
    fun `baixa exata de produto por peso chega a zero mesmo com residuo de Double`() = runTest {
        // 0.8999999999999999: saldo que a subtração em Double deixava gravado.
        val queijo = Product(id = 1, stock = 0.8999999999999999, costPrice = BigDecimal("20.00"))
        cadastrar(queijo)

        service().vender(item(0.9))

        assertEquals(0.0, queijo.stock, 0.0)
    }

    @Test
    fun `um milesimo acima do estoque e recusado`() = runTest {
        cadastrar(Product(id = 1, name = "Queijo", stock = 0.3))
        assertTrue(erroAoVender(service(), item(0.301)).contains("Estoque insuficiente para o produto: Queijo"))
        verifyNoInteractions(saleDao)
    }

    @Test
    fun `insumo insuficiente cancela a venda`() = runTest {
        cadastrar(Product(id = 1, name = "Pão", stock = 10.0, isOwnProduction = true))
        cadastrarInsumo(Ingredient(id = 9, name = "Óleo", packageQuantity = 900.0, currentStock = 150.0), 1, 100.0)

        val mensagem = erroAoVender(service(), item(2.0))

        assertEquals("Estoque insuficiente do insumo \"Óleo\" para produzir \"Pão\".", mensagem)
        verifyNoInteractions(saleDao)
    }

    @Test
    fun `produto inexistente cancela a venda`() = runTest {
        assertTrue(erroAoVender(service(), item(1.0, produto = 404)).contains("não encontrado"))
        verifyNoInteractions(saleDao)
    }

    @Test
    fun `grava total em centavos e snapshot de custo com insumos`() = runTest {
        cadastrar(Product(id = 1, stock = 20.0, isOwnProduction = true, costPrice = BigDecimal("99.00")))
        cadastrarInsumo(
            Ingredient(id = 9, packagePrice = BigDecimal("7.20"), packageQuantity = 900.0, currentStock = 900.0),
            productId = 1, usado = 100.0
        )

        service().vender(item(3.0))

        val chamadas = mockingDetails(saleDao).invocations.toList()
        val venda = chamadas.first { it.method.name == "insertSale" }.getArgument<Sale>(0)
        val itens = chamadas.first { it.method.name == "insertSaleItems" }.getArgument<List<SaleItem>>(0)
        assertEquals(BigDecimal("10.50"), venda.totalPrice)
        assertEquals(BigDecimal("2.40"), venda.totalCost)
        assertEquals(SALE_ID, itens.single().saleId)
        // Produção própria ignora o custo de aquisição.
        assertEquals(BigDecimal("0.80"), itens.single().costPrice)
    }

    @Test
    fun `total e custo da venda somam os itens e arredondam so no final`() = runTest {
        cadastrar(Product(id = 1, stock = 1.0, costPrice = BigDecimal("20.00")))
        cadastrar(Product(id = 2, stock = 9.0, costPrice = BigDecimal("0.99")))
        val queijo = SaleItem(0, 1, "Queijo", BigDecimal("39.90"), BigDecimal.ZERO, 0.333)
        val bala = SaleItem(0, 2, "Bala", BigDecimal("1.99"), BigDecimal.ZERO, 3.0)

        service().vender(queijo, bala)

        val venda = mockingDetails(saleDao).invocations.first { it.method.name == "insertSale" }.getArgument<Sale>(0)
        // 13,2867 + 5,97 = 19,2567 e 6,66 + 2,97 = 9,63
        assertEquals(BigDecimal("19.26"), venda.totalPrice)
        assertEquals(BigDecimal("9.63"), venda.totalCost)
    }

    private companion object {
        const val USER = 1L
        const val SALE_ID = 1L
    }
}
