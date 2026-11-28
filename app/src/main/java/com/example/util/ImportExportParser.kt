package com.example.util

import com.example.data.model.AppLanguage
import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.FolderEntity
import com.example.data.model.ParsedCardDraft
import com.example.data.model.StudyLogEntity
import com.example.data.model.StudyModeType
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import com.example.data.model.VocabSetEntity
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID

data class BackupPayload(
    val folders: List<FolderEntity>,
    val sets: List<VocabSetEntity>,
    val cards: List<FlashcardEntity>,
    val logs: List<StudyLogEntity>,
    val settings: UserSettings? = null
)

data class SmartParseReport(
    val drafts: List<ParsedCardDraft>,
    val detectedFormat: String,
    val skippedLines: Int = 0,
    val duplicateCount: Int = 0
)

private enum class FieldRole {
    IGNORE, WORD, TRANSLATION, DEFINITION, EXAMPLE, EXAMPLE_TRANSLATION, POS, PRONUNCIATION, SYNONYMS, ANTONYMS, NOTES
}

object ImportExportParser {

    fun decodeBytesSmart(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val text = when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
            else -> String(bytes, StandardCharsets.UTF_8)
        }
        return normalizeRawText(text)
    }

    fun normalizeRawText(raw: String): String {
        return raw
            .replace("\uFEFF", "")
            .replace("\u00A0", " ")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
    }

    fun suggestTitleFromFileName(fileName: String?): String? {
        if (fileName.isNullOrBlank()) return null
        val base = fileName.substringBeforeLast('.').trim()
        if (base.isBlank()) return null
        return base.replace('_', ' ').replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun parseBulkText(raw: String): List<ParsedCardDraft> {
        return parseBulkDetailed(raw, deduplicate = false).drafts
    }

    fun parseBulkDetailed(
        raw: String,
        existingWords: Set<String> = emptySet(),
        deduplicate: Boolean = true
    ): SmartParseReport {
        val cleaned = normalizeRawText(raw)
        if (cleaned.isEmpty()) return SmartParseReport(emptyList(), "Empty")

        var rawDrafts: List<ParsedCardDraft> = emptyList()
        var format = "Smart Text"
        var skipped = 0

        // 1. JSON array or object
        if (cleaned.startsWith("[") || cleaned.startsWith("{")) {
            val fromJson = parseJsonCards(cleaned)
            if (fromJson.isNotEmpty()) {
                rawDrafts = fromJson
                format = "JSON"
            }
        }

        // 2. Labeled multi-line blocks (Word: ..., Translation: ...)
        if (rawDrafts.isEmpty() && looksLikeLabeledBlocks(cleaned)) {
            val (blocks, blockSkipped) = parseLabeledBlocks(cleaned)
            if (blocks.isNotEmpty()) {
                rawDrafts = blocks
                skipped = blockSkipped
                format = "Structured Notes"
            }
        }

        // 3. Markdown table (| Word | Translation | ... |)
        if (rawDrafts.isEmpty() && looksLikeMarkdownTable(cleaned)) {
            val (tableDrafts, tableSkipped) = parseMarkdownTable(cleaned)
            if (tableDrafts.isNotEmpty()) {
                rawDrafts = tableDrafts
                skipped = tableSkipped
                format = "Markdown Table"
            }
        }

        // 4. Tabular TSV / CSV / Semicolon CSV (supports multi-line quoted CSV & smart header mapping)
        if (rawDrafts.isEmpty()) {
            val detectedDelimiter = detectTabularDelimiter(cleaned)
            if (detectedDelimiter != null) {
                val (tabularDrafts, tabularSkipped) = parseDelimitedText(cleaned, detectedDelimiter)
                if (tabularDrafts.isNotEmpty()) {
                    rawDrafts = tabularDrafts
                    skipped = tabularSkipped
                    format = when (detectedDelimiter) {
                        '\t' -> "TSV"
                        ';' -> "CSV (;)"
                        else -> "CSV"
                    }
                }
            }
        }

        // 5. Smart line-by-line text/list extractor (Quizlet, Anki, ChatGPT, Telegram, textbook notes)
        if (rawDrafts.isEmpty()) {
            val (lineDrafts, lineSkipped) = parseSmartLines(cleaned)
            rawDrafts = lineDrafts
            skipped = lineSkipped
            format = "Smart Text"
        }

        if (!deduplicate) {
            return SmartParseReport(
                drafts = rawDrafts,
                detectedFormat = format,
                skippedLines = skipped,
                duplicateCount = 0
            )
        }

        val seen = existingWords.map { it.trim().lowercase() }.toMutableSet()
        val unique = mutableListOf<ParsedCardDraft>()
        var dupes = 0
        for (draft in rawDrafts) {
            val key = draft.word.trim().lowercase()
            if (key.isEmpty() || draft.translation.isBlank()) {
                skipped++
                continue
            }
            if (!seen.add(key)) {
                dupes++
                continue
            }
            unique.add(draft)
        }

        return SmartParseReport(
            drafts = unique,
            detectedFormat = format,
            skippedLines = skipped,
            duplicateCount = dupes
        )
    }

    private fun looksLikeLabeledBlocks(text: String): Boolean {
        val lines = text.lines()
        val wordLabels = lines.count {
            it.trim().matches(Regex("^(word|term|english|so'z|soz)\\s*[:=].+", RegexOption.IGNORE_CASE))
        }
        val transLabels = lines.count {
            it.trim().matches(Regex("^(translation|meaning|uzbek|tarjima|ma'nosi)\\s*[:=].+", RegexOption.IGNORE_CASE))
        }
        return wordLabels >= 1 && transLabels >= 1
    }

    private fun parseLabeledBlocks(text: String): Pair<List<ParsedCardDraft>, Int> {
        val results = mutableListOf<ParsedCardDraft>()
        var skipped = 0
        var word = ""
        var translation = ""
        var definition = ""
        var example = ""
        var exampleTrans = ""
        var pos = ""
        var ipa = ""
        var notes = ""

        fun flushCurrent() {
            if (word.isNotBlank() && translation.isNotBlank()) {
                val (cleanWord, extractedIpa, extractedPos) = extractInlineAnnotations(word)
                results.add(
                    ParsedCardDraft(
                        word = cleanWord,
                        translation = translation.trim(),
                        definition = definition.trim(),
                        example = example.trim(),
                        exampleTranslation = exampleTrans.trim(),
                        partOfSpeech = pos.ifBlank { extractedPos }.trim(),
                        pronunciation = ipa.ifBlank { extractedIpa }.trim(),
                        notes = notes.trim()
                    )
                )
            } else if (word.isNotBlank() || translation.isNotBlank()) {
                skipped++
            }
            word = ""
            translation = ""
            definition = ""
            example = ""
            exampleTrans = ""
            pos = ""
            ipa = ""
            notes = ""
        }

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isBlank() || line.matches(Regex("^[-=]{3,}$"))) {
                if (word.isNotBlank() && translation.isNotBlank()) flushCurrent()
                continue
            }
            val colonIdx = line.indexOfAny(charArrayOf(':', '='))
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim().lowercase()
            val value = line.substring(colonIdx + 1).trim()
            when (key) {
                "word", "term", "english", "en", "so'z", "soz", "vocabulary" -> {
                    if (word.isNotBlank()) flushCurrent()
                    word = value
                }
                "translation", "meaning", "uzbek", "uz", "tarjima", "ma'nosi", "back" -> translation = value
                "definition", "def", "izoh", "meaning_en" -> definition = value
                "example", "ex", "sentence", "misol" -> example = value
                "example translation", "example_uz", "misol tarjimasi" -> exampleTrans = value
                "pos", "part of speech", "partofspeech", "turkum", "so'z turkumi" -> pos = value
                "ipa", "pronunciation", "phonetic", "transkripsiya" -> ipa = value
                "note", "notes", "izohlar" -> notes = value
            }
        }
        flushCurrent()
        return results to skipped
    }

    private fun looksLikeMarkdownTable(text: String): Boolean {
        val pipeLines = text.lines().map { it.trim() }.filter { it.startsWith("|") && it.endsWith("|") }
        return pipeLines.size >= 2
    }

    private fun parseMarkdownTable(text: String): Pair<List<ParsedCardDraft>, Int> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val rows = mutableListOf<List<String>>()
        for (line in lines) {
            if (!line.contains('|')) continue
            if (line.matches(Regex("^[|\\s:-]+$"))) continue
            val cols = line.trim('|').split('|').map { it.trim() }
            if (cols.size >= 2) rows.add(cols)
        }
        if (rows.isEmpty()) return emptyList<ParsedCardDraft>() to 0
        return rowsToDrafts(rows)
    }

    private fun detectTabularDelimiter(text: String): Char? {
        val sampleLines = text.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .take(15)
        if (sampleLines.isEmpty()) return null

        val tabLines = sampleLines.count { it.contains('\t') }
        if (tabLines >= 1 && tabLines * 2 >= sampleLines.size) return '\t'

        val semiLines = sampleLines.count { splitDelimitedLine(it, ';').size >= 2 }
        if (semiLines >= 1 && semiLines * 2 >= sampleLines.size) return ';'

        val commaLines = sampleLines.count {
            !it.contains(" — ") && !it.contains(" – ") && !it.contains(" - ") &&
                splitDelimitedLine(it, ',').size >= 2
        }
        // Only treat as CSV if header starts with known column OR majority of lines have >=2 CSV columns without dash separators
        val firstLine = sampleLines.first()
        val hasCsvHeader = detectColumnMap(splitDelimitedLine(firstLine, ',')) != null
        if (hasCsvHeader || (commaLines >= 2 && commaLines * 2 >= sampleLines.size)) return ','

        return null
    }

    private fun parseDelimitedText(text: String, delimiter: Char): Pair<List<ParsedCardDraft>, Int> {
        val cleanedLines = text.lines()
            .filterNot { it.trimStart().startsWith("#") }
            .joinToString("\n")
        val records = splitDelimitedRecords(cleanedLines, delimiter)
        if (records.isEmpty()) return emptyList<ParsedCardDraft>() to 0
        return rowsToDrafts(records)
    }

    private fun rowsToDrafts(rows: List<List<String>>): Pair<List<ParsedCardDraft>, Int> {
        if (rows.isEmpty()) return emptyList<ParsedCardDraft>() to 0
        val firstRow = rows.first()
        val headerMap = detectColumnMap(firstRow)
        val startIdx = if (headerMap != null) 1 else 0
        val roleMap = headerMap ?: defaultPositionalMap(firstRow.size)

        val drafts = mutableListOf<ParsedCardDraft>()
        var skipped = 0

        for (i in startIdx until rows.size) {
            val cols = rows[i]
            if (cols.all { it.isBlank() }) continue

            var word = ""
            var translation = ""
            var definition = ""
            var example = ""
            var exampleTrans = ""
            var pos = ""
            var ipa = ""
            var synonyms = emptyList<String>()
            var antonyms = emptyList<String>()
            var notes = ""

            cols.forEachIndexed { idx, rawVal ->
                val v = rawVal.trim()
                if (v.isEmpty()) return@forEachIndexed
                when (roleMap.getOrNull(idx) ?: FieldRole.IGNORE) {
                    FieldRole.WORD -> if (word.isEmpty()) word = v
                    FieldRole.TRANSLATION -> if (translation.isEmpty()) translation = v
                    FieldRole.DEFINITION -> if (definition.isEmpty()) definition = v
                    FieldRole.EXAMPLE -> if (example.isEmpty()) example = v
                    FieldRole.EXAMPLE_TRANSLATION -> if (exampleTrans.isEmpty()) exampleTrans = v
                    FieldRole.POS -> if (pos.isEmpty()) pos = v
                    FieldRole.PRONUNCIATION -> if (ipa.isEmpty()) ipa = v
                    FieldRole.SYNONYMS -> synonyms = v.split(',', ';').map { it.trim() }.filter { it.isNotBlank() }
                    FieldRole.ANTONYMS -> antonyms = v.split(',', ';').map { it.trim() }.filter { it.isNotBlank() }
                    FieldRole.NOTES -> if (notes.isEmpty()) notes = v
                    FieldRole.IGNORE -> Unit
                }
            }

            if (word.isNotBlank() && translation.isNotBlank()) {
                val (cleanWord, extractedIpa, extractedPos) = extractInlineAnnotations(word)
                drafts.add(
                    ParsedCardDraft(
                        word = cleanWord,
                        translation = translation,
                        definition = definition,
                        example = example,
                        exampleTranslation = exampleTrans,
                        partOfSpeech = pos.ifBlank { extractedPos },
                        pronunciation = ipa.ifBlank { extractedIpa },
                        synonyms = synonyms,
                        antonyms = antonyms,
                        notes = notes
                    )
                )
            } else {
                skipped++
            }
        }
        return drafts to skipped
    }

    private fun detectColumnMap(headerCols: List<String>): List<FieldRole>? {
        val roles = headerCols.map { col ->
            val key = col.trim().lowercase().replace("_", "").replace(" ", "")
            when (key) {
                "no", "nr", "num", "number", "#", "id", "index" -> FieldRole.IGNORE
                "word", "term", "english", "en", "eng", "front", "soz", "so'z", "vocabulary", "phrase" -> FieldRole.WORD
                "translation", "meaning", "uzbek", "uz", "uzb", "back", "tarjima", "manosi", "ma'nosi" -> FieldRole.TRANSLATION
                "definition", "def", "description", "izoh", "englishdefinition" -> FieldRole.DEFINITION
                "example", "ex", "examplesentence", "sentence", "misol" -> FieldRole.EXAMPLE
                "exampletranslation", "exampleuz", "misoltarjimasi", "exuz" -> FieldRole.EXAMPLE_TRANSLATION
                "partofspeech", "pos", "turkum", "sozturkumi", "grammar" -> FieldRole.POS
                "pronunciation", "ipa", "phonetic", "transcription", "transkripsiya" -> FieldRole.PRONUNCIATION
                "synonyms", "synonym", "sinonim", "sinonimlar" -> FieldRole.SYNONYMS
                "antonyms", "antonym", "antonim", "antonimlar" -> FieldRole.ANTONYMS
                "notes", "note", "comment", "izohlar" -> FieldRole.NOTES
                else -> null
            }
        }
        val recognizedCount = roles.count { it != null }
        val hasWord = roles.contains(FieldRole.WORD)
        val hasTranslation = roles.contains(FieldRole.TRANSLATION)
        return if ((hasWord && hasTranslation) || recognizedCount >= 2) {
            roles.map { it ?: FieldRole.IGNORE }
        } else {
            null
        }
    }

    private fun defaultPositionalMap(colCount: Int): List<FieldRole> {
        val order = listOf(
            FieldRole.WORD,
            FieldRole.TRANSLATION,
            FieldRole.DEFINITION,
            FieldRole.EXAMPLE,
            FieldRole.EXAMPLE_TRANSLATION,
            FieldRole.POS,
            FieldRole.PRONUNCIATION
        )
        return List(colCount) { idx -> order.getOrElse(idx) { FieldRole.IGNORE } }
    }

    private fun parseSmartLines(text: String): Pair<List<ParsedCardDraft>, Int> {
        val results = mutableListOf<ParsedCardDraft>()
        var skipped = 0
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }

        for ((index, rawLine) in lines.withIndex()) {
            if (rawLine.startsWith("#") || rawLine.matches(Regex("^[-=_*]{3,}$"))) continue

            // Strip common list numbering / bullets: "1. ", "1) ", "[1] ", "- ", "• ", "* "
            val line = rawLine
                .replace(Regex("^\\s*(?:\\[?\\d{1,4}\\]?[.):]|[-•*▪◦]+)\\s+"), "")
                .trim()
            if (line.isBlank()) continue

            // Skip plain text header line like "English - Uzbek"
            if (index == 0 && (
                    line.equals("word - translation", ignoreCase = true) ||
                        line.equals("english - uzbek", ignoreCase = true) ||
                        line.equals("english — uzbek", ignoreCase = true)
                    )
            ) {
                continue
            }

            if (line.contains('\t')) {
                val cols = line.split('\t').map { it.trim() }
                if (cols.size >= 2 && cols[0].isNotBlank() && cols[1].isNotBlank()) {
                    val (cleanWord, extractedIpa, extractedPos) = extractInlineAnnotations(cols[0])
                    val (cleanTranslation, inlineExample, inlineDef) = if (cols.size == 2) {
                        extractRightDetails(cols[1])
                    } else {
                        Triple(cols[1], "", "")
                    }
                    if (cleanWord.isNotBlank() && cleanTranslation.isNotBlank()) {
                        results.add(
                            ParsedCardDraft(
                                word = cleanWord,
                                translation = cleanTranslation,
                                definition = cols.getOrNull(2).orEmpty().ifBlank { inlineDef },
                                example = cols.getOrNull(3).orEmpty().ifBlank { inlineExample },
                                exampleTranslation = cols.getOrNull(4).orEmpty(),
                                partOfSpeech = cols.getOrNull(5).orEmpty().ifBlank { extractedPos },
                                pronunciation = cols.getOrNull(6).orEmpty().ifBlank { extractedIpa }
                            )
                        )
                        continue
                    }
                }
            }

            val split = splitSmartPair(line)
            if (split != null) {
                val (rawWord, rawRight) = split
                val (cleanWord, extractedIpa, extractedPos) = extractInlineAnnotations(rawWord)
                val (cleanTranslation, inlineExample, inlineDef) = extractRightDetails(rawRight)

                if (cleanWord.isNotBlank() && cleanTranslation.isNotBlank()) {
                    results.add(
                        ParsedCardDraft(
                            word = cleanWord,
                            translation = cleanTranslation,
                            definition = inlineDef,
                            example = inlineExample,
                            partOfSpeech = extractedPos,
                            pronunciation = extractedIpa
                        )
                    )
                } else {
                    skipped++
                }
            } else {
                skipped++
            }
        }
        return results to skipped
    }

    private fun splitSmartPair(line: String): Pair<String, String>? {
        val separators = listOf(
            " — ", " – ", " - ", " -> ", " => ", " → ", " ⇒ ", " = ", " : ", " | ", "\t"
        )
        for (sep in separators) {
            val idx = line.indexOf(sep)
            if (idx > 0) {
                val left = line.substring(0, idx).trim()
                val right = line.substring(idx + sep.length).trim()
                if (left.isNotBlank() && right.isNotBlank()) return left to right
            }
        }
        // Fallback single-char wide dashes or arrows (doesn't touch ASCII hyphenated words)
        for (ch in listOf('—', '–', '→', '⇒', '=')) {
            val idx = line.indexOf(ch)
            if (idx > 0) {
                val left = line.substring(0, idx).trim()
                val right = line.substring(idx + 1).trim()
                if (left.isNotBlank() && right.isNotBlank()) return left to right
            }
        }
        // Colon without leading space: "word: translation" (skip URLs)
        if (!line.contains("://")) {
            val colonIdx = line.indexOf(':')
            if (colonIdx in 1 until line.length - 1) {
                val left = line.substring(0, colonIdx).trim()
                val right = line.substring(colonIdx + 1).trim()
                if (left.isNotBlank() && right.isNotBlank()) return left to right
            }
        }
        return null
    }

    /**
     * Extracts inline IPA (/.../ or [...]) and Part of Speech ((v.), (noun), [adj]) from the word segment.
     * Example: "Mitigate /ˈmɪt.ɪ.ɡeɪt/ (v.)" -> Triple("Mitigate", "/ˈmɪt.ɪ.ɡeɪt/", "verb")
     */
    private fun extractInlineAnnotations(rawWord: String): Triple<String, String, String> {
        var working = rawWord.trim().trim('"', '\'')
        var ipa = ""
        var pos = ""

        // Extract IPA inside /.../
        val slashIpaRegex = Regex("/([^/\\s]{2,40}|[^/]{2,40})/")
        slashIpaRegex.find(working)?.let { m ->
            ipa = m.value.trim()
            working = working.removeRange(m.range).trim()
        }

        // Extract POS in parentheses or brackets: (n), (n.), (v), (v.), (adj), (adv), (prep), (phr.v), [noun]
        val posMap = mapOf(
            "n" to "noun", "noun" to "noun",
            "v" to "verb", "verb" to "verb", "vt" to "verb", "vi" to "verb",
            "adj" to "adjective", "adjective" to "adjective",
            "adv" to "adverb", "adverb" to "adverb",
            "prep" to "preposition", "preposition" to "preposition",
            "conj" to "conjunction", "conjunction" to "conjunction",
            "pron" to "pronoun", "pronoun" to "pronoun",
            "phr.v" to "phrasal verb", "phrv" to "phrasal verb", "phrasal verb" to "phrasal verb",
            "idiom" to "idiom", "idm" to "idiom"
        )
        val bracketPosRegex = Regex("[(\\[]\\s*([a-zA-Z.]{1,15})\\s*[)\\]]")
        bracketPosRegex.findAll(working).toList().reversed().forEach { m ->
            val token = m.groupValues[1].trim().trimEnd('.').lowercase()
            val mapped = posMap[token]
            if (mapped != null) {
                if (pos.isEmpty()) pos = mapped
                working = working.removeRange(m.range).trim()
            } else if (ipa.isEmpty() && m.value.startsWith("[") && m.groupValues[1].any { it.code > 127 }) {
                ipa = m.value.trim()
                working = working.removeRange(m.range).trim()
            }
        }

        working = working.replace(Regex("\\s{2,}"), " ").trim().trim('"', '\'')
        return Triple(working, ipa, pos)
    }

    /**
     * Separates optional inline Example / Definition if user put "tarjima | Example: ..." on right side.
     */
    private fun extractRightDetails(rawRight: String): Triple<String, String, String> {
        val parts = rawRight.split(Regex("\\s*\\|\\s*"))
        val mainTrans = parts.first().trim().trim('"')
        var example = ""
        var definition = ""
        for (extra in parts.drop(1)) {
            val trimmed = extra.trim()
            when {
                trimmed.startsWith("ex:", true) -> example = trimmed.substringAfter(":").trim()
                trimmed.startsWith("example:", true) -> example = trimmed.substringAfter(":").trim()
                trimmed.startsWith("misol:", true) -> example = trimmed.substringAfter(":").trim()
                trimmed.startsWith("def:", true) -> definition = trimmed.substringAfter(":").trim()
                trimmed.startsWith("definition:", true) -> definition = trimmed.substringAfter(":").trim()
                example.isEmpty() -> example = trimmed
            }
        }
        return Triple(mainTrans, example, definition)
    }

    private fun parseJsonCards(raw: String): List<ParsedCardDraft> {
        return try {
            val arr = if (raw.startsWith("[")) {
                JSONArray(raw)
            } else {
                val obj = JSONObject(raw)
                listOf("cards", "words", "items", "vocabulary", "entries", "data")
                    .firstNotNullOfOrNull { obj.optJSONArray(it) }
                    ?: return emptyList()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val word = firstNonBlank(o, "word", "term", "english", "en", "front")
                    val trans = firstNonBlank(o, "translation", "meaning", "uzbek", "uz", "back")
                    if (word.isNotBlank() && trans.isNotBlank()) {
                        add(
                            ParsedCardDraft(
                                word = word.trim(),
                                translation = trans.trim(),
                                definition = firstNonBlank(o, "definition", "def", "description").trim(),
                                example = firstNonBlank(o, "example", "sentence").trim(),
                                exampleTranslation = firstNonBlank(o, "exampleTranslation", "example_uz").trim(),
                                partOfSpeech = firstNonBlank(o, "partOfSpeech", "pos").trim(),
                                pronunciation = firstNonBlank(o, "pronunciation", "ipa", "phonetic").trim(),
                                synonyms = readStringListFlexible(o, "synonyms"),
                                antonyms = readStringListFlexible(o, "antonyms"),
                                notes = firstNonBlank(o, "notes", "note").trim()
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun firstNonBlank(o: JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = o.optString(k)
            if (v.isNotBlank() && !v.equals("null", ignoreCase = true)) return v
        }
        return ""
    }

    private fun readStringListFlexible(o: JSONObject, key: String): List<String> {
        val arr = o.optJSONArray(key)
        if (arr != null) {
            return List(arr.length()) { idx -> arr.optString(idx).trim() }.filter { it.isNotBlank() }
        }
        val str = o.optString(key)
        if (str.isNotBlank() && !str.equals("null", ignoreCase = true)) {
            return str.split(',', ';').map { it.trim() }.filter { it.isNotBlank() }
        }
        return emptyList()
    }

    private fun splitDelimitedRecords(text: String, delimiter: Char): List<List<String>> {
        if (delimiter == '\t') {
            return text.lines()
                .map { it.trimEnd() }
                .filter { it.isNotBlank() }
                .map { it.split('\t').map { col -> col.trim() } }
        }

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                }
                c == '\n' && !inQuotes -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                else -> cell.append(c)
            }
            i++
        }
        currentRow.add(cell.toString().trim())
        if (currentRow.any { it.isNotBlank() }) {
            rows.add(currentRow.toList())
        }
        return rows
    }

    private fun splitDelimitedLine(line: String, delimiter: Char): List<String> {
        if (delimiter == '\t') return line.split('\t').map { it.trim() }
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
                c == delimiter && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }

    fun exportSetToCsv(cards: List<FlashcardEntity>): String {
        val sb = StringBuilder("word,translation,definition,example,exampleTranslation,partOfSpeech,pronunciation,synonyms,antonyms,notes\n")
        for (c in cards) {
            sb.append(
                listOf(
                    csvEscape(c.word),
                    csvEscape(c.translation),
                    csvEscape(c.definition),
                    csvEscape(c.example),
                    csvEscape(c.exampleTranslation),
                    csvEscape(c.partOfSpeech),
                    csvEscape(c.pronunciation),
                    csvEscape(c.synonyms.joinToString("; ")),
                    csvEscape(c.antonyms.joinToString("; ")),
                    csvEscape(c.notes)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    fun exportSetToTsv(cards: List<FlashcardEntity>): String {
        val sb = StringBuilder("word\ttranslation\tdefinition\texample\texampleTranslation\tpartOfSpeech\tpronunciation\n")
        for (c in cards) {
            val clean = { s: String -> s.replace('\t', ' ').replace('\n', ' ') }
            sb.append(
                listOf(
                    clean(c.word),
                    clean(c.translation),
                    clean(c.definition),
                    clean(c.example),
                    clean(c.exampleTranslation),
                    clean(c.partOfSpeech),
                    clean(c.pronunciation)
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
            put("themeMode", settings.themeMode.name)
            put("language", settings.language.code)
            put("dailyGoal", settings.dailyGoal)
            put("newCardsPerDay", settings.newCardsPerDay)
            put("maxReviewsPerDay", settings.maxReviewsPerDay)
            put("learningStepsMinutes", settings.learningStepsMinutes)
            put("initialIntervalDays", settings.initialIntervalDays)
            put("easyIntervalDays", settings.easyIntervalDays)
            put("soundEnabled", settings.soundEnabled)
            put("animationsEnabled", settings.animationsEnabled)
            put("ttsSpeed", settings.ttsSpeed.toDouble())
            put("ttsVoiceName", settings.ttsVoiceName)
            put("spellingTolerance", settings.spellingTolerance)
            put("autoSpeakInStudy", settings.autoSpeakInStudy)
            put("customCategories", JSONArray(settings.customCategories))
        })

        return root.toString(2)
    }

    fun parseBackupJson(raw: String): BackupPayload? {
        return try {
            val root = JSONObject(normalizeRawText(raw))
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

            val parsedSettings = root.optJSONObject("settings")?.let { s ->
                val customCatsArr = s.optJSONArray("customCategories")
                val customCats = if (customCatsArr != null) {
                    List(customCatsArr.length()) { idx -> customCatsArr.optString(idx) }.filter { it.isNotBlank() }
                } else emptyList()
                UserSettings(
                    themeMode = ThemeMode.entries.firstOrNull { it.name == s.optString("themeMode") } ?: ThemeMode.SYSTEM,
                    language = AppLanguage.entries.firstOrNull { it.code == s.optString("language") } ?: AppLanguage.EN,
                    dailyGoal = s.optInt("dailyGoal", 50),
                    newCardsPerDay = s.optInt("newCardsPerDay", 50),
                    maxReviewsPerDay = s.optInt("maxReviewsPerDay", 0),
                    learningStepsMinutes = s.optString("learningStepsMinutes", "1,10"),
                    initialIntervalDays = s.optInt("initialIntervalDays", 1),
                    easyIntervalDays = s.optInt("easyIntervalDays", 4),
                    soundEnabled = s.optBoolean("soundEnabled", true),
                    animationsEnabled = s.optBoolean("animationsEnabled", true),
                    ttsSpeed = s.optDouble("ttsSpeed", 1.0).toFloat(),
                    ttsVoiceName = s.optString("ttsVoiceName", ""),
                    spellingTolerance = s.optInt("spellingTolerance", 1),
                    autoSpeakInStudy = s.optBoolean("autoSpeakInStudy", false),
                    onboardingCompleted = true,
                    customCategories = customCats
                )
            }

            BackupPayload(
                folders = folders,
                sets = sets,
                cards = cards,
                logs = logs,
                settings = parsedSettings
            )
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
