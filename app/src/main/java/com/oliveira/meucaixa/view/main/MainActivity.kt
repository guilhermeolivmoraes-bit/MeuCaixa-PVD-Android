package com.oliveira.meucaixa.view.main

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = binding.navHostFragment.getFragment<NavHostFragment>().navController
        binding.bottomNavView.setupWithNavController(navController)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNavView.isVisible = destination.id !in SCREENS_WITHOUT_BOTTOM_NAV
        }
        // "Início" limpa a pilha do app; sem isso, voltar levaria às telas de login.
        binding.bottomNavView.setOnItemSelectedListener { item ->
            if (item.itemId == R.id.navigation_dashboard) {
                navController.navigate(R.id.action_main_app_to_dashboard)
                true
            } else {
                NavigationUI.onNavDestinationSelected(item, navController)
            }
        }
    }

    private companion object {
        /** Telas de acesso e formulários, que não devem ser abandonados por engano (RNF02). */
        val SCREENS_WITHOUT_BOTTOM_NAV = setOf(
            R.id.welcomeFragment, R.id.loginFragment, R.id.signUpFragment,
            R.id.addEditProductFragment, R.id.addEditIngredientFragment
        )
    }
}
