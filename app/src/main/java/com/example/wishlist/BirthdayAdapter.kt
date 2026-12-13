package com.example.wishlist

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.wishlist.data.RemoteUser
import com.example.wishlist.databinding.CardFriendBinding

data class UpcomingBirthday(
    val user: RemoteUser,
    val daysLeft: Int
)

class BirthdayAdapter(
    private val onFriendClick: (RemoteUser) -> Unit
) : RecyclerView.Adapter<BirthdayAdapter.BirthdayViewHolder>() {

    private var items: List<UpcomingBirthday> = emptyList()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<UpcomingBirthday>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BirthdayViewHolder {
        val binding = CardFriendBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return BirthdayViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: BirthdayViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class BirthdayViewHolder(
        private val binding: CardFriendBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        @SuppressLint("SetTextI18n")
        fun bind(item: UpcomingBirthday) {
            binding.tvFriendName.text = "${item.user.name} ${item.user.surname}"
            binding.tvFriendDate.text = item.user.birthDate

            binding.tvDaysLeft.text = when (item.daysLeft) {
                0 -> "Сегодня!"
                1 -> "Завтра"
                else -> "Через ${item.daysLeft} дн."
            }

            binding.root.setOnClickListener {
                onFriendClick(item.user)
            }
        }
    }
}
