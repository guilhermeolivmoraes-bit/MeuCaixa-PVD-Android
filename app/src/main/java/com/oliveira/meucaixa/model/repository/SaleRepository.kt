package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem
import com.oliveira.meucaixa.model.util.TimePeriod
import kotlinx.coroutines.flow.Flow

/** Só lê e grava vendas; a regra de fechamento fica exclusivamente no SaleService. */
class SaleRepository(private val saleDao: SaleDao) {

    fun observeSales(userId: Long, period: TimePeriod): Flow<List<Sale>> =
        saleDao.getSalesForPeriod(userId, period.start, period.end)

    /** Deve ser chamado dentro da transação do fechamento. */
    suspend fun insertSaleWithItems(sale: Sale, items: List<SaleItem>): Long {
        val saleId = saleDao.insertSale(sale)
        items.forEach { it.saleId = saleId }
        saleDao.insertSaleItems(items)
        return saleId
    }
}
