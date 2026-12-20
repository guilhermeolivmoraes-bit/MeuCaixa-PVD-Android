package com.oliveira.meucaixa.view.sales

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentNewSaleBinding
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.common.toCurrency
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.sales.NewSaleViewModel

class NewSaleFragment : Fragment(R.layout.fragment_new_sale) {

    private val viewModel: NewSaleViewModel by viewModels()

    private var errorDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFragmentResultListener(PRODUCT_REQUEST) { _, result ->
            viewModel.addProduct(result.getLong(PRODUCT_ID))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentNewSaleBinding.bind(view)
        val adapter = CartAdapter(
            onIncrease = viewModel::increaseQuantity,
            onDecrease = viewModel::decreaseQuantity,
            onRemove = viewModel::removeFromCart
        )
        binding.recyclerViewCart.adapter = adapter
        binding.buttonBack.setOnClickListener { findNavController().popBackStack() }
        binding.buttonSearchProduct.setOnClickListener {
            findNavController().navigate(R.id.action_newSale_to_productSearch)
        }
        binding.buttonFinalizeSale.setOnClickListener { viewModel.checkout() }

        collectWhenStarted(viewModel.cart) { cart ->
            adapter.submitList(cart.items)
            binding.recyclerViewCart.isVisible = cart.items.isNotEmpty()
            binding.emptyCartView.isVisible = cart.items.isEmpty()
            binding.textTotalValue.text = cart.total.toCurrency()
            binding.buttonFinalizeSale.isEnabled = cart.items.isNotEmpty()
        }
        collectWhenStarted(viewModel.messages) { showMessage(it) }
        collectWhenStarted(viewModel.checkout) { state ->
            binding.overlayLoading.isVisible = state is UiState.Loading
            when (state) {
                is UiState.Success -> {
                    viewModel.resetCheckoutState()
                    showMessage(getString(R.string.sale_saved))
                    findNavController().popBackStack()
                }
                is UiState.Error -> showCheckoutError(state.message)
                UiState.Empty, UiState.Loading -> Unit
            }
        }
    }

    /** O erro só é descartado quando a pessoa confirma; girar a tela mostra o aviso de novo. */
    private fun showCheckoutError(message: String) {
        if (errorDialog != null) return
        errorDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.sale_error)
            .setMessage(message)
            .setPositiveButton(R.string.understood) { _, _ ->
                errorDialog = null
                viewModel.resetCheckoutState()
            }
            .setCancelable(false)
            .show()
    }

    override fun onDestroyView() {
        errorDialog?.dismiss()
        errorDialog = null
        super.onDestroyView()
    }

    companion object {
        /** A tela de busca devolve o produto escolhido por este pedido. */
        const val PRODUCT_REQUEST = "sale_product_req"
        const val PRODUCT_ID = "productId"
    }
}
