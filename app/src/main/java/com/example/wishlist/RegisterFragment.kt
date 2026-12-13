package com.example.wishlist

import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Toast
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.data.RemoteUser
import com.example.wishlist.databinding.FragmentRegisterBinding
import java.util.Calendar

class RegisterFragment : Fragment(R.layout.fragment_register) {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentRegisterBinding.bind(view)

        binding.cbShowPassword.setOnCheckedChangeListener { _, isChecked ->
            val method = if (isChecked) {
                HideReturnsTransformationMethod.getInstance()
            } else {
                PasswordTransformationMethod.getInstance()
            }
            binding.etPassword.transformationMethod = method
            binding.etReturnPassword.transformationMethod = method
            binding.etPassword.setSelection(binding.etPassword.text.length)
            binding.etReturnPassword.setSelection(binding.etReturnPassword.text.length)
        }

        binding.etDateBirth.addTextChangedListener(object : TextWatcher {
            private var isUpdating = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (isUpdating || s == null) return
                isUpdating = true

                val digits = s.toString().replace(Regex("[^\\d]"), "").take(8)
                val formatted = StringBuilder()
                for (i in digits.indices) {
                    formatted.append(digits[i])
                    if ((i == 1 || i == 3) && i != digits.lastIndex) {
                        formatted.append('.')
                    }
                }

                val result = formatted.toString()
                binding.etDateBirth.setText(result)
                binding.etDateBirth.setSelection(result.length)
                isUpdating = false
            }
        })

        binding.btnConfirmRegistration.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val surname = binding.etSurname.text.toString().trim()
            val birthDate = binding.etDateBirth.text.toString().trim()
            val login = binding.etLogin.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val returnPassword = binding.etReturnPassword.text.toString().trim()

            if (name.isEmpty() || surname.isEmpty() || birthDate.isEmpty() ||
                login.isEmpty() || password.isEmpty()
            ) {
                Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!isValidBirthDate(birthDate)) {
                Toast.makeText(
                    requireContext(),
                    "Введите корректную дату рождения (ДД.ММ.ГГГГ)",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }


            if (password != returnPassword) {
                Toast.makeText(requireContext(), "Пароли не совпадают", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val remoteUser = RemoteUser(
                login = login,
                name = name,
                surname = surname,
                birthDate = birthDate,
                password = password
            )

            binding.btnConfirmRegistration.isEnabled = false
            FirestoreRepository.registerUser(
                user = remoteUser,
                onSuccess = {
                    if (_binding == null) return@registerUser
                    val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
                    prefs.edit { putString("CURRENT_USER_LOGIN", login) }
                    Toast.makeText(requireContext(), "Регистрация успешна!", Toast.LENGTH_SHORT).show()
                    goToHome()
                },
                onError = { message ->
                    if (_binding == null) return@registerUser
                    binding.btnConfirmRegistration.isEnabled = true
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                }
            )
        }

        binding.btnToLogin.setOnClickListener {
            findNavController().navigate(R.id.loginFragment)
        }
    }

    private fun goToHome() {
        val navOptions = NavOptions.Builder()
            .setPopUpTo(findNavController().graph.startDestinationId, true)
            .build()
        findNavController().navigate(R.id.homeFragment, null, navOptions)
    }

    private fun isValidBirthDate(dateStr: String): Boolean {
        if (!Regex("^\\d{2}\\.\\d{2}\\.\\d{4}$").matches(dateStr)) return false

        val parts = dateStr.split(".")
        val day = parts[0].toIntOrNull() ?: return false
        val month = parts[1].toIntOrNull() ?: return false
        val year = parts[2].toIntOrNull() ?: return false

        val today = Calendar.getInstance()
        val currentYear = today.get(Calendar.YEAR)
        if (year < 1900 || year > currentYear) return false

        val parsed = Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, month - 1, day)
        }

        return try {
            parsed.timeInMillis
            !parsed.after(today)
        } catch (_: IllegalArgumentException) {
            false
        }
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
