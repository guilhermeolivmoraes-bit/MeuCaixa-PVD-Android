package com.oliveira.meucaixa.view.common

import android.content.Context
import android.util.AttributeSet
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import com.google.android.material.card.MaterialCardView

/**
 * Cartão clicável que o leitor de tela anuncia como botão (RNF05).
 *
 * É uma subclasse porque o MaterialCardView define o próprio tipo depois de qualquer
 * AccessibilityDelegate.
 */
class ButtonCardView(context: Context, attrs: AttributeSet?) : MaterialCardView(context, attrs) {

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Button::class.java.name
    }
}
