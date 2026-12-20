package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Query

@Dao
interface ReportsDao {

    // TODO(Etapa 4): apurar em BigDecimal (RNF08), junto com a migração do ReportsViewModel.
    @Query(
        "SELECT IFNULL(SUM(si.productPrice * si.quantity), 0.0) - IFNULL(SUM(si.costPrice * si.quantity), 0.0) " +
            "FROM sale_items si INNER JOIN sales s ON si.saleId = s.id " +
            "WHERE s.user_id = :userId AND s.date >= :startTime AND s.date < :endTime"
    )
    fun getNetProfitForPeriod(userId: Long, startTime: Long, endTime: Long): LiveData<Double>
}
