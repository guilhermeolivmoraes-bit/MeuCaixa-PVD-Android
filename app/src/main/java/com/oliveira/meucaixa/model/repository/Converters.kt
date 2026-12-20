package com.oliveira.meucaixa.model.repository

import androidx.room.TypeConverter
import java.math.BigDecimal

/** Persiste [BigDecimal] como TEXT no SQLite, preservando a escala original do valor. */
class Converters {

    @TypeConverter
    fun fromString(value: String?): BigDecimal? = value?.let(::BigDecimal)

    @TypeConverter
    fun toString(value: BigDecimal?): String? = value?.toString()
}
