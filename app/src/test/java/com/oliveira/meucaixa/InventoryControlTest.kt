package com.oliveira.meucaixa

import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.service.SaleService
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.`when`

class InventoryControlTest {

    private val saleDao = daoMock<SaleDao>()
    private val productDao = daoMock<ProductDao>()
    private val ingredientDao = daoMock<IngredientDao>()
    private val recipeDao = daoMock<ProductIngredientDao>()
    private val saleService = SaleService(
        ImmediateTransactionRunner(), SaleRepository(saleDao), productDao, ingredientDao, recipeDao
    )

    private fun callsTo(mock: Any, method: String) =
        mockingDetails(mock).invocations.filter { it.method.name == method }

    @Test
    fun testSaleReducesProductStock() = runTest {
        val product = Product(id = 100, name = "Refrigerante", stock = 10.0, isOwnProduction = false)
        `when`(productDao.findById(100, USER)).thenReturn(product)
        `when`(recipeDao.findIngredientsForProduct(100)).thenReturn(emptyList())

        saleService.processCheckout(
            USER, listOf(SaleItem(0, 100, "Refrigerante", BigDecimal("10.0"), BigDecimal("5.0"), 2.0))
        )

        val updated = callsTo(productDao, "update").single().getArgument<Product>(0)
        assertEquals(8.0, updated.stock, 0.001)
    }

    @Test
    fun testSaleReducesIngredientStockForOwnProduction() = runTest {
        val bolo = Product(id = 200, name = "Bolo", stock = 5.0, isOwnProduction = true)
        val farinha = Ingredient(
            id = 300, name = "Farinha de Trigo", packagePrice = BigDecimal("5.0"),
            packageQuantity = 1.0, currentStock = 2.0
        )
        `when`(productDao.findById(200, USER)).thenReturn(bolo)
        `when`(recipeDao.findIngredientsForProduct(200))
            .thenReturn(listOf(ProductIngredient(200, 300, 0.5)))
        `when`(ingredientDao.getIngredientById(300)).thenReturn(farinha)

        saleService.processCheckout(
            USER, listOf(SaleItem(0, 200, "Bolo", BigDecimal("20.0"), BigDecimal.ZERO, 2.0))
        )

        // 1. Estoque do bolo: 5 - 2 = 3
        assertEquals(3.0, callsTo(productDao, "update").single().getArgument<Product>(0).stock, 0.001)
        // 2. Estoque da farinha: 2 kg - (0,5 kg x 2) = 1 kg
        val updated = callsTo(ingredientDao, "update").single().getArgument<Ingredient>(0)
        assertEquals(1.0, updated.currentStock, 0.001)
        // 3. Custo unitário: 0,5 kg x R$ 5,00/kg = R$ 2,50
        val saved = callsTo(saleDao, "insertSaleItems").single().getArgument<List<SaleItem>>(0)
        assertEquals(2.50, saved[0].costPrice!!.toDouble(), 0.001)
    }

    @Test
    fun testSaleWithInsufficientStockIsCancelled() = runTest {
        `when`(productDao.findById(100, USER)).thenReturn(Product(id = 100, stock = 1.0))

        // RF12: saldo negativo cancela a venda inteira e informa o operador
        val result = runCatching {
            saleService.processCheckout(
                USER, listOf(SaleItem(0, 100, "Produto", BigDecimal("10.0"), BigDecimal("5.0"), 5.0))
            )
        }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(callsTo(productDao, "update").isEmpty())
        assertTrue(callsTo(saleDao, "insertSaleItems").isEmpty())
    }

    private companion object {
        const val USER = 1L
    }
}
