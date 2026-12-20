package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.ProductUnit
import com.oliveira.meucaixa.model.entity.isSoldByWeight
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.model.service.ProductService
import com.oliveira.meucaixa.model.service.RecipeCostCalculator
import com.oliveira.meucaixa.model.util.QuantityStyle
import com.oliveira.meucaixa.model.util.contentOf
import com.oliveira.meucaixa.model.util.format
import com.oliveira.meucaixa.model.util.formatMoneyField
import com.oliveira.meucaixa.model.util.parse
import com.oliveira.meucaixa.model.util.parseMoneyInput
import com.oliveira.meucaixa.model.util.quantityStyle
import com.oliveira.meucaixa.model.util.toMoney
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import java.math.BigDecimal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Conteúdo dos campos, como exibido na tela. */
data class ProductForm(
    val name: String = "",
    val price: String = "",
    val costPrice: String = "",
    val stock: String = "",
    val isSoldByWeight: Boolean = false,
    val isOwnProduction: Boolean = false
) {
    val stockStyle: QuantityStyle get() = stockStyle(isSoldByWeight)

    val isValid: Boolean
        get() = name.isNotBlank() && parseMoneyInput(price).signum() > 0 && stockStyle.parse(stock) != null

    /** Compara o conteúdo, e não o texto: a máscara pode acrescentar separador de milhar. */
    fun hasSameContentAs(other: ProductForm): Boolean = content() == other.content()

    private fun content() = listOf(
        name.trim(), parseMoneyInput(price), parseMoneyInput(costPrice),
        stockStyle.contentOf(stock), isSoldByWeight, isOwnProduction
    )

    companion object {
        fun stockStyle(isSoldByWeight: Boolean): QuantityStyle =
            if (isSoldByWeight) QuantityStyle.DECIMAL else QuantityStyle.INTEGER

        fun from(product: Product) = ProductForm(
            name = product.name.orEmpty(),
            price = formatMoneyField(product.price),
            costPrice = formatMoneyField(product.costPrice),
            stock = stockStyle(product.isSoldByWeight).format(product.stock),
            isSoldByWeight = product.isSoldByWeight,
            isOwnProduction = product.isOwnProduction
        )
    }
}

/** Insumo da receita em edição; [cost] é arredondado apenas para exibição. */
data class RecipeLine(
    val ingredientId: Long,
    val name: String,
    val quantity: Double,
    val unit: MeasureUnit,
    val cost: BigDecimal,
    val isPackageMissing: Boolean
)

data class Recipe(val lines: List<RecipeLine> = emptyList(), val totalCost: BigDecimal = BigDecimal.ZERO.toMoney()) {
    /** Insumo sem quantidade de embalagem entra na receita com custo zero (RF09). */
    val hasIncompleteCost: Boolean get() = lines.any { it.isPackageMissing }
}

enum class RecipeInputError { NO_INGREDIENT, INVALID_QUANTITY, DUPLICATE }

/** Compartilhado entre o formulário do produto e a folha da receita, no escopo do formulário. */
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

    private val _uiState = MutableStateFlow<UiState<ProductForm>>(UiState.Empty)

    /** [UiState.Success] traz os dados gravados; [UiState.Empty] é um cadastro novo. */
    val uiState: StateFlow<UiState<ProductForm>> = _uiState.asStateFlow()

    private val _ingredients = MutableStateFlow<UiState<List<Ingredient>>>(UiState.Loading)

    /** Insumos disponíveis para compor a receita. */
    val ingredients: StateFlow<UiState<List<Ingredient>>> = _ingredients.asStateFlow()

    private val _selectedIngredient = MutableStateFlow<Ingredient?>(null)

    /** Insumo escolhido na folha da receita, ainda não adicionado. */
    val selectedIngredient: StateFlow<Ingredient?> = _selectedIngredient.asStateFlow()

    /** Quantidade usada por id do insumo. */
    private val quantities = MutableStateFlow<Map<Long, Double>>(emptyMap())

    val recipe: StateFlow<Recipe> = combine(_ingredients, quantities) { ingredients, quantities ->
        buildRecipe((ingredients as? UiState.Success)?.data.orEmpty(), quantities)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Recipe())

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val resultChannel = Channel<OperationResult>(Channel.BUFFERED)

    /** Desfecho de salvar ou excluir; em caso de sucesso, a tela pode ser fechada. */
    val results: Flow<OperationResult> = resultChannel.receiveAsFlow()

    private var savedProduct = Product()
    private var savedForm = ProductForm()
    private var savedQuantities = emptyMap<Long, Double>()
    private var loadedId = 0L

    init {
        viewModelScope.launch {
            ingredientService.observeIngredients(userId)
                .catch { _ingredients.value = UiState.Error("Não foi possível carregar os insumos.") }
                .collect { _ingredients.value = if (it.isEmpty()) UiState.Empty else UiState.Success(it) }
        }
    }

    /**
     * Carrega produto e receita para edição; só com ambos a tela pode salvar, senão a receita
     * gravada seria apagada. Chamadas repetidas, como na rotação da tela, são ignoradas.
     * [restoredRecipe] é a receita em edição se o Android recriou o app.
     */
    fun load(id: Long, restoredRecipe: Map<Long, Double>? = null) {
        if (loadedId == id && _uiState.value !is UiState.Error) return
        loadedId = id
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            var product: Product? = null
            var saved = emptyMap<Long, Double>()
            val result = runOperation("", LOAD_ERROR) {
                product = productService.getProduct(id, userId)
                saved = productService.getRecipe(id).associate { it.ingredientId to it.quantityUsed }
            }
            val loaded = product
            _uiState.value = if (result is OperationResult.Error || loaded == null) {
                UiState.Error(LOAD_ERROR)
            } else {
                savedProduct = loaded
                savedForm = ProductForm.from(loaded)
                savedQuantities = saved
                quantities.value = restoredRecipe ?: saved
                UiState.Success(savedForm)
            }
        }
    }

    fun recipeSnapshot(): Map<Long, Double> = quantities.value

    fun restoreRecipe(snapshot: Map<Long, Double>) {
        quantities.value = snapshot
    }

    fun selectIngredient(ingredient: Ingredient?) {
        _selectedIngredient.value = ingredient
    }

    /** Inclui o insumo escolhido, na unidade dele. Retorna o problema encontrado ou null. */
    fun addSelectedIngredient(quantityText: String): RecipeInputError? {
        val ingredient = _selectedIngredient.value ?: return RecipeInputError.NO_INGREDIENT
        if (ingredient.id in quantities.value) return RecipeInputError.DUPLICATE
        val quantity = MeasureUnit.fromStored(ingredient.unitOfMeasure).quantityStyle.parse(quantityText)
        if (quantity == null || quantity.signum() <= 0) return RecipeInputError.INVALID_QUANTITY

        quantities.update { it + (ingredient.id to quantity.toDouble()) }
        _selectedIngredient.value = null
        return null
    }

    fun removeIngredient(ingredientId: Long) = quantities.update { it - ingredientId }

    private fun buildRecipe(available: List<Ingredient>, quantities: Map<Long, Double>): Recipe {
        val byId = available.associateBy { it.id }
        val used = quantities.mapNotNull { (id, quantity) -> byId[id]?.let { it to quantity } }
        val costs = used.map { (ingredient, quantity) -> RecipeCostCalculator.ingredientCost(ingredient, quantity) }
        return Recipe(
            lines = used.mapIndexed { index, (ingredient, quantity) ->
                RecipeLine(
                    ingredientId = ingredient.id,
                    name = ingredient.name.orEmpty(),
                    quantity = quantity,
                    unit = MeasureUnit.fromStored(ingredient.unitOfMeasure),
                    cost = costs[index].toMoney(),
                    isPackageMissing = ingredient.packageQuantity <= 0
                )
            },
            totalCost = RecipeCostCalculator.totalCost(BigDecimal.ZERO, costs)
        )
    }

    fun hasUnsavedChanges(form: ProductForm): Boolean =
        !form.hasSameContentAs(savedForm) || quantities.value != savedQuantities

    fun save(form: ProductForm) {
        if (!form.isValid) return
        val product = Product(
            id = savedProduct.id,
            userId = userId,
            name = form.name.trim(),
            price = parseMoneyInput(form.price),
            stock = checkNotNull(form.stockStyle.parse(form.stock)).toDouble(),
            unitType = if (form.isSoldByWeight) ProductUnit.WEIGHT else ProductUnit.EACH,
            isOwnProduction = form.isOwnProduction,
            // Na produção própria o custo vem da receita; o custo de compra gravado é preservado.
            costPrice = if (form.isOwnProduction) savedProduct.costPrice else parseMoneyInput(form.costPrice)
        )
        val items = quantities.value.map { (ingredientId, quantity) -> ProductIngredient(product.id, ingredientId, quantity) }
        submit("Produto salvo com sucesso!", "Erro ao salvar o produto.") { productService.save(product, items) }
    }

    fun delete() = submit("Produto excluído com sucesso!", "Erro ao excluir o produto.") {
        productService.delete(savedProduct.id)
    }

    private fun submit(successMessage: String, errorMessage: String, block: suspend () -> Unit) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val result = runOperation(successMessage, errorMessage, block)
            // Em caso de sucesso o botão segue bloqueado: a tela está sendo fechada.
            if (result is OperationResult.Error) _isSubmitting.value = false
            resultChannel.send(result)
        }
    }

    private companion object {
        const val LOAD_ERROR = "Não foi possível carregar o produto."
    }
}
