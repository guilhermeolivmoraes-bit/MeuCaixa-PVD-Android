package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Uma gravação iniciada termina mesmo que o usuário saia da tela. */
class ProductRepository(
    private val productDao: ProductDao,
    private val productIngredientDao: ProductIngredientDao,
    private val transactions: TransactionRunner
) {

    constructor(db: AppDatabase) : this(
        db.productDao(),
        db.productIngredientDao(),
        RoomTransactionRunner(db)
    )

    fun observeProducts(userId: Long): Flow<List<Product>> = productDao.getAll(userId)

    /** Produtos com estoque cujo nome contém [text]; texto em branco traz todos. */
    fun searchAvailable(userId: Long, text: String): Flow<List<Product>> =
        if (text.isBlank()) productDao.getAvailable(userId)
        else productDao.searchAvailableByName(userId, "%$text%")

    fun observeProduct(productId: Long, userId: Long): Flow<Product?> =
        productDao.getById(productId, userId)

    suspend fun getProduct(productId: Long, userId: Long): Product? =
        productDao.findById(productId, userId)

    fun observeRecipe(productId: Long): Flow<List<ProductIngredient>> =
        productIngredientDao.getIngredientsForProduct(productId)

    /** Grava o produto novo e sua receita em uma única transação. */
    suspend fun saveProductWithIngredients(product: Product, ingredients: List<ProductIngredient>) =
        withContext(NonCancellable) {
            transactions.run {
                val productId = productDao.insert(product)
                ingredients.forEach { it.productId = productId }
                productIngredientDao.insertAll(ingredients)
            }
        }

    /** Atualiza o produto e substitui sua receita em uma única transação. */
    suspend fun updateProductWithIngredients(product: Product, ingredients: List<ProductIngredient>) =
        withContext(NonCancellable) {
            transactions.run {
                productDao.update(product)
                ingredients.forEach { it.productId = product.id }
                productIngredientDao.replaceRecipe(product.id, ingredients)
            }
        }

    /** Exclui o produto e sua receita. Retorna false, sem excluir, se houver vendas registradas. */
    suspend fun deleteIfNeverSold(productId: Long): Boolean =
        withContext(NonCancellable) {
            transactions.run {
                val canDelete = !productDao.hasSales(productId)
                if (canDelete) productDao.deleteById(productId)
                canDelete
            }
        }
}
