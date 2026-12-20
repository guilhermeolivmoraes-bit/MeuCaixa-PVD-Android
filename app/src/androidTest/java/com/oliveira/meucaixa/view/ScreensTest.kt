package com.oliveira.meucaixa.view

import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ActivityMainBinding
import com.oliveira.meucaixa.view.main.MainActivity
import com.oliveira.meucaixa.view.products.AddEditProductFragment
import com.oliveira.meucaixa.view.products.RecipeIngredientsBottomSheet
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Abre todas as telas nos dois temas, sem gravar nada. Exige a tela do aparelho desbloqueada. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @After
    fun restoreTheme() = setNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

    @Test
    fun telasAbremNoTemaClaro() = openAll(AppCompatDelegate.MODE_NIGHT_NO)

    @Test
    fun telasAbremNoTemaEscuro() = openAll(AppCompatDelegate.MODE_NIGHT_YES)

    private fun setNightMode(mode: Int) =
        instrumentation.runOnMainSync { AppCompatDelegate.setDefaultNightMode(mode) }

    private fun openAll(nightMode: Int) {
        setNightMode(nightMode)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            SCREENS.forEach { (destination, hasBottomNav) ->
                scenario.onActivity { it.navController().navigate(destination, arguments(destination)) }
                settle()
                scenario.onActivity { activity ->
                    val expected = if (destination == R.id.main_app_nav_graph) R.id.navigation_dashboard else destination
                    assertEquals(expected, activity.navController().currentDestination?.id)
                    assertEquals(hasBottomNav, activity.binding().bottomNavView.isVisible)
                    assertTrue(activity.currentScreen().requireView().isShown)
                }
                // Recria a tela como em uma rotação.
                scenario.recreate()
                settle()
            }
            openRecipe(scenario)
        }
    }

    private fun openRecipe(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { it.navController().navigate(R.id.addEditProductFragment) }
        settle()
        scenario.onActivity {
            RecipeIngredientsBottomSheet().show(it.currentScreen().childFragmentManager, "recipe")
        }
        settle()
        scenario.recreate()
        settle()
        scenario.onActivity {
            val product = it.currentScreen() as AddEditProductFragment
            assertTrue(product.childFragmentManager.findFragmentByTag("recipe")!!.requireView().isShown)
        }
    }

    private fun arguments(destination: Int) = when (destination) {
        R.id.addEditProductFragment -> bundleOf("productId" to 1L)
        R.id.addEditIngredientFragment -> bundleOf("ingredientId" to 1L)
        else -> null
    }

    private fun settle() {
        Thread.sleep(SETTLE_MS)
        instrumentation.waitForIdleSync()
    }

    private fun MainActivity.binding() =
        ActivityMainBinding.bind(findViewById<ViewGroup>(android.R.id.content).getChildAt(0))

    private fun MainActivity.host(): NavHostFragment = binding().navHostFragment.getFragment()

    private fun MainActivity.navController(): NavController = host().navController

    private fun MainActivity.currentScreen() = host().childFragmentManager.primaryNavigationFragment!!

    private companion object {
        const val SETTLE_MS = 350L

        /** Destino e se a barra inferior deve aparecer nele. */
        val SCREENS = listOf(
            R.id.signUpFragment to false,
            R.id.loginFragment to false,
            R.id.main_app_nav_graph to true,
            R.id.navigation_products to true,
            R.id.addEditProductFragment to false,
            R.id.addEditIngredientFragment to false,
            R.id.navigation_sale to true,
            R.id.productSearchFragment to true,
            R.id.navigation_reports to true
        )
    }
}
