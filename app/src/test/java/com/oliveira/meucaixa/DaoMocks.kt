package com.oliveira.meucaixa

import org.mockito.Mockito.mock

private val EMPTY_DATABASE = mapOf(
    "insert" to 1L,
    "insertSale" to 1L,
    "hasSales" to false,
    "isUsedInRecipe" to false,
    "findIngredientsForProduct" to emptyList<Any>()
)

/**
 * Mock de DAO que se comporta como um banco vazio. Em funções suspend, o Mockito não conhece o
 * tipo de retorno e devolveria null no lugar de lista vazia, zero ou false.
 */
inline fun <reified T : Any> daoMock(): T = mock(T::class.java) { emptyDatabaseAnswer(it.method.name) }

fun emptyDatabaseAnswer(method: String): Any? = EMPTY_DATABASE[method]
