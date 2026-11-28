package com.example.util

import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.ParsedCardDraft
import com.example.data.model.StudyLogEntity
import com.example.data.model.StudyModeType
import com.example.data.model.UserSettings
import com.example.data.model.VocabSetEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupPayload(
    val folders: List<FolderEntity>,
    val sets: List<VocabSetEntity>,
    val cards: List<FlashcardEntity>,
    val logs: List<StudyLogEntity>,
    val settings: UserSettings? = null
)

object ImportExportParser {

    fun parseBulkText(raw: String): List<ParsedCardDraft> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Try JSON array or object first
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val fromJson = parseJsonCards(trimmed)
            if (fromJson.isNotEmpty()) return fromJson
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotBlank() }
        val results = mutableListOf<ParsedCardDraft>()

        for ((index, line) in lines.withIndex()) {
            // Skip common CSV/TSV header row
            if (index == 0 && (
                    line.startsWith("word\t", ignoreCase = true) ||
                        line.startsWith("word,", ignoreCase = true) ||
                        line.startsWith("english\t", ignoreCase = true) ||
                        line.startsWith("english,", ignoreCase = true)
                    )
            ) {
                continue
            }

            when {
                line.contains('\t') -> {
                    val parts = line.split('\t').map { it.trim() }
                    val word = parts.getOrNull(0).orEmpty()
                    val translation = parts.getOrNull(1).orEmpty()
                    if (word.isNotBlank() && translation.isNotBlank()) {
                        results.add(
                            ParsedCardDraft(
                                word = word,
                                translation = translation,
                                definition = parts.getOrNull(2).orEmpty(),
                                example = parts.getOrNull(3).orEmpty(),
                                exampleTranslation = parts.getOrNull(4).orEmpty(),
                                partOfSpeech = parts.getOrNull(5).orEmpty()
                            )
                        )
                    }
                }
                line.contains(',') && countCsvColumns(line) >= 2 && !line.contains(" — ") && !line.contains(" - ") -> {
                    val cols = parseCsvLine(line)
                    val word = cols.getOrNull(0)?.trim().orEmpty()
                    val translation = cols.getOrNull(1)?.trim().orEmpty()
                    if (word.isNotBlank() && translation.isNotBlank()) {
                        results.add(
                            ParsedCardDraft(
                                word = word,
                                translation = translation,
                                definition = cols.getOrNull(2)?.trim().orEmpty(),
                                example = cols.getOrNull(3)?.trim().orEmpty(),
                                exampleTranslation = cols.getOrNull(4)?.trim().orEmpty(),
                                partOfSpeech = cols.getOrNull(5)?.trim().orEmpty()
                            )
                        )
                    }
                }
                else -> {
                    val separators = listOf(" — ", " – ", " - ", " : ", " = ", " -> ", " | ")
                    var matched = false
                    for (sep in separators) {
                        val idx = line.indexOf(sep)
                        if (idx > 0) {
                            val word = line.substring(0, idx).trim()
                            val rest = line.substring(idx + sep.length).trim()
                            if (word.isNotBlank() && rest.isNotBlank()) {
                                results.add(ParsedCardDraft(word = word, translation = rest))
                                matched = true
                                break
                            }
                        }
                    }
                    if (!matched) {
                        // Fallback: split on single dash if surrounded or obvious
                        val dashIdx = line.indexOf('—')
                        if (dashIdx > 0) {
                            val word = line.substring(0, dashIdx).trim()
                            val trans = line.substring(dashIdx + 1).trim()
                            if (word.isNotBlank() && trans.isNotBlank()) {
                                results.add(ParsedCardDraft(word = word, translation = trans))
                            }
                        }
                    }
                }
            }
        }
        return results
    }

    private fun parseJsonCards(raw: String): List<ParsedCardDraft> {
        return try {
            val arr = if (raw.startsWith("[")) {
                JSONArray(raw)
            } else {
                val obj = JSONObject(raw)
                obj.optJSONArray("cards") ?: return emptyList()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val word = o.optString("word").ifBlank { o.optString("english") }
                    val trans = o.optString("translation").ifBlank { o.optString("uzbek") }
                    if (word.isNotBlank() && trans.isNotBlank()) {
                        add(
                            ParsedCardDraft(
                                word = word.trim(),
                                translation = trans.trim(),
                                definition = o.optString("definition").trim(),
                                example = o.optString("example").trim(),
                                exampleTranslation = o.optString("exampleTranslation").trim(),
                                partOfSpeech = o.optString("partOfSpeech").trim(),
                                pronunciation = o.optString("pronunciation").trim()
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun countCsvColumns(line: String): Int = parseCsvLine(line).size

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }

    fun exportSetToCsv(cards: List<FlashcardEntity>): String {
        val sb = StringBuilder("word,translation,definition,example,exampleTranslation,partOfSpeech,pronunciation\n")
        for (c in cards) {
            sb.append(
                listOf(
                    csvEscape(c.word),
                    csvEscape(c.translation),
                    csvEscape(c.definition),
                    csvEscape(c.example),
                    csvEscape(c.exampleTranslation),
                    csvEscape(c.partOfSpeech),
                    csvEscape(c.pronunciation)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    fun exportSetToTsv(cards: List<FlashcardEntity>): String {
        val sb = StringBuilder("word\ttranslation\tdefinition\texample\texampleTranslation\n")
        for (c in cards) {
            val clean = { s: String -> s.replace('\t', ' ').replace('\n', ' ') }
            sb.append(
                listOf(
                    clean(c.word),
                    clean(c.translation),
                    clean(c.definition),
                    clean(c.example),
                    clean(c.exampleTranslation)
                ).joinToString("\t")
            ).append('\n')
        }
        return sb.toString()
    }

    fun exportSetToJson(set: VocabSetEntity, cards: List<FlashcardEntity>): String {
        val root = JSONObject()
        root.put("format", "leximaster-set-v1")
        root.put("set", setToJson(set))
        val arr = JSONArray()
        cards.forEach { arr.put(cardToJson(it)) }
        root.put("cards", arr)
        return root.toString(2)
    }

    fun exportBackupJson(
        folders: List<FolderEntity>,
        sets: List<VocabSetEntity>,
        cards: List<FlashcardEntity>,
        logs: List<StudyLogEntity>,
        settings: UserSettings
    ): String {
        val root = JSONObject()
        root.put("format", "leximaster-backup-v1")
        root.put("exportedAt", System.currentTimeMillis())

        val foldersArr = JSONArray()
        folders.forEach { f ->
            foldersArr.put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("parentFolderId", f.parentFolderId ?: JSONObject.NULL)
                put("colorHex", f.colorHex)
                put("createdAt", f.createdAt)
            })
        }
        root.put("folders", foldersArr)

        val setsArr = JSONArray()
        sets.forEach { setsArr.put(setToJson(it)) }
        root.put("sets", setsArr)

        val cardsArr = JSONArray()
        cards.forEach { cardsArr.put(cardToJson(it)) }
        root.put("cards", cardsArr)

        val logsArr = JSONArray()
        logs.forEach { l ->
            logsArr.put(JSONObject().apply {
                put("id", l.id)
                put("dateKey", l.dateKey)
                put("timestamp", l.timestamp)
                put("cardId", l.cardId)
                put("setId", l.setId)
                put("mode", l.mode.name)
                put("isCorrect", l.isCorrect)
                put("responseTimeMs", l.responseTimeMs)
                put("isNewWord", l.isNewWord)
            })
        }
        root.put("logs", logsArr)

        root.put("settings", JSONObject().apply {
            put("dailyGoal", settings.dailyGoal)
            put("newCardsPerDay", settings.newCardsPerDay)
            put("maxReviewsPerDay", settings.maxReviewsPerDay)
            put("learningStepsMinutes", settings.learningStepsMinutes)
            put("initialIntervalDays", settings.initialIntervalDays)
            put("easyIntervalDays", settings.easyIntervalDays)
            put("ttsSpeed", settings.ttsSpeed.toDouble())
            put("spellingTolerance", settings.spellingTolerance)
        })

        return root.toString(2)
    }

    fun parseBackupJson(raw: String): BackupPayload? {
        return try {
            val root = JSONObject(raw)
            val folders = mutableListOf<FolderEntity>()
            val foldersArr = root.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until foldersArr.length()) {
                val o = foldersArr.getJSONObject(i)
                folders.add(
                    FolderEntity(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = o.optString("name", "Folder"),
                        parentFolderId = o.optString("parentFolderId").takeIf { it.isNotBlank() && it != "null" },
                        colorHex = o.optString("colorHex", "#4F46E5"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val sets = mutableListOf<VocabSetEntity>()
            val setsArr = root.optJSONArray("sets") ?: JSONArray()
            for (i in 0 until setsArr.length()) {
                val o = setsArr.getJSONObject(i)
                sets.add(jsonToSet(o))
            }
            // Support single-set JSON import too
            if (sets.isEmpty() && root.has("set")) {
                sets.add(jsonToSet(root.getJSONObject("set")))
            }

            val cards = mutableListOf<FlashcardEntity>()
            val cardsArr = root.optJSONArray("cards") ?: JSONArray()
            for (i in 0 until cardsArr.length()) {
                val o = cardsArr.getJSONObject(i)
                cards.add(jsonToCard(o, sets.firstOrNull()?.id ?: ""))
            }

            val logs = mutableListOf<StudyLogEntity>()
            val logsArr = root.optJSONArray("logs") ?: JSONArray()
            for (i in 0 until logsArr.length()) {
                val o = logsArr.getJSONObject(i)
                logs.add(
                    StudyLogEntity(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        dateKey = o.optString("dateKey"),
                        timestamp = o.optLong("timestamp"),
                        cardId = o.optString("cardId"),
                        setId = o.optString("setId"),
                        mode = StudyModeType.entries.firstOrNull { it.name == o.optString("mode") } ?: StudyModeType.STUDY,
                        isCorrect = o.optBoolean("isCorrect", true),
                        responseTimeMs = o.optLong("responseTimeMs", 0L),
                        isNewWord = o.optBoolean("isNewWord", false)
                    )
                )
            }

            BackupPayload(folders = folders, sets = sets, cards = cards, logs = logs)
        } catch (_: Exception) {
            null
        }
    }

    private fun setToJson(s: VocabSetEntity): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("description", s.description)
        put("category", s.category)
        put("coverColorHex", s.coverColorHex)
        put("tags", JSONArray(s.tags))
        put("folderId", s.folderId ?: JSONObject.NULL)
        put("isFavorite", s.isFavorite)
        put("difficulty", s.difficulty)
        put("isLibrarySample", s.isLibrarySample)
        put("createdAt", s.createdAt)
        put("lastStudiedAt", s.lastStudiedAt ?: JSONObject.NULL)
    }

    private fun jsonToSet(o: JSONObject): VocabSetEntity {
        val tagsArr = o.optJSONArray("tags") ?: JSONArray()
        val tags = List(tagsArr.length()) { idx -> tagsArr.optString(idx) }.filter { it.isNotBlank() }
        return VocabSetEntity(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            title = o.optString("title", "Imported Set"),
            description = o.optString("description"),
            category = o.optString("category", "General English"),
            coverColorHex = o.optString("coverColorHex", "#4F46E5"),
            tags = tags,
            folderId = o.optString("folderId").takeIf { it.isNotBlank() && it != "null" },
            isFavorite = o.optBoolean("isFavorite", false),
            difficulty = o.optString("difficulty", "Intermediate"),
            isLibrarySample = o.optBoolean("isLibrarySample", false),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            lastStudiedAt = if (o.isNull("lastStudiedAt")) null else o.optLong("lastStudiedAt")
        )
    }

    private fun cardToJson(c: FlashcardEntity): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("setId", c.setId)
        put("word", c.word)
        put("translation", c.translation)
        put("definition", c.definition)
        put("example", c.example)
        put("exampleTranslation", c.exampleTranslation)
        put("synonyms", JSONArray(c.synonyms))
        put("antonyms", JSONArray(c.antonyms))
        put("partOfSpeech", c.partOfSpeech)
        put("pronunciation", c.pronunciation)
        put("notes", c.notes)
        put("tags", JSONArray(c.tags))
        put("isFavorite", c.isFavorite)
        put("createdAt", c.createdAt)
        put("lastReviewedAt", c.lastReviewedAt ?: JSONObject.NULL)
        put("nextReviewAt", c.nextReviewAt)
        put("reviewCount", c.reviewCount)
        put("learningStep", c.learningStep)
        put("easeFactor", c.easeFactor)
        put("interval", c.interval)
        put("repetitions", c.repetitions)
        put("lapses", c.lapses)
        put("difficulty", c.difficulty)
        put("status", c.status.key)
    }

    private fun jsonToCard(o: JSONObject, fallbackSetId: String): FlashcardEntity {
        fun readArr(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        }
        return FlashcardEntity(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            setId = o.optString("setId").ifBlank { fallbackSetId },
            word = o.optString("word"),
            translation = o.optString("translation"),
            definition = o.optString("definition"),
            example = o.optString("example"),
            exampleTranslation = o.optString("exampleTranslation"),
            synonyms = readArr("synonyms"),
            antonyms = readArr("antonyms"),
            partOfSpeech = o.optString("partOfSpeech"),
            pronunciation = o.optString("pronunciation"),
            notes = o.optString("notes"),
            tags = readArr("tags"),
            isFavorite = o.optBoolean("isFavorite", false),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            lastReviewedAt = if (o.isNull("lastReviewedAt")) null else o.optLong("lastReviewedAt"),
            nextReviewAt = o.optLong("nextReviewAt", 0L),
            reviewCount = o.optInt("reviewCount", 0),
            learningStep = o.optInt("learningStep", 0),
            easeFactor = o.optDouble("easeFactor", 2.5),
            interval = o.optDouble("interval", 0.0),
            repetitions = o.optInt("repetitions", 0),
            lapses = o.optInt("lapses", 0),
            difficulty = o.optDouble("difficulty", 0.3),
            status = CardStatus.fromKey(o.optString("status", "new"))
        )
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun levenshteinDistance(a: String, b: String): Int {
        val s1 = a.trim().lowercase()
        val s2 = b.trim().lowercase()
        if (s1 == s2) return 0
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length

        val dp = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..s2.length) {
                val temp = dp[j]
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[s2.length]
    }
}
