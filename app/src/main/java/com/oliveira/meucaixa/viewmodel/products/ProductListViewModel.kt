package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.model.service.ProductService
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ProductListViewModel(
    application: Application,
    private val userId: Long,
    private val productService: ProductService,
    private val ingredientService: IngredientService
) : AndroidViewModel(application) {

    private constructor(application: Application, db: AppDatabase) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        ProductService(ProductRepository(db)),
        IngredientService(IngredientRepository(db.ingredientDao()))
    )

    constructor(application: Application) : this(application, AppDatabase.getDatabase(application))

    val products: StateFlow<UiState<List<Product>>> =
        productService.observeProducts(userId)
            .stateInUi(viewModelScope, "Não foi possível carregar os produtos.") { it.isEmpty() }

    val ingredients: StateFlow<UiState<List<Ingredient>>> =
        ingredientService.observeIngredients(userId)
            .stateInUi(viewModelScope, "Não foi possível carregar os insumos.") { it.isEmpty() }

    // region TODO(Etapa 5): ponte para o Fragment em Java; remover e observar os StateFlow.
    fun getAllProducts(): LiveData<List<Product>> =
        productService.observeProducts(userId).asLiveData()

    fun getAllIngredients(): LiveData<List<Ingredient>> =
        ingredientService.observeIngredients(userId).asLiveData()

    /** Cada chamada devolve o próprio resultado, que não é reentregue ao recriar a tela. */
    fun deleteProduct(product: Product): LiveData<OperationResult> =
        launchOperation("Produto excluído com sucesso!", "Erro ao excluir o produto.") {
            productService.delete(product.id)
        }

    fun deleteIngredient(ingredient: Ingredient): LiveData<OperationResult> =
        launchOperation("Insumo excluído com sucesso!", "Erro ao excluir o insumo.") {
            ingredientService.delete(ingredient)
        }

    private fun launchOperation(
        successMessage: String,
        errorMessage: String,
        block: suspend () -> Unit
    ): LiveData<OperationResult> {
        val result = MutableLiveData<OperationResult>()
        viewModelScope.launch { result.value = runOperation(successMessage, errorMessage, block) }
        return result
    }
    // endregion
}
