package com.example.wishlist.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val surname: String,
    val birthDate: String,
    val login: String,
    val password: String,
    val photoUri: String? = null
)
