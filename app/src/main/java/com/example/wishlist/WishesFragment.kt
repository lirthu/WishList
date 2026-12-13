package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.data.RemoteWish
import com.example.wishlist.databinding.FragmentWishesBinding

class WishesFragment : Fragment(R.layout.fragment_wishes) {

    private var _binding: FragmentWishesBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: WishlistAdapter
    private var currentLogin: String = ""
    private var targetLogin: String = ""
    private var isOwnWishlist: Boolean = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentWishesBinding.bind(view)

        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        currentLogin = prefs.getString("CURRENT_USER_LOGIN", null).orEmpty()

        val argLogin = arguments?.getString("targetUserLogin").orEmpty()
        targetLogin = argLogin.ifEmpty { currentLogin }
        isOwnWishlist = targetLogin == currentLogin

        binding.tvWishlistTitle.text = if (isOwnWishlist) {
            "Мой вишлист"
        } else {
            "Вишлист друга"
        }
        binding.btnAddWish.visibility = if (isOwnWishlist) View.VISIBLE else View.GONE

        adapter = WishlistAdapter(
            isOwnWishlist = isOwnWishlist,
            currentLogin = currentLogin,
            onToggleBought = { wish, isChecked -> toggleWishBought(wish, isChecked) },
            onDeleteClick = { wish -> confirmAndDeleteWish(wish) }
        )
        binding.rvWishes.layoutManager = LinearLayoutManager(requireContext())
        binding.rvWishes.adapter = adapter

        binding.btnAddWish.setOnClickListener {
            showAddWishDialog()
        }

        loadWishes()
    }

    private fun loadWishes() {
        if (targetLogin.isEmpty()) return

        FirestoreRepository.getWishesForUser(
            ownerLogin = targetLogin,
            onResult = { wishes ->
                if (_binding == null) return@getWishesForUser
                binding.tvEmptyWishes.visibility =
                    if (wishes.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(wishes)
            },
            onError = { msg ->
                if (_binding == null) return@getWishesForUser
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun toggleWishBought(wish: RemoteWish, isChecked: Boolean) {
        if (isOwnWishlist || currentLogin.isEmpty()) {
            loadWishes()
            return
        }

        FirestoreRepository.toggleWish(
            wishId = wish.id,
            currentLogin = currentLogin,
            isChecked = isChecked,
            onComplete = {
                if (_binding == null) return@toggleWish
                loadWishes()
            },
            onError = { msg ->
                if (_binding == null) return@toggleWish
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                loadWishes()
            }
        )
    }

    private fun confirmAndDeleteWish(wish: RemoteWish) {
        if (!isOwnWishlist || wish.ownerLogin != currentLogin) return

        // Перечитываем актуальный список, чтобы проверить, не занял ли друг подарок только что
        FirestoreRepository.getWishesForUser(
            ownerLogin = targetLogin,
            onResult = { wishes ->
                if (_binding == null) return@getWishesForUser
                val freshWish = wishes.find { it.id == wish.id } ?: return@getWishesForUser
                val isReserved = freshWish.boughtByLogin != null || freshWish.isBought

                if (isReserved) {
                    val ctx = requireContext()
                    val color = ContextCompat.getColor(ctx, R.color.buttons)
                    val dialog = AlertDialog.Builder(ctx)
                        .setTitle("Желание уже выбрано")
                        .setMessage("Кто-то из друзей уже отметил это желание. Вы уверены, что хотите его удалить?")
                        .setPositiveButton("Да, удалить") { _, _ ->
                            performDelete(freshWish.id)
                        }
                        .setNegativeButton("Отмена", null)
                        .show()

                    dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(color)
                    dialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(color)
                } else {
                    performDelete(freshWish.id)
                }
            },
            onError = { msg ->
                if (_binding == null) return@getWishesForUser
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun performDelete(wishId: String) {
        FirestoreRepository.deleteWish(
            wishId = wishId,
            onSuccess = {
                if (_binding == null) return@deleteWish
                loadWishes()
            },
            onError = { msg ->
                if (_binding == null) return@deleteWish
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showAddWishDialog() {
        val ctx = requireContext()
        val color = ContextCompat.getColor(ctx, R.color.buttons)

        val etTitle = EditText(ctx).apply {
            hint = "Название подарка"
            setTextColor(color)
            setHintTextColor(color)
        }
        val etDescription = EditText(ctx).apply {
            hint = "Описание или ссылка (необязательно)"
            setTextColor(color)
            setHintTextColor(color)
        }

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 10)
            addView(etTitle)
            addView(etDescription)
        }

        val dialog = AlertDialog.Builder(ctx)
            .setTitle("Новое желание")
            .setView(container)
            .setPositiveButton("Добавить") { _, _ ->
                val title = etTitle.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (title.isEmpty()) {
                    Toast.makeText(ctx, "Введите название подарка", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                FirestoreRepository.addWish(
                    wish = RemoteWish(
                        ownerLogin = targetLogin,
                        title = title,
                        description = description
                    ),
                    onSuccess = {
                        if (_binding == null) return@addWish
                        loadWishes()
                    },
                    onError = { msg ->
                        if (_binding == null) return@addWish
                        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Отмена", null)
            .show()

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(color)
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(color)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}