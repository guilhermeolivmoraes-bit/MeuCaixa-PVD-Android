package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.oliveira.meucaixa.model.entity.ProductIngredient
import com.oliveira.meucaixa.model.entity.RecipeIngredientDetail

@Dao
interface ProductIngredientDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(productIngredient: ProductIngredient)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(ingredients: List<ProductIngredient>)

    @Update
    fun update(productIngredient: ProductIngredient)

    @Delete
    fun delete(productIngredient: ProductIngredient)

    @Query("SELECT * FROM product_ingredients WHERE product_id = :productId")
    fun getIngredientsForProduct(productId: Long): LiveData<List<ProductIngredient>>

    @Query("SELECT * FROM product_ingredients WHERE product_id = :productId")
    fun getIngredientsForProductSynchronous(productId: Long): List<ProductIngredient>

    @Query("DELETE FROM product_ingredients WHERE product_id = :productId")
    fun deleteIngredientsForProduct(productId: Long)

    @Query(
        "SELECT i.id AS ingredientId, i.name AS ingredientName, pi.quantity_used AS quantityUsed " +
            "FROM ingredients i " +
            "INNER JOIN product_ingredients pi ON i.id = pi.ingredient_id " +
            "WHERE pi.product_id = :productId"
    )
    fun getRecipeDetailsForProduct(productId: Long): LiveData<List<RecipeIngredientDetail>>

    /** Substitui a receita inteira do produto de forma atômica. */
    @Transaction
    fun replaceRecipe(productId: Long, newRecipe: List<ProductIngredient>) {
        deleteIngredientsForProduct(productId)
        insertAll(newRecipe)
    }
}
