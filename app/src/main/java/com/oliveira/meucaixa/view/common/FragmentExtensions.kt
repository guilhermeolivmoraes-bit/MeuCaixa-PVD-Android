package com.oliveira.meucaixa.view.common

import android.view.View
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.oliveira.meucaixa.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Coleta [flow] apenas enquanto a tela está visível. Chamar em onViewCreated. */
internal fun <T> Fragment.collectWhenStarted(flow: Flow<T>, action: (T) -> Unit) {
    val owner = viewLifecycleOwner
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { flow.collect { action(it) } }
    }
}

/** A mensagem continua visível mesmo que a tela seja fechada em seguida. */
internal fun Fragment.showMessage(message: String, anchor: View? = null) {
    Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG).setAnchorView(anchor).show()
}

/** Confirmação obrigatória antes de excluir algo (RNF02). */
internal fun Fragment.confirmDeletion(
    @StringRes title: Int,
    message: String,
    @StringRes confirmLabel: Int = R.string.delete,
    onConfirm: () -> Unit
) {
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setMessage(message)
        .setPositiveButton(confirmLabel) { _, _ -> onConfirm() }
        .setNegativeButton(R.string.cancel, null)
        .show()
}
