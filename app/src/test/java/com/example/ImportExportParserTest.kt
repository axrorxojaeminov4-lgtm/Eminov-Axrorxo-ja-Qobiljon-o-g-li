package com.example

import com.example.data.model.FlashcardEntity
import com.example.util.ImportExportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `parse csv with quoted fields`() {
        val csv = """
            word,translation,definition,example
            "Significant","Muhim, sezilarli","Important or notable","A significant change occurred."
        """.trimIndent()
        val parsed = ImportExportParser.parseBulkText(csv)
        assertEquals(1, parsed.size)
        assertEquals("Significant", parsed[0].word)
        assertEquals("Muhim, sezilarli", parsed[0].translation)
        assertEquals("Important or notable", parsed[0].definition)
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
    fun `levenshtein distance handles spelling tolerance`() {
        assertEquals(0, ImportExportParser.levenshteinDistance("Nevertheless", "nevertheless"))
        assertEquals(1, ImportExportParser.levenshteinDistance("Neverthless", "Nevertheless"))
        assertEquals(2, ImportExportParser.levenshteinDistance("Neverthles", "Nevertheless"))
    }
}
