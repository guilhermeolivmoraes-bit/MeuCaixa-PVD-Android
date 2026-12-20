package com.oliveira.meucaixa.model.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductIngredientTest {

    @Test
    fun `igualdade considera apenas o insumo`() {
        val a = ProductIngredient(1L, 10L, 0.1)
        val b = ProductIngredient(2L, 10L, 0.5)

        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, ProductIngredient(1L, 11L, 0.1))
    }

    @Test
    fun `set nao aceita insumo repetido e encontra o item apos definir o produto`() {
        val item = ProductIngredient(0L, 10L, 0.1)
        val receita = hashSetOf(item)

        assertFalse(receita.add(ProductIngredient(0L, 10L, 0.9)))
        item.productId = 99L
        assertTrue(receita.remove(item))
    }
}
