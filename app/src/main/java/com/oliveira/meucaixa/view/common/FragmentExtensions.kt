package com.oliveira.meucaixa.view.common

import android.view.View
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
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

/** Fecha o formulário; se houver alterações não salvas, pede confirmação antes (RNF02). */
internal fun Fragment.leaveForm(hasUnsavedChanges: Boolean) {
    if (!hasUnsavedChanges) {
        findNavController().popBackStack()
        return
    }
    MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.discard_draft)
        .setMessage(R.string.discard_draft_message)
        .setPositiveButton(R.string.leave) { _, _ -> findNavController().popBackStack() }
        .setNegativeButton(R.string.keep_editing, null)
        .show()
}

/** Aplica [action] ao botão voltar do sistema enquanto a tela existir. */
internal fun Fragment.onBackPressed(action: () -> Unit) {
    requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { action() }
}
