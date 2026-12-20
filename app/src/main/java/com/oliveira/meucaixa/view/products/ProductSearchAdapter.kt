package com.oliveira.meucaixa.view.products

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.oliveira.meucaixa.databinding.ItemSearchResultBinding
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.view.common.stockLabel
import com.oliveira.meucaixa.view.common.toCurrency

class ProductSearchAdapter(private val onChoose: (Product) -> Unit) :
    ListAdapter<Product, ProductSearchAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemSearchResultBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemSearchResultBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val product = getItem(position)
        searchResultName.text = product.name
        searchResultStock.text = root.context.stockLabel(product)
        searchResultPrice.text = product.price.toCurrency()
        root.setOnClickListener { onChoose(product) }
    }

    private object Diff : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product) = oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Product, newItem: Product) =
            oldItem.name == newItem.name &&
                oldItem.price == newItem.price &&
                oldItem.stock == newItem.stock &&
                oldItem.unitType == newItem.unitType
    }
}
