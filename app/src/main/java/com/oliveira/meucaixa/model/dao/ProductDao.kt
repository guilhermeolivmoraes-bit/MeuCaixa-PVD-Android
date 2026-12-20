package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.oliveira.meucaixa.model.entity.Product

@Dao
interface ProductDao {

    @Query("SELECT * FROM products WHERE user_id = :userId AND product_stock > 0 ORDER BY product_name ASC")
    fun getAll(userId: Long): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE user_id = :userId AND product_name LIKE :query AND product_stock > 0 ORDER BY product_name ASC")
    fun searchByName(userId: Long, query: String): LiveData<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id AND user_id = :userId LIMIT 1")
    fun getByIdSynchronous(id: Long, userId: Long): Product?

    @Query("SELECT * FROM products WHERE id = :id AND user_id = :userId LIMIT 1")
    fun getById(id: Long, userId: Long): LiveData<Product?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(product: Product): Long

    @Update
    fun update(product: Product)

    @Query("DELETE FROM products WHERE id = :productId")
    fun deleteById(productId: Long)
}
