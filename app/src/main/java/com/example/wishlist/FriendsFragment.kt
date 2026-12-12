package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.AppDatabase
import com.example.wishlist.data.FriendRequestEntity
import com.example.wishlist.data.WishlistDao
import com.example.wishlist.databinding.FragmentFriendsBinding
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

class FriendsFragment : Fragment(R.layout.fragment_friends) {

    private var _binding: FragmentFriendsBinding? = null
    private val binding get() = _binding!!

    private lateinit var dao: WishlistDao
    private lateinit var adapter: FriendsAdapter
    private var currentUserId: Int = -1
    private var selectedTab: Int = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFriendsBinding.bind(view)

        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        currentUserId = prefs.getInt("CURRENT_USER_ID", -1)
        dao = AppDatabase.getDatabase(requireContext()).wishlistDao()

        // Настройка адаптера и списка
        adapter = FriendsAdapter(
            onAcceptClick = { item -> acceptRequest(item.requestId) },
            onRemoveClick = { item -> deleteRequest(item.requestId) },
            onItemClick = { item ->
                val bundle = Bundle().apply {
                    putInt("targetUserId", item.user.id)
                }
                findNavController().navigate(R.id.wishlistFragment, bundle)
            }
        )

        binding.rvFriendsList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFriendsList.adapter = adapter

        // Создаём 3 вкладки
        binding.tabLayoutFriends.addTab(binding.tabLayoutFriends.newTab().setText("Все друзья"))
        binding.tabLayoutFriends.addTab(binding.tabLayoutFriends.newTab().setText("Входящие"))
        binding.tabLayoutFriends.addTab(binding.tabLayoutFriends.newTab().setText("Исходящие"))

        binding.tabLayoutFriends.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedTab = tab?.position ?: 0
                loadTabData()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // Кнопка поиска и добавления друга
        binding.btnFindFriend.setOnClickListener {
            showAddFriendDialog()
        }

        loadTabData()
    }
    private fun loadTabData() {
        if (currentUserId == -1) return

        viewLifecycleOwner.lifecycleScope.launch {
            val items: List<FriendItem> = when (selectedTab) {
                0 -> { // Все друзья
                    val relations = dao.getAcceptedRelations(currentUserId)
                    relations.mapNotNull { rel ->
                        val friendId = if (rel.senderId == currentUserId) rel.receiverId else rel.senderId
                        dao.getUserById(friendId)?.let { user -> FriendItem(rel.id, user) }
                    }
                }
                1 -> { // Входящие заявки
                    val requests = dao.getIncomingRequests(currentUserId)
                    requests.mapNotNull { req ->
                        dao.getUserById(req.senderId)?.let { user -> FriendItem(req.id, user) }
                    }
                }
                2 -> { // Исходящие заявки
                    val requests = dao.getOutgoingRequests(currentUserId)
                    requests.mapNotNull { req ->
                        dao.getUserById(req.receiverId)?.let { user -> FriendItem(req.id, user) }
                    }
                }
                else -> emptyList()
            }

            binding.tvEmptyFriends.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            adapter.submitList(items, selectedTab)
        }
    }

    private fun acceptRequest(requestId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            dao.acceptFriendRequest(requestId)
            Toast.makeText(requireContext(), "Заявка принята!", Toast.LENGTH_SHORT).show()
            loadTabData()
        }
    }

    private fun deleteRequest(requestId: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            dao.deleteFriendRequest(requestId)
            loadTabData()
        }
    }

    private fun showAddFriendDialog() {
        // Создаём поле для ввода логина программно
        val inputEditText = android.widget.EditText(requireContext()).apply {
            hint = "Введите логин друга"
            isSingleLine = true
        }

        // Оборачиваем в контейнер, чтобы добавить аккуратные отступы по краям диалога
        val container = android.widget.FrameLayout(requireContext()).apply {
            setPadding(50, 20, 50, 10)
            addView(inputEditText)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Добавить друга")
            .setView(container)
            .setPositiveButton("Отправить") { _, _ ->
                val targetLogin = inputEditText.text.toString().trim()

                if (targetLogin.isEmpty()) {
                    Toast.makeText(requireContext(), "Введите логин", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    // 1. Ищем пользователя по логину в базе
                    val targetUser = dao.getUserByLogin(targetLogin)

                    if (targetUser == null) {
                        Toast.makeText(requireContext(), "Такого пользователя нет", Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    // 2. Проверяем, не пытается ли пользователь добавить сам себя
                    if (targetUser.id == currentUserId) {
                        Toast.makeText(requireContext(), "Нельзя добавить самого себя", Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    // 3. Проверяем, нет ли уже дружбы или активной заявки
                    val existingRelation = dao.getRelationBetween(currentUserId, targetUser.id)
                    if (existingRelation != null) {
                        val message = if (existingRelation.status == "ACCEPTED") {
                            "Пользователь уже у вас в друзьях"
                        } else {
                            "Заявка уже отправлена или ожидает ответа"
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    // 4. Отправляем заявку в друзья
                    dao.sendFriendRequest(
                        FriendRequestEntity(
                            senderId = currentUserId,
                            receiverId = targetUser.id,
                            status = "PENDING"
                        )
                    )
                    Toast.makeText(requireContext(), "Заявка отправлена!", Toast.LENGTH_SHORT).show()
                    loadTabData()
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
