package com.oliveira.meucaixa.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "product_ingredients",
    primaryKeys = ["product_id", "ingredient_id"],
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["product_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Ingredient::class,
            parentColumns = ["id"],
            childColumns = ["ingredient_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["product_id"]), Index(value = ["ingredient_id"])]
)
class ProductIngredient(
    @ColumnInfo(name = "product_id")
    var productId: Long,

    @ColumnInfo(name = "ingredient_id")
    var ingredientId: Long,

    @ColumnInfo(name = "quantity_used")
    var quantityUsed: Double
) {
    // Igualdade só pelo insumo: a receita é editada em um Set que não admite insumo repetido,
    // e productId é preenchido depois, quando o item já está no Set.
    override fun equals(other: Any?): Boolean =
        this === other || (other is ProductIngredient && ingredientId == other.ingredientId)

    override fun hashCode(): Int = ingredientId.hashCode()
}
