package com.oliveira.meucaixa.model.entity

import com.oliveira.meucaixa.model.util.toMoney
import java.math.BigDecimal

/** Item do carrinho na UI; não é uma entidade do banco. */
class CartItem(val product: Product?, var quantity: Double) {

    val totalPrice: BigDecimal
        get() = (product?.price ?: BigDecimal.ZERO)
            .multiply(BigDecimal.valueOf(quantity))
            .toMoney()
}
