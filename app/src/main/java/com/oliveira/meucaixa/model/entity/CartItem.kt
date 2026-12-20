package com.oliveira.meucaixa.model.entity

import com.oliveira.meucaixa.model.util.toMoney
import java.math.BigDecimal

/** Item do carrinho na UI; não é uma entidade do banco. */
data class CartItem(
    val productId: Long,
    val name: String,
    val unitPrice: BigDecimal,
    val quantity: Double
) {
    constructor(product: Product, quantity: Double) : this(
        product.id, product.name.orEmpty(), product.price ?: BigDecimal.ZERO, quantity
    )

    internal val exactPrice: BigDecimal get() = unitPrice.multiply(BigDecimal.valueOf(quantity))

    val totalPrice: BigDecimal get() = exactPrice.toMoney()
}

data class Cart(val items: List<CartItem> = emptyList()) {

    /** Arredonda só a soma, como o SaleService faz ao gravar a venda. */
    val total: BigDecimal get() = items.fold(BigDecimal.ZERO) { sum, item -> sum + item.exactPrice }.toMoney()

    fun add(product: Product, quantity: Double): Cart =
        if (items.any { it.productId == product.id }) changeQuantity(product.id, quantity)
        else Cart(items + CartItem(product, quantity))

    /** Remove o item se a quantidade chegar a zero. */
    fun changeQuantity(productId: Long, delta: Double): Cart = Cart(
        items.map { if (it.productId == productId) it.copy(quantity = it.quantity + delta) else it }
            .filter { it.quantity > 0 }
    )

    fun remove(productId: Long): Cart = Cart(items.filterNot { it.productId == productId })
}
