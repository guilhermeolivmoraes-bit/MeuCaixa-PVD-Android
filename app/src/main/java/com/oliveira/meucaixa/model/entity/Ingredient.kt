package com.oliveira.meucaixa.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(
    tableName = "ingredients",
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
class Ingredient(
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0,

    @ColumnInfo(name = "user_id")
    var userId: Long = 0,

    var name: String? = null,
    var packagePrice: BigDecimal? = null,
    var packageQuantity: Double = 0.0,
    var unitOfMeasure: String? = null,

    @ColumnInfo(name = "current_stock")
    var currentStock: Double = 0.0
)
