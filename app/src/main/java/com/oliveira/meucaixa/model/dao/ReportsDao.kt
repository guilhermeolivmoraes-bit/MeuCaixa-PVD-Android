package com.oliveira.meucaixa.model.dao

import androidx.room.Dao
import androidx.room.Query
import com.oliveira.meucaixa.model.entity.SoldItemAmounts
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportsDao {

    // A soma é feita em BigDecimal no Kotlin: SUM do SQLite converteria os valores para REAL.
    @Query(
        "SELECT si.productPrice, si.costPrice, si.quantity " +
            "FROM sale_items si INNER JOIN sales s ON si.saleId = s.id " +
            "WHERE s.user_id = :userId AND s.date >= :startTime AND s.date < :endTime"
    )
    fun getSoldItemAmounts(userId: Long, startTime: Long, endTime: Long): Flow<List<SoldItemAmounts>>
}
