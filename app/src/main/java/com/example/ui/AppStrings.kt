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

    fun label(lang: AppLanguage, key: String): String {
        val uz = lang == AppLanguage.UZ
        return when (key) {
            "search_hint" -> if (uz) "Inglizcha so'z, o'zbekcha tarjima yoki teg qidiring..." else "Search English words, Uzbek translations, tags..."
            "continue_study" -> if (uz) "O'rganishni davom ettirish" else "Continue Studying"
            "review_due" -> if (uz) "Takrorlash" else "Review Due"
            "learn_new" -> if (uz) "Yangi so'zlar" else "Learn New"
            "practice_difficult" -> if (uz) "Qiyin so'zlar" else "Difficult Words"
            "practice_modes" -> if (uz) "Mashg'ulot turlari" else "Practice Modes"
            "weekly_activity" -> if (uz) "Haftalik faollik" else "Weekly Activity"
            "recent_sets" -> if (uz) "Oxirgi o'rganilgan to'plamlar" else "Recently Studied Sets"
            "word_of_day" -> if (uz) "Kun so'zi" else "Word of the Day"
            "all_sets" -> if (uz) "Barchasi" else "All Sets"
            "full_stats" -> if (uz) "Batafsil" else "Full Stats"
            "total_learned" -> if (uz) "O'rganilgan" else "Total Learned"
            "due_review" -> if (uz) "Takrorlash kerak" else "Due for Review"
            "new_words" -> if (uz) "Yangi so'zlar" else "New Words"
            "accuracy" -> if (uz) "Aniqlik" else "Accuracy"
            "stats_title" -> if (uz) "O'quv statistikasi" else "Learning Statistics"
            "settings_title" -> if (uz) "Sozlamalar" else "Settings"
            else -> key
        }
    }
}
