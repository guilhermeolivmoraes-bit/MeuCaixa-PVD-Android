package com.oliveira.meucaixa.view.products

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.ItemPagerRecyclerBinding
import com.oliveira.meucaixa.viewmodel.common.UiState

/** Páginas com lista própria e estados de carregamento, vazio e erro. */
class ProductPagerAdapter(private val pages: List<Page<*>>) :
    RecyclerView.Adapter<ProductPagerAdapter.ViewHolder>() {

    class Page<T>(val listAdapter: ListAdapter<T, *>, @param:StringRes val emptyTitle: Int) {
        internal var state: UiState<List<T>> = UiState.Loading
    }

    class ViewHolder(val binding: ItemPagerRecyclerBinding) : RecyclerView.ViewHolder(binding.root)

    fun <T> show(page: Page<T>, state: UiState<List<T>>) {
        page.state = state
        page.listAdapter.submitList((state as? UiState.Success)?.data.orEmpty())
        // Com payload, o RecyclerView reaproveita a página e mantém a posição da lista.
        notifyItemChanged(pages.indexOf(page), Unit)
    }

    override fun getItemCount() = pages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemPagerRecyclerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = with(holder.binding) {
        val page = pages[position]
        val state = page.state
        if (pagerRecyclerView.adapter !== page.listAdapter) pagerRecyclerView.adapter = page.listAdapter

        progress.isVisible = state is UiState.Loading
        pagerRecyclerView.isVisible = state is UiState.Success
        emptyState.root.isVisible = state is UiState.Empty || state is UiState.Error
        if (state is UiState.Error) {
            emptyState.imageEmpty.setImageResource(R.drawable.ic_warning)
            emptyState.textEmptyTitle.text = state.message
        } else {
            emptyState.imageEmpty.setImageResource(R.drawable.ic_products)
            emptyState.textEmptyTitle.setText(page.emptyTitle)
        }
        emptyState.textEmptySubtitle.isVisible = state is UiState.Empty
    }
}
