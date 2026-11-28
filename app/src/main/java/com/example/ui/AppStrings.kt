package com.example.ui

import com.example.data.model.AppLanguage
import java.util.Calendar

object AppStrings {
    fun greeting(lang: AppLanguage, hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        return if (lang == AppLanguage.UZ) {
            when (hour) {
                in 5..11 -> "Xayrli tong!"
                in 12..17 -> "Xayrli kun!"
                in 18..21 -> "Xayrli kech!"
                else -> "Xayrli tun!"
            }
        } else {
            when (hour) {
                in 5..11 -> "Good morning!"
                in 12..17 -> "Good afternoon!"
                in 18..21 -> "Good evening!"
                else -> "Late night study!"
            }
        }
    }

    fun navLabel(lang: AppLanguage, route: String): String {
        val uz = lang == AppLanguage.UZ
        return when (route) {
            "dashboard" -> if (uz) "Bosh sahifa" else "Dashboard"
            "sets" -> if (uz) "To'plamlar" else "My Sets"
            "study" -> if (uz) "O'rganish" else "Study"
            "learn" -> if (uz) "Mashq" else "Learn"
            "test" -> if (uz) "Test" else "Test"
            "match" -> if (uz) "Juftlash" else "Match"
            "writing" -> if (uz) "Yozish" else "Writing"
            "library" -> if (uz) "Kutubxona" else "Library"
            "statistics" -> if (uz) "Statistika" else "Statistics"
            "folders" -> if (uz) "Papkalar" else "Folders"
            "settings" -> if (uz) "Sozlamalar" else "Settings"
            else -> route
        }
    }

    fun motivationalMessage(lang: AppLanguage, todayCount: Int, goal: Int): String {
        val ratio = if (goal <= 0) 1f else todayCount.toFloat() / goal
        return if (lang == AppLanguage.UZ) {
            when {
                todayCount == 0 -> "Bugungi maqsadingizni boshlang — har bir so'z muhim!"
                ratio < 0.5f -> "Ajoyib boshlanish! Maqsad sari davom eting."
                ratio < 1f -> "Yarmidan o'tdingiz! Ozgina qoldi."
                else -> "Kunlik maqsad bajarildi! Barakalla!"
            }
        } else {
            when {
                todayCount == 0 -> "Ready to build your vocabulary today? Every word counts."
                ratio < 0.5f -> "Great momentum! Keep going toward your daily target."
                ratio < 1f -> "Over halfway there! Finish strong today."
                else -> "Daily goal achieved! Long-term memory reinforced."
            }
        }
    }
}
