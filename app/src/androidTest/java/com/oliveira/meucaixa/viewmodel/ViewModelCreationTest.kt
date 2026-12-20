package com.oliveira.meucaixa.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oliveira.meucaixa.viewmodel.auth.AuthViewModel
import com.oliveira.meucaixa.viewmodel.dashboard.DashboardViewModel
import com.oliveira.meucaixa.viewmodel.products.AddEditIngredientViewModel
import com.oliveira.meucaixa.viewmodel.products.AddEditProductViewModel
import com.oliveira.meucaixa.viewmodel.products.ProductListViewModel
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel
import com.oliveira.meucaixa.viewmodel.sales.ReportsViewModel
import org.junit.Test
import org.junit.runner.RunWith

/** A factory padrão cria o ViewModel por reflexão e só encontra o construtor (Application). */
@RunWith(AndroidJUnit4::class)
class ViewModelCreationTest {

    @Test
    fun factoryPadraoCriaTodosOsViewModels() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val application = instrumentation.targetContext.applicationContext as Application
        instrumentation.runOnMainSync {
            val store = ViewModelStore()
            val provider = ViewModelProvider(
                store, ViewModelProvider.AndroidViewModelFactory.getInstance(application)
            )
            listOf(
                AuthViewModel::class.java,
                DashboardViewModel::class.java,
                ProductListViewModel::class.java,
                AddEditProductViewModel::class.java,
                AddEditIngredientViewModel::class.java,
                NewSaleViewModel::class.java,
                ReportsViewModel::class.java
            ).forEach { provider[it] }
            store.clear()
        }
    }
}
