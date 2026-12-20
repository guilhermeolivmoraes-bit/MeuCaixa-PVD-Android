package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.model.service.ProductService
import com.oliveira.meucaixa.model.service.RecipeCostCalculator
import com.oliveira.meucaixa.model.util.toMoney
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class AddEditProductViewModel(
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

    private val _ingredients = MutableStateFlow<UiState<List<Ingredient>>>(UiState.Loading)

    /** Insumos disponíveis para compor a receita. */
    val ingredients: StateFlow<UiState<List<Ingredient>>> = _ingredients.asStateFlow()

    private val _recipeCost = MutableStateFlow(BigDecimal.ZERO.toMoney())

    /** Custo total da receita em edição, já em centavos (RF09). */
    val recipeCost: StateFlow<BigDecimal> = _recipeCost.asStateFlow()

    // Não é um StateFlow: a igualdade de ProductIngredient ignora a quantidade, e o StateFlow
    // descartaria como "igual" uma receita que só mudou de quantidade.
    private val recipe = linkedSetOf<ProductIngredient>()
    private var isRecipeLoaded = false

    init {
        viewModelScope.launch {
            ingredientService.observeIngredients(userId)
                .catch { _ingredients.value = UiState.Error("Não foi possível carregar os insumos.") }
                .collect {
                    _ingredients.value = if (it.isEmpty()) UiState.Empty else UiState.Success(it)
                    recalculateTotalCost()
                }
        }
    }

    /** Carrega a receita gravada uma única vez, para não sobrescrever a edição em andamento. */
    fun loadRecipe(existing: List<ProductIngredient>?) {
        if (isRecipeLoaded) return
        recipe.clear()
        recipe.addAll(existing.orEmpty())
        isRecipeLoaded = true
        recalculateTotalCost()
    }

    /** Retorna false se o insumo já estiver na receita. */
    fun addIngredientToRecipe(ingredient: ProductIngredient): Boolean =
        recipe.add(ingredient).also { recalculateTotalCost() }

    fun removeIngredientFromRecipe(ingredient: ProductIngredient) {
        recipe.remove(ingredient)
        recalculateTotalCost()
    }

    fun clearRecipeIngredients() {
        recipe.clear()
        isRecipeLoaded = false
        recalculateTotalCost()
    }

    private fun recalculateTotalCost() {
        val available = (_ingredients.value as? UiState.Success)?.data.orEmpty().associateBy { it.id }
        val costs = recipe.mapNotNull { item ->
            available[item.ingredientId]?.let { RecipeCostCalculator.ingredientCost(it, item.quantityUsed) }
        }
        _recipeCost.value = RecipeCostCalculator.totalCost(BigDecimal.ZERO, costs)
    }

    // region TODO(Etapa 5): ponte para as telas em Java; remover e observar os StateFlow.
    val allIngredients: LiveData<List<Ingredient>> =
        ingredientService.observeIngredients(userId).asLiveData()

    val totalRecipeCost: LiveData<BigDecimal> = recipeCost.asLiveData()

    val recipeIngredients: Set<ProductIngredient> get() = recipe

    fun getProductById(productId: Long): LiveData<Product?> =
        productService.observeProduct(productId, userId).asLiveData()

    fun getIngredientsForProduct(productId: Long): LiveData<List<ProductIngredient>> =
        productService.observeRecipe(productId).asLiveData()

    /** Parcela de um insumo, arredondada apenas para exibição. */
    fun calculateIngredientCost(ingredient: Ingredient, quantityUsed: Double): BigDecimal =
        RecipeCostCalculator.ingredientCost(ingredient, quantityUsed).toMoney()

    /** Cada chamada devolve o próprio resultado, que não vaza para a próxima edição. */
    fun saveProduct(product: Product): LiveData<OperationResult> {
        product.userId = userId
        // Copia a receita: ela é limpa quando outra edição começa.
        val recipeToSave = recipe.toList()
        return launchOperation("Produto salvo com sucesso!", "Erro ao salvar o produto.") {
            productService.save(product, recipeToSave)
        }
    }

    fun deleteProduct(product: Product): LiveData<OperationResult> =
        launchOperation("Produto excluído com sucesso!", "Erro ao excluir o produto.") {
            productService.delete(product.id)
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
