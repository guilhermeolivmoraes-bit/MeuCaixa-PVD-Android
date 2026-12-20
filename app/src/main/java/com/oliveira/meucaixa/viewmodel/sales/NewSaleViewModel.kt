package com.oliveira.meucaixa.viewmodel.sales

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.Cart
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.entity.isOutOfStock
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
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

    private val _cart = MutableStateFlow(Cart())
    val cart: StateFlow<Cart> = _cart.asStateFlow()

    private val messageChannel = Channel<String>(Channel.BUFFERED)

    /** Avisos para exibir uma única vez. */
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    /** Inclui uma unidade (ou 1 kg) do produto escolhido na busca. */
    fun addProduct(productId: Long) {
        viewModelScope.launch {
            var product: Product? = null
            val result = runOperation("", ADD_ERROR) { product = productService.getProduct(productId, userId) }
            val found = product
            when {
                result is OperationResult.Error || found == null -> messageChannel.send(ADD_ERROR)
                found.isOutOfStock -> messageChannel.send("Produto sem estoque: ${found.name}")
                else -> _cart.update { it.add(found, 1.0) }
            }
        }
    }

    fun increaseQuantity(productId: Long) = _cart.update { it.changeQuantity(productId, 1.0) }

    fun decreaseQuantity(productId: Long) = _cart.update { it.changeQuantity(productId, -1.0) }

    fun removeFromCart(productId: Long) = _cart.update { it.remove(productId) }

    /** Fecha a venda. Em caso de erro, o carrinho é preservado (RF12). */
    fun checkout() {
        if (_checkout.value is UiState.Loading) return
        // O custo é apurado pelo SaleService no momento da venda.
        val items = _cart.value.items.map {
            SaleItem(0, it.productId, it.name, it.unitPrice, BigDecimal.ZERO, it.quantity)
        }
        if (items.isEmpty()) return
        _checkout.value = UiState.Loading
        viewModelScope.launch {
            val result = runOperation("", "Não foi possível concluir a venda. Nada foi gravado.") {
                saleService.processCheckout(userId, items)
            }
            _checkout.value = when (result) {
                is OperationResult.Success -> {
                    _cart.value = Cart()
                    UiState.Success(Unit)
                }
                is OperationResult.Error -> UiState.Error(result.message)
            }
        }
    }

    /** Chamar depois que a tela tratar o sucesso ou a pessoa fechar o aviso de erro. */
    fun resetCheckoutState() {
        _checkout.value = UiState.Empty
    }

    private companion object {
        const val ADD_ERROR = "Não foi possível incluir o produto. Tente novamente."
    }
}
