package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.data.RemoteUser
import com.example.wishlist.databinding.FragmentProfileBinding

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private var currentUser: RemoteUser? = null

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

        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentLogin = prefs.getString("CURRENT_USER_LOGIN", null)

        if (!currentLogin.isNullOrEmpty()) {
            loadUserData(currentLogin)
        }

        binding.ivProfilePhoto.setOnClickListener {
            showPhotoOptionsDialog()
        }

        binding.btnChangeData.setOnClickListener {
            showEditProfileDialog()
        }

        binding.btnExit.setOnClickListener {
            logoutAndGoToLogin()
        }

        binding.btnDeleteAccount.setOnClickListener {
            showDeleteAccountDialog()
        }
    }

    private fun loadUserData(login: String) {
        FirestoreRepository.getUserByLogin(
            login = login,
            onResult = { user ->
                if (_binding == null) return@getUserByLogin
                currentUser = user
                if (user != null) {
                    bindUser(user)
                }
            },
            onError = { msg ->
                if (_binding == null) return@getUserByLogin
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun bindUser(user: RemoteUser) {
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

    private fun showPhotoOptionsDialog() {
        val context = requireContext()
        val options = arrayOf("Выбрать фото из галереи", "Удалить фотографию")

        val titleView = TextView(context).apply {
            text = "Фотография профиля"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor("#111111".toColorInt())
            setPadding(60, 48, 60, 16)
        }

        val adapter = object : ArrayAdapter<String>(
            context,
            android.R.layout.select_dialog_item,
            options
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent) as TextView
                view.setTextColor("#222222".toColorInt())
                return view
            }
        }

        val dialog = AlertDialog.Builder(context)
            .setCustomTitle(titleView)
            .setAdapter(adapter) { _, which ->
                when (which) {
                    0 -> pickImageLauncher.launch(arrayOf("image/*"))
                    1 -> updateUserPhoto(null)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(
            ContextCompat.getColor(context, R.color.buttons)
        )
    }


    private fun updateUserPhoto(newPhotoUri: String?) {
        val user = currentUser ?: return
        val updatedUser = user.copy(photoUri = newPhotoUri)
        FirestoreRepository.updateUser(
            user = updatedUser,
            onSuccess = {
                if (_binding == null) return@updateUser
                currentUser = updatedUser
                bindUser(updatedUser)
            },
            onError = { msg ->
                if (_binding == null) return@updateUser
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun AlertDialog.applyColor() {
        val color = ContextCompat.getColor(context, R.color.buttons)
        findViewById<TextView>(android.R.id.message)?.setTextColor(color)
        getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(color)
        getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(color)
    }


    private fun showDeleteAccountDialog() {
        val user = currentUser ?: return
        val ctx = requireContext()

        AlertDialog.Builder(ctx)
            .setTitle("Удаление аккаунта")
            .setMessage("Вы уверены, что хотите безвозвратно удалить свой аккаунт?")
            .setPositiveButton("Да, удалить") { _, _ ->
                FirestoreRepository.deleteUser(
                    login = user.login,
                    onSuccess = {
                        if (_binding == null) return@deleteUser
                        logoutAndGoToLogin()
                    },
                    onError = { msg ->
                        if (_binding == null) return@deleteUser
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Отмена", null)
            .show()
            .applyColor()
    }

    private fun logoutAndGoToLogin() {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        prefs.edit { remove("CURRENT_USER_LOGIN") }

        val navOptions = NavOptions.Builder()
            .setPopUpTo(findNavController().graph.startDestinationId, true)
            .build()
        findNavController().navigate(R.id.loginFragment, null, navOptions)
    }

    private fun showEditProfileDialog() {
        val user = currentUser ?: return
        val ctx = requireContext()
        val color = ContextCompat.getColor(ctx, R.color.buttons)

        fun field(hintText: String, value: String = "", isPassword: Boolean = false) =
            EditText(ctx).apply {
                hint = hintText
                setText(value)
                setTextColor(color)
                setHintTextColor(color)
                if (isPassword) {
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
            }

        val etName = field("Имя", user.name)
        val etSurname = field("Фамилия", user.surname)
        val etBirthDate = field("Дата рождения (ДД.ММ.ГГГГ)", user.birthDate)
        val etPassword = field("Новый пароль (оставьте пустым, чтобы не менять)", isPassword = true)
        val etConfirmPassword = field("Повторите новый пароль", isPassword = true)

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 10)
            listOf(etName, etSurname, etBirthDate, etPassword, etConfirmPassword).forEach(::addView)
        }

        AlertDialog.Builder(ctx)
            .setTitle("Изменить данные")
            .setView(container)
            .setPositiveButton("Сохранить") { _, _ ->
                val newName = etName.text.toString().trim()
                val newSurname = etSurname.text.toString().trim()
                val newBirthDate = etBirthDate.text.toString().trim()
                val newPass = etPassword.text.toString().trim()
                val confirmPass = etConfirmPassword.text.toString().trim()

                if (newName.isEmpty() || newSurname.isEmpty() || newBirthDate.isEmpty()) {
                    Toast.makeText(ctx, "Заполните все основные поля", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (newPass.isNotEmpty() && newPass != confirmPass) {
                    Toast.makeText(ctx, "Новые пароли не совпадают", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val updatedUser = user.copy(
                    name = newName,
                    surname = newSurname,
                    birthDate = newBirthDate,
                    password = newPass.ifEmpty { user.password }
                )

                FirestoreRepository.updateUser(
                    user = updatedUser,
                    onSuccess = {
                        if (_binding == null) return@updateUser
                        currentUser = updatedUser
                        bindUser(updatedUser)
                        Toast.makeText(ctx, "Данные обновлены", Toast.LENGTH_SHORT).show()
                    },
                    onError = { msg ->
                        if (_binding == null) return@updateUser
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Отмена", null)
            .show()
            .applyColor()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
