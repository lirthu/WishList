package com.example.wishlist.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wishes")
data class WishEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val userId: Int,
    val title: String,
    val description: String = "",
    val price: Double = 0.0,
    val isBought: Boolean = false,
    val boughtByUserId: Int? = null
)
