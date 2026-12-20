package com.oliveira.meucaixa.view.utils

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import java.lang.ref.WeakReference
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val NON_DIGITS = Regex("[^\\d]")
private val PT_BR_SYMBOLS = DecimalFormatSymbols(Locale("pt", "BR")).apply {
    decimalSeparator = ','
    groupingSeparator = '.'
}
private val MONEY_FORMAT = DecimalFormat("#,##0.00", PT_BR_SYMBOLS)
private val WEIGHT_FORMAT = DecimalFormat("#,##0.000", PT_BR_SYMBOLS)

/** Interpreta os dígitos como centavos: "1050" vira "10,50". */
internal fun formatMoneyInput(raw: String): String =
    MONEY_FORMAT.format(digitsToDecimal(raw, decimalPlaces = 2))

/** Interpreta os dígitos como milésimos: "250" vira "0,250". */
internal fun formatWeightInput(raw: String): String =
    WEIGHT_FORMAT.format(digitsToDecimal(raw, decimalPlaces = 3))

/** Aplica dd/MM/aaaa progressivamente, conforme os dígitos são informados. */
internal fun formatDateInput(raw: String): String {
    val digits = raw.replace(NON_DIGITS, "")
    return when {
        digits.length > 4 -> "${digits.substring(0, 2)}/${digits.substring(2, 4)}/${digits.substring(4).take(4)}"
        digits.length > 2 -> "${digits.substring(0, 2)}/${digits.substring(2)}"
        else -> digits
    }
}

private fun digitsToDecimal(raw: String, decimalPlaces: Int): BigDecimal {
    val digits = raw.replace(NON_DIGITS, "")
    return if (digits.isEmpty()) BigDecimal.ZERO else BigDecimal(digits).movePointLeft(decimalPlaces)
}

/** Reescreve o campo com [format] a cada digitação, mantendo o cursor no final. */
abstract class NumericMaskTextWatcher(
    editText: EditText,
    private val format: (String) -> String
) : TextWatcher {

    private val editTextReference = WeakReference(editText)

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

    override fun afterTextChanged(s: Editable) {
        val editText = editTextReference.get() ?: return

        editText.removeTextChangedListener(this)
        val formatted = format(s.toString())
        editText.setText(formatted)
        editText.setSelection(formatted.length)
        editText.addTextChangedListener(this)
    }
}
