package com.example.wishlist

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.wishlist.data.FirestoreRepository
import com.example.wishlist.data.RemoteUser
import com.example.wishlist.databinding.FragmentHomeBinding
import java.util.Calendar
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: BirthdayAdapter
    private var friendsList: List<RemoteUser> = emptyList()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentHomeBinding.bind(view)

        adapter = BirthdayAdapter { friend ->
            val bundle = Bundle().apply {
                putString("targetUserLogin", friend.login)
            }
            findNavController().navigate(R.id.wishlistFragment, bundle)
        }
        binding.rvBirthdays.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBirthdays.adapter = adapter

        binding.btnAllFriends.setOnClickListener {
            findNavController().navigate(R.id.friendsFragment)
        }

        binding.calendarView.setOnDateChangeListener { _, _, month, dayOfMonth ->
            checkBirthdayOnDate(dayOfMonth, month + 1)
        }
        binding.btnAbout.setOnClickListener {
            val intent = Intent(requireContext(), AboutActivity::class.java)
            startActivity(intent)
        }

        loadUpcomingBirthdays()
        requestNotificationPermissionIfNeeded()
    }

    private fun loadUpcomingBirthdays() {
        val prefs = requireContext().getSharedPreferences("wishlist_prefs", Context.MODE_PRIVATE)
        val currentLogin = prefs.getString("CURRENT_USER_LOGIN", null).orEmpty()
        if (currentLogin.isEmpty()) return

        FirestoreRepository.getAllRelationsForUser(
            userLogin = currentLogin,
            onResult = { relations ->
                if (_binding == null) return@getAllRelationsForUser

                val friendLogins = relations
                    .filter { it.status == "ACCEPTED" }
                    .map { rel ->
                        if (rel.senderLogin == currentLogin) rel.receiverLogin else rel.senderLogin
                    }

                FirestoreRepository.getUsersByLogins(
                    logins = friendLogins,
                    onResult = { friends ->
                        if (_binding == null) return@getUsersByLogins
                        friendsList = friends

                        val upcoming = friends.mapNotNull { user ->
                            calculateDaysLeft(user.birthDate)?.let { days ->
                                UpcomingBirthday(user, days)
                            }
                        }.sortedBy { it.daysLeft }.take(5)

                        adapter.submitList(upcoming)
                    },
                    onError = { msg ->
                        if (_binding == null) return@getUsersByLogins
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onError = { msg ->
                if (_binding == null) return@getAllRelationsForUser
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        )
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
        val month = (parts[1].toIntOrNull() ?: return null) - 1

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

        if (nextBirthday.before(today)) {
            nextBirthday.add(Calendar.YEAR, 1)
        }

        val diffMillis = nextBirthday.timeInMillis - today.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(diffMillis).toInt()
    }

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
