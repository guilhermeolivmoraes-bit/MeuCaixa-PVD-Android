package com.oliveira.meucaixa.viewmodel.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.oliveira.meucaixa.model.entity.User
import com.oliveira.meucaixa.model.manager.SessionManager
import com.oliveira.meucaixa.model.repository.AppDatabase
import com.oliveira.meucaixa.model.repository.UserRepository
import com.oliveira.meucaixa.viewmodel.common.OperationResult
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.common.runOperation
import com.oliveira.meucaixa.viewmodel.common.stateInUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Como a tela de login se apresenta. */
sealed interface LoginMode {
    /** Saudação ao último usuário cadastrado: só falta a data de nascimento. */
    data class KnownUser(val name: String) : LoginMode

    data class FullForm(val showSignUpPrompt: Boolean) : LoginMode
}

sealed interface AuthEvent {
    data object LoggedIn : AuthEvent
    data class SignedUp(val name: String) : AuthEvent
    data class Failure(val message: String) : AuthEvent
}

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

    private val choseOtherUser = MutableStateFlow(false)

    /** [UiState.Error] indica que o último usuário não pôde ser lido; o login manual segue possível. */
    val loginMode: StateFlow<UiState<LoginMode>> =
        combine(userRepository.observeLastUser().map { it?.fullName.orEmpty() }, choseOtherUser) { name, other ->
            if (name.isEmpty() || other) LoginMode.FullForm(showSignUpPrompt = !other) else LoginMode.KnownUser(name)
        }.stateInUi(viewModelScope, "Não foi possível carregar o último usuário.") { false }

    private val _isSubmitting = MutableStateFlow(false)

    /** Enquanto verdadeiro, a tela bloqueia o botão para não enviar duas vezes. */
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val eventChannel = Channel<AuthEvent>(Channel.BUFFERED)
    val events: Flow<AuthEvent> = eventChannel.receiveAsFlow()

    fun switchUser() {
        choseOtherUser.value = true
    }

    fun signUp(name: String, birthDate: String) = submit("Não foi possível concluir o cadastro. Tente novamente.") {
        val userId = userRepository.insert(User(fullName = name, birthDate = birthDate))
        sessionManager.saveLoggedInUserId(userId)
        AuthEvent.SignedUp(name)
    }

    fun login(name: String, birthDate: String) = submit("Não foi possível entrar. Tente novamente.") {
        val user = userRepository.findUser(name, birthDate)
        if (user == null) {
            AuthEvent.Failure("Usuário ou data de nascimento inválidos")
        } else {
            sessionManager.saveLoggedInUserId(user.id)
            AuthEvent.LoggedIn
        }
    }

    private fun submit(errorMessage: String, action: suspend () -> AuthEvent) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            var event: AuthEvent? = null
            val result = runOperation("", errorMessage) { event = action() }
            _isSubmitting.value = false
            eventChannel.send(
                if (result is OperationResult.Error) AuthEvent.Failure(result.message) else checkNotNull(event)
            )
        }
    }
}
