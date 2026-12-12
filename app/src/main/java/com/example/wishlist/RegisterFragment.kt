package com.example.wishlist

import android.content.Context
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.wishlist.data.AppDatabase
import com.example.wishlist.data.UserEntity
import com.example.wishlist.databinding.FragmentRegisterBinding
import kotlinx.coroutines.launch
import androidx.core.content.edit
import androidx.navigation.NavOptions


class RegisterFragment : Fragment(R.layout.fragment_register) {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentRegisterBinding.bind(view)

        val dao = AppDatabase.getDatabase(requireContext()).wishlistDao()

        // 1. Показ и скрытие пароля по чекбоксу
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

        // 2. Кнопка подтверждения регистрации
        binding.btnConfirmRegistration.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val surname = binding.etSurname.text.toString().trim()
            val birthDate = binding.etDateBirth.text.toString().trim()
            val login = binding.etLogin.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val returnPassword = binding.etReturnPassword.text.toString().trim()

            // Проверка на пустые поля
            if (name.isEmpty() || surname.isEmpty() || birthDate.isEmpty() ||
                login.isEmpty() || password.isEmpty()
            ) {
                Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Проверка совпадения паролей
            if (password != returnPassword) {
                Toast.makeText(requireContext(), "Пароли не совпадают", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Запись в базу данных
            viewLifecycleOwner.lifecycleScope.launch {
                val existingUser = dao.getUserByLogin(login)
                if (existingUser != null) {
                    Toast.makeText(requireContext(), "Такой логин уже занят", Toast.LENGTH_SHORT)
                        .show()
                } else {
                    val newUser = UserEntity(
                        name = name,
                        surname = surname,
                        birthDate = birthDate,
                        login = login,
                        password = password
                    )
                    val newUserId = dao.registerUser(newUser)
                    saveCurrentUserId(newUserId.toInt())

                    Toast.makeText(requireContext(), "Регистрация успешна!", Toast.LENGTH_SHORT)
                        .show()

                    // Укажите ваш ID перехода на HomeFragment из nav_graph.xml
                    findNavController().navigate(R.id.homeFragment)
                }
            }
        }

        // 3. Кнопка перехода на экран входа («Войти»)
        binding.btnToLogin.setOnClickListener {
            // Укажите ваш ID перехода на LoginFragment из nav_graph.xml
            val navOptions = NavOptions.Builder()
                // Очищаем всю историю переходов вплоть до корневого графа навигации
                .setPopUpTo(findNavController().graph.startDestinationId, true)
                .build()

            findNavController().navigate(R.id.loginFragment, null, navOptions)
        }

        binding.etDateBirth.addTextChangedListener(object : android.text.TextWatcher {
            private var isUpdating = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: android.text.Editable?) {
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



    }

    private fun saveCurrentUserId(userId: Int) {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        prefs.edit { putInt("CURRENT_USER_ID", userId) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
