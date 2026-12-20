package com.oliveira.meucaixa.model.service

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.entity.User
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.repository.ReportsRepository
import com.oliveira.meucaixa.model.util.TimePeriod
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifica as transações com o Room real, em um banco em memória (não toca nos dados do app).
 *
 * Em aparelho com dados, não usar connectedAndroidTest, que desinstala o app ao terminar; instalar
 * com installDebug e installDebugAndroidTest e executar com "adb shell am instrument".
 */
@RunWith(AndroidJUnit4::class)
class CheckoutRoomTest {

    private lateinit var db: AppDatabase
    private lateinit var sales: SaleService
    private lateinit var products: ProductRepository
    private var userId = 0L
    private var flourId = 0L

    @Before
    fun setUp(): Unit = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        sales = SaleService(db)
        products = ProductRepository(db)
        userId = db.userDao().insert(User(fullName = "Teste", birthDate = "01/01/2000"))
        flourId = db.ingredientDao().insert(
            Ingredient(
                userId = userId, name = "Farinha", packagePrice = BigDecimal("12.00"),
                packageQuantity = 1.0, unitOfMeasure = "kg", currentStock = 0.3
            )
        )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun saveBread(stock: Double): Long {
        products.saveProductWithIngredients(
            Product(
                userId = userId, name = "Pão", price = BigDecimal("3.50"),
                stock = stock, unitType = "un", isOwnProduction = true
            ),
            listOf(ProductIngredient(0, flourId, 0.1))
        )
        return longQuery("SELECT MAX(id) FROM products")
    }

    private fun item(productId: Long, quantity: Double) =
        SaleItem(0, productId, "Pão", BigDecimal("3.50"), BigDecimal.ZERO, quantity)

    private suspend fun sellExpectingError(vararg items: SaleItem) {
        try {
            sales.processCheckout(userId, items.toList())
        } catch (e: IllegalStateException) {
            return
        }
        fail("A venda deveria ter sido cancelada")
    }

    private fun longQuery(sql: String): Long =
        db.query(sql, null).use { it.moveToFirst(); it.getLong(0) }

    private fun textQuery(sql: String): String =
        db.query(sql, null).use { it.moveToFirst(); it.getString(0) }

    private suspend fun flourStock() = db.ingredientDao().getIngredientById(flourId)!!.currentStock

    private suspend fun breadStock(id: Long) = db.productDao().findById(id, userId)!!.stock

    @Test
    fun vendaComEstoqueExatoGravaTudo() = runBlocking {
        val bread = saveBread(stock = 3.0)

        sales.processCheckout(userId, listOf(item(bread, 3.0)))

        assertEquals(0.0, breadStock(bread), 0.0)
        assertEquals(0.0, flourStock(), 0.0)
        assertEquals("10.50", textQuery("SELECT totalPrice FROM sales"))
        assertEquals("3.60", textQuery("SELECT totalCost FROM sales"))
        assertEquals("1.20", textQuery("SELECT costPrice FROM sale_items"))
        assertEquals(1, longQuery("SELECT COUNT(*) FROM sale_items si JOIN sales s ON s.id = si.saleId"))
    }

    @Test
    fun faltaDeInsumoDesfazABaixaDoProduto() = runBlocking {
        val bread = saveBread(stock = 10.0)

        sellExpectingError(item(bread, 4.0))

        assertEquals(10.0, breadStock(bread), 0.0)
        assertEquals(0.3, flourStock(), 0.0)
        assertEquals(0, longQuery("SELECT COUNT(*) FROM sales"))
    }

    @Test
    fun erroNoSegundoItemDesfazOPrimeiro() = runBlocking {
        val bread = saveBread(stock = 10.0)

        sellExpectingError(item(bread, 2.0), item(404, 1.0))

        assertEquals(10.0, breadStock(bread), 0.0)
        assertEquals(0.3, flourStock(), 0.0)
        assertEquals(0, longQuery("SELECT COUNT(*) FROM sales"))
        assertEquals(0, longQuery("SELECT COUNT(*) FROM sale_items"))
    }

    @Test
    fun atualizarProdutoSubstituiAReceita() = runBlocking {
        val bread = saveBread(stock = 1.0)
        val product = db.productDao().findById(bread, userId)!!
        product.price = BigDecimal("4.00")

        products.updateProductWithIngredients(product, listOf(ProductIngredient(0, flourId, 0.2)))

        val recipe = db.productIngredientDao().findIngredientsForProduct(bread)
        assertEquals(0.2, recipe.single().quantityUsed, 0.0)
        assertEquals("4.00", textQuery("SELECT product_price FROM products"))
    }

    @Test
    fun receitaInvalidaDesfazOCadastroDoProduto() = runBlocking {
        val saved = runCatching {
            products.saveProductWithIngredients(
                Product(userId = userId, name = "Bolo"),
                listOf(ProductIngredient(0, 999, 1.0))
            )
        }

        assertTrue("Insumo inexistente deveria violar a FK", saved.isFailure)
        assertEquals(0, longQuery("SELECT COUNT(*) FROM products"))
    }

    @Test
    fun lucroDoPeriodoUsaOsValoresDaVenda() = runBlocking {
        val bread = saveBread(stock = 3.0)
        val reports = ReportsRepository(db.reportsDao())
        assertEquals(BigDecimal("0.00"), reports.observeNetProfit(userId, TimePeriod.dayOf()).first())

        sales.processCheckout(userId, listOf(item(bread, 3.0)))

        // 3 x (3,50 - 1,20)
        assertEquals(BigDecimal("6.90"), reports.observeNetProfit(userId, TimePeriod.dayOf()).first())
        assertEquals(BigDecimal("0.00"), reports.observeNetProfit(userId, TimePeriod(0, 1)).first())
    }

    @Test
    fun produtoVendidoNaoPodeSerExcluido() = runBlocking {
        val bread = saveBread(stock = 3.0)
        sales.processCheckout(userId, listOf(item(bread, 1.0)))

        val error = runCatching { ProductService(products).delete(bread) }.exceptionOrNull()

        assertEquals("Produto com vendas registradas não pode ser excluído", error?.message)
        assertEquals(2.0, breadStock(bread), 0.0)
        assertEquals(1, longQuery("SELECT COUNT(*) FROM product_ingredients"))
    }

    @Test
    fun produtoSemVendasEExcluidoComAReceita() = runBlocking {
        val bread = saveBread(stock = 3.0)

        ProductService(products).delete(bread)

        assertEquals(0, longQuery("SELECT COUNT(*) FROM products"))
        assertEquals(0, longQuery("SELECT COUNT(*) FROM product_ingredients"))
        assertEquals(1, longQuery("SELECT COUNT(*) FROM ingredients"))
    }

    @Test
    fun vendaIniciadaTerminaMesmoComAChamadaCancelada() = runBlocking {
        val bread = saveBread(stock = 3.0)

        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            sales.processCheckout(userId, listOf(item(bread, 1.0)))
        }
        job.cancelAndJoin()

        assertEquals(1, longQuery("SELECT COUNT(*) FROM sales"))
        assertEquals(2.0, breadStock(bread), 0.0)
    }

    @Test
    fun produtoZeradoFicaNaListaEForaDaBuscaDeVenda() = runBlocking {
        val bread = saveBread(stock = 1.0)
        val service = ProductService(products)
        assertEquals(1, service.searchAvailable(userId, "p").first().size)

        sales.processCheckout(userId, listOf(item(bread, 1.0)))

        assertEquals(listOf(bread), service.observeProducts(userId).first().map { it.id })
        assertTrue(service.searchAvailable(userId, "").first().isEmpty())
        assertTrue(service.searchAvailable(userId, "P").first().isEmpty())
    }
}
