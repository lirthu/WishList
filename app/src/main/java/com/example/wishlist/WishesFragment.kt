package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.AppDatabase
import com.example.wishlist.data.WishEntity
import com.example.wishlist.data.WishlistDao
import com.example.wishlist.databinding.FragmentWishesBinding
import kotlinx.coroutines.launch

class WishesFragment : Fragment(R.layout.fragment_wishes) {

    private var _binding: FragmentWishesBinding? = null
    private val binding get() = _binding!!

    private lateinit var dao: WishlistDao
    private lateinit var adapter: WishlistAdapter
    private var targetUserId: Int = -1
    private var isOwnWishlist: Boolean = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentWishesBinding.bind(view)

        dao = AppDatabase.getDatabase(requireContext()).wishlistDao()
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("CURRENT_USER_ID", -1)

        // Если передан аргумент targetUserId, открываем вишлист друга, иначе свой
        val argUserId = arguments?.getInt("targetUserId", -1) ?: -1
        targetUserId = if (argUserId != -1) argUserId else currentUserId
        isOwnWishlist = targetUserId == currentUserId

        binding.tvWishlistTitle.text = if (isOwnWishlist) {
            "Мой вишлист"
        } else {
            "Вишлист друга"
        }
        binding.btnAddWish.visibility = if (isOwnWishlist) View.VISIBLE else View.GONE

        adapter = WishlistAdapter(
            isOwnWishlist = isOwnWishlist,
            currentUserId = currentUserId,
            onToggleBought = { wish, isChecked -> toggleWishBought(wish, isChecked, currentUserId) },
            onDeleteClick = { wish -> deleteWish(wish) }
        )

        binding.rvWishes.layoutManager = LinearLayoutManager(requireContext())
        binding.rvWishes.adapter = adapter

        binding.btnAddWish.setOnClickListener {
            showAddWishDialog()
        }

        loadWishes()
    }
    private fun loadWishes() {
        if (targetUserId == -1) return

        viewLifecycleOwner.lifecycleScope.launch {
            val wishes = dao.getWishesForUser(targetUserId)
            binding.tvEmptyWishes.visibility = if (wishes.isEmpty()) View.VISIBLE else View.GONE
            adapter.submitList(wishes)
        }
    }

    private fun toggleWishBought(wish: WishEntity, isChecked: Boolean, currentUserId: Int) {
        if (isOwnWishlist || currentUserId == -1) {
            loadWishes()
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val freshWish = dao.getWishById(wish.id) ?: return@launch
            val ownerOfCheck = freshWish.boughtByUserId

            val allowed = if (isChecked) {
                ownerOfCheck == null || ownerOfCheck == currentUserId
            } else {
                ownerOfCheck == currentUserId
            }

            if (allowed) {
                dao.updateWish(
                    freshWish.copy(
                        isBought = isChecked,
                        boughtByUserId = if (isChecked) currentUserId else null
                    )
                )
            } else {
                Toast.makeText(
                    requireContext(),
                    "Этот подарок уже отметил другой пользователь",
                    Toast.LENGTH_SHORT
                ).show()
            }
            loadWishes()
        }
    }


    private fun deleteWish(wish: WishEntity) {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("CURRENT_USER_ID", -1)

        if (!isOwnWishlist || wish.userId != currentUserId) {
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val freshWish = dao.getWishById(wish.id) ?: return@launch
            val isReserved = freshWish.boughtByUserId != null || freshWish.isBought

            if (isReserved) {
                AlertDialog.Builder(requireContext())
                    .setTitle("Желание уже выбрано")
                    .setMessage("Кто-то из друзей уже отметил это желание. Вы уверены, что хотите его удалить?")
                    .setPositiveButton("Да, удалить") { _, _ ->
                        viewLifecycleOwner.lifecycleScope.launch {
                            dao.deleteWish(freshWish)
                            loadWishes()
                        }
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            } else {
                dao.deleteWish(freshWish)
                loadWishes()
            }
        }
    }



    private fun showAddWishDialog() {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 10)
        }

        val etTitle = EditText(requireContext()).apply {
            hint = "Название подарка"
        }
        val etDescription = EditText(requireContext()).apply {
            hint = "Описание или ссылка (необязательно)"
        }

        container.addView(etTitle)
        container.addView(etDescription)

        AlertDialog.Builder(requireContext())
            .setTitle("Новое желание")
            .setView(container)
            .setPositiveButton("Добавить") { _, _ ->
                val title = etTitle.text.toString().trim()
                val description = etDescription.text.toString().trim()

                if (title.isEmpty()) {
                    Toast.makeText(requireContext(), "Введите название подарка", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    dao.addWish(
                        WishEntity(
                            userId = targetUserId,
                            title = title,
                            description = description,
                        )
                    )
                    loadWishes()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

