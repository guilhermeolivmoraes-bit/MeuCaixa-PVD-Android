package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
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

    private val resultChannel = Channel<OperationResult>(Channel.BUFFERED)

    /** Desfecho de cada exclusão, para exibir uma única vez. */
    val deletionResults: Flow<OperationResult> = resultChannel.receiveAsFlow()

    fun deleteProduct(product: Product) =
        launchDeletion("Produto excluído com sucesso!", "Erro ao excluir o produto.") {
            productService.delete(product.id)
        }

    fun deleteIngredient(ingredient: Ingredient) =
        launchDeletion("Insumo excluído com sucesso!", "Erro ao excluir o insumo.") {
            ingredientService.delete(ingredient)
        }

    private fun launchDeletion(successMessage: String, errorMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch { resultChannel.send(runOperation(successMessage, errorMessage, block)) }
    }
}
