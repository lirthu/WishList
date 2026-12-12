package com.example.wishlist

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.AppDatabase
import com.example.wishlist.data.UserEntity
import com.example.wishlist.databinding.FragmentHomeBinding
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit
import android.Manifest
import androidx.activity.result.contract.ActivityResultContracts


class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: BirthdayAdapter
    private var friendsList: List<UserEntity> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        adapter = BirthdayAdapter { friend ->
            val bundle = Bundle().apply {
                putInt("targetUserId", friend.id)
            }
            findNavController().navigate(R.id.wishlistFragment, bundle)
        }

        binding.rvBirthdays.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBirthdays.adapter = adapter

        // Переход на экран всех друзей
        binding.btnAllFriends.setOnClickListener {
            findNavController().navigate(R.id.friendsFragment)
        }

        // Реакция на выбор даты в календаре
        binding.calendarView.setOnDateChangeListener { _, _, month, dayOfMonth ->
            checkBirthdayOnDate(dayOfMonth, month + 1)
        }

        loadUpcomingBirthdays()
        requestNotificationPermissionIfNeeded()

    }
    private fun loadUpcomingBirthdays() {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentUserId = prefs.getInt("CURRENT_USER_ID", -1)
        if (currentUserId == -1) return

        val dao = AppDatabase.getDatabase(requireContext()).wishlistDao()

        viewLifecycleOwner.lifecycleScope.launch {
            val relations = dao.getAcceptedRelations(currentUserId)
            val friends = relations.mapNotNull { rel ->
                val friendId = if (rel.senderId == currentUserId) rel.receiverId else rel.senderId
                dao.getUserById(friendId)
            }
            friendsList = friends

            // Считаем дни до дня рождения для каждого друга, сортируем и берём топ-5
            val upcoming = friends.mapNotNull { user ->
                calculateDaysLeft(user.birthDate)?.let { days ->
                    UpcomingBirthday(user, days)
                }
            }.sortedBy { it.daysLeft }.take(5)

            adapter.submitList(upcoming)
        }
    }

    private fun checkBirthdayOnDate(day: Int, month: Int) {
        val birthdayPeople = friendsList.filter { user ->
            val parts = user.birthDate.split(".")
            parts.size >= 2 && parts[0].toIntOrNull() == day && parts[1].toIntOrNull() == month
        }

        if (birthdayPeople.isNotEmpty()) {
            val names = birthdayPeople.joinToString(", ") { "${it.name} ${it.surname}" }
            Toast.makeText(requireContext(), "День рождения: $names!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun calculateDaysLeft(birthDateStr: String): Int? {
        val parts = birthDateStr.split(".")
        if (parts.size < 2) return null

        val day = parts[0].toIntOrNull() ?: return null
        val month = (parts[1].toIntOrNull() ?: return null) - 1 // В Calendar месяцы с 0

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val nextBirthday = Calendar.getInstance().apply {
            set(Calendar.YEAR, today.get(Calendar.YEAR))
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Если в этом году день рождения уже прошёл, переносим на следующий год
        if (nextBirthday.before(today)) {
            nextBirthday.add(Calendar.YEAR, 1)
        }

        val diffMillis = nextBirthday.timeInMillis - today.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(diffMillis).toInt()
    }
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val granted = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
