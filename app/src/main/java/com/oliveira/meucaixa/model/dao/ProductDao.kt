package com.oliveira.meucaixa.model.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.oliveira.meucaixa.model.entity.Product
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    /** Inclui os produtos sem estoque, para permitir a reposição. */
    @Query("SELECT * FROM products WHERE user_id = :userId ORDER BY product_name ASC")
    fun getAll(userId: Long): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE user_id = :userId AND product_stock > 0 ORDER BY product_name ASC")
    fun getAvailable(userId: Long): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE user_id = :userId AND product_name LIKE :query AND product_stock > 0 ORDER BY product_name ASC")
    fun searchAvailableByName(userId: Long, query: String): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id AND user_id = :userId LIMIT 1")
    suspend fun findById(id: Long, userId: Long): Product?

    @Query("SELECT * FROM products WHERE id = :id AND user_id = :userId LIMIT 1")
    fun getById(id: Long, userId: Long): Flow<Product?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteById(productId: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM sale_items WHERE productId = :productId)")
    suspend fun hasSales(productId: Long): Boolean
}
