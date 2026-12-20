package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.ReportsDao
import com.oliveira.meucaixa.model.entity.SoldItemAmounts
import com.oliveira.meucaixa.model.entity.netProfit
import com.oliveira.meucaixa.model.util.TimePeriod
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReportsRepository(private val reportsDao: ReportsDao) {

    fun observeNetProfit(userId: Long, period: TimePeriod): Flow<BigDecimal> =
        reportsDao.getSoldItemAmounts(userId, period.start, period.end)
            .map(List<SoldItemAmounts>::netProfit)
}
