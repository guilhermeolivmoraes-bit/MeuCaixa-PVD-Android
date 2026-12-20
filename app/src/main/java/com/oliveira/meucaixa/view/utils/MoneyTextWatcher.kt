package com.oliveira.meucaixa.view.utils

import android.widget.EditText

class MoneyTextWatcher(editText: EditText) : NumericMaskTextWatcher(editText, ::formatMoneyInput)
