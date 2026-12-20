package com.oliveira.meucaixa.model.entity

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CartItemTest {

    @Test
    fun `total arredonda HALF_UP para centavos`() {
        val queijo = Product(price = BigDecimal("39.90"))
        assertEquals(BigDecimal("9.98"), CartItem(queijo, 0.250).totalPrice)
    }

    @Test
    fun `sem produto o total e zero`() {
        assertEquals(BigDecimal("0.00"), CartItem(null, 2.0).totalPrice)
    }
}
