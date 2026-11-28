package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "leximaster_prefs")

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val NEW_CARDS_PER_DAY = intPreferencesKey("new_cards_per_day")
        val MAX_REVIEWS_PER_DAY = intPreferencesKey("max_reviews_per_day")
        val LEARNING_STEPS = stringPreferencesKey("learning_steps_minutes")
        val INITIAL_INTERVAL_DAYS = intPreferencesKey("initial_interval_days")
        val EASY_INTERVAL_DAYS = intPreferencesKey("easy_interval_days")
        val LANGUAGE = stringPreferencesKey("language")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val TTS_VOICE = stringPreferencesKey("tts_voice_name")
        val SPELLING_TOLERANCE = intPreferencesKey("spelling_tolerance")
        val AUTO_SPEAK_STUDY = booleanPreferencesKey("auto_speak_study")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PREFERRED_CATEGORIES = stringPreferencesKey("preferred_categories")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories")
        val LIBRARY_SEEDED = booleanPreferencesKey("library_seeded")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                ThemeMode.entries.firstOrNull { m -> m.name == it }
            } ?: ThemeMode.SYSTEM,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 50,
            newCardsPerDay = prefs[Keys.NEW_CARDS_PER_DAY] ?: 50,
            maxReviewsPerDay = prefs[Keys.MAX_REVIEWS_PER_DAY] ?: 0,
            learningStepsMinutes = prefs[Keys.LEARNING_STEPS] ?: "1,10",
            initialIntervalDays = prefs[Keys.INITIAL_INTERVAL_DAYS] ?: 1,
            easyIntervalDays = prefs[Keys.EASY_INTERVAL_DAYS] ?: 4,
            language = prefs[Keys.LANGUAGE]?.let {
                AppLanguage.entries.firstOrNull { l -> l.code == it }
            } ?: AppLanguage.EN,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
            ttsVoiceName = prefs[Keys.TTS_VOICE] ?: "",
            spellingTolerance = prefs[Keys.SPELLING_TOLERANCE] ?: 1,
            autoSpeakInStudy = prefs[Keys.AUTO_SPEAK_STUDY] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            preferredCategories = decodeCsvList(prefs[Keys.PREFERRED_CATEGORIES]),
            customCategories = decodeCsvList(prefs[Keys.CUSTOM_CATEGORIES])
        )
    }

    suspend fun isLibrarySeeded(): Boolean {
        return context.dataStore.data.first()[Keys.LIBRARY_SEEDED] ?: false
    }

    suspend fun markLibrarySeeded(seeded: Boolean = true) {
        context.dataStore.edit { it[Keys.LIBRARY_SEEDED] = seeded }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val current = UserSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let {
                    ThemeMode.entries.firstOrNull { m -> m.name == it }
                } ?: ThemeMode.SYSTEM,
                dailyGoal = prefs[Keys.DAILY_GOAL] ?: 50,
                newCardsPerDay = prefs[Keys.NEW_CARDS_PER_DAY] ?: 50,
                maxReviewsPerDay = prefs[Keys.MAX_REVIEWS_PER_DAY] ?: 0,
                learningStepsMinutes = prefs[Keys.LEARNING_STEPS] ?: "1,10",
                initialIntervalDays = prefs[Keys.INITIAL_INTERVAL_DAYS] ?: 1,
                easyIntervalDays = prefs[Keys.EASY_INTERVAL_DAYS] ?: 4,
                language = prefs[Keys.LANGUAGE]?.let {
                    AppLanguage.entries.firstOrNull { l -> l.code == it }
                } ?: AppLanguage.EN,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
                ttsSpeed = prefs[Keys.TTS_SPEED] ?: 1.0f,
                ttsVoiceName = prefs[Keys.TTS_VOICE] ?: "",
                spellingTolerance = prefs[Keys.SPELLING_TOLERANCE] ?: 1,
                autoSpeakInStudy = prefs[Keys.AUTO_SPEAK_STUDY] ?: false,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                preferredCategories = decodeCsvList(prefs[Keys.PREFERRED_CATEGORIES]),
                customCategories = decodeCsvList(prefs[Keys.CUSTOM_CATEGORIES])
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.DAILY_GOAL] = updated.dailyGoal
            prefs[Keys.NEW_CARDS_PER_DAY] = updated.newCardsPerDay
            prefs[Keys.MAX_REVIEWS_PER_DAY] = updated.maxReviewsPerDay
            prefs[Keys.LEARNING_STEPS] = updated.learningStepsMinutes
            prefs[Keys.INITIAL_INTERVAL_DAYS] = updated.initialIntervalDays
            prefs[Keys.EASY_INTERVAL_DAYS] = updated.easyIntervalDays
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.ANIMATIONS_ENABLED] = updated.animationsEnabled
            prefs[Keys.TTS_SPEED] = updated.ttsSpeed
            prefs[Keys.TTS_VOICE] = updated.ttsVoiceName
            prefs[Keys.SPELLING_TOLERANCE] = updated.spellingTolerance
            prefs[Keys.AUTO_SPEAK_STUDY] = updated.autoSpeakInStudy
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.PREFERRED_CATEGORIES] = updated.preferredCategories.joinToString("|")
            prefs[Keys.CUSTOM_CATEGORIES] = updated.customCategories.joinToString("|")
        }
    }

    suspend fun resetSettings() {
        context.dataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.LIBRARY_SEEDED] = true
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    private fun decodeCsvList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("|").map { it.trim() }.filter { it.isNotBlank() }
    }
}
