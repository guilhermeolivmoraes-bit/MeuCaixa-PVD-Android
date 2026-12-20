package com.oliveira.meucaixa.view.utils

import android.widget.EditText

class WeightTextWatcher(editText: EditText) : NumericMaskTextWatcher(editText, ::formatWeightInput)
