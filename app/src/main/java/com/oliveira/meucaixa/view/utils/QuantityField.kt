package com.oliveira.meucaixa.view.utils

import android.text.InputType
import android.text.method.DigitsKeyListener
import android.widget.EditText
import com.oliveira.meucaixa.model.util.QuantityStyle

/** Ajusta o teclado e a máscara de um campo de quantidade ao estilo da unidade escolhida. */
class QuantityField(private val editText: EditText) {

    private val mask = WeightTextWatcher(editText)

    /** Não altera o texto já digitado; use [setText] para trocá-lo junto com o estilo. */
    var style: QuantityStyle = QuantityStyle.INTEGER
        set(value) {
            field = value
            editText.removeTextChangedListener(mask)
            when (value) {
                QuantityStyle.INTEGER -> editText.inputType = InputType.TYPE_CLASS_NUMBER
                QuantityStyle.DECIMAL -> {
                    // O teclado numérico padrão recusa a vírgula.
                    editText.keyListener = DigitsKeyListener.getInstance("0123456789,.")
                    editText.setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
                }
                QuantityStyle.THOUSANDTHS -> {
                    editText.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    editText.addTextChangedListener(mask)
                }
            }
        }

    /** Escreve o texto como está: a máscara transformaria um campo vazio em "0,000". */
    fun setText(text: String) {
        editText.removeTextChangedListener(mask)
        editText.setText(text)
        if (style == QuantityStyle.THOUSANDTHS) editText.addTextChangedListener(mask)
    }
}
