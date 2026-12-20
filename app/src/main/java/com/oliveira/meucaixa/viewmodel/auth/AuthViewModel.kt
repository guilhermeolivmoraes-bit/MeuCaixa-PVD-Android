package com.oliveira.meucaixa.viewmodel.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.User
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.UserRepository
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class AuthViewModel(
    application: Application,
    private val sessionManager: SessionManager,
    private val userRepository: UserRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        SessionManager(application),
        UserRepository(AppDatabase.getDatabase(application).userDao())
    )

    /** Nome do último usuário cadastrado, para a saudação; vazio se ninguém se cadastrou. */
    val lastUserName: StateFlow<UiState<String>> =
        userRepository.observeLastUser()
            .map { it?.fullName.orEmpty() }
            .stateInUi(viewModelScope, "Não foi possível carregar o último usuário.") { it.isEmpty() }

    // region TODO(Etapa 5): ponte para os Fragments em Java; trocar os callbacks por eventos.
    interface LoginCallback {
        fun onSuccess()
        fun onFailure()
    }

    fun getLastUser(): LiveData<User?> = userRepository.observeLastUser().asLiveData()

    /** [onSignUpFinished] é chamado na Main Thread. */
    fun signUp(name: String, birthDate: String, onSignUpFinished: Runnable?) {
        viewModelScope.launch {
            val userId = userRepository.insert(User(fullName = name, birthDate = birthDate))
            sessionManager.saveLoggedInUserId(userId)
            onSignUpFinished?.run()
        }
    }

    /** [callback] é chamado na Main Thread. */
    fun login(name: String, birthDate: String, callback: LoginCallback) {
        viewModelScope.launch {
            val user = userRepository.findUser(name, birthDate)
            if (user != null) {
                sessionManager.saveLoggedInUserId(user.id)
                callback.onSuccess()
            } else {
                callback.onFailure()
            }
        }
    }
    // endregion
}
