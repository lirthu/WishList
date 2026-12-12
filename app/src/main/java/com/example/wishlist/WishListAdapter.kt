package com.example.wishlist

import android.annotation.SuppressLint
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.wishlist.data.WishEntity
import com.example.wishlist.databinding.CardWishBinding

class WishlistAdapter(
    private val isOwnWishlist: Boolean,
    private val currentUserId: Int,
    private val onToggleBought: (WishEntity, Boolean) -> Unit,
    private val onDeleteClick: (WishEntity) -> Unit
) : RecyclerView.Adapter<WishlistAdapter.WishViewHolder>() {

    private var items: List<WishEntity> = emptyList()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<WishEntity>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WishViewHolder {
        val binding = CardWishBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return WishViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: WishViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class WishViewHolder(
        private val binding: CardWishBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(wish: WishEntity) {
            binding.tvWishTitle.text = wish.title

            // Зачёркиваем название, если подарок уже куплен
            binding.tvWishTitle.paintFlags = if (wish.isBought) {
                binding.tvWishTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.tvWishTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            if (wish.description.isNotBlank()) {
                binding.tvWishDescription.visibility = View.VISIBLE
                binding.tvWishDescription.text = wish.description
            } else {
                binding.tvWishDescription.visibility = View.GONE
            }


            val canToggle = !isOwnWishlist &&
                    (wish.boughtByUserId == null || wish.boughtByUserId == currentUserId)

            binding.cbWishBought.setOnCheckedChangeListener(null)
            binding.cbWishBought.isChecked = wish.isBought
            binding.cbWishBought.isEnabled = canToggle
            binding.cbWishBought.setOnCheckedChangeListener { _, isChecked ->
                if (canToggle) {
                    onToggleBought(wish, isChecked)
                }
            }
            val canDelete = isOwnWishlist && wish.userId == currentUserId
            binding.btnDeleteWish.visibility = if (canDelete) View.VISIBLE else View.GONE
            binding.btnDeleteWish.setOnClickListener {
                if (canDelete) {
                    onDeleteClick(wish)
                }
            }

        }
    }
}
