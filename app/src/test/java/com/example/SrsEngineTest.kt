package com.example

import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.SrsRating
import com.example.data.model.UserSettings
import com.example.data.srs.SrsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsEngineTest {
    private val settings = UserSettings(
        newCardsPerDay = 50,
        maxReviewsPerDay = 0,
        learningStepsMinutes = "1,10",
        initialIntervalDays = 1,
        easyIntervalDays = 4
    )

    @Test
    fun `new card progresses through learning steps and graduates on good`() {
        val now = 1_000_000_000L
        val card = FlashcardEntity(id = "c1", setId = "s1", word = "Nevertheless", translation = "Shunga qaramay")

        // Step 0 -> Step 1 (10m)
        val step1 = SrsEngine.applyRating(card, SrsRating.GOOD, settings, now)
        assertEquals(CardStatus.LEARNING, step1.status)
        assertEquals(1, step1.learningStep)
        assertEquals(now + 10 * 60_000L, step1.nextReviewAt)

        // Step 1 -> Graduate to REVIEW (1d)
        val graduated = SrsEngine.applyRating(step1, SrsRating.GOOD, settings, now + 600_000L)
        assertEquals(CardStatus.REVIEW, graduated.status)
        assertEquals(1.0, graduated.interval, 0.01)
        assertEquals(1, graduated.repetitions)
    }

    @Test
    fun `easy rating on new card jumps straight to review with easy interval`() {
        val now = 1_000_000_000L
        val card = FlashcardEntity(id = "c2", setId = "s1", word = "Approach", translation = "Yondashuv")
        val updated = SrsEngine.applyRating(card, SrsRating.EASY, settings, now)
        assertEquals(CardStatus.REVIEW, updated.status)
        assertEquals(4.0, updated.interval, 0.01)
    }

    @Test
    fun `again rating on review card increments lapses and resets to learning`() {
        val now = 1_000_000_000L
        val card = FlashcardEntity(
            id = "c3",
            setId = "s1",
            word = "Mitigate",
            translation = "Yumshatmoq",
            status = CardStatus.REVIEW,
            interval = 8.0,
            repetitions = 3,
            easeFactor = 2.5
        )
        val lapsed = SrsEngine.applyRating(card, SrsRating.AGAIN, settings, now)
        assertEquals(CardStatus.LEARNING, lapsed.status)
        assertEquals(1, lapsed.lapses)
        assertEquals(0, lapsed.repetitions)
        assertTrue(lapsed.easeFactor < 2.5)
    }

    @Test
    fun `queues prioritize due reviews before new cards`() {
        val now = 1_000_000_000L
        val dueCard = FlashcardEntity(
            id = "due",
            setId = "s1",
            word = "Due",
            translation = "Muddatli",
            status = CardStatus.REVIEW,
            nextReviewAt = now - 1000L
        )
        val futureCard = FlashcardEntity(
            id = "future",
            setId = "s1",
            word = "Future",
            translation = "Kelajak",
            status = CardStatus.REVIEW,
            nextReviewAt = now + 100_000L
        )
        val newCard = FlashcardEntity(
            id = "new1",
            setId = "s1",
            word = "New",
            translation = "Yangi",
            status = CardStatus.NEW
        )

        val queues = SrsEngine.buildQueues(
            cards = listOf(newCard, futureCard, dueCard),
            settings = settings,
            todayNewStudied = 0,
            todayReviewsStudied = 0,
            now = now
        )
        assertEquals(listOf("due"), queues.dueReviews.map { it.id })
        assertEquals(listOf("new1"), queues.newCards.map { it.id })
        assertEquals(listOf("due", "new1"), queues.combinedQueue.map { it.id })
    }
}
