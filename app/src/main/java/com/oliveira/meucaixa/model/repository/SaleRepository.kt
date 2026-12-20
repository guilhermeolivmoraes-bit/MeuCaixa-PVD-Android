package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.SaleDao
import com.oliveira.meucaixa.model.entity.Sale
import com.oliveira.meucaixa.model.entity.SaleItem

/** Só grava a venda; a regra de fechamento fica exclusivamente no SaleService. */
class SaleRepository(private val saleDao: SaleDao) {

    /** Deve ser chamado dentro da transação do fechamento, fora da Main Thread. */
    fun insertSaleWithItems(sale: Sale, items: List<SaleItem>): Long {
        val saleId = saleDao.insertSale(sale)
        items.forEach { it.saleId = saleId }
        saleDao.insertSaleItems(items)
        return saleId
    }
}
