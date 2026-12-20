package com.oliveira.meucaixa.model.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import java.math.BigDecimal

/** Nome, preço e custo são um snapshot do produto no momento da venda. */
@Entity(
    tableName = "sale_items",
    primaryKeys = ["saleId", "productId"],
    foreignKeys = [
        ForeignKey(
            entity = Sale::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("saleId"), Index("productId")]
)
class SaleItem(
    var saleId: Long,
    var productId: Long,
    var productName: String?,
    var productPrice: BigDecimal?,
    var costPrice: BigDecimal?,
    var quantity: Double
)
