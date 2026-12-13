package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.wishlist.databinding.ActivityAboutBinding

class AboutActivity : AppCompatActivity() {

    private var _binding: ActivityAboutBinding? = null
    private val binding get() = _binding!!

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            saveAndShowPhoto(uri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        _binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        applyPhoto(prefs.getString(KEY_AUTHOR_PHOTO_URI, null))

        binding.ivMyPhoto.setOnClickListener {
            showPhotoOptionsDialog()
        }

        binding.btnBackFromAbout.setOnClickListener {
            finish()
        }
    }

    private fun showPhotoOptionsDialog() {
        val options = arrayOf("Выбрать фото из галереи", "Удалить фотографию")
        AlertDialog.Builder(this)
            .setTitle("Фотография автора")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> pickImageLauncher.launch(arrayOf("image/*"))
                    1 -> saveAndShowPhoto(null)
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun saveAndShowPhoto(uriString: String?) {
        val prefs = getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        prefs.edit {
            if (uriString != null) {
                putString(KEY_AUTHOR_PHOTO_URI, uriString)
            } else {
                remove(KEY_AUTHOR_PHOTO_URI)
            }
        }
        applyPhoto(uriString)
    }

    private fun applyPhoto(uriString: String?) {
        if (!uriString.isNullOrEmpty()) {
            try {
                binding.ivMyPhoto.setImageURI(uriString.toUri())
            } catch (_: Exception) {
                binding.ivMyPhoto.setImageResource(R.drawable.secret_default_photo)
            }
        } else {
            binding.ivMyPhoto.setImageResource(R.drawable.secret_default_photo)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        private const val KEY_AUTHOR_PHOTO_URI = "AUTHOR_PHOTO_URI"
    }
}
