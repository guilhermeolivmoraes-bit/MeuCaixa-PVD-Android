package com.oliveira.meucaixa.model.entity

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CartItemTest {

    private val pao = Product(id = 1, name = "Pão", price = BigDecimal("3.50"))
    private val queijo = Product(id = 2, name = "Queijo", price = BigDecimal("39.90"))

    @Test
    fun `total arredonda HALF_UP para centavos`() {
        assertEquals(BigDecimal("9.98"), CartItem(queijo, 0.250).totalPrice)
    }

    @Test
    fun `produto sem preco soma zero`() {
        assertEquals(BigDecimal("0.00"), CartItem(Product(id = 3), 2.0).totalPrice)
    }

    @Test
    fun `incluir o mesmo produto soma a quantidade e mantem a ordem`() {
        val carrinho = Cart().add(pao, 1.0).add(queijo, 1.0).add(pao, 1.0)
        assertEquals(listOf(1L to 2.0, 2L to 1.0), carrinho.items.map { it.productId to it.quantity })
        assertEquals(BigDecimal("46.90"), carrinho.total)
    }

    @Test
    fun `diminuir ate zero ou remover tira o item`() {
        val carrinho = Cart().add(pao, 2.0).add(queijo, 1.0)
        assertEquals(1.0, carrinho.changeQuantity(1, -1.0).items.first().quantity, 0.0)
        assertEquals(listOf(2L), carrinho.changeQuantity(1, -1.0).changeQuantity(1, -1.0).items.map { it.productId })
        assertEquals(listOf(1L), carrinho.remove(2).items.map { it.productId })
    }

    @Test
    fun `total arredonda so a soma como a venda gravada`() {
        // 0,333 x 0,50 = 0,1665 por item; arredondar cada um daria 0,17 + 0,17 = 0,34.
        val a = Product(id = 1, price = BigDecimal("0.50"))
        val b = Product(id = 2, price = BigDecimal("0.50"))
        assertEquals(BigDecimal("0.33"), Cart().add(a, 0.333).add(b, 0.333).total)
        assertEquals(BigDecimal("0.00"), Cart().total)
    }
}
