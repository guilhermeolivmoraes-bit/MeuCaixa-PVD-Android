package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem

@Dao
abstract class SaleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertSale(sale: Sale): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract fun insertSaleItems(items: List<SaleItem>)

    @Query("SELECT * FROM sales WHERE user_id = :userId AND date >= :startOfDay AND date < :endOfDay ORDER BY date DESC")
    abstract fun getSalesForDay(userId: Long, startOfDay: Long, endOfDay: Long): LiveData<List<Sale>>

    @Query("SELECT * FROM sales WHERE user_id = :userId AND date >= :startOfMonth AND date < :endOfMonth ORDER BY date DESC")
    abstract fun getSalesForMonth(userId: Long, startOfMonth: Long, endOfMonth: Long): LiveData<List<Sale>>
}
