package com.oliveira.meucaixa.model.repository

import android.content.Context
import androidx.lifecycle.LiveData
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    constructor(context: Context) : this(AppDatabase.getDatabase(context))

    fun getProductById(productId: Long, userId: Long): LiveData<Product?> =
        productDao.getById(productId, userId)

    fun getIngredientsForProduct(productId: Long): LiveData<List<ProductIngredient>> =
        productIngredientDao.getIngredientsForProduct(productId)

    /** Grava o produto novo e sua receita em uma única transação. */
    suspend fun saveProductWithIngredients(product: Product, ingredients: List<ProductIngredient>) =
        withContext(Dispatchers.IO) {
            transactions.run {
                val productId = productDao.insert(product)
                ingredients.forEach { it.productId = productId }
                productIngredientDao.insertAll(ingredients)
            }
        }

    /** Atualiza o produto e substitui sua receita em uma única transação. */
    suspend fun updateProductWithIngredients(product: Product, ingredients: List<ProductIngredient>) =
        withContext(Dispatchers.IO) {
            transactions.run {
                productDao.update(product)
                ingredients.forEach { it.productId = product.id }
                productIngredientDao.replaceRecipe(product.id, ingredients)
            }
        }

    suspend fun updateProduct(product: Product) =
        withContext(Dispatchers.IO) { productDao.update(product) }
}
