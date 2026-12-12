package com.example.wishlist.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface WishlistDao {

    @Insert
    suspend fun registerUser(user: UserEntity): Long

    @Query("SELECT * FROM users WHERE login = :login LIMIT 1")
    suspend fun getUserByLogin(login: String): UserEntity?

    @Query("SELECT * FROM users WHERE login = :login AND password = :password LIMIT 1")
    suspend fun loginUser(login: String, password: String): UserEntity?

    @Insert
    suspend fun addWish(wish: WishEntity)

    @Update
    suspend fun updateWish(wish: WishEntity)

    @Delete
    suspend fun deleteWish(wish: WishEntity)

    @Query("SELECT * FROM wishes WHERE userId = :userId")
    suspend fun getWishesForUser(userId: Int): List<WishEntity>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Int): UserEntity?

    // --- Поиск пользователей для добавления в друзья ---
    @Query("SELECT * FROM users WHERE id != :currentUserId")
    suspend fun getAllOtherUsers(currentUserId: Int): List<UserEntity>

    // --- Управление заявками ---
    @Insert
    suspend fun sendFriendRequest(request: FriendRequestEntity)

    @Query("UPDATE friend_requests SET status = 'ACCEPTED' WHERE id = :requestId")
    suspend fun acceptFriendRequest(requestId: Int)

    @Query("DELETE FROM friend_requests WHERE id = :requestId")
    suspend fun deleteFriendRequest(requestId: Int)

    // --- Получение списков ---
// 1. Все принятые заявки текущего пользователя
    @Query("SELECT * FROM friend_requests WHERE (senderId = :userId OR receiverId = :userId) AND status = 'ACCEPTED'")
    suspend fun getAcceptedRelations(userId: Int): List<FriendRequestEntity>

    // 2. Входящие заявки (где я получатель, статус PENDING)
    @Query("SELECT * FROM friend_requests WHERE receiverId = :userId AND status = 'PENDING'")
    suspend fun getIncomingRequests(userId: Int): List<FriendRequestEntity>

    // 3. Исходящие заявки (где я отправитель, статус PENDING)
    @Query("SELECT * FROM friend_requests WHERE senderId = :userId AND status = 'PENDING'")
    suspend fun getOutgoingRequests(userId: Int): List<FriendRequestEntity>

    @Query("SELECT * FROM users WHERE id IN (:userIds)")
    suspend fun getUsersByIds(userIds: List<Int>): List<UserEntity>

    @Query("SELECT * FROM friend_requests WHERE (senderId = :u1 AND receiverId = :u2) OR (senderId = :u2 AND receiverId = :u1) LIMIT 1")
    suspend fun getRelationBetween(u1: Int, u2: Int): FriendRequestEntity?

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :userId") suspend fun deleteUserById(userId: Int)

    @Query("SELECT * FROM wishes WHERE id = :wishId LIMIT 1")
    suspend fun getWishById(wishId: Int): WishEntity?
}

