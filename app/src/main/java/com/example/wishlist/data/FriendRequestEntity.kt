package com.example.wishlist.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "friend_requests")
data class FriendRequestEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val senderId: Int,      // ID того, кто отправил заявку
    val receiverId: Int,    // ID того, кому отправили заявку
    val status: String      // "PENDING" (ожидает) или "ACCEPTED" (в друзьях)
)
