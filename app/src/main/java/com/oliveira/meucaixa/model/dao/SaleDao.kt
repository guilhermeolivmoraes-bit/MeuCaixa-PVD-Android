package com.oliveira.meucaixa.model.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SaleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSale(sale: Sale): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSaleItems(items: List<SaleItem>)

    @Query("SELECT * FROM sales WHERE user_id = :userId AND date >= :start AND date < :end ORDER BY date DESC")
    abstract fun getSalesForPeriod(userId: Long, start: Long, end: Long): Flow<List<Sale>>
}
