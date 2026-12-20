package com.oliveira.meucaixa.view.products

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ItemRecipeIngredientBinding
import com.oliveira.meucaixa.view.common.label
import com.oliveira.meucaixa.view.common.toCurrency
import com.oliveira.meucaixa.viewmodel.products.RecipeLine

class RecipeIngredientAdapter(private val onRemove: (RecipeLine) -> Unit) :
    ListAdapter<RecipeLine, RecipeIngredientAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemRecipeIngredientBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemRecipeIngredientBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val line = getItem(position)
        textIngredientName.text = line.name
        textIngredientQuantity.text = line.unit.label(line.quantity)
        textIngredientCost.text = root.context.getString(R.string.recipe_item_cost, line.cost.toCurrency())
        buttonRemoveIngredient.contentDescription = root.context.getString(R.string.cd_remove_ingredient, line.name)
        buttonRemoveIngredient.setOnClickListener { onRemove(line) }
    }

    private object Diff : DiffUtil.ItemCallback<RecipeLine>() {
        override fun areItemsTheSame(oldItem: RecipeLine, newItem: RecipeLine) =
            oldItem.ingredientId == newItem.ingredientId

        override fun areContentsTheSame(oldItem: RecipeLine, newItem: RecipeLine) = oldItem == newItem
    }
}
