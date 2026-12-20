package com.oliveira.meucaixa.view.products

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentAddEditProductBinding
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.confirmDeletion
import com.oliveira.meucaixa.view.common.leaveForm
import com.oliveira.meucaixa.view.common.onBackPressed
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.common.showQuantityError
import com.oliveira.meucaixa.view.utils.MoneyTextWatcher
import com.oliveira.meucaixa.view.utils.QuantityField
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.products.AddEditProductViewModel
import com.oliveira.meucaixa.viewmodel.products.ProductForm

class AddEditProductFragment : Fragment(R.layout.fragment_add_edit_product) {

    private val viewModel: AddEditProductViewModel by viewModels()

    /** Evita que os dados gravados sobrescrevam a edição quando a tela volta ao primeiro plano. */
    private var isFormFilled = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentAddEditProductBinding.bind(view)
        val stockField = QuantityField(binding.editTextProductStock)

        val productId = arguments?.getLong(ARG_PRODUCT_ID, NEW_PRODUCT) ?: NEW_PRODUCT
        val isEditing = productId != NEW_PRODUCT
        isFormFilled = !isEditing || savedInstanceState?.getBoolean(KEY_FORM_FILLED) == true
        val restoredRecipe = savedInstanceState?.readRecipe()
        if (isEditing) viewModel.load(productId, restoredRecipe) else restoredRecipe?.let(viewModel::restoreRecipe)

        binding.textTitle.setText(if (isEditing) R.string.edit_product else R.string.add_product)
        binding.buttonDelete.isVisible = isEditing
        setupFields(binding, stockField)
        setupActions(binding)

        collectWhenStarted(viewModel.uiState) { state ->
            binding.progress.isVisible = state is UiState.Loading
            binding.formScroll.isVisible = state !is UiState.Loading
            if (state is UiState.Error) showMessage(state.message)
            if (state is UiState.Success && !isFormFilled) {
                isFormFilled = true
                fillForm(binding, stockField, state.data)
            }
            updateForm(binding, stockField)
        }
        collectWhenStarted(viewModel.isSubmitting) { updateButtons(binding) }
        collectWhenStarted(viewModel.results) { result ->
            showMessage(result.message)
            if (result is OperationResult.Success) findNavController().popBackStack()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FORM_FILLED, isFormFilled)
        // Antes de carregar ainda não há receita em edição para preservar.
        if (isFormFilled) {
            val recipe = viewModel.recipeSnapshot()
            outState.putLongArray(KEY_RECIPE_IDS, recipe.keys.toLongArray())
            outState.putDoubleArray(KEY_RECIPE_QUANTITIES, recipe.values.toDoubleArray())
        }
    }

    private fun Bundle.readRecipe(): Map<Long, Double>? {
        val ids = getLongArray(KEY_RECIPE_IDS) ?: return null
        val quantities = getDoubleArray(KEY_RECIPE_QUANTITIES) ?: return null
        return ids.zip(quantities.asIterable()).toMap()
    }

    private fun setupFields(binding: FragmentAddEditProductBinding, stockField: QuantityField) {
        with(binding) {
            editTextProductPrice.addTextChangedListener(MoneyTextWatcher(editTextProductPrice))
            editTextCostPrice.addTextChangedListener(MoneyTextWatcher(editTextCostPrice))
            listOf(editTextProductName, editTextProductPrice, editTextProductStock, editTextCostPrice)
                .forEach { it.doAfterTextChanged { updateButtons(binding) } }
            radioGroupUnitType.setOnCheckedChangeListener { _, _ -> updateForm(binding, stockField) }
            switchOwnProduction.setOnCheckedChangeListener { _, _ -> updateForm(binding, stockField) }
        }
    }

    private fun setupActions(binding: FragmentAddEditProductBinding) {
        binding.buttonSave.setOnClickListener { viewModel.save(readForm(binding)) }
        binding.buttonDelete.setOnClickListener {
            val name = binding.editTextProductName.text.toString()
            confirmDeletion(R.string.delete_product, getString(R.string.delete_product_message, name)) {
                viewModel.delete()
            }
        }
        binding.buttonManageIngredients.setOnClickListener {
            if (childFragmentManager.findFragmentByTag(RECIPE_TAG) == null) {
                RecipeIngredientsBottomSheet().show(childFragmentManager, RECIPE_TAG)
            }
        }
        val leave = { leaveForm(viewModel.hasUnsavedChanges(readForm(binding))) }
        binding.buttonBack.setOnClickListener { leave() }
        onBackPressed(leave)
    }

    private fun fillForm(binding: FragmentAddEditProductBinding, stockField: QuantityField, form: ProductForm) {
        binding.editTextProductName.setText(form.name)
        binding.editTextProductPrice.setText(form.price)
        binding.editTextCostPrice.setText(form.costPrice)
        binding.radioGroupUnitType.check(if (form.isSoldByWeight) R.id.radio_peso else R.id.radio_unidade)
        binding.switchOwnProduction.isChecked = form.isOwnProduction
        stockField.setText(form.stock)
    }

    private fun readForm(binding: FragmentAddEditProductBinding) = ProductForm(
        name = binding.editTextProductName.text.toString(),
        price = binding.editTextProductPrice.text.toString(),
        costPrice = binding.editTextCostPrice.text.toString(),
        stock = binding.editTextProductStock.text.toString(),
        isSoldByWeight = binding.radioPeso.isChecked,
        isOwnProduction = binding.switchOwnProduction.isChecked
    )

    private fun updateForm(binding: FragmentAddEditProductBinding, stockField: QuantityField) {
        val isOwnProduction = binding.switchOwnProduction.isChecked
        binding.layoutCostPrice.isVisible = !isOwnProduction
        binding.buttonManageIngredients.isVisible = isOwnProduction
        stockField.style = ProductForm.stockStyle(binding.radioPeso.isChecked)
        updateButtons(binding)
    }

    private fun updateButtons(binding: FragmentAddEditProductBinding) {
        val form = readForm(binding)
        val isLoaded = viewModel.uiState.value.let { it is UiState.Success || it is UiState.Empty }
        val isSubmitting = viewModel.isSubmitting.value
        binding.layoutProductStock.showQuantityError(form.stock, form.stockStyle)
        binding.buttonSave.isEnabled = isLoaded && form.isValid && !isSubmitting
        binding.buttonDelete.isEnabled = isLoaded && !isSubmitting
        binding.textSaveHint.isVisible = !form.isValid
    }

    private companion object {
        const val ARG_PRODUCT_ID = "productId"
        const val NEW_PRODUCT = -1L
        const val RECIPE_TAG = "recipe"
        const val KEY_FORM_FILLED = "formFilled"
        const val KEY_RECIPE_IDS = "recipeIds"
        const val KEY_RECIPE_QUANTITIES = "recipeQuantities"
    }
}
