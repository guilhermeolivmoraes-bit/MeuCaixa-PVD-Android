package com.oliveira.meucaixa.view.products

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.BottomSheetRecipeIngredientsBinding
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.util.quantityStyle
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.confirmDeletion
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.common.toCurrency
import com.oliveira.meucaixa.view.utils.QuantityField
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.products.AddEditProductViewModel
import com.oliveira.meucaixa.viewmodel.products.Recipe
import com.oliveira.meucaixa.viewmodel.products.RecipeInputError
import com.oliveira.meucaixa.viewmodel.products.RecipeLine

/** Edita a receita do produto aberto em [AddEditProductFragment], que precisa ser o pai. */
class RecipeIngredientsBottomSheet : BottomSheetDialogFragment(R.layout.bottom_sheet_recipe_ingredients) {

    private val viewModel: AddEditProductViewModel by viewModels({ requireParentFragment() })

    /** Item da lista suspensa; o nome é só o texto, pois dois insumos podem ter nomes iguais. */
    private class Option(val ingredient: Ingredient) {
        override fun toString() = ingredient.name.orEmpty()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireDialog() as BottomSheetDialog).behavior.state = BottomSheetBehavior.STATE_EXPANDED

        val binding = BottomSheetRecipeIngredientsBinding.bind(view)
        val quantityField = QuantityField(binding.editTextRecipeQuantity)
        val adapter = RecipeIngredientAdapter(::confirmRemoval)
        binding.recyclerViewRecipeIngredients.adapter = adapter
        showSelection(binding, quantityField, viewModel.selectedIngredient.value)

        binding.autoCompleteIngredient.setOnItemClickListener { parent, _, position, _ ->
            quantityField.setText("")
            viewModel.selectIngredient((parent.getItemAtPosition(position) as Option).ingredient)
        }
        binding.editTextRecipeQuantity.doAfterTextChanged { binding.layoutQuantity.error = null }
        binding.buttonAddIngredient.setOnClickListener { addIngredient(binding, quantityField) }
        binding.buttonConfirmRecipe.setOnClickListener {
            requireParentFragment().showMessage(getString(R.string.recipe_confirmed))
            dismiss()
        }

        collectWhenStarted(viewModel.ingredients) { showOptions(binding, it) }
        collectWhenStarted(viewModel.selectedIngredient) { showSelection(binding, quantityField, it) }
        collectWhenStarted(viewModel.recipe) { recipe ->
            adapter.submitList(recipe.lines)
            showRecipe(binding, recipe)
        }
    }

    private fun showOptions(binding: BottomSheetRecipeIngredientsBinding, state: UiState<List<Ingredient>>) {
        val options = (state as? UiState.Success)?.data.orEmpty().map(::Option)
        binding.autoCompleteIngredient.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, options)
        )
        binding.layoutSelectIngredient.helperText = when (state) {
            UiState.Loading -> getString(R.string.loading)
            UiState.Empty -> getString(R.string.no_ingredients_to_choose)
            is UiState.Error -> state.message
            is UiState.Success -> null
        }
        binding.buttonAddIngredient.isEnabled = state is UiState.Success
    }

    private fun showSelection(
        binding: BottomSheetRecipeIngredientsBinding,
        quantityField: QuantityField,
        ingredient: Ingredient?
    ) {
        // false: não filtra a lista pelo texto escolhido.
        binding.autoCompleteIngredient.setText(ingredient?.name.orEmpty(), false)
        if (ingredient != null) binding.layoutSelectIngredient.error = null
        val unit = ingredient?.let { MeasureUnit.fromStored(it.unitOfMeasure) }
        unit?.let { quantityField.style = it.quantityStyle }
        binding.editTextRecipeQuantity.isEnabled = unit != null
        binding.layoutQuantity.hint =
            if (unit == null) getString(R.string.quantity_used)
            else getString(R.string.quantity_used_in_unit, unit.symbol)
    }

    private fun addIngredient(binding: BottomSheetRecipeIngredientsBinding, quantityField: QuantityField) {
        when (viewModel.addSelectedIngredient(binding.editTextRecipeQuantity.text.toString())) {
            null -> quantityField.setText("")
            RecipeInputError.NO_INGREDIENT ->
                binding.layoutSelectIngredient.error = getString(R.string.error_select_ingredient)
            RecipeInputError.DUPLICATE ->
                binding.layoutSelectIngredient.error = getString(R.string.error_duplicate_ingredient)
            RecipeInputError.INVALID_QUANTITY ->
                binding.layoutQuantity.error = getString(R.string.error_recipe_quantity)
        }
    }

    private fun showRecipe(binding: BottomSheetRecipeIngredientsBinding, recipe: Recipe) {
        binding.textTotalCost.text = getString(R.string.recipe_total_cost, recipe.totalCost.toCurrency())
        binding.textCostAlert.isVisible = recipe.hasIncompleteCost
        binding.textRecipeStatus.isVisible = recipe.lines.isEmpty()
    }

    private fun confirmRemoval(line: RecipeLine) = confirmDeletion(
        R.string.remove_ingredient,
        getString(R.string.remove_ingredient_message, line.name),
        confirmLabel = R.string.remove
    ) { viewModel.removeIngredient(line.ingredientId) }
}
