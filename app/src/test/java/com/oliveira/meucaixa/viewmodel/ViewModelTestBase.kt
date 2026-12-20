package com.oliveira.meucaixa.viewmodel

import android.app.Application
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import com.oliveira.meucaixa.ImmediateTransactionRunner
import com.oliveira.meucaixa.daoMock
import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.dao.ProductDao
import com.oliveira.meucaixa.model.dao.ProductIngredientDao
import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.repository.IngredientRepository
import com.oliveira.meucaixa.model.repository.ProductRepository
import com.oliveira.meucaixa.model.repository.SaleRepository
import com.oliveira.meucaixa.model.service.IngredientService
import com.oliveira.meucaixa.model.service.ProductService
import com.oliveira.meucaixa.model.service.SaleService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails

@OptIn(ExperimentalCoroutinesApi::class)
abstract class ViewModelTestBase {

    @get:Rule
    val instantTaskExecutor = InstantTaskExecutorRule()

    protected val application: Application = mock(Application::class.java)
    protected val productDao: ProductDao = daoMock()
    protected val ingredientDao: IngredientDao = daoMock()
    protected val recipeDao: ProductIngredientDao = daoMock()
    protected val saleDao: SaleDao = daoMock()

    protected val productService = ProductService(
        ProductRepository(productDao, recipeDao, ImmediateTransactionRunner())
    )
    protected val ingredientService = IngredientService(IngredientRepository(ingredientDao))
    protected val saleService = SaleService(
        ImmediateTransactionRunner(), SaleRepository(saleDao), productDao, ingredientDao, recipeDao
    )

    @Before
    fun setMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMainDispatcher() = Dispatchers.resetMain()

    protected fun callsTo(mock: Any, method: String) =
        mockingDetails(mock).invocations.filter { it.method.name == method }

    /** Registra os estados enquanto o teste roda, como uma tela observando. */
    protected fun <T> TestScope.collectStates(flow: StateFlow<T>): List<T> = collectEvents(flow)

    protected fun <T> TestScope.collectEvents(flow: Flow<T>): List<T> {
        val states = mutableListOf<T>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect(states::add) }
        return states
    }

    /** Observa como o Fragment em Java faz e registra os valores entregues. */
    protected fun <T> LiveData<T>.observed(): List<T> {
        val values = mutableListOf<T>()
        observeForever { values.add(it) }
        return values
    }

    protected companion object {
        const val USER = 1L
    }
}
