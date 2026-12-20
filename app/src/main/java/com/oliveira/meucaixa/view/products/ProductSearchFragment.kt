package com.oliveira.meucaixa.view.products

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentProductSearchBinding
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.sales.NewSaleFragment
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel

class ProductSearchFragment : Fragment(R.layout.fragment_product_search) {

    /** Usado só para a busca; o carrinho fica no ViewModel de NewSaleFragment. */
    private val viewModel: NewSaleViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentProductSearchBinding.bind(view)
        val adapter = ProductSearchAdapter { product ->
            setFragmentResult(
                NewSaleFragment.PRODUCT_REQUEST, bundleOf(NewSaleFragment.PRODUCT_ID to product.id)
            )
            findNavController().popBackStack()
        }
        binding.recyclerViewSearchResults.adapter = adapter
        binding.buttonBack.setOnClickListener { findNavController().popBackStack() }
        binding.editTextRealSearch.doAfterTextChanged { viewModel.setSearchQuery(it.toString()) }
        viewModel.setSearchQuery(binding.editTextRealSearch.text.toString())
        showKeyboard(binding.editTextRealSearch)

        collectWhenStarted(viewModel.searchState) { state ->
            adapter.submitList((state as? UiState.Success)?.data.orEmpty())
            binding.textSearchStatus.isVisible = state !is UiState.Success
            binding.textSearchStatus.text = when (state) {
                UiState.Loading -> getString(R.string.loading)
                UiState.Empty -> getString(R.string.no_products_found)
                is UiState.Error -> state.message
                is UiState.Success -> null
            }
        }
    }

    private fun showKeyboard(field: View) {
        field.requestFocus()
        // O teclado só abre depois que o campo está na janela.
        field.post {
            activity?.let { WindowCompat.getInsetsController(it.window, field).show(WindowInsetsCompat.Type.ime()) }
        }
    }
}
