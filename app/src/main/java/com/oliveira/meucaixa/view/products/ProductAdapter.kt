package com.oliveira.meucaixa.view.products

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ItemProductBinding
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.isOutOfStock
import com.oliveira.meucaixa.view.common.stockLabel
import com.oliveira.meucaixa.view.common.toCurrency

private const val LOW_STOCK = 5

class ProductAdapter(
    private val onEdit: (Product) -> Unit,
    private val onDelete: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val product = getItem(position)
        val context = root.context
        // Produção própria não acompanha estoque baixo, mas também não é vendida sem estoque.
        val needsAttention = product.isOutOfStock || (!product.isOwnProduction && product.stock <= LOW_STOCK)

        textPrimary.text = product.name
        textSecondary.text = product.price.toCurrency()
        textTertiary.text =
            if (product.isOwnProduction && !product.isOutOfStock) context.getString(R.string.own_production)
            else context.stockLabel(product)
        textTertiary.setTextColor(
            MaterialColors.getColor(
                root,
                if (needsAttention) com.google.android.material.R.attr.colorError
                else com.google.android.material.R.attr.colorOnSurfaceVariant
            )
        )
        iconWarning.isVisible = needsAttention
        // "Sem estoque" já está escrito ao lado; o ícone só informa quando é estoque baixo.
        iconWarning.contentDescription =
            if (product.isOutOfStock) null else context.getString(R.string.low_stock)

        btnEdit.contentDescription = context.getString(R.string.cd_edit, product.name)
        btnDelete.contentDescription = context.getString(R.string.cd_delete, product.name)
        btnEdit.setOnClickListener { onEdit(product) }
        btnDelete.setOnClickListener { onDelete(product) }
    }

    private object Diff : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product) = oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Product, newItem: Product) =
            oldItem.name == newItem.name &&
                oldItem.price == newItem.price &&
                oldItem.stock == newItem.stock &&
                oldItem.unitType == newItem.unitType &&
                oldItem.isOwnProduction == newItem.isOwnProduction
    }
}
