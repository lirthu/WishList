package com.example.wishlist

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.wishlist.data.UserEntity
import com.example.wishlist.databinding.CardActivityFriendsBinding

// Удобная модель для одной строки списка (содержит ID заявки и данные пользователя)
data class FriendItem(
    val requestId: Int,
    val user: UserEntity
)

class FriendsAdapter(
    private val onAcceptClick: (FriendItem) -> Unit,
    private val onRemoveClick: (FriendItem) -> Unit,
    private val onItemClick: (FriendItem) -> Unit
) : RecyclerView.Adapter<FriendsAdapter.FriendViewHolder>() {

    private var items: List<FriendItem> = emptyList()
    private var currentTab: Int = 0 // 0 - Все друзья, 1 - Входящие, 2 - Исходящие

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<FriendItem>, tabIndex: Int) {
        items = newItems
        currentTab = tabIndex
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
        val binding = CardActivityFriendsBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return FriendViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
        holder.bind(items[position])
    }
    inner class FriendViewHolder(
        private val binding: CardActivityFriendsBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(item: FriendItem) {
            binding.tvFriendName.text = "${item.user.name} ${item.user.surname}"
            binding.tvFriendLogin.text = "@${item.user.login}"

            binding.root.setOnClickListener {
                if (currentTab == 0) {
                    onItemClick(item)
                }
            }


            when (currentTab) {
                0 -> { // Вкладка "Все друзья": оставляем только кнопку "Удалить"
                    binding.btnPositiveAction.visibility = View.GONE
                    binding.btnNegativeAction.visibility = View.VISIBLE
                    binding.btnNegativeAction.text = "Удалить"
                }
                1 -> { // Вкладка "Входящие": кнопки "Принять" и "Отклонить"
                    binding.btnPositiveAction.visibility = View.VISIBLE
                    binding.btnPositiveAction.text = "Принять"
                    binding.btnNegativeAction.visibility = View.VISIBLE
                    binding.btnNegativeAction.text = "Отклонить"
                }
                2 -> { // Вкладка "Исходящие": оставляем только кнопку "Отменить"
                    binding.btnPositiveAction.visibility = View.GONE
                    binding.btnNegativeAction.visibility = View.VISIBLE
                    binding.btnNegativeAction.text = "Отменить"
                }
            }

            binding.btnPositiveAction.setOnClickListener { onAcceptClick(item) }
            binding.btnNegativeAction.setOnClickListener { onRemoveClick(item) }
        }
    }
}


