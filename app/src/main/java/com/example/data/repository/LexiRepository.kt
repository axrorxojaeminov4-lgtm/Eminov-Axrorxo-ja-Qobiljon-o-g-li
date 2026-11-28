package com.example.data.repository

import com.example.data.local.LexiDao
import com.example.data.local.SettingsStore
import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.MatchRecordEntity
import com.example.data.model.ParsedCardDraft
import com.example.data.model.SrsRating
import com.example.data.model.StudyLogEntity
import com.example.data.model.StudyModeType
import com.example.data.model.UserSettings
import com.example.data.model.VocabSetEntity
import com.example.data.srs.SrsEngine
import com.example.util.ImportExportParser
import com.example.util.PreloadedLibrary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class LexiRepository(
    private val dao: LexiDao,
    private val settingsStore: SettingsStore
) {
    val foldersFlow: Flow<List<FolderEntity>> = dao.observeAllFolders()
    val setsFlow: Flow<List<VocabSetEntity>> = dao.observeAllSets()
    val cardsFlow: Flow<List<FlashcardEntity>> = dao.observeAllCards()
    val studyLogsFlow: Flow<List<StudyLogEntity>> = dao.observeAllStudyLogs()
    val matchRecordsFlow: Flow<List<MatchRecordEntity>> = dao.observeAllMatchRecords()
    val settingsFlow: Flow<UserSettings> = settingsStore.settingsFlow

    fun observeSet(setId: String): Flow<VocabSetEntity?> = dao.observeSetById(setId)
    fun observeCardsForSet(setId: String): Flow<List<FlashcardEntity>> = dao.observeCardsBySet(setId)

    suspend fun ensureSeeded() {
        if (!settingsStore.isLibrarySeeded()) {
            val existingSets = dao.getAllSetsOnce()
            if (existingSets.isEmpty()) {
                val seed = PreloadedLibrary.buildSeedData()
                dao.insertFolders(seed.folders)
                dao.insertSets(seed.sets)
                dao.insertCards(seed.cards)
            }
            settingsStore.markLibrarySeeded(true)
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        settingsStore.updateSettings(transform)
    }

    // Folders
    suspend fun createFolder(name: String, colorHex: String, parentFolderId: String? = null): FolderEntity {
        val folder = FolderEntity(name = name.trim(), colorHex = colorHex, parentFolderId = parentFolderId)
        dao.insertFolder(folder)
        return folder
    }

    suspend fun renameFolder(folder: FolderEntity, newName: String, newColorHex: String) {
        dao.updateFolder(folder.copy(name = newName.trim(), colorHex = newColorHex))
    }

    suspend fun deleteFolder(folderId: String) {
        dao.detachSetsFromFolder(folderId)
        dao.detachChildFolders(folderId)
        dao.deleteFolderById(folderId)
    }

    suspend fun moveSetToFolder(setId: String, folderId: String?) {
        val set = dao.getSetById(setId) ?: return
        dao.updateSet(set.copy(folderId = folderId))
    }

    // Sets
    suspend fun createSet(
        title: String,
        description: String = "",
        category: String = "General English",
        coverColorHex: String = "#4F46E5",
        tags: List<String> = emptyList(),
        folderId: String? = null,
        difficulty: String = "Intermediate"
    ): VocabSetEntity {
        val set = VocabSetEntity(
            title = title.trim(),
            description = description.trim(),
            category = category.trim().ifBlank { "General English" },
            coverColorHex = coverColorHex,
            tags = tags,
            folderId = folderId,
            difficulty = difficulty
        )
        dao.insertSet(set)
        return set
    }

    suspend fun updateSet(set: VocabSetEntity) {
        dao.updateSet(set)
    }

    suspend fun deleteSet(setId: String) {
        dao.deleteSetById(setId)
    }

    suspend fun duplicateSet(setId: String): VocabSetEntity? {
        val orig = dao.getSetById(setId) ?: return null
        val origCards = dao.getCardsBySetOnce(setId)
        val newSet = orig.copy(
            id = UUID.randomUUID().toString(),
            title = "${orig.title} (Copy)",
            isLibrarySample = false,
            createdAt = System.currentTimeMillis(),
            lastStudiedAt = null
        )
        dao.insertSet(newSet)
        val copiedCards = origCards.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                setId = newSet.id,
                createdAt = System.currentTimeMillis(),
                lastReviewedAt = null,
                nextReviewAt = 0L,
                reviewCount = 0,
                learningStep = 0,
                easeFactor = 2.5,
                interval = 0.0,
                repetitions = 0,
                lapses = 0,
                status = CardStatus.NEW
            )
        }
        dao.insertCards(copiedCards)
        return newSet
    }

    suspend fun toggleSetFavorite(setId: String) {
        val set = dao.getSetById(setId) ?: return
        dao.updateSet(set.copy(isFavorite = !set.isFavorite))
    }

    // Cards
    suspend fun upsertCard(card: FlashcardEntity) {
        dao.insertCard(card)
    }

    suspend fun addBulkCards(setId: String, drafts: List<ParsedCardDraft>): Int {
        val now = System.currentTimeMillis()
        val entities = drafts.mapIndexedNotNull { idx, d ->
            if (d.word.isBlank() || d.translation.isBlank()) return@mapIndexedNotNull null
            FlashcardEntity(
                setId = setId,
                word = d.word.trim(),
                translation = d.translation.trim(),
                definition = d.definition.trim(),
                example = d.example.trim(),
                exampleTranslation = d.exampleTranslation.trim(),
                partOfSpeech = d.partOfSpeech.trim(),
                pronunciation = d.pronunciation.trim(),
                createdAt = now + idx
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertCards(entities)
        }
        return entities.size
    }

    suspend fun deleteCard(cardId: String) {
        dao.deleteCardById(cardId)
    }

    suspend fun toggleCardFavorite(card: FlashcardEntity) {
        dao.updateCard(card.copy(isFavorite = !card.isFavorite))
    }

    // SRS & Study Logging
    suspend fun recordCardReview(
        card: FlashcardEntity,
        rating: SrsRating,
        mode: StudyModeType,
        responseTimeMs: Long = 0L
    ): FlashcardEntity {
        val settings = settingsFlow.first()
        val wasNew = card.status == CardStatus.NEW
        val updated = SrsEngine.applyRating(card, rating, settings)
        dao.updateCard(updated)
        dao.getSetById(card.setId)?.let { set ->
            dao.updateSet(set.copy(lastStudiedAt = System.currentTimeMillis()))
        }
        dao.insertStudyLog(
            StudyLogEntity(
                dateKey = todayDateKey(),
                cardId = card.id,
                setId = card.setId,
                mode = mode,
                isCorrect = rating != SrsRating.AGAIN,
                responseTimeMs = responseTimeMs,
                isNewWord = wasNew
            )
        )
        return updated
    }

    suspend fun recordPracticeAttempt(
        card: FlashcardEntity,
        isCorrect: Boolean,
        mode: StudyModeType,
        responseTimeMs: Long = 0L,
        advanceSrs: Boolean = true
    ) {
        if (advanceSrs) {
            val rating = if (isCorrect) SrsRating.GOOD else SrsRating.AGAIN
            recordCardReview(card, rating, mode, responseTimeMs)
        } else {
            dao.insertStudyLog(
                StudyLogEntity(
                    dateKey = todayDateKey(),
                    cardId = card.id,
                    setId = card.setId,
                    mode = mode,
                    isCorrect = isCorrect,
                    responseTimeMs = responseTimeMs,
                    isNewWord = false
                )
            )
        }
    }

    suspend fun saveMatchRecord(setId: String, difficulty: String, timeMs: Long, score: Int): Boolean {
        val key = "${setId}_${difficulty}"
        val existing = dao.getMatchRecord(key)
        val isNewBest = existing == null || score > existing.bestScore || (score == existing.bestScore && timeMs < existing.bestTimeMs)
        if (isNewBest) {
            dao.insertMatchRecord(
                MatchRecordEntity(
                    id = key,
                    setId = setId,
                    difficulty = difficulty,
                    bestTimeMs = timeMs,
                    bestScore = score
                )
            )
        }
        return isNewBest
    }

    // Export / Import / Backup / Restore
    suspend fun exportSet(setId: String, format: String): String {
        val set = dao.getSetById(setId) ?: return ""
        val cards = dao.getCardsBySetOnce(setId)
        return when (format.lowercase()) {
            "csv" -> ImportExportParser.exportSetToCsv(cards)
            "tsv" -> ImportExportParser.exportSetToTsv(cards)
            else -> ImportExportParser.exportSetToJson(set, cards)
        }
    }

    suspend fun exportFullBackup(): String {
        return ImportExportParser.exportBackupJson(
            folders = dao.getAllFoldersOnce(),
            sets = dao.getAllSetsOnce(),
            cards = dao.getAllCardsOnce(),
            logs = dao.getAllStudyLogsOnce(),
            settings = settingsFlow.first()
        )
    }

    suspend fun restoreFromBackupJson(rawJson: String, replaceExisting: Boolean = false): Result<Int> {
        val payload = ImportExportParser.parseBackupJson(rawJson)
            ?: return Result.failure(IllegalArgumentException("Invalid LexiMaster backup JSON format."))
        if (payload.sets.isEmpty() && payload.cards.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup file contains no sets or cards."))
        }
        if (replaceExisting) {
            dao.clearAllData()
        }
        if (payload.folders.isNotEmpty()) dao.insertFolders(payload.folders)
        if (payload.sets.isNotEmpty()) dao.insertSets(payload.sets)
        if (payload.cards.isNotEmpty()) dao.insertCards(payload.cards)
        if (payload.logs.isNotEmpty()) dao.insertStudyLogs(payload.logs)
        return Result.success(payload.cards.size)
    }

    suspend fun importRawIntoNewSet(title: String, category: String, rawText: String): Result<VocabSetEntity> {
        // Check if JSON backup/set export
        val trimmed = rawText.trim()
        if (trimmed.startsWith("{") && trimmed.contains("\"sets\"")) {
            val res = restoreFromBackupJson(trimmed, replaceExisting = false)
            return if (res.isSuccess) {
                val latest = dao.getAllSetsOnce().firstOrNull()
                    ?: createSet(title, category = category)
                Result.success(latest)
            } else {
                Result.failure(res.exceptionOrNull() ?: Exception("Import failed"))
            }
        }
        val drafts = ImportExportParser.parseBulkText(rawText)
        if (drafts.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid word pairs detected. Use Tab, CSV, or 'English — Uzbek'."))
        }
        val set = createSet(title = title.ifBlank { "Imported Set" }, category = category)
        addBulkCards(set.id, drafts)
        return Result.success(set)
    }

    suspend fun resetLearningProgress() {
        dao.resetAllCardProgress()
        dao.clearAllStudyLogs()
        dao.clearAllMatchRecords()
    }

    suspend fun resetApplication() {
        dao.clearAllData()
        settingsStore.resetSettings()
        val seed = PreloadedLibrary.buildSeedData()
        dao.insertFolders(seed.folders)
        dao.insertSets(seed.sets)
        dao.insertCards(seed.cards)
    }

    companion object {
        fun todayDateKey(timeMs: Long = System.currentTimeMillis()): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return sdf.format(Date(timeMs))
        }

        fun dateKeysLastNDays(days: Int): List<String> {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
            return List(days) {
                val key = sdf.format(cal.time)
                cal.add(Calendar.DAY_OF_YEAR, 1)
                key
            }
        }
    }
}
