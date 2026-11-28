package com.example

import com.example.data.model.AppLanguage
import com.example.data.model.FlashcardEntity
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import com.example.util.ImportExportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ImportExportParserTest {

    @Test
    fun `parse 500 bulk words with dashes and tabs`() {
        val lines = (1..500).joinToString("\n") { i ->
            if (i % 2 == 0) "Word$i\tTarjima$i\tDefinition $i\tExample $i"
            else "Word$i — Tarjima$i"
        }
        val parsed = ImportExportParser.parseBulkText(lines)
        assertEquals(500, parsed.size)
        assertEquals("Word1", parsed[0].word)
        assertEquals("Tarjima1", parsed[0].translation)
        assertEquals("Definition 2", parsed[1].definition)
        assertEquals("Word500", parsed[499].word)
    }

    @Test
    fun `parse csv with quoted fields and multiline values`() {
        val csv = """
            No,English,POS,Uzbek,Definition,Example
            1,"Significant",adjective,"Muhim, sezilarli","Important or
            notable","A significant change occurred."
        """.trimIndent()
        val report = ImportExportParser.parseBulkDetailed(csv)
        assertEquals("CSV", report.detectedFormat)
        assertEquals(1, report.drafts.size)
        assertEquals("Significant", report.drafts[0].word)
        assertEquals("Muhim, sezilarli", report.drafts[0].translation)
        assertEquals("adjective", report.drafts[0].partOfSpeech)
        assertTrue(report.drafts[0].definition.contains("notable"))
    }

    @Test
    fun `parse semicolon csv and suggest title from filename`() {
        val semi = """
            Word;Translation;Example
            Resilient;Bardoshli;She stayed resilient.
            Alleviate;Yengillashtirmoq;Medicine helped alleviate pain.
        """.trimIndent()
        val report = ImportExportParser.parseBulkDetailed(semi)
        assertEquals("CSV (;)", report.detectedFormat)
        assertEquals(2, report.drafts.size)
        assertEquals("Resilient", report.drafts[0].word)
        assertEquals("Medicine helped alleviate pain.", report.drafts[1].example)
        assertEquals("Ielts academic words", ImportExportParser.suggestTitleFromFileName("ielts_academic-words.csv"))
    }

    @Test
    fun `parse numbered list with inline IPA POS and example`() {
        val raw = """
            # IELTS Unit 1
            1. Mitigate /ˈmɪt.ɪ.ɡeɪt/ (v.) — Yumshatmoq, kamaytirmoq | Example: We must mitigate risks.
            2) Ubiquitous [adj] -> Hamma joyda mavjud
            - Serendipity : Kutilmagan omad
        """.trimIndent()
        val report = ImportExportParser.parseBulkDetailed(raw)
        assertEquals("Smart Text", report.detectedFormat)
        assertEquals(3, report.drafts.size)
        assertEquals("Mitigate", report.drafts[0].word)
        assertEquals("/ˈmɪt.ɪ.ɡeɪt/", report.drafts[0].pronunciation)
        assertEquals("verb", report.drafts[0].partOfSpeech)
        assertEquals("Yumshatmoq, kamaytirmoq", report.drafts[0].translation)
        assertEquals("We must mitigate risks.", report.drafts[0].example)
        assertEquals("adjective", report.drafts[1].partOfSpeech)
        assertEquals("Serendipity", report.drafts[2].word)
    }

    @Test
    fun `parse markdown table and labeled notes`() {
        val md = """
            | Word | Translation | Example |
            | --- | --- | --- |
            | Concise | Qisqa va lo'nda | Keep your answer concise. |
            | Ambiguous | Ikki ma'noli | The rule was ambiguous. |
        """.trimIndent()
        val mdReport = ImportExportParser.parseBulkDetailed(md)
        assertEquals("Markdown Table", mdReport.detectedFormat)
        assertEquals(2, mdReport.drafts.size)
        assertEquals("Concise", mdReport.drafts[0].word)

        val notes = """
            Word: Persevere
            Translation: Matonat bilan davom etmoq
            POS: verb
            Notes: Often followed by 'in' or 'with'
            ---
            Word: Lucid
            Translation: Aniq, ravshan
        """.trimIndent()
        val notesReport = ImportExportParser.parseBulkDetailed(notes)
        assertEquals("Structured Notes", notesReport.detectedFormat)
        assertEquals(2, notesReport.drafts.size)
        assertEquals("Often followed by 'in' or 'with'", notesReport.drafts[0].notes)
    }

    @Test
    fun `decodeBytesSmart handles UTF-8 BOM and UTF-16LE BOM and deduplicates`() {
        val text = "Apple — Olma\nBanana — Banan\napple — Olma"
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            text.toByteArray(StandardCharsets.UTF_8)
        val decoded8 = ImportExportParser.decodeBytesSmart(utf8Bom)
        val report = ImportExportParser.parseBulkDetailed(
            raw = decoded8,
            existingWords = setOf("banana"),
            deduplicate = true
        )
        assertEquals(1, report.drafts.size)
        assertEquals("Apple", report.drafts[0].word)
        assertEquals(2, report.duplicateCount)

        val utf16Le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "Goal — Maqsad".toByteArray(StandardCharsets.UTF_16LE)
        assertEquals("Goal — Maqsad", ImportExportParser.decodeBytesSmart(utf16Le))
    }

    @Test
    fun `export csv and tsv roundtrip with parser`() {
        val cards = listOf(
            FlashcardEntity(
                id = "c1",
                setId = "s1",
                word = "Nevertheless",
                translation = "Shunga qaramay",
                definition = "In spite of that",
                example = "Nevertheless, we continued."
            ),
            FlashcardEntity(
                id = "c2",
                setId = "s1",
                word = "Approach",
                translation = "Yondashuv, usul",
                definition = "A way of dealing with something",
                example = "A fresh approach helps."
            )
        )
        val csv = ImportExportParser.exportSetToCsv(cards)
        val tsv = ImportExportParser.exportSetToTsv(cards)

        val fromCsv = ImportExportParser.parseBulkText(csv)
        val fromTsv = ImportExportParser.parseBulkText(tsv)

        assertEquals(2, fromCsv.size)
        assertEquals("Yondashuv, usul", fromCsv[1].translation)
        assertEquals(2, fromTsv.size)
        assertTrue(tsv.contains("Nevertheless\tShunga qaramay"))
    }

    @Test
    fun `parse smart lines preserves multi-column tabs and inline definitions`() {
        val raw = """
            1. Pragmatic — Amaliy | Def: Dealing with things sensibly | Example: Take a pragmatic approach.
            2. Ubiquitous	Hamma joyda bor	Found everywhere	Smartphones are ubiquitous.	Smartfonlar hamma joyda bor.	adjective	/juːˈbɪk.wɪ.təs/
        """.trimIndent()
        val report = ImportExportParser.parseBulkDetailed(raw)
        assertEquals(2, report.drafts.size)
        assertEquals("Dealing with things sensibly", report.drafts[0].definition)
        assertEquals("Take a pragmatic approach.", report.drafts[0].example)
        assertEquals("Found everywhere", report.drafts[1].definition)
        assertEquals("Smartphones are ubiquitous.", report.drafts[1].example)
        assertEquals("Smartfonlar hamma joyda bor.", report.drafts[1].exampleTranslation)
        assertEquals("adjective", report.drafts[1].partOfSpeech)
        assertEquals("/juːˈbɪk.wɪ.təs/", report.drafts[1].pronunciation)
    }

    @Test
    fun `levenshtein distance handles spelling tolerance`() {
        assertEquals(0, ImportExportParser.levenshteinDistance("Nevertheless", "nevertheless"))
        assertEquals(1, ImportExportParser.levenshteinDistance("Neverthless", "Nevertheless"))
        assertEquals(2, ImportExportParser.levenshteinDistance("Neverthles", "Nevertheless"))
    }
}

