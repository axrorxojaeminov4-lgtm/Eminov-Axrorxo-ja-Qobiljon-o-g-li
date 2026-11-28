package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.CardStatus
import com.example.data.model.StudyModeType
import org.json.JSONArray

class Converters {
    @TypeConverter
    fun fromStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(value)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            value.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }
    }

    @TypeConverter
    fun fromCardStatus(status: CardStatus): String = status.key

    @TypeConverter
    fun toCardStatus(key: String): CardStatus = CardStatus.fromKey(key)

    @TypeConverter
    fun fromStudyModeType(mode: StudyModeType): String = mode.name

    @TypeConverter
    fun toStudyModeType(name: String): StudyModeType =
        StudyModeType.entries.firstOrNull { it.name == name } ?: StudyModeType.STUDY
}
