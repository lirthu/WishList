package com.example.wishlist

import android.content.Context
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Toast
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.databinding.FragmentLoginBinding

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        if (!prefs.getString("CURRENT_USER_LOGIN", null).isNullOrEmpty()) {
            goToHome()
            return
        }

        _binding = FragmentLoginBinding.bind(view)

        binding.cbShowPassword.setOnCheckedChangeListener { _, isChecked ->
            binding.etPassword.transformationMethod = if (isChecked) {
                HideReturnsTransformationMethod.getInstance()
            } else {
                PasswordTransformationMethod.getInstance()
            }
            binding.etPassword.setSelection(binding.etPassword.text.length)
        }

        binding.btnEnter.setOnClickListener {
            val login = binding.etLogin.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (login.isEmpty() || password.isEmpty()) {
                Toast.makeText(requireContext(), "Введите логин и пароль", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            binding.btnEnter.isEnabled = false
            FirestoreRepository.loginUser(
                login = login,
                password = password,
                onSuccess = { user ->
                    if (_binding == null) return@loginUser
                    prefs.edit { putString("CURRENT_USER_LOGIN", user.login) }
                    goToHome()
                },
                onError = { message ->
                    if (_binding == null) return@loginUser
                    binding.btnEnter.isEnabled = true
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            )
        }

        binding.btnRegistration.setOnClickListener {
            findNavController().navigate(R.id.registrationFragment)
        }
    }

    private fun goToHome() {
        val navOptions = NavOptions.Builder()
            .setPopUpTo(findNavController().graph.startDestinationId, true)
            .build()
        findNavController().navigate(R.id.homeFragment, null, navOptions)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
