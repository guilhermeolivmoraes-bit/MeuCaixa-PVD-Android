package com.oliveira.meucaixa.view.sales

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ItemCartBinding
import com.oliveira.meucaixa.model.entity.CartItem
import com.oliveira.meucaixa.view.common.toCartQuantity
import com.oliveira.meucaixa.view.common.toCurrency

/** Só exibe e repassa os toques; quantidade e total são calculados no ViewModel. */
class CartAdapter(
    private val onIncrease: (Long) -> Unit,
    private val onDecrease: (Long) -> Unit,
    private val onRemove: (Long) -> Unit
) : ListAdapter<CartItem, CartAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemCartBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val item = getItem(position)
        val context = root.context
        textCartItemName.text = item.name
        textCartItemQuantity.text = item.quantity.toCartQuantity()
        textCartItemPrice.text = item.totalPrice.toCurrency()

        buttonIncreaseQuantity.contentDescription = context.getString(R.string.cd_increase_quantity, item.name)
        buttonDecreaseQuantity.contentDescription = context.getString(R.string.cd_decrease_quantity, item.name)
        buttonDeleteItem.contentDescription = context.getString(R.string.cd_remove_from_cart, item.name)
        buttonIncreaseQuantity.setOnClickListener { onIncrease(item.productId) }
        buttonDecreaseQuantity.setOnClickListener { onDecrease(item.productId) }
        buttonDeleteItem.setOnClickListener { onRemove(item.productId) }
    }

    private object Diff : DiffUtil.ItemCallback<CartItem>() {
        override fun areItemsTheSame(oldItem: CartItem, newItem: CartItem) = oldItem.productId == newItem.productId

        override fun areContentsTheSame(oldItem: CartItem, newItem: CartItem) = oldItem == newItem

        // Com payload, a linha é atualizada sem piscar e o foco do TalkBack continua no botão.
        override fun getChangePayload(oldItem: CartItem, newItem: CartItem) = Unit
    }
}
