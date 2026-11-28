package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LexiDatabase
import com.example.data.local.SettingsStore
import com.example.data.model.AppLanguage
import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.MatchRecordEntity
import com.example.data.model.ParsedCardDraft
import com.example.data.model.SrsRating
import com.example.data.model.StudyLogEntity
import com.example.data.model.StudyModeType
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import com.example.data.model.VocabSetEntity
import com.example.data.repository.LexiRepository
import com.example.data.srs.SrsEngine
import com.example.util.TtsManager
import com.example.util.TtsState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DailyActivityPoint(
    val dateKey: String,
    val label: String,
    val count: Int,
    val correctCount: Int
)

data class DashboardStats(
    val totalWords: Int = 0,
    val masteredWords: Int = 0,
    val learningWords: Int = 0,
    val difficultWords: Int = 0,
    val newWordsAvailable: Int = 0,
    val dueForReviewCount: Int = 0,
    val todayStudiedCount: Int = 0,
    val todayNewCount: Int = 0,
    val todayReviewCount: Int = 0,
    val dailyStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalReviewsCompleted: Int = 0,
    val accuracyPercent: Int = 0,
    val retentionRatePercent: Int = 0,
    val avgResponseSeconds: Double = 0.0,
    val dueTomorrowCount: Int = 0,
    val dueThisWeekCount: Int = 0,
    val weeklyActivity: List<DailyActivityPoint> = emptyList(),
    val monthlyActivity: List<DailyActivityPoint> = emptyList(),
    val insights: List<String> = emptyList(),
    val wordOfTheDay: FlashcardEntity? = null,
    val modeBreakdown: Map<StudyModeType, Pair<Int, Int>> = emptyMap(),
    val weakestCards: List<FlashcardEntity> = emptyList()
)

data class LexiUiState(
    val isLoaded: Boolean = false,
    val folders: List<FolderEntity> = emptyList(),
    val sets: List<VocabSetEntity> = emptyList(),
    val cards: List<FlashcardEntity> = emptyList(),
    val studyLogs: List<StudyLogEntity> = emptyList(),
    val matchRecords: List<MatchRecordEntity> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val stats: DashboardStats = DashboardStats(),
    val ttsState: TtsState = TtsState(),
    val selectedSetIdForMode: String? = null
)

class LexiViewModel(application: Application) : AndroidViewModel(application) {
    private val db = LexiDatabase.getInstance(application)
    private val settingsStore = SettingsStore(application)
    val repository = LexiRepository(db.lexiDao(), settingsStore)
    val ttsManager = TtsManager(application)

    private val _selectedSetIdForMode = MutableStateFlow<String?>(null)
    private val _isLoaded = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<LexiUiState> = combine(
        combine(
            repository.foldersFlow,
            repository.setsFlow,
            repository.cardsFlow
        ) { folders, sets, cards -> Triple(folders, sets, cards) },
        combine(
            repository.studyLogsFlow,
            repository.matchRecordsFlow,
            repository.settingsFlow
        ) { logs, records, settings -> Triple(logs, records, settings) },
        ttsManager.state,
        _selectedSetIdForMode,
        _isLoaded
    ) { (folders, sets, cards), (logs, records, settings), tts, selectedSetId, loaded ->
        LexiUiState(
            isLoaded = loaded,
            folders = folders,
            sets = sets,
            cards = cards,
            studyLogs = logs,
            matchRecords = records,
            settings = settings,
            stats = computeStats(sets, cards, logs),
            ttsState = tts,
            selectedSetIdForMode = selectedSetId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LexiUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isLoaded.value = true
        }
    }

    fun selectSetForMode(setId: String?) {
        _selectedSetIdForMode.value = setId
    }

    fun showToast(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun speak(text: String, slow: Boolean = false) {
        val s = uiState.value.settings
        val speed = if (slow) 0.65f else s.ttsSpeed
        ttsManager.speak(
            text = text,
            speed = speed,
            voiceName = s.ttsVoiceName,
            enabled = s.soundEnabled
        )
    }

    // Onboarding & Settings
    fun completeOnboarding(
        language: AppLanguage,
        dailyGoal: Int,
        categories: List<String>,
        firstSetTitle: String?
    ) {
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    language = language,
                    dailyGoal = dailyGoal,
                    newCardsPerDay = dailyGoal,
                    preferredCategories = categories,
                    onboardingCompleted = true
                )
            }
            if (!firstSetTitle.isNullOrBlank()) {
                repository.createSet(
                    title = firstSetTitle,
                    category = categories.firstOrNull() ?: "General English",
                    description = "Personal vocabulary starter set"
                )
            }
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }

    // Sets
    fun createSet(
        title: String,
        description: String,
        category: String,
        coverColorHex: String,
        tags: List<String>,
        folderId: String?,
        difficulty: String,
        onCreated: (VocabSetEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val set = repository.createSet(title, description, category, coverColorHex, tags, folderId, difficulty)
            showToast("Created \"${set.title}\"")
            onCreated(set)
        }
    }

    fun updateSet(set: VocabSetEntity) {
        viewModelScope.launch {
            repository.updateSet(set)
            showToast("Set updated")
        }
    }

    fun deleteSet(setId: String) {
        viewModelScope.launch {
            repository.deleteSet(setId)
            showToast("Set deleted")
        }
    }

    fun duplicateSet(setId: String) {
        viewModelScope.launch {
            val copy = repository.duplicateSet(setId)
            if (copy != null) showToast("Duplicated as \"${copy.title}\"")
        }
    }

    fun toggleSetFavorite(setId: String) {
        viewModelScope.launch { repository.toggleSetFavorite(setId) }
    }

    // Cards
    fun upsertCard(card: FlashcardEntity) {
        viewModelScope.launch {
            repository.upsertCard(card)
            showToast("Saved \"${card.word}\"")
        }
    }

    fun addBulkCards(setId: String, drafts: List<ParsedCardDraft>, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = repository.addBulkCards(setId, drafts)
            showToast("Added $count flashcards")
            onDone(count)
        }
    }

    fun deleteCard(cardId: String) {
        viewModelScope.launch {
            repository.deleteCard(cardId)
            showToast("Card deleted")
        }
    }

    fun toggleCardFavorite(card: FlashcardEntity) {
        viewModelScope.launch { repository.toggleCardFavorite(card) }
    }

    // Folders
    fun createFolder(name: String, colorHex: String, parentFolderId: String? = null) {
        viewModelScope.launch {
            repository.createFolder(name, colorHex, parentFolderId)
            showToast("Folder \"$name\" created")
        }
    }

    fun renameFolder(folder: FolderEntity, newName: String, newColorHex: String) {
        viewModelScope.launch {
            repository.renameFolder(folder, newName, newColorHex)
            showToast("Folder updated")
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
            showToast("Folder deleted")
        }
    }

    fun moveSetToFolder(setId: String, folderId: String?) {
        viewModelScope.launch {
            repository.moveSetToFolder(setId, folderId)
            showToast("Set moved")
        }
    }

    // Study & Practice actions
    fun rateStudyCard(card: FlashcardEntity, rating: SrsRating, responseTimeMs: Long = 0L) {
        viewModelScope.launch {
            repository.recordCardReview(card, rating, StudyModeType.STUDY, responseTimeMs)
        }
    }

    fun recordModeAttempt(
        card: FlashcardEntity,
        isCorrect: Boolean,
        mode: StudyModeType,
        responseTimeMs: Long = 0L,
        advanceSrs: Boolean = true
    ) {
        viewModelScope.launch {
            repository.recordPracticeAttempt(card, isCorrect, mode, responseTimeMs, advanceSrs)
        }
    }

    fun saveMatchResult(setId: String, difficulty: String, timeMs: Long, score: Int) {
        viewModelScope.launch {
            val isBest = repository.saveMatchRecord(setId, difficulty, timeMs, score)
            if (isBest) showToast("New Match best record: $score pts!")
        }
    }

    // Categories
    fun addCustomCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        updateSettings { s ->
            if (clean in s.customCategories) s
            else s.copy(customCategories = s.customCategories + clean)
        }
        showToast("Category \"$clean\" added")
    }

    // Import / Export / Reset
    fun importTextAsNewSet(title: String, category: String, raw: String, onDone: (VocabSetEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.importRawIntoNewSet(title, category, raw)
            res.onSuccess {
                showToast("Imported \"${it.title}\"")
                onDone(it)
            }.onFailure {
                showToast(it.message ?: "Import failed")
                onDone(null)
            }
        }
    }

    fun importDraftsAsNewSet(
        title: String,
        category: String,
        drafts: List<ParsedCardDraft>,
        onDone: (VocabSetEntity?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.importDraftsIntoNewSet(title, category, drafts)
            res.onSuccess {
                showToast("Imported \"${it.title}\" (${drafts.size} cards)")
                onDone(it)
            }.onFailure {
                showToast(it.message ?: "Import failed")
                onDone(null)
            }
        }
    }

    fun restoreBackup(rawJson: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            val res = repository.restoreFromBackupJson(rawJson, replaceExisting)
            res.onSuccess { count ->
                showToast("Restored $count flashcards from backup")
            }.onFailure {
                showToast(it.message ?: "Restore failed")
            }
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetLearningProgress()
            showToast("Learning progress reset")
        }
    }

    fun resetApplication() {
        viewModelScope.launch {
            repository.resetApplication()
            showToast("Application reset to defaults")
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
    }

    private fun computeStats(
        sets: List<VocabSetEntity>,
        cards: List<FlashcardEntity>,
        logs: List<StudyLogEntity>
    ): DashboardStats {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val todayKey = LexiRepository.todayDateKey(now)
        val todayLogs = logs.filter { it.dateKey == todayKey }

        val todayStudiedUnique = todayLogs.map { it.cardId }.distinct().size
        val todayNew = todayLogs.count { it.isNewWord }
        val todayReview = todayLogs.count { !it.isNewWord }

        val mastered = cards.count { it.status == CardStatus.MASTERED }
        val learning = cards.count { it.status == CardStatus.LEARNING || it.status == CardStatus.REVIEW }
        val difficult = cards.count { it.lapses > 0 || (it.reviewCount > 0 && it.easeFactor < 2.1) }
        val newAvail = cards.count { it.status == CardStatus.NEW }
        val dueNow = cards.count { it.status != CardStatus.NEW && it.nextReviewAt <= now }
        val dueTomorrow = cards.count {
            it.status != CardStatus.NEW && it.nextReviewAt > now && it.nextReviewAt <= now + dayMs
        }
        val dueThisWeek = cards.count {
            it.status != CardStatus.NEW && it.nextReviewAt > now && it.nextReviewAt <= now + 7 * dayMs
        }

        val totalReviews = logs.size
        val correctReviews = logs.count { it.isCorrect }
        val accuracy = if (totalReviews == 0) 0 else ((correctReviews * 100.0) / totalReviews).roundToInt()

        val matureReviews = logs.filter { !it.isNewWord }
        val retention = if (matureReviews.isEmpty()) accuracy
        else ((matureReviews.count { it.isCorrect } * 100.0) / matureReviews.size).roundToInt()

        val timedLogs = logs.filter { it.responseTimeMs in 200L..60_000L }
        val avgRespSec = if (timedLogs.isEmpty()) 0.0
        else (timedLogs.map { it.responseTimeMs }.average() / 1000.0)

        // Streaks
        val activeDays = logs.map { it.dateKey }.toSet()
        val (currentStreak, longestStreak) = computeStreaks(activeDays, todayKey)

        // Activity charts
        val last7Keys = LexiRepository.dateKeysLastNDays(7)
        val last30Keys = LexiRepository.dateKeysLastNDays(30)
        val logsByDay = logs.groupBy { it.dateKey }
        val dayLabelFormat = SimpleDateFormat("EEE", Locale.US)
        val parseFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val weekly = last7Keys.map { key ->
            val dayLogs = logsByDay[key].orEmpty()
            val label = try {
                dayLabelFormat.format(parseFormat.parse(key) ?: Date())
            } catch (_: Exception) {
                key.takeLast(2)
            }
            DailyActivityPoint(
                dateKey = key,
                label = label,
                count = dayLogs.size,
                correctCount = dayLogs.count { it.isCorrect }
            )
        }

        val monthly = last30Keys.map { key ->
            val dayLogs = logsByDay[key].orEmpty()
            DailyActivityPoint(
                dateKey = key,
                label = key.takeLast(2),
                count = dayLogs.size,
                correctCount = dayLogs.count { it.isCorrect }
            )
        }

        // Insights
        val insights = buildList {
            if (dueNow > 0) {
                add("You have $dueNow ${if (dueNow == 1) "word" else "words"} due for review right now.")
            } else if (newAvail > 0) {
                add("All due reviews caught up! $newAvail new words are ready to learn.")
            }
            if (totalReviews > 0) {
                add("Your overall recall accuracy is $accuracy% across $totalReviews reviews.")
            }
            val setMap = sets.associateBy { it.id }
            val hardestCat = cards
                .filter { it.lapses > 0 || it.reviewCount > 0 }
                .groupBy { setMap[it.setId]?.category ?: "General English" }
                .mapValues { (_, list) -> list.sumOf { it.lapses } }
                .maxByOrNull { it.value }
            if (hardestCat != null && hardestCat.value > 0) {
                add("Your most challenging category is ${hardestCat.key} (${hardestCat.value} lapses).")
            }
            if (currentStreak >= 2) {
                add("Impressive $currentStreak-day study streak! Consistency drives long-term retention.")
            }
            if (isEmpty()) {
                add("Start your first study session to unlock personalized retention insights.")
            }
        }

        // Word of the Day (deterministic per day)
        val wotd = if (cards.isNotEmpty()) {
            val idx = kotlin.math.abs(todayKey.hashCode()) % cards.size
            cards[idx]
        } else null

        // Mode breakdown: Pair(total, correct)
        val modeBreakdown = StudyModeType.entries.associateWith { mode ->
            val modeLogs = logs.filter { it.mode == mode }
            modeLogs.size to modeLogs.count { it.isCorrect }
        }

        // Weakest words (highest lapses or lowest ease among reviewed cards)
        val weakestCards = cards
            .filter { it.lapses > 0 || (it.reviewCount > 0 && it.easeFactor < 2.25) }
            .sortedWith(compareByDescending<FlashcardEntity> { it.lapses }.thenBy { it.easeFactor })
            .take(8)

        return DashboardStats(
            totalWords = cards.size,
            masteredWords = mastered,
            learningWords = learning,
            difficultWords = difficult,
            newWordsAvailable = newAvail,
            dueForReviewCount = dueNow,
            todayStudiedCount = todayStudiedUnique,
            todayNewCount = todayNew,
            todayReviewCount = todayReview,
            dailyStreak = currentStreak,
            longestStreak = longestStreak,
            totalReviewsCompleted = totalReviews,
            accuracyPercent = accuracy,
            retentionRatePercent = retention,
            avgResponseSeconds = avgRespSec,
            dueTomorrowCount = dueTomorrow,
            dueThisWeekCount = dueThisWeek,
            weeklyActivity = weekly,
            monthlyActivity = monthly,
            insights = insights,
            wordOfTheDay = wotd,
            modeBreakdown = modeBreakdown,
            weakestCards = weakestCards
        )
    }

    private fun computeStreaks(activeDays: Set<String>, todayKey: String): Pair<Int, Int> {
        if (activeDays.isEmpty()) return 0 to 0
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sortedDates = activeDays.mapNotNull {
            try { sdf.parse(it)?.time } catch (_: Exception) { null }
        }.sorted()
        if (sortedDates.isEmpty()) return 0 to 0

        val dayMs = 86_400_000L
        var longest = 1
        var run = 1
        for (i in 1 until sortedDates.size) {
            val diffDays = ((sortedDates[i] - sortedDates[i - 1]) / dayMs).toInt()
            if (diffDays == 1) {
                run++
                if (run > longest) longest = run
            } else if (diffDays > 1) {
                run = 1
            }
        }

        val cal = java.util.Calendar.getInstance()
        val yesterdayKey = run {
            val c = java.util.Calendar.getInstance()
            c.add(java.util.Calendar.DAY_OF_YEAR, -1)
            sdf.format(c.time)
        }
        var current = 0
        if (todayKey in activeDays || yesterdayKey in activeDays) {
            if (todayKey !in activeDays) {
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            }
            while (sdf.format(cal.time) in activeDays) {
                current++
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            }
        }
        return current to longest
    }
}
