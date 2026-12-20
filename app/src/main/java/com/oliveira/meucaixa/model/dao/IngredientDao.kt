package com.oliveira.meucaixa.model.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.oliveira.meucaixa.model.entity.Ingredient
import kotlinx.coroutines.flow.Flow

@Dao
interface IngredientDao {

    @Insert
    suspend fun insert(ingredient: Ingredient): Long

    @Update
    suspend fun update(ingredient: Ingredient)

    @Delete
    suspend fun delete(ingredient: Ingredient)

    @Query("SELECT * FROM ingredients WHERE user_id = :userId ORDER BY name ASC")
    fun getAllIngredients(userId: Long): Flow<List<Ingredient>>

    @Query("SELECT * FROM ingredients WHERE id = :id")
    suspend fun getIngredientById(id: Long): Ingredient?

    @Query("SELECT EXISTS(SELECT 1 FROM product_ingredients WHERE ingredient_id = :ingredientId)")
    suspend fun isUsedInRecipe(ingredientId: Long): Boolean
}
