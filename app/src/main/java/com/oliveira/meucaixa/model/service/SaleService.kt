package com.oliveira.meucaixa.model.service

import android.app.Application
import android.util.Log
import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.RoomTransactionRunner
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.repository.TransactionRunner
import com.oliveira.meucaixa.model.util.toMoney
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fonte única da regra de fechamento de venda (RF12). */
class SaleService(
    private val transactions: TransactionRunner,
    private val saleRepository: SaleRepository,
    private val productDao: ProductDao,
    private val ingredientDao: IngredientDao,
    private val productIngredientDao: ProductIngredientDao,
    private val ioDispatcher: CoroutineDispatcher
) {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    constructor(db: AppDatabase) : this(
        RoomTransactionRunner(db),
        SaleRepository(db.saleDao()),
        db.productDao(),
        db.ingredientDao(),
        db.productIngredientDao(),
        Dispatchers.IO
    )

    constructor(application: Application) : this(AppDatabase.getDatabase(application))

    interface CheckoutCallback {
        fun onSuccess()
        fun onError(e: Exception)
    }

    // TODO(Etapa 4): remover quando o NewSaleViewModel chamar processCheckout no viewModelScope.
    /** Ponte para os ViewModels em Java. O callback é chamado fora da Main Thread. */
    fun processCheckoutAsync(
        userId: Long,
        totalValue: BigDecimal,
        totalCost: BigDecimal,
        items: List<SaleItem>,
        callback: CheckoutCallback?
    ) {
        scope.launch {
            try {
                processCheckout(userId, totalValue, totalCost, items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Venda cancelada; nenhuma alteração foi gravada.", e)
                callback?.onError(e)
                return@launch
            }
            callback?.onSuccess()
        }
    }

    /**
     * Grava a venda e baixa o estoque de produtos e insumos em uma única transação.
     *
     * @throws IllegalStateException se um produto não existir ou faltar estoque; nada é gravado.
     */
    suspend fun processCheckout(
        userId: Long,
        totalValue: BigDecimal,
        totalCost: BigDecimal,
        items: List<SaleItem>
    ) {
        withContext(ioDispatcher) {
            transactions.run {
                val soldItems = items.map { sellItem(userId, it) }
                val sale = Sale(
                    userId = userId,
                    date = System.currentTimeMillis(),
                    totalPrice = totalValue.toMoney(),
                    totalCost = totalCost.toMoney()
                )
                saleRepository.insertSaleWithItems(sale, soldItems)
            }
        }
    }

    /** Baixa o estoque do item e devolve o snapshot a ser gravado, com o custo do momento. */
    private fun sellItem(userId: Long, item: SaleItem): SaleItem {
        val product = productDao.getByIdSynchronous(item.productId, userId)
            ?: throw IllegalStateException(
                "Produto \"${item.productName}\" não encontrado no banco de dados. A venda foi cancelada."
            )

        val soldQuantity = BigDecimal.valueOf(item.quantity)
        product.stock = remainingStock(product.stock, soldQuantity)
            ?: throw IllegalStateException("Estoque insuficiente para o produto: ${product.name}")
        productDao.update(product)

        val baseCost = if (product.isOwnProduction) null else product.costPrice
        return SaleItem(
            saleId = 0,
            productId = item.productId,
            productName = item.productName,
            productPrice = item.productPrice,
            costPrice = RecipeCostCalculator.totalCost(
                baseCost ?: BigDecimal.ZERO,
                consumeRecipe(product, soldQuantity)
            ),
            quantity = item.quantity
        )
    }

    /** Baixa os insumos da receita e devolve a parcela de custo de cada um, sem arredondar. */
    private fun consumeRecipe(product: Product, soldQuantity: BigDecimal): List<BigDecimal> =
        productIngredientDao.getIngredientsForProductSynchronous(product.id).mapNotNull { recipeItem ->
            val ingredient = ingredientDao.getIngredientById(recipeItem.ingredientId)
                ?: return@mapNotNull null

            val consumed = BigDecimal.valueOf(recipeItem.quantityUsed).multiply(soldQuantity)
            ingredient.currentStock = remainingStock(ingredient.currentStock, consumed)
                ?: throw IllegalStateException(
                    "Estoque insuficiente do insumo \"${ingredient.name}\" para produzir \"${product.name}\"."
                )
            ingredientDao.update(ingredient)

            RecipeCostCalculator.ingredientCost(ingredient, recipeItem.quantityUsed)
        }

    /**
     * Saldo após a baixa, ou null se for insuficiente. Subtrai em decimal porque, em Double,
     * 0,3 - 3 x 0,1 fica negativo e recusaria uma venda com estoque exato.
     */
    private fun remainingStock(current: Double, used: BigDecimal): Double? {
        val remaining = BigDecimal.valueOf(current).toStockScale() - used.toStockScale()
        return when {
            remaining.signum() < 0 -> null
            remaining < MINIMUM_STOCK -> 0.0
            else -> remaining.toDouble()
        }
    }

    // Seis casas descartam o resíduo de Double que vendas antigas possam ter gravado no estoque.
    private fun BigDecimal.toStockScale(): BigDecimal = setScale(STOCK_SCALE, RoundingMode.HALF_UP)

    private companion object {
        const val TAG = "CheckoutFlow"
        const val STOCK_SCALE = 6

        /** Saldos abaixo de um milésimo não são exibidos e contam como zerados. */
        val MINIMUM_STOCK = BigDecimal("0.001")
    }
}
