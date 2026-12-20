package com.oliveira.meucaixa.viewmodel.sales

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.service.ProductService
import com.oliveira.meucaixa.model.service.SaleService
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class NewSaleViewModel(
    application: Application,
    private val userId: Long,
    private val productService: ProductService,
    private val saleService: SaleService
) : AndroidViewModel(application) {

    private constructor(application: Application, db: AppDatabase) : this(
        application,
        SessionManager(application).getLoggedInUserId(),
        ProductService(ProductRepository(db)),
        SaleService(db)
    )

    constructor(application: Application) : this(application, AppDatabase.getDatabase(application))

    private val searchQuery = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val foundProducts: Flow<List<Product>> =
        searchQuery.filterNotNull().flatMapLatest { productService.searchAvailable(userId, it) }

    /** Resultado da busca incremental (RF10). */
    val searchState: StateFlow<UiState<List<Product>>> =
        foundProducts.stateInUi(viewModelScope, "Não foi possível buscar os produtos.") { it.isEmpty() }

    private val _checkout = MutableStateFlow<UiState<Unit>>(UiState.Empty)

    /** Andamento do fechamento; [UiState.Empty] quando não há nenhum em curso. */
    val checkout: StateFlow<UiState<Unit>> = _checkout.asStateFlow()

    // TODO(Etapa 5): virar StateFlow. Hoje o CartAdapter altera a quantidade direto no SaleItem.
    private val cart = linkedMapOf<Long, SaleItem>()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun addItemToCart(product: Product, quantity: Double) {
        val existing = cart[product.id]
        if (existing != null) {
            existing.quantity += quantity
        } else {
            cart[product.id] =
                SaleItem(0, product.id, product.name, product.price, BigDecimal.ZERO, quantity)
        }
    }

    fun removeItemFromCart(productId: Long) {
        cart.remove(productId)
    }

    fun getCartItemsAsList(): List<SaleItem> = cart.values.toList()

    /** Fecha a venda. Em caso de erro, o carrinho é preservado (RF12). */
    fun checkout() {
        if (_checkout.value is UiState.Loading) return
        // Copia os itens: os originais continuam editáveis pela tela.
        val items = cart.values.map {
            SaleItem(0, it.productId, it.productName, it.productPrice, it.costPrice, it.quantity)
        }
        _checkout.value = UiState.Loading
        viewModelScope.launch {
            val result = runOperation("", "Não foi possível concluir a venda. Nada foi gravado.") {
                saleService.processCheckout(userId, items)
            }
            _checkout.value = when (result) {
                is OperationResult.Success -> {
                    cart.clear()
                    UiState.Success(Unit)
                }
                is OperationResult.Error -> UiState.Error(result.message)
            }
        }
    }

    fun resetCheckoutState() {
        _checkout.value = UiState.Empty
    }

    // region TODO(Etapa 5): ponte para os Fragments em Java; remover e observar os StateFlow.
    enum class CheckoutState { IDLE, LOADING, SUCCESS, ERROR }

    val checkoutState: LiveData<CheckoutState> = checkout.map {
        when (it) {
            UiState.Empty -> CheckoutState.IDLE
            UiState.Loading -> CheckoutState.LOADING
            is UiState.Success -> CheckoutState.SUCCESS
            is UiState.Error -> CheckoutState.ERROR
        }
    }.asLiveData()

    /**
     * O Fragment lê o valor sem observar. Por isso devolve um LiveData já preenchido com a
     * mensagem atual; um asLiveData() guardado ficaria vazio por não ter observador.
     */
    val checkoutErrorMessage: LiveData<String?>
        get() = MutableLiveData((checkout.value as? UiState.Error)?.message)

    @JvmField
    val searchResults: LiveData<List<Product>> = foundProducts.asLiveData()

    /** Entrega o produto uma única vez: a tela o inclui no carrinho a cada valor recebido. */
    fun getProductById(productId: Long): LiveData<Product?> =
        liveData { emit(productService.getProduct(productId, userId)) }

    /** Total e custo são calculados pelo SaleService; os valores da tela são ignorados. */
    @Suppress("UNUSED_PARAMETER")
    fun saveCompleteSale(totalValue: BigDecimal, totalCost: BigDecimal) = checkout()
    // endregion
}
