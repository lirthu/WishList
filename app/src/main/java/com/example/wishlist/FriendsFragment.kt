package com.example.wishlist

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.databinding.FragmentFriendsBinding
import com.google.android.material.tabs.TabLayout

class FriendsFragment : Fragment(R.layout.fragment_friends) {

    private var _binding: FragmentFriendsBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: FriendsAdapter
    private var currentLogin: String = ""
    private var selectedTab: Int = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFriendsBinding.bind(view)

        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        currentLogin = prefs.getString("CURRENT_USER_LOGIN", null).orEmpty()

        adapter = FriendsAdapter(
            onAcceptClick = { item -> acceptRequest(item.requestId) },
            onRemoveClick = { item -> deleteRequest(item.requestId) },
            onItemClick = { item ->
                val bundle = Bundle().apply {
                    putString("targetUserLogin", item.user.login)
                }
                findNavController().navigate(R.id.wishlistFragment, bundle)
            }
        )
        binding.rvFriendsList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFriendsList.adapter = adapter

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

        binding.btnFindFriend.setOnClickListener {
            showAddFriendDialog()
        }

        loadTabData()
    }

    private fun loadTabData() {
        if (currentLogin.isEmpty()) return

        FirestoreRepository.getAllRelationsForUser(
            userLogin = currentLogin,
            onResult = { relations ->
                if (_binding == null) return@getAllRelationsForUser

                val filteredPairs: List<Pair<String, String>> = when (selectedTab) {
                    0 -> relations
                        .filter { it.status == "ACCEPTED" }
                        .map { rel ->
                            val other = if (rel.senderLogin == currentLogin) {
                                rel.receiverLogin
                            } else {
                                rel.senderLogin
                            }
                            rel.id to other
                        }
                    1 -> relations
                        .filter { it.status == "PENDING" && it.receiverLogin == currentLogin }
                        .map { rel -> rel.id to rel.senderLogin }
                    2 -> relations
                        .filter { it.status == "PENDING" && it.senderLogin == currentLogin }
                        .map { rel -> rel.id to rel.receiverLogin }
                    else -> emptyList()
                }

                val otherLogins = filteredPairs.map { it.second }
                FirestoreRepository.getUsersByLogins(
                    logins = otherLogins,
                    onResult = { users ->
                        if (_binding == null) return@getUsersByLogins
                        val byLogin = users.associateBy { it.login }
                        val items = filteredPairs.mapNotNull { (reqId, login) ->
                            byLogin[login]?.let { user -> FriendItem(reqId, user) }
                        }
                        binding.tvEmptyFriends.visibility =
                            if (items.isEmpty()) View.VISIBLE else View.GONE
                        adapter.submitList(items, selectedTab)
                    },
                    onError = { msg ->
                        if (_binding == null) return@getUsersByLogins
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onError = { msg ->
                if (_binding == null) return@getAllRelationsForUser
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun acceptRequest(requestId: String) {
        FirestoreRepository.acceptFriendRequest(
            requestId = requestId,
            onSuccess = {
                if (_binding == null) return@acceptFriendRequest
                Toast.makeText(requireContext(), "Заявка принята!", Toast.LENGTH_SHORT).show()
                loadTabData()
            },
            onError = { msg ->
                if (_binding == null) return@acceptFriendRequest
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun deleteRequest(requestId: String) {
        FirestoreRepository.deleteFriendRequest(
            requestId = requestId,
            onSuccess = {
                if (_binding == null) return@deleteFriendRequest
                loadTabData()
            },
            onError = { msg ->
                if (_binding == null) return@deleteFriendRequest
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun showAddFriendDialog() {
        val context = requireContext()

        val inputEditText = EditText(context).apply {
            hint = "Введите логин друга"
            isSingleLine = true
            setTextColor("#222222".toColorInt())
            setHintTextColor("#888888".toColorInt())
        }

        val container = FrameLayout(context).apply {
            setPadding(50, 20, 50, 10)
            addView(inputEditText)
        }

        val titleView = TextView(context).apply {
            text = "Добавить друга"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor("#111111".toColorInt())
            setPadding(60, 48, 60, 16)
        }

        val dialog = AlertDialog.Builder(context)
            .setCustomTitle(titleView)
            .setView(container)
            .setPositiveButton("Отправить") { _, _ ->
                val targetLogin = inputEditText.text.toString().trim()
                if (targetLogin.isEmpty()) {
                    Toast.makeText(context, "Введите логин", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                FirestoreRepository.sendFriendRequest(
                    senderLogin = currentLogin,
                    receiverLogin = targetLogin,
                    onSuccess = {
                        if (_binding == null) return@sendFriendRequest
                        Toast.makeText(context, "Заявка отправлена!", Toast.LENGTH_SHORT).show()
                        loadTabData()
                    },
                    onError = { msg ->
                        if (_binding == null) return@sendFriendRequest
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Отмена", null)
            .show()

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)?.setTextColor(
            ContextCompat.getColor(context, R.color.buttons)
        )
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)?.setTextColor(
            ContextCompat.getColor(context, R.color.buttons)
        )
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
