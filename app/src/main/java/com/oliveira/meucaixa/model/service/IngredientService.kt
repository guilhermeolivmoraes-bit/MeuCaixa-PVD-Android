package com.oliveira.meucaixa.model.service

import android.app.Application
import androidx.lifecycle.LiveData
import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.repository.IngredientRepository

class IngredientService(private val repository: IngredientRepository) {

    constructor(application: Application) : this(IngredientRepository(application))

    fun getAllIngredients(userId: Long): LiveData<List<Ingredient>> =
        repository.getAllIngredients(userId)

    suspend fun insert(ingredient: Ingredient): Long = repository.insert(ingredient)

    suspend fun getIngredientById(id: Long): Ingredient? = repository.getIngredientById(id)
}
