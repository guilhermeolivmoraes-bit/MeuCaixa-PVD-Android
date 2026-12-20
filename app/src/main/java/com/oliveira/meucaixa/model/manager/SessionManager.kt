package com.oliveira.meucaixa.model.manager

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    // Mesmo arquivo do PreferenceManager.getDefaultSharedPreferences, onde o AuthViewModel grava a sessão.
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    /** Retorna -1 se nenhum usuário estiver logado. */
    fun getLoggedInUserId(): Long = sharedPreferences.getLong(USER_ID_KEY, NO_USER)

    private companion object {
        const val USER_ID_KEY = "last_user_id"
        const val NO_USER = -1L
    }
}
