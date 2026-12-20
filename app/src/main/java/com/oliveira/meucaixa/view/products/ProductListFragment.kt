package com.oliveira.meucaixa.view.products

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayoutMediator
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentProductListBinding
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.confirmDeletion
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.viewmodel.products.ProductListViewModel

class ProductListFragment : Fragment(R.layout.fragment_product_list) {

    private val viewModel: ProductListViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentProductListBinding.bind(view)

        val products = ProductPagerAdapter.Page(
            ProductAdapter(
                onEdit = { open(R.id.action_global_to_addEditProduct, "productId", it.id) },
                onDelete = ::confirmProductDeletion
            ),
            R.string.empty_products_title
        )
        val ingredients = ProductPagerAdapter.Page(
            IngredientAdapter(
                onEdit = { open(R.id.action_global_to_addEditIngredient, "ingredientId", it.id) },
                onDelete = ::confirmIngredientDeletion
            ),
            R.string.empty_ingredients_title
        )
        val pagerAdapter = ProductPagerAdapter(listOf(products, ingredients))
        setupPages(binding, pagerAdapter)

        collectWhenStarted(viewModel.products) { pagerAdapter.show(products, it) }
        collectWhenStarted(viewModel.ingredients) { pagerAdapter.show(ingredients, it) }
        collectWhenStarted(viewModel.deletionResults) { showMessage(it.message, anchor = binding.fabAddProduct) }
    }

    private fun setupPages(binding: FragmentProductListBinding, pagerAdapter: ProductPagerAdapter) {
        binding.viewPager.adapter = pagerAdapter
        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.setText(if (position == INGREDIENTS_PAGE) R.string.ingredients else R.string.products)
        }.attach()

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val isIngredients = position == INGREDIENTS_PAGE
                binding.textTitle.setText(if (isIngredients) R.string.my_ingredients else R.string.my_products)
                binding.fabAddProduct.contentDescription =
                    getString(if (isIngredients) R.string.add_ingredient else R.string.add_product)
                binding.fabAddProduct.setOnClickListener {
                    findNavController().navigate(
                        if (isIngredients) R.id.action_global_to_addEditIngredient
                        else R.id.action_global_to_addEditProduct
                    )
                }
            }
        })
    }

    private fun open(action: Int, argument: String, id: Long) =
        findNavController().navigate(action, bundleOf(argument to id))

    private fun confirmProductDeletion(product: Product) =
        confirmDeletion(R.string.delete_product, getString(R.string.delete_product_message, product.name)) {
            viewModel.deleteProduct(product)
        }

    private fun confirmIngredientDeletion(ingredient: Ingredient) =
        confirmDeletion(R.string.delete_ingredient, getString(R.string.delete_ingredient_message, ingredient.name)) {
            viewModel.deleteIngredient(ingredient)
        }

    private companion object {
        const val INGREDIENTS_PAGE = 1
    }
}
