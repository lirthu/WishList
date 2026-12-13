package com.example.wishlist.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PropertyName

data class RemoteUser(
    val login: String = "",
    val name: String = "",
    val surname: String = "",
    val birthDate: String = "",
    val password: String = "",
    val photoUri: String? = null
)

data class RemoteFriendRequest(
    val id: String = "",
    val senderLogin: String = "",
    val receiverLogin: String = "",
    val status: String = "PENDING"
)

data class RemoteWish(
    val id: String = "",
    val ownerLogin: String = "",
    val title: String = "",
    val description: String = "",
    val price: Double = 0.0,
    @get:PropertyName("isBought")
    @set:PropertyName("isBought" +
            "")
    var isBought: Boolean = false,
    val boughtByLogin: String? = null
)

object FirestoreRepository {
    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    fun registerUser(
        user: RemoteUser,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val docRef = db.collection("users").document(user.login)
        docRef.get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    onError("Такой логин уже занят")
                } else {
                    docRef.set(user)
                        .addOnSuccessListener { onSuccess() }
                        .addOnFailureListener { e ->
                            onError(e.localizedMessage ?: "Ошибка записи")
                        }
                }
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Нет связи с сервером")
            }
    }

    fun loginUser(
        login: String,
        password: String,
        onSuccess: (RemoteUser) -> Unit,
        onError: (String) -> Unit
    ) {
        getUserByLogin(
            login = login,
            onResult = { user ->
                if (user != null && user.password == password) {
                    onSuccess(user)
                } else {
                    onError("Неверный логин или пароль")
                }
            },
            onError = onError
        )
    }

    fun getUserByLogin(
        login: String,
        onResult: (RemoteUser?) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        db.collection("users").document(login).get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.toObject(RemoteUser::class.java))
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Нет связи с сервером")
            }
    }

    fun updateUser(
        user: RemoteUser,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("users").document(user.login).set(user)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Не удалось обновить профиль")
            }
    }

    fun deleteUser(
        login: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("users").document(login).delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Не удалось удалить аккаунт")
            }
    }

    fun getUsersByLogins(
        logins: List<String>,
        onResult: (List<RemoteUser>) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val unique = logins.filter { it.isNotBlank() }.distinct()
        if (unique.isEmpty()) {
            onResult(emptyList())
            return
        }
        val chunks = unique.chunked(30)
        val collected = mutableListOf<RemoteUser>()
        var remaining = chunks.size

        for (chunk in chunks) {
            db.collection("users").whereIn("login", chunk).get()
                .addOnSuccessListener { snap ->
                    collected.addAll(snap.toObjects(RemoteUser::class.java))
                    remaining--
                    if (remaining == 0) onResult(collected)
                }
                .addOnFailureListener { e ->
                    onError(e.localizedMessage ?: "Ошибка загрузки пользователей")
                }
        }
    }

    private fun relationDocId(first: String, second: String): String {
        val sorted = listOf(first, second).sorted()
        return "${sorted[0]}__${sorted[1]}"
    }

    fun sendFriendRequest(
        senderLogin: String,
        receiverLogin: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (senderLogin == receiverLogin) {
            onError("Нельзя добавить самого себя")
            return
        }
        getUserByLogin(
            login = receiverLogin,
            onResult = { target ->
                if (target == null) {
                    onError("Такого пользователя нет")
                    return@getUserByLogin
                }
                val docId = relationDocId(senderLogin, receiverLogin)
                val relRef = db.collection("friend_requests").document(docId)
                relRef.get()
                    .addOnSuccessListener { snapshot ->
                        if (snapshot.exists()) {
                            val status = snapshot.getString("status")
                            val msg = if (status == "ACCEPTED") {
                                "Пользователь уже у вас в друзьях"
                            } else {
                                "Заявка уже отправлена или ожидает ответа"
                            }
                            onError(msg)
                        } else {
                            val req = RemoteFriendRequest(
                                id = docId,
                                senderLogin = senderLogin,
                                receiverLogin = receiverLogin,
                                status = "PENDING"
                            )
                            relRef.set(req)
                                .addOnSuccessListener { onSuccess() }
                                .addOnFailureListener { e ->
                                    onError(e.localizedMessage ?: "Ошибка отправки заявки")
                                }
                        }
                    }
                    .addOnFailureListener { e ->
                        onError(e.localizedMessage ?: "Нет связи с сервером")
                    }
            },
            onError = onError
        )
    }

    fun acceptFriendRequest(
        requestId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        db.collection("friend_requests").document(requestId)
            .update("status", "ACCEPTED")
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка принятия заявки")
            }
    }

    fun deleteFriendRequest(
        requestId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        db.collection("friend_requests").document(requestId).delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка удаления")
            }
    }

    fun getAllRelationsForUser(
        userLogin: String,
        onResult: (List<RemoteFriendRequest>) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val result = mutableMapOf<String, RemoteFriendRequest>()
        var done = 0

        fun finishOne() {
            done++
            if (done == 2) onResult(result.values.toList())
        }

        db.collection("friend_requests").whereEqualTo("senderLogin", userLogin).get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { doc ->
                    doc.toObject(RemoteFriendRequest::class.java)?.let {
                        result[doc.id] = it.copy(id = doc.id)
                    }
                }
                finishOne()
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка загрузки связей")
            }

        db.collection("friend_requests").whereEqualTo("receiverLogin", userLogin).get()
            .addOnSuccessListener { snap ->
                snap.documents.forEach { doc ->
                    doc.toObject(RemoteFriendRequest::class.java)?.let {
                        result[doc.id] = it.copy(id = doc.id)
                    }
                }
                finishOne()
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка загрузки связей")
            }
    }

    fun getWishesForUser(
        ownerLogin: String,
        onResult: (List<RemoteWish>) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        db.collection("wishes").whereEqualTo("ownerLogin", ownerLogin).get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.mapNotNull { doc ->
                    doc.toObject(RemoteWish::class.java)?.copy(id = doc.id)
                }
                onResult(list)
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка загрузки вишлиста")
            }
    }

    fun addWish(
        wish: RemoteWish,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val ref = db.collection("wishes").document()
        ref.set(wish.copy(id = ref.id))
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка добавления желания")
            }
    }

    fun toggleWish(
        wishId: String,
        currentLogin: String,
        isChecked: Boolean,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        val ref = db.collection("wishes").document(wishId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val ownerLogin = snap.getString("ownerLogin")
            if (ownerLogin == currentLogin) {
                throw IllegalStateException("Автор не может отмечать своё желание")
            }
            val bookedBy = snap.getString("boughtByLogin")
            val allowed = if (isChecked) {
                bookedBy == null || bookedBy == currentLogin
            } else {
                bookedBy == currentLogin
            }
            if (!allowed) {
                throw IllegalStateException("Этот подарок уже отметил другой пользователь")
            }
            tx.update(
                ref,
                mapOf(
                    "isBought" to isChecked,
                    "boughtByLogin" to if (isChecked) currentLogin else null
                )
            )
        }.addOnSuccessListener {
            onComplete()
        }.addOnFailureListener { e ->
            onError(e.localizedMessage ?: "Не удалось обновить статус")
        }
    }
    fun deleteWish(
        wishId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        db.collection("wishes").document(wishId).delete()
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "Ошибка удаления желания")
            }
    }
}