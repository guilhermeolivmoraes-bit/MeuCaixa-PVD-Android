package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.repository.ProductRepository
import kotlinx.coroutines.flow.Flow

class ProductService(private val repository: ProductRepository) {

    fun observeProducts(userId: Long): Flow<List<Product>> = repository.observeProducts(userId)

    /** Busca incremental por nome (RF10); texto em branco lista todos. */
    fun search(userId: Long, text: String): Flow<List<Product>> =
        if (text.isBlank()) repository.observeProducts(userId) else repository.searchByName(userId, text)

    fun observeProduct(productId: Long, userId: Long): Flow<Product?> =
        repository.observeProduct(productId, userId)

    suspend fun getProduct(productId: Long, userId: Long): Product? =
        repository.getProduct(productId, userId)

    fun observeRecipe(productId: Long): Flow<List<ProductIngredient>> =
        repository.observeRecipe(productId)

    /** Insere o produto novo (id zero) ou atualiza o existente, junto com a receita. */
    suspend fun save(product: Product, recipe: List<ProductIngredient>) {
        if (product.id == 0L) {
            repository.saveProductWithIngredients(product, recipe)
        } else {
            repository.updateProductWithIngredients(product, recipe)
        }
    }

    /** @throws BusinessRuleException se o produto já tiver sido vendido; o histórico é preservado. */
    suspend fun delete(productId: Long) {
        if (!repository.deleteIfNeverSold(productId)) {
            throw BusinessRuleException("Produto com vendas registradas não pode ser excluído")
        }
    }
}
