package com.oliveira.meucaixa.model.service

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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Fonte única da regra de fechamento de venda (RF12). */
class SaleService(
    private val transactions: TransactionRunner,
    private val saleRepository: SaleRepository,
    private val productDao: ProductDao,
    private val ingredientDao: IngredientDao,
    private val productIngredientDao: ProductIngredientDao
) {

    constructor(db: AppDatabase) : this(
        RoomTransactionRunner(db),
        SaleRepository(db.saleDao()),
        db.productDao(),
        db.ingredientDao(),
        db.productIngredientDao()
    )

    /**
     * Grava a venda e baixa o estoque de produtos e insumos em uma única transação. Total e custo
     * são calculados a partir dos itens. Uma vez iniciada, termina mesmo que a tela seja fechada.
     *
     * @throws BusinessRuleException se um produto não existir ou faltar estoque; nada é gravado.
     */
    suspend fun processCheckout(userId: Long, items: List<SaleItem>) {
        withContext(NonCancellable) {
            transactions.run {
                val soldItems = items.map { sellItem(userId, it) }
                val sale = Sale(
                    userId = userId,
                    date = System.currentTimeMillis(),
                    totalPrice = soldItems.total(SaleItem::productPrice),
                    totalCost = soldItems.total(SaleItem::costPrice)
                )
                saleRepository.insertSaleWithItems(sale, soldItems)
            }
        }
    }

    private fun List<SaleItem>.total(unitValue: (SaleItem) -> BigDecimal?): BigDecimal =
        fold(BigDecimal.ZERO) { total, item ->
            total + (unitValue(item) ?: BigDecimal.ZERO).multiply(BigDecimal.valueOf(item.quantity))
        }.toMoney()

    /** Baixa o estoque do item e devolve o snapshot a ser gravado, com o custo do momento. */
    private suspend fun sellItem(userId: Long, item: SaleItem): SaleItem {
        val product = productDao.findById(item.productId, userId)
            ?: throw BusinessRuleException(
                "Produto \"${item.productName}\" não encontrado no banco de dados. A venda foi cancelada."
            )

        val soldQuantity = BigDecimal.valueOf(item.quantity)
        product.stock = remainingStock(product.stock, soldQuantity)
            ?: throw BusinessRuleException("Estoque insuficiente para o produto: ${product.name}")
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
    private suspend fun consumeRecipe(product: Product, soldQuantity: BigDecimal): List<BigDecimal> =
        productIngredientDao.findIngredientsForProduct(product.id).mapNotNull { recipeItem ->
            val ingredient = ingredientDao.getIngredientById(recipeItem.ingredientId)
                ?: return@mapNotNull null

            val consumed = BigDecimal.valueOf(recipeItem.quantityUsed).multiply(soldQuantity)
            ingredient.currentStock = remainingStock(ingredient.currentStock, consumed)
                ?: throw BusinessRuleException(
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
        const val STOCK_SCALE = 6

        /** Saldos abaixo de um milésimo não são exibidos e contam como zerados. */
        val MINIMUM_STOCK = BigDecimal("0.001")
    }
}
