package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.MatchRecordEntity
import com.example.data.model.StudyLogEntity
import com.example.data.model.VocabSetEntity

@Database(
    entities = [
        FolderEntity::class,
        VocabSetEntity::class,
        FlashcardEntity::class,
        StudyLogEntity::class,
        MatchRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class LexiDatabase : RoomDatabase() {
    abstract fun lexiDao(): LexiDao

    companion object {
        @Volatile
        private var INSTANCE: LexiDatabase? = null

        fun getInstance(context: Context): LexiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LexiDatabase::class.java,
                    "leximaster_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
