package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.MatchRecordEntity
import com.example.data.model.StudyLogEntity
import com.example.data.model.VocabSetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LexiDao {
    // Folders
    @Query("SELECT * FROM folders ORDER BY name ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAllFoldersOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    @Query("UPDATE vocab_sets SET folderId = NULL WHERE folderId = :folderId")
    suspend fun detachSetsFromFolder(folderId: String)

    @Query("UPDATE folders SET parentFolderId = NULL WHERE parentFolderId = :folderId")
    suspend fun detachChildFolders(folderId: String)

    // Vocab Sets
    @Query("SELECT * FROM vocab_sets ORDER BY COALESCE(lastStudiedAt, createdAt) DESC")
    fun observeAllSets(): Flow<List<VocabSetEntity>>

    @Query("SELECT * FROM vocab_sets")
    suspend fun getAllSetsOnce(): List<VocabSetEntity>

    @Query("SELECT * FROM vocab_sets WHERE id = :setId")
    fun observeSetById(setId: String): Flow<VocabSetEntity?>

    @Query("SELECT * FROM vocab_sets WHERE id = :setId")
    suspend fun getSetById(setId: String): VocabSetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: VocabSetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<VocabSetEntity>)

    @Update
    suspend fun updateSet(set: VocabSetEntity)

    @Query("DELETE FROM vocab_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: String)

    // Flashcards
    @Query("SELECT * FROM flashcards ORDER BY createdAt DESC")
    fun observeAllCards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards")
    suspend fun getAllCardsOnce(): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE setId = :setId ORDER BY createdAt ASC")
    fun observeCardsBySet(setId: String): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE setId = :setId ORDER BY createdAt ASC")
    suspend fun getCardsBySetOnce(setId: String): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE id = :cardId")
    suspend fun getCardById(cardId: String): FlashcardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: FlashcardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<FlashcardEntity>)

    @Update
    suspend fun updateCard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: String)

    @Query("UPDATE flashcards SET learningStep = 0, easeFactor = 2.5, interval = 0.0, repetitions = 0, lapses = 0, difficulty = 0.3, status = 'new', lastReviewedAt = NULL, nextReviewAt = 0, reviewCount = 0")
    suspend fun resetAllCardProgress()

    // Study Logs
    @Query("SELECT * FROM study_logs ORDER BY timestamp DESC")
    fun observeAllStudyLogs(): Flow<List<StudyLogEntity>>

    @Query("SELECT * FROM study_logs")
    suspend fun getAllStudyLogsOnce(): List<StudyLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyLog(log: StudyLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyLogs(logs: List<StudyLogEntity>)

    @Query("DELETE FROM study_logs")
    suspend fun clearAllStudyLogs()

    // Match Records
    @Query("SELECT * FROM match_records")
    fun observeAllMatchRecords(): Flow<List<MatchRecordEntity>>

    @Query("SELECT * FROM match_records WHERE id = :id")
    suspend fun getMatchRecord(id: String): MatchRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchRecord(record: MatchRecordEntity)

    @Query("DELETE FROM match_records")
    suspend fun clearAllMatchRecords()

    // Wipe everything
    @Query("DELETE FROM flashcards")
    suspend fun clearAllCards()

    @Query("DELETE FROM vocab_sets")
    suspend fun clearAllSets()

    @Query("DELETE FROM folders")
    suspend fun clearAllFolders()

    @Transaction
    suspend fun clearAllData() {
        clearAllStudyLogs()
        clearAllMatchRecords()
        clearAllCards()
        clearAllSets()
        clearAllFolders()
    }
}
