package com.oliveira.meucaixa.model.service

import android.app.Application
import androidx.lifecycle.LiveData
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.repository.ProductRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ProductService(private val repository: ProductRepository) {

    // TODO(Etapa 4): expor funções suspend e usar o viewModelScope no lugar deste escopo.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    constructor(application: Application) : this(ProductRepository(application))

    fun getProductById(productId: Long, userId: Long): LiveData<Product?> =
        repository.getProductById(productId, userId)

    fun getIngredientsForProduct(productId: Long): LiveData<List<ProductIngredient>> =
        repository.getIngredientsForProduct(productId)

    fun saveProductWithIngredients(product: Product, ingredients: Set<ProductIngredient>) {
        // Copia antes de trocar de thread: o Set pertence ao ViewModel e pode ser limpo em seguida.
        val recipe = ingredients.toList()
        scope.launch { repository.saveProductWithIngredients(product, recipe) }
    }

    fun updateProductWithIngredients(product: Product, ingredients: Set<ProductIngredient>) {
        val recipe = ingredients.toList()
        scope.launch { repository.updateProductWithIngredients(product, recipe) }
    }

    fun updateProduct(product: Product) {
        scope.launch { repository.updateProduct(product) }
    }
}
