package com.oliveira.meucaixa.viewmodel.products

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import java.math.BigDecimal
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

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

    private val _uiState = MutableStateFlow<UiState<Ingredient>>(UiState.Empty)

    /** Insumo em edição; [UiState.Empty] em um cadastro novo. */
    val uiState: StateFlow<UiState<Ingredient>> = _uiState.asStateFlow()

    // Canais separados: um Channel entrega cada evento a um único coletor.
    private val savedChannel = Channel<Unit>(Channel.BUFFERED)
    val savedEvents: Flow<Unit> = savedChannel.receiveAsFlow()

    private val errorChannel = Channel<String>(Channel.BUFFERED)
    val errorEvents: Flow<String> = errorChannel.receiveAsFlow()

    fun fetchIngredient(id: Long) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            var ingredient: Ingredient? = null
            val result = runOperation("", "Não foi possível carregar o insumo.") {
                ingredient = ingredientService.getIngredientById(id)
            }
            if (result is OperationResult.Error) {
                _uiState.value = UiState.Error(result.message)
                errorChannel.send(result.message)
            } else {
                _uiState.value = ingredient?.let { UiState.Success(it) } ?: UiState.Empty
            }
        }
    }

    fun saveIngredient(
        currentIngredient: Ingredient?,
        name: String,
        priceText: String,
        quantityText: String,
        currentStockText: String
    ) {
        viewModelScope.launch {
            if (name.isBlank()) {
                errorChannel.send("O nome do insumo não pode ser vazio.")
                return@launch
            }
            val ingredient = Ingredient(
                id = currentIngredient?.id ?: 0,
                userId = userId,
                name = name,
                packagePrice = digitsToDecimal(priceText, decimalPlaces = 2),
                packageQuantity = digitsToDecimal(quantityText, decimalPlaces = 3).toDouble(),
                // Preserva a unidade já válida e troca o texto legado "Kg/g" por "kg".
                unitOfMeasure = MeasureUnit.fromStored(currentIngredient?.unitOfMeasure).symbol,
                currentStock = digitsToDecimal(currentStockText, decimalPlaces = 3).toDouble()
            )
            notify(runOperation("", "Erro ao salvar no banco de dados.") { ingredientService.save(ingredient) })
        }
    }

    fun deleteIngredient(currentIngredient: Ingredient?) {
        if (currentIngredient == null) return
        viewModelScope.launch {
            notify(
                runOperation("", "Erro ao deletar do banco de dados.") {
                    ingredientService.delete(currentIngredient)
                }
            )
        }
    }

    private suspend fun notify(result: OperationResult) = when (result) {
        is OperationResult.Success -> savedChannel.send(Unit)
        is OperationResult.Error -> errorChannel.send(result.message)
    }

    /** Os campos têm máscara de casas fixas: os dígitos "1250" com duas casas valem 12,50. */
    private fun digitsToDecimal(text: String, decimalPlaces: Int): BigDecimal {
        val digits = text.filter(Char::isDigit)
        return if (digits.isEmpty()) BigDecimal.ZERO else BigDecimal(digits).movePointLeft(decimalPlaces)
    }

    // region TODO(Etapa 5): ponte para o Fragment em Java; remover e observar os fluxos acima.
    val ingredient: LiveData<Ingredient> =
        uiState.filterIsInstance<UiState.Success<Ingredient>>().map { it.data }.asLiveData()

    val saveSuccessEvent: LiveData<Boolean> = savedEvents.map { true }.asLiveData()

    val saveErrorEvent: LiveData<String> = errorEvents.asLiveData()
    // endregion
}
