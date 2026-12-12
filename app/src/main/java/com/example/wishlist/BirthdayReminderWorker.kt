package com.example.wishlist

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.wishlist.data.AppDatabase
import java.util.Calendar
import java.util.concurrent.TimeUnit

class BirthdayReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("CURRENT_USER_ID", -1)
        if (currentUserId == -1) return Result.success()

        createChannel()

        val dao = AppDatabase.getDatabase(applicationContext).wishlistDao()
        val relations = dao.getAcceptedRelations(currentUserId)
        val targetOffsets = setOf(30, 7, 3, 1)
        val year = Calendar.getInstance().get(Calendar.YEAR)

        for (rel in relations) {
            val friendId = if (rel.senderId == currentUserId) rel.receiverId else rel.senderId
            val friend = dao.getUserById(friendId) ?: continue
            val daysLeft = calculateDaysLeft(friend.birthDate) ?: continue
            if (daysLeft !in targetOffsets) continue

            val sentKey = "sent_${currentUserId}_${friend.id}_${daysLeft}_$year"
            if (prefs.getBoolean(sentKey, false)) continue

            val whenText = when (daysLeft) {
                30 -> "через месяц"
                7 -> "через неделю"
                3 -> "через 3 дня"
                else -> "завтра"
            }

            showNotification(
                notificationId = friend.id * 100 + daysLeft,
                text = "У ${friend.name} ${friend.surname} день рождения $whenText"
            )
            prefs.edit { putBoolean(sentKey, true) }
        }

        return Result.success()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Дни рождения друзей",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun showNotification(notificationId: Int, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Скоро день рождения")
            .setContentText(text)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
    }

    private fun calculateDaysLeft(birthDateStr: String): Int? {
        val parts = birthDateStr.split(".")
        if (parts.size < 2) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = (parts[1].toIntOrNull() ?: return null) - 1

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = Calendar.getInstance().apply {
            set(Calendar.YEAR, today.get(Calendar.YEAR))
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.before(today)) next.add(Calendar.YEAR, 1)

        return TimeUnit.MILLISECONDS.toDays(next.timeInMillis - today.timeInMillis).toInt()
    }

    companion object {
        private const val CHANNEL_ID = "birthdays_channel"
    }
}
