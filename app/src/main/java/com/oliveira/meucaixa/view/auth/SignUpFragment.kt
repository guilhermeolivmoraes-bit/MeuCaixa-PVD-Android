package com.oliveira.meucaixa.view.auth

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentSignupBinding
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.utils.DateMaskTextWatcher
import com.oliveira.meucaixa.viewmodel.auth.AuthEvent
import com.oliveira.meucaixa.viewmodel.auth.AuthViewModel

/** dd/MM/aaaa */
internal const val BIRTH_DATE_LENGTH = 10

class SignUpFragment : Fragment(R.layout.fragment_signup) {

    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentSignupBinding.bind(view)

        binding.editTextDobSignup.addTextChangedListener(DateMaskTextWatcher(binding.editTextDobSignup))
        binding.editTextNameSignup.doAfterTextChanged { updateConfirmButton(binding) }
        binding.editTextDobSignup.doAfterTextChanged { updateConfirmButton(binding) }
        binding.buttonConfirmSignup.setOnClickListener {
            viewModel.signUp(binding.typedName(), binding.editTextDobSignup.text.toString())
        }

        collectWhenStarted(viewModel.isSubmitting) { updateConfirmButton(binding) }
        collectWhenStarted(viewModel.events) { event ->
            when (event) {
                // O login já saúda o último usuário cadastrado, que é este.
                is AuthEvent.SignedUp -> {
                    showMessage(getString(R.string.user_registered))
                    findNavController().navigate(R.id.action_signUpFragment_to_loginFragment)
                }
                is AuthEvent.Failure -> showMessage(event.message)
                AuthEvent.LoggedIn -> Unit
            }
        }
    }

    private fun FragmentSignupBinding.typedName() = editTextNameSignup.text.toString().trim()

    private fun updateConfirmButton(binding: FragmentSignupBinding) {
        val isComplete = binding.typedName().isNotEmpty() &&
            binding.editTextDobSignup.text?.length == BIRTH_DATE_LENGTH
        binding.textSignupHint.isVisible = !isComplete
        binding.buttonConfirmSignup.isEnabled = isComplete && !viewModel.isSubmitting.value
    }
}
