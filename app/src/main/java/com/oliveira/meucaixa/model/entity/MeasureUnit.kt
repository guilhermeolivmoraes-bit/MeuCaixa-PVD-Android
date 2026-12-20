package com.oliveira.meucaixa.model.entity

/** Unidades aceitas em ingredients.unitOfMeasure (RF06). [symbol] é o texto gravado no banco. */
enum class MeasureUnit(val symbol: String) {
    UNIT("un"),
    KILOGRAM("kg"),
    GRAM("g"),
    LITER("L"),
    MILLILITER("ml");

    companion object {
        /**
         * Antes do seletor de unidade, todo insumo era gravado como "Kg/g" com valores em kg.
         * Por isso, esse texto legado e qualquer valor ausente ou desconhecido são lidos como kg.
         */
        fun fromStored(value: String?): MeasureUnit =
            entries.firstOrNull { it.symbol.equals(value?.trim(), ignoreCase = true) } ?: KILOGRAM
    }
}
