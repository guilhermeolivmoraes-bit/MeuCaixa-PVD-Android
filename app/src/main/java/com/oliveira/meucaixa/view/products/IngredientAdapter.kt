package com.oliveira.meucaixa.view.products

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ItemProductBinding
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.view.common.label
import com.oliveira.meucaixa.view.common.toCurrency

class IngredientAdapter(
    private val onEdit: (Ingredient) -> Unit,
    private val onDelete: (Ingredient) -> Unit
) : ListAdapter<Ingredient, IngredientAdapter.ViewHolder>(Diff) {

    /** Usa o mesmo layout da lista de produtos. */
    class ViewHolder(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val ingredient = getItem(position)
        val context = root.context
        val unit = MeasureUnit.fromStored(ingredient.unitOfMeasure)

        textPrimary.text = ingredient.name
        textSecondary.text = ingredient.packagePrice.toCurrency()
        textTertiary.text = context.getString(R.string.package_value, unit.label(ingredient.packageQuantity))
        iconWarning.isVisible = false

        btnEdit.contentDescription = context.getString(R.string.cd_edit, ingredient.name)
        btnDelete.contentDescription = context.getString(R.string.cd_delete, ingredient.name)
        btnEdit.setOnClickListener { onEdit(ingredient) }
        btnDelete.setOnClickListener { onDelete(ingredient) }
    }

    private object Diff : DiffUtil.ItemCallback<Ingredient>() {
        override fun areItemsTheSame(oldItem: Ingredient, newItem: Ingredient) = oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Ingredient, newItem: Ingredient) =
            oldItem.name == newItem.name &&
                oldItem.packagePrice == newItem.packagePrice &&
                oldItem.packageQuantity == newItem.packageQuantity &&
                oldItem.unitOfMeasure == newItem.unitOfMeasure
    }
}
