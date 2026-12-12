package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.edit
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.wishlist.data.AppDatabase
import com.example.wishlist.data.UserEntity
import com.example.wishlist.data.WishlistDao
import com.example.wishlist.databinding.FragmentProfileBinding
import kotlinx.coroutines.launch
import androidx.core.net.toUri
import android.app.DatePickerDialog
import android.content.DialogInterface
import android.widget.ScrollView
import android.widget.Toast
import java.util.Calendar
import java.util.Locale


class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var dao: WishlistDao
    private var currentUser: UserEntity? = null

    // Системный выбор фото из галереи с сохранением постоянных прав доступа к файлу
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            updateUserPhoto(uri.toString())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProfileBinding.bind(view)

        dao = AppDatabase.getDatabase(requireContext()).wishlistDao()
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("CURRENT_USER_ID", -1)

        if (currentUserId != -1) {
            loadUserData(currentUserId)
        }

        // 1. Нажатие на фото профиля (выбор из галереи или удаление)
        binding.ivProfilePhoto.setOnClickListener {
            showPhotoOptionsDialog()
        }

        // 2. Нажатие на кнопку «Изменить данные»
        binding.btnChangeData.setOnClickListener {
            showEditProfileDialog()
        }

        // 3. Нажатие на кнопку «Выйти»
        binding.btnExit.setOnClickListener {
            logoutAndGoToLogin()
        }

        // 4. Нажатие на кнопку «Удалить аккаунт»
        binding.btnDeleteAccount.setOnClickListener {
            showDeleteAccountDialog()
        }
    }
    private fun loadUserData(userId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            val user = dao.getUserById(userId)
            currentUser = user
            if (user != null) {
                binding.tvUserName.text = user.name
                binding.tvUserSurname.text = user.surname
                binding.tvUserDateBirth.text = user.birthDate
                binding.tvUserLogin.text = user.login

                if (!user.photoUri.isNullOrEmpty()) {
                    try {
                        binding.ivProfilePhoto.setImageURI(user.photoUri.toUri())
                    } catch (_: Exception) {
                        binding.ivProfilePhoto.setImageResource(R.drawable.ic_default_photo)
                    }
                } else {
                    binding.ivProfilePhoto.setImageResource(R.drawable.ic_default_photo)
                }
            }
        }
    }

    private fun showPhotoOptionsDialog() {
        val options = arrayOf("Выбрать фото из галереи", "Удалить фотографию")
        AlertDialog.Builder(requireContext())
            .setTitle("Фотография профиля")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickImageLauncher.launch(arrayOf("image/*"))
                    1 -> updateUserPhoto(null)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun updateUserPhoto(newPhotoUri: String?) {
        val user = currentUser ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val updatedUser = user.copy(photoUri = newPhotoUri)
            dao.updateUser(updatedUser)
            currentUser = updatedUser

            if (newPhotoUri != null) {
                binding.ivProfilePhoto.setImageURI(newPhotoUri.toUri())
            } else {
                binding.ivProfilePhoto.setImageResource(R.drawable.ic_default_photo)
            }
        }
    }

    private fun showDeleteAccountDialog() {
        val user = currentUser ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Удаление аккаунта")
            .setMessage("Вы уверены, что хотите безвозвратно удалить свой аккаунт?")
            .setPositiveButton("Да, удалить") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    dao.deleteUserById(user.id)
                    logoutAndGoToLogin()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun logoutAndGoToLogin() {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        prefs.edit { remove("CURRENT_USER_ID") }

        val navOptions = NavOptions.Builder()
            .setPopUpTo(findNavController().graph.startDestinationId, true)
            .build()
        findNavController().navigate(R.id.loginFragment, null, navOptions)
    }

    private fun showEditProfileDialog() {
        val user = currentUser ?: return
        val context = requireContext()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 40, 60, 10)
        }

        val etName = EditText(context).apply {
            hint = "Имя"
            setText(user.name)
        }

        val etSurname = EditText(context).apply {
            hint = "Фамилия"
            setText(user.surname)
        }

        val etBirthDate = EditText(context).apply {
            hint = "Дата рождения"
            setText(user.birthDate)
            isFocusable = false
            isFocusableInTouchMode = false
            isClickable = true
            inputType = InputType.TYPE_NULL

            setOnClickListener {
                showDatePicker(this)
            }
        }

        val etPassword = EditText(context).apply {
            hint = "Новый пароль (необязательно)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val etConfirmPassword = EditText(context).apply {
            hint = "Повторите новый пароль"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        container.addView(etName)
        container.addView(etSurname)
        container.addView(etBirthDate)
        container.addView(etPassword)
        container.addView(etConfirmPassword)

        val scrollView = ScrollView(context).apply {
            addView(container)
        }

        val dialog = AlertDialog.Builder(context)
            .setTitle("Редактирование данных")
            .setView(scrollView)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена", null)
            .create()

        dialog.show()

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setOnClickListener {
            val newName = etName.text.toString().trim()
            val newSurname = etSurname.text.toString().trim()
            val newBirthDate = etBirthDate.text.toString().trim()
            val pass1 = etPassword.text.toString()
            val pass2 = etConfirmPassword.text.toString()

            if (newName.isEmpty()) {
                etName.error = "Введите имя"
                return@setOnClickListener
            }
            if (newSurname.isEmpty()) {
                etSurname.error = "Введите фамилию"
                return@setOnClickListener
            }
            if (pass1 != pass2) {
                etConfirmPassword.error = "Пароли не совпадают"
                return@setOnClickListener
            }

            val finalPassword = if (pass1.isNotEmpty()) pass1 else user.password

            val updatedUser = user.copy(
                name = newName,
                surname = newSurname,
                birthDate = newBirthDate,
                password = finalPassword
            )

            viewLifecycleOwner.lifecycleScope.launch {
                dao.updateUser(updatedUser)
                currentUser = updatedUser

                _binding?.apply {
                    tvUserName.text = newName
                    tvUserSurname.text = newSurname
                    tvUserDateBirth.text = newBirthDate
                }

                Toast.makeText(context, "Данные сохранены", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
    }


    private fun showDatePicker(targetEditText: EditText) {
        val calendar = Calendar.getInstance()

        // Если в поле уже есть дата формата "дд.мм.гггг", открываем календарь на ней
        val currentText = targetEditText.text.toString()
        if (currentText.matches(Regex("\\d{2}\\.\\d{2}\\.\\d{4}"))) {
            val parts = currentText.split(".")
            calendar.set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt())
        }

        val datePickerDialog = DatePickerDialog(
            requireContext(),
            { _, selectedYear, selectedMonth, selectedDay ->
                val formattedDate = String.format(
                    Locale.getDefault(),
                    "%02d.%02d.%04d",
                    selectedDay,
                    selectedMonth + 1,
                    selectedYear
                )
                targetEditText.setText(formattedDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        // Запрещаем выбирать будущие даты
        datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
        datePickerDialog.show()
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
