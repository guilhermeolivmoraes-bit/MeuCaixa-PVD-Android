package com.oliveira.meucaixa.view.products

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentAddEditIngredientBinding
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.util.quantityStyle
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
import com.oliveira.meucaixa.viewmodel.products.AddEditIngredientViewModel
import com.oliveira.meucaixa.viewmodel.products.IngredientForm

class AddEditIngredientFragment : Fragment(R.layout.fragment_add_edit_ingredient) {

    private val viewModel: AddEditIngredientViewModel by viewModels()

    /** Evita que os dados gravados sobrescrevam a edição quando a tela volta ao primeiro plano. */
    private var isFormFilled = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentAddEditIngredientBinding.bind(view)
        val packageField = QuantityField(binding.editTextIngredientQuantity)
        val stockField = QuantityField(binding.editTextIngredientCurrentStock)

        val ingredientId = arguments?.getLong(ARG_INGREDIENT_ID, NEW_INGREDIENT) ?: NEW_INGREDIENT
        val isEditing = ingredientId != NEW_INGREDIENT
        isFormFilled = !isEditing || savedInstanceState?.getBoolean(KEY_FORM_FILLED) == true
        // A unidade precisa estar definida antes de o Android restaurar o texto dos campos.
        val restoredUnit = savedInstanceState?.getString(KEY_UNIT)?.let(MeasureUnit::fromStored)
        if (isEditing) viewModel.load(ingredientId, restoredUnit) else restoredUnit?.let(viewModel::selectUnit)

        binding.textTitle.setText(if (isEditing) R.string.edit_ingredient else R.string.add_ingredient)
        binding.buttonDelete.isVisible = isEditing
        binding.editTextIngredientPrice.addTextChangedListener(MoneyTextWatcher(binding.editTextIngredientPrice))

        val unitButtons = unitButtons(binding)
        unitButtons.forEach { (unit, button) ->
            button.setOnClickListener {
                if (viewModel.selectUnit(unit)) {
                    packageField.setText("")
                    stockField.setText("")
                }
                // Tocar na unidade já escolhida não pode desmarcá-la.
                binding.toggleUnit.check(button.id)
            }
        }
        showUnit(binding, unitButtons, packageField, stockField, viewModel.unit.value)

        listOf(
            binding.editTextIngredientName, binding.editTextIngredientPrice,
            binding.editTextIngredientQuantity, binding.editTextIngredientCurrentStock
        ).forEach { it.doAfterTextChanged { updateSaveButton(binding) } }
        binding.buttonSave.setOnClickListener { viewModel.save(readForm(binding)) }
        binding.buttonDelete.setOnClickListener {
            val name = binding.editTextIngredientName.text.toString()
            confirmDeletion(R.string.delete_ingredient, getString(R.string.delete_ingredient_message, name)) {
                viewModel.delete()
            }
        }
        val leave = { leaveForm(viewModel.hasUnsavedChanges(readForm(binding))) }
        binding.buttonBack.setOnClickListener { leave() }
        onBackPressed(leave)

        collectWhenStarted(viewModel.unit) { unit ->
            showUnit(binding, unitButtons, packageField, stockField, unit)
            updateSaveButton(binding)
        }
        collectWhenStarted(viewModel.isUnitLocked) { isLocked ->
            unitButtons.values.forEach { it.isEnabled = !isLocked }
            binding.textUnitLocked.isVisible = isLocked
        }
        collectWhenStarted(viewModel.uiState) { state ->
            binding.progress.isVisible = state is UiState.Loading
            binding.formScroll.isVisible = state !is UiState.Loading
            if (state is UiState.Error) showMessage(state.message)
            if (state is UiState.Success && !isFormFilled) {
                isFormFilled = true
                fillForm(binding, packageField, stockField, state.data)
            }
            updateSaveButton(binding)
        }
        collectWhenStarted(viewModel.isSubmitting) { updateSaveButton(binding) }
        collectWhenStarted(viewModel.results) { result ->
            showMessage(result.message)
            if (result is OperationResult.Success) findNavController().popBackStack()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FORM_FILLED, isFormFilled)
        outState.putString(KEY_UNIT, viewModel.unit.value.symbol)
    }

    private fun unitButtons(binding: FragmentAddEditIngredientBinding): Map<MeasureUnit, Button> = mapOf(
        MeasureUnit.UNIT to binding.buttonUnitEach,
        MeasureUnit.GRAM to binding.buttonUnitGram,
        MeasureUnit.KILOGRAM to binding.buttonUnitKilogram,
        MeasureUnit.MILLILITER to binding.buttonUnitMilliliter,
        MeasureUnit.LITER to binding.buttonUnitLiter
    )

    private fun showUnit(
        binding: FragmentAddEditIngredientBinding,
        unitButtons: Map<MeasureUnit, Button>,
        packageField: QuantityField,
        stockField: QuantityField,
        unit: MeasureUnit
    ) {
        unitButtons[unit]?.let { binding.toggleUnit.check(it.id) }
        packageField.style = unit.quantityStyle
        stockField.style = unit.quantityStyle
        binding.layoutIngredientQuantity.hint = getString(R.string.package_quantity, unit.symbol)
        binding.layoutIngredientCurrentStock.hint = getString(R.string.current_stock, unit.symbol)
    }

    private fun fillForm(
        binding: FragmentAddEditIngredientBinding,
        packageField: QuantityField,
        stockField: QuantityField,
        form: IngredientForm
    ) {
        packageField.style = form.unit.quantityStyle
        stockField.style = form.unit.quantityStyle
        binding.editTextIngredientName.setText(form.name)
        binding.editTextIngredientPrice.setText(form.price)
        packageField.setText(form.packageQuantity)
        stockField.setText(form.stock)
    }

    private fun readForm(binding: FragmentAddEditIngredientBinding) = IngredientForm(
        name = binding.editTextIngredientName.text.toString(),
        price = binding.editTextIngredientPrice.text.toString(),
        packageQuantity = binding.editTextIngredientQuantity.text.toString(),
        stock = binding.editTextIngredientCurrentStock.text.toString(),
        unit = viewModel.unit.value
    )

    private fun updateSaveButton(binding: FragmentAddEditIngredientBinding) {
        val isLoaded = viewModel.uiState.value.let { it is UiState.Success || it is UiState.Empty }
        val form = readForm(binding)
        val isValid = form.isValid
        binding.layoutIngredientQuantity.showQuantityError(form.packageQuantity, form.unit.quantityStyle)
        binding.layoutIngredientCurrentStock.showQuantityError(form.stock, form.unit.quantityStyle)
        val isSubmitting = viewModel.isSubmitting.value
        binding.buttonSave.isEnabled = isLoaded && isValid && !isSubmitting
        binding.buttonDelete.isEnabled = isLoaded && !isSubmitting
        binding.textSaveHint.isVisible = !isValid
    }

    private companion object {
        const val ARG_INGREDIENT_ID = "ingredientId"
        const val NEW_INGREDIENT = -1L
        const val KEY_FORM_FILLED = "formFilled"
        const val KEY_UNIT = "unit"
    }
}
