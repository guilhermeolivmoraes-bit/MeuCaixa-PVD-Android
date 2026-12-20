package com.oliveira.meucaixa.view.auth

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentLoginBinding
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.utils.DateMaskTextWatcher
import com.oliveira.meucaixa.viewmodel.auth.AuthEvent
import com.oliveira.meucaixa.viewmodel.auth.AuthViewModel
import com.oliveira.meucaixa.viewmodel.auth.LoginMode
import com.oliveira.meucaixa.viewmodel.common.UiState

class LoginFragment : Fragment(R.layout.fragment_login) {

    private val viewModel: AuthViewModel by viewModels()

    /** Usuário da saudação; null quando o nome é digitado. */
    private var knownUser: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentLoginBinding.bind(view)

        binding.editTextDobLogin.addTextChangedListener(DateMaskTextWatcher(binding.editTextDobLogin))
        binding.editTextNameLogin.doAfterTextChanged { binding.layoutNameLogin.error = null }
        binding.editTextDobLogin.doAfterTextChanged { binding.layoutDobLogin.error = null }
        binding.buttonConfirmLogin.setOnClickListener { login(binding) }
        binding.buttonSwitchUser.setOnClickListener {
            binding.editTextDobLogin.text = null
            viewModel.switchUser()
        }
        binding.buttonSignupPrompt.setOnClickListener {
            findNavController().navigate(R.id.action_loginFragment_to_signUpFragment)
        }

        collectWhenStarted(viewModel.loginMode) { state ->
            when (state) {
                is UiState.Success -> showMode(binding, state.data)
                is UiState.Error -> {
                    showMode(binding, LoginMode.FullForm(showSignUpPrompt = true))
                    showMessage(state.message)
                }
                UiState.Loading, UiState.Empty -> Unit
            }
        }
        collectWhenStarted(viewModel.isSubmitting) { binding.buttonConfirmLogin.isEnabled = !it }
        collectWhenStarted(viewModel.events) { event ->
            when (event) {
                AuthEvent.LoggedIn -> findNavController().navigate(R.id.action_loginFragment_to_main_app)
                is AuthEvent.Failure -> showMessage(event.message)
                is AuthEvent.SignedUp -> Unit
            }
        }
    }

    private fun showMode(binding: FragmentLoginBinding, mode: LoginMode) {
        knownUser = (mode as? LoginMode.KnownUser)?.name
        binding.textGreeting.text = knownUser?.let { getString(R.string.greeting, it) }
        binding.textGreeting.isVisible = knownUser != null
        binding.buttonSwitchUser.isVisible = knownUser != null
        binding.layoutNameLogin.isVisible = knownUser == null
        binding.signupPromptContainer.isVisible = (mode as? LoginMode.FullForm)?.showSignUpPrompt == true
    }

    private fun login(binding: FragmentLoginBinding) {
        val name = knownUser ?: binding.editTextNameLogin.text.toString().trim()
        val birthDate = binding.editTextDobLogin.text.toString()

        val isNameValid = name.isNotEmpty()
        val isDateValid = birthDate.length == BIRTH_DATE_LENGTH
        if (!isNameValid) binding.layoutNameLogin.error = getString(R.string.error_required_field)
        if (!isDateValid) binding.layoutDobLogin.error = getString(R.string.invalid_birth_date)

        if (isNameValid && isDateValid) viewModel.login(name, birthDate)
    }
}
