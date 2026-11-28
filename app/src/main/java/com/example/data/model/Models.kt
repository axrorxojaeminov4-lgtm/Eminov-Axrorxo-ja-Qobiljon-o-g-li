package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class ThemeMode { LIGHT, DARK, SYSTEM }

enum class AppLanguage(val code: String, val displayName: String) {
    EN("en", "English"),
    UZ("uz", "O'zbekcha")
}

enum class CardStatus(val key: String) {
    NEW("new"),
    LEARNING("learning"),
    REVIEW("review"),
    MASTERED("mastered");

    companion object {
        fun fromKey(key: String): CardStatus =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NEW
    }
}

enum class SrsRating { AGAIN, HARD, GOOD, EASY }

enum class StudyModeType { STUDY, LEARN, TEST, MATCH, WRITING }

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val parentFolderId: String? = null,
    val colorHex: String = "#4F46E5",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vocab_sets")
data class VocabSetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val category: String = "General English",
    val coverColorHex: String = "#4F46E5",
    val tags: List<String> = emptyList(),
    val folderId: String? = null,
    val isFavorite: Boolean = false,
    val difficulty: String = "Intermediate",
    val isLibrarySample: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastStudiedAt: Long? = null
)

@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = VocabSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("setId"), Index("nextReviewAt"), Index("status")]
)
data class FlashcardEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val setId: String,
    val word: String,
    val translation: String,
    val definition: String = "",
    val example: String = "",
    val exampleTranslation: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val notes: String = "",
    val imageUri: String? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long? = null,
    val nextReviewAt: Long = 0L,
    val reviewCount: Int = 0,
    val learningStep: Int = 0,
    val easeFactor: Double = 2.5,
    val interval: Double = 0.0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val difficulty: Double = 0.3,
    val status: CardStatus = CardStatus.NEW
)

@Entity(tableName = "study_logs", indices = [Index("dateKey"), Index("setId")])
data class StudyLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateKey: String,
    val timestamp: Long = System.currentTimeMillis(),
    val cardId: String,
    val setId: String,
    val mode: StudyModeType,
    val isCorrect: Boolean,
    val responseTimeMs: Long = 0L,
    val isNewWord: Boolean = false
)

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey val id: String, // e.g. "${setId}_${difficulty}"
    val setId: String,
    val difficulty: String,
    val bestTimeMs: Long,
    val bestScore: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyGoal: Int = 50,
    val newCardsPerDay: Int = 50,
    val maxReviewsPerDay: Int = 0, // 0 = unlimited
    val learningStepsMinutes: String = "1,10",
    val initialIntervalDays: Int = 1,
    val easyIntervalDays: Int = 4,
    val language: AppLanguage = AppLanguage.EN,
    val soundEnabled: Boolean = true,
    val animationsEnabled: Boolean = true,
    val ttsSpeed: Float = 1.0f,
    val ttsVoiceName: String = "",
    val spellingTolerance: Int = 1,
    val autoSpeakInStudy: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val preferredCategories: List<String> = emptyList(),
    val customCategories: List<String> = emptyList()
)

data class ParsedCardDraft(
    val word: String,
    val translation: String,
    val definition: String = "",
    val example: String = "",
    val exampleTranslation: String = "",
    val partOfSpeech: String = "",
    val pronunciation: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val notes: String = ""
)

val DefaultLibraryCategories = listOf(
    "General English",
    "IELTS Academic",
    "IELTS Reading",
    "IELTS Listening",
    "IELTS Speaking",
    "IELTS Writing",
    "Academic Vocabulary",
    "4000 Essential English Words",
    "Medical English",
    "Anatomy",
    "Physiology",
    "Pathology",
    "Pharmacology",
    "Clinical Medicine",
    "Phrasal Verbs",
    "Idioms",
    "Business English"
)
