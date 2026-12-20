package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.oliveira.meucaixa.model.entity.Ingredient

@Dao
interface IngredientDao {

    @Insert
    fun insert(ingredient: Ingredient): Long

    @Update
    fun update(ingredient: Ingredient)

    @Delete
    fun delete(ingredient: Ingredient)

    @Query("SELECT * FROM ingredients WHERE user_id = :userId ORDER BY name ASC")
    fun getAllIngredients(userId: Long): LiveData<List<Ingredient>>

    @Query("SELECT * FROM ingredients WHERE id = :id")
    fun getIngredientById(id: Long): Ingredient?
}
