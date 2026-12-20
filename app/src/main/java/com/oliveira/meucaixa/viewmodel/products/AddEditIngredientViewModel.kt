package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.model.util.contentOf
import com.oliveira.meucaixa.model.util.format
import com.oliveira.meucaixa.model.util.formatMoneyField
import com.oliveira.meucaixa.model.util.parse
import com.oliveira.meucaixa.model.util.parseMoneyInput
import com.oliveira.meucaixa.model.util.quantityStyle
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import java.math.BigDecimal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Conteúdo dos campos, como exibido na tela. */
data class IngredientForm(
    val name: String = "",
    val price: String = "",
    val packageQuantity: String = "",
    val stock: String = "",
    val unit: MeasureUnit = MeasureUnit.KILOGRAM
) {
    private val parsedPackage: BigDecimal? get() = unit.quantityStyle.parse(packageQuantity)

    /** O estoque é opcional; em branco vale zero. */
    private val parsedStock: BigDecimal?
        get() = if (stock.isBlank()) BigDecimal.ZERO else unit.quantityStyle.parse(stock)

    val isValid: Boolean
        get() = name.isNotBlank() &&
            parseMoneyInput(price).signum() > 0 &&
            (parsedPackage?.signum() ?: 0) > 0 &&
            parsedStock != null

    /** Compara o conteúdo, e não o texto: a máscara pode acrescentar separador de milhar. */
    fun hasSameContentAs(other: IngredientForm): Boolean = content() == other.content()

    private fun content() = listOf(
        name.trim(), parseMoneyInput(price), unit,
        unit.quantityStyle.contentOf(packageQuantity), unit.quantityStyle.contentOf(stock)
    )

    fun toIngredient(id: Long, userId: Long) = Ingredient(
        id = id,
        userId = userId,
        name = name.trim(),
        packagePrice = parseMoneyInput(price),
        packageQuantity = checkNotNull(parsedPackage).toDouble(),
        unitOfMeasure = unit.symbol,
        currentStock = checkNotNull(parsedStock).toDouble()
    )

    companion object {
        fun from(ingredient: Ingredient): IngredientForm {
            val unit = MeasureUnit.fromStored(ingredient.unitOfMeasure)
            return IngredientForm(
                name = ingredient.name.orEmpty(),
                price = formatMoneyField(ingredient.packagePrice),
                packageQuantity = unit.format(ingredient.packageQuantity),
                stock = unit.format(ingredient.currentStock),
                unit = unit
            )
        }
    }
}

class AddEditIngredientViewModel(
    application: Application,
    private val userId: Long,
    private val ingredientService: IngredientService
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        IngredientService(IngredientRepository(AppDatabase.getDatabase(application).ingredientDao()))
    )

    private val _uiState = MutableStateFlow<UiState<IngredientForm>>(UiState.Empty)

    /** [UiState.Success] traz os dados gravados; [UiState.Empty] é um cadastro novo. */
    val uiState: StateFlow<UiState<IngredientForm>> = _uiState.asStateFlow()

    private val _unit = MutableStateFlow(MeasureUnit.KILOGRAM)
    val unit: StateFlow<MeasureUnit> = _unit.asStateFlow()

    private val _isUnitLocked = MutableStateFlow(false)

    /** Verdadeiro se o insumo está em alguma receita. O Service repete a verificação ao salvar. */
    val isUnitLocked: StateFlow<Boolean> = _isUnitLocked.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val resultChannel = Channel<OperationResult>(Channel.BUFFERED)

    /** Desfecho de salvar ou excluir; em caso de sucesso, a tela pode ser fechada. */
    val results: Flow<OperationResult> = resultChannel.receiveAsFlow()

    private var ingredientId = 0L
    private var savedForm = IngredientForm()

    /**
     * Carrega o insumo para edição. Chamadas repetidas, como na rotação da tela, são ignoradas.
     * [restoredUnit] é a unidade que estava escolhida se o Android recriou o app durante a edição.
     */
    fun load(id: Long, restoredUnit: MeasureUnit? = null) {
        if (ingredientId == id && _uiState.value !is UiState.Error) return
        ingredientId = id
        restoredUnit?.let { _unit.value = it }
        _uiState.value = UiState.Loading
        viewModelScope.launch {
            var ingredient: Ingredient? = null
            var isUsed = false
            val result = runOperation("", LOAD_ERROR) {
                ingredient = ingredientService.getIngredientById(id)
                isUsed = ingredientService.isUsedInRecipe(id)
            }
            val loaded = ingredient
            _uiState.value = if (result is OperationResult.Error || loaded == null) {
                UiState.Error(LOAD_ERROR)
            } else {
                savedForm = IngredientForm.from(loaded)
                _unit.value = restoredUnit ?: savedForm.unit
                _isUnitLocked.value = isUsed
                UiState.Success(savedForm)
            }
        }
    }

    /** Retorna true se a unidade mudou; nesse caso, embalagem e estoque devem ser digitados de novo. */
    fun selectUnit(unit: MeasureUnit): Boolean {
        if (_isUnitLocked.value || _unit.value == unit) return false
        _unit.value = unit
        return true
    }

    fun hasUnsavedChanges(form: IngredientForm): Boolean = !form.hasSameContentAs(savedForm)

    fun save(form: IngredientForm) {
        if (!form.isValid) return
        submit("Insumo salvo com sucesso!", "Erro ao salvar o insumo.") {
            ingredientService.save(form.toIngredient(ingredientId, userId))
        }
    }

    fun delete() = submit("Insumo excluído com sucesso!", "Erro ao excluir o insumo.") {
        ingredientService.delete(Ingredient(id = ingredientId))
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
        const val LOAD_ERROR = "Não foi possível carregar o insumo."
    }
}
