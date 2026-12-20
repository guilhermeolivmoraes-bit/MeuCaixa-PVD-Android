package com.oliveira.meucaixa.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["user_id"])]
)
class Product(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0,

    @ColumnInfo(name = "user_id")
    var userId: Long = 0,

    @ColumnInfo(name = "product_name")
    var name: String? = null,

    @ColumnInfo(name = "product_price")
    var price: BigDecimal? = null,

    @ColumnInfo(name = "product_stock")
    var stock: Double = 0.0,

    @ColumnInfo(name = "unit_type")
    var unitType: String? = null,

    @ColumnInfo(name = "is_own_production")
    var isOwnProduction: Boolean = false,

    @ColumnInfo(name = "cost_price")
    var costPrice: BigDecimal? = null
)
