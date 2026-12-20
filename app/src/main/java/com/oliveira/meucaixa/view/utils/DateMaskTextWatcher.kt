package com.oliveira.meucaixa.view.utils

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

class DateMaskTextWatcher(private val editText: EditText) : TextWatcher {

    private var current = ""

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

    override fun afterTextChanged(s: Editable) {
        if (s.toString() == current) return

        current = formatDateInput(s.toString())
        editText.setText(current)
        editText.setSelection(current.length)
    }
}
