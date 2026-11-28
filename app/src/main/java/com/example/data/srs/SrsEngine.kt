package com.example.data.srs

import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.SrsRating
import com.example.data.model.UserSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class StudyQueues(
    val dueReviews: List<FlashcardEntity>,
    val newCards: List<FlashcardEntity>,
    val combinedQueue: List<FlashcardEntity>
)

object SrsEngine {
    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 86_400_000L

    fun parseLearningSteps(raw: String): List<Int> {
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
        return parsed.ifEmpty { listOf(1, 10) }
    }

    fun buildQueues(
        cards: List<FlashcardEntity>,
        settings: UserSettings,
        todayNewStudied: Int,
        todayReviewsStudied: Int,
        now: Long = System.currentTimeMillis()
    ): StudyQueues {
        val rawDue = cards
            .filter { it.status != CardStatus.NEW && it.nextReviewAt <= now }
            .sortedWith(compareBy<FlashcardEntity> { it.nextReviewAt }.thenByDescending { it.lapses })

        val dueLimit = if (settings.maxReviewsPerDay > 0) {
            max(0, settings.maxReviewsPerDay - todayReviewsStudied)
        } else {
            Int.MAX_VALUE
        }
        val dueReviews = rawDue.take(dueLimit)

        val remainingNewQuota = max(0, settings.newCardsPerDay - todayNewStudied)
        val newCards = cards
            .filter { it.status == CardStatus.NEW }
            .sortedBy { it.createdAt }
            .take(remainingNewQuota)

        // Prioritize due reviews before introducing new cards
        val combined = dueReviews + newCards
        return StudyQueues(
            dueReviews = dueReviews,
            newCards = newCards,
            combinedQueue = combined
        )
    }

    fun applyRating(
        card: FlashcardEntity,
        rating: SrsRating,
        settings: UserSettings,
        now: Long = System.currentTimeMillis()
    ): FlashcardEntity {
        val steps = parseLearningSteps(settings.learningStepsMinutes)
        val initialDays = max(1, settings.initialIntervalDays).toDouble()
        val easyDays = max(initialDays.toInt() + 1, settings.easyIntervalDays).toDouble()

        var step = card.learningStep
        var ease = card.easeFactor
        var interval = card.interval
        var reps = card.repetitions
        var lapses = card.lapses
        var difficulty = card.difficulty
        var status = card.status
        val nextReviewAt: Long

        when (status) {
            CardStatus.NEW, CardStatus.LEARNING -> {
                when (rating) {
                    SrsRating.AGAIN -> {
                        step = 0
                        interval = 0.0
                        reps = 0
                        if (status == CardStatus.LEARNING) lapses += 1
                        ease = max(1.3, ease - 0.2)
                        difficulty = min(1.0, difficulty + 0.15)
                        status = CardStatus.LEARNING
                        nextReviewAt = now + steps.first() * MINUTE_MS
                    }
                    SrsRating.HARD -> {
                        val currentStepMin = steps.getOrElse(step) { steps.last() }
                        val hardMin = max(1, (currentStepMin * 1.5).roundToInt())
                        difficulty = min(1.0, difficulty + 0.05)
                        status = CardStatus.LEARNING
                        nextReviewAt = now + hardMin * MINUTE_MS
                    }
                    SrsRating.GOOD -> {
                        val nextStep = step + 1
                        if (nextStep < steps.size) {
                            step = nextStep
                            status = CardStatus.LEARNING
                            nextReviewAt = now + steps[nextStep] * MINUTE_MS
                        } else {
                            // Graduate to REVIEW
                            step = steps.size
                            reps = 1
                            interval = initialDays
                            status = CardStatus.REVIEW
                            difficulty = max(0.1, difficulty - 0.05)
                            nextReviewAt = now + (interval * DAY_MS).toLong()
                        }
                    }
                    SrsRating.EASY -> {
                        step = steps.size
                        reps = max(1, reps + 1)
                        interval = easyDays
                        ease = min(3.2, ease + 0.15)
                        difficulty = max(0.05, difficulty - 0.15)
                        status = if (interval >= 21.0 && reps >= 3) CardStatus.MASTERED else CardStatus.REVIEW
                        nextReviewAt = now + (interval * DAY_MS).toLong()
                    }
                }
            }
            CardStatus.REVIEW, CardStatus.MASTERED -> {
                when (rating) {
                    SrsRating.AGAIN -> {
                        lapses += 1
                        reps = 0
                        step = 0
                        interval = max(1.0, interval * 0.25)
                        ease = max(1.3, ease - 0.2)
                        difficulty = min(1.0, difficulty + 0.2)
                        status = CardStatus.LEARNING
                        nextReviewAt = now + steps.first() * MINUTE_MS
                    }
                    SrsRating.HARD -> {
                        reps += 1
                        interval = max(1.0, interval * 1.2)
                        ease = max(1.3, ease - 0.15)
                        difficulty = min(1.0, difficulty + 0.05)
                        status = CardStatus.REVIEW
                        nextReviewAt = now + (interval * DAY_MS).toLong()
                    }
                    SrsRating.GOOD -> {
                        reps += 1
                        interval = when {
                            reps == 1 -> initialDays
                            reps == 2 -> max(initialDays + 2.0, 6.0)
                            else -> max(1.0, (interval * ease).roundToInt().toDouble())
                        }
                        difficulty = max(0.1, difficulty - 0.05)
                        status = if (interval >= 21.0 && reps >= 3) CardStatus.MASTERED else CardStatus.REVIEW
                        nextReviewAt = now + (interval * DAY_MS).toLong()
                    }
                    SrsRating.EASY -> {
                        reps += 1
                        ease = min(3.5, ease + 0.15)
                        interval = when {
                            reps <= 1 -> easyDays
                            else -> max(easyDays, (interval * ease * 1.3).roundToInt().toDouble())
                        }
                        difficulty = max(0.05, difficulty - 0.12)
                        status = if (interval >= 21.0 && reps >= 3) CardStatus.MASTERED else CardStatus.REVIEW
                        nextReviewAt = now + (interval * DAY_MS).toLong()
                    }
                }
            }
        }

        return card.copy(
            lastReviewedAt = now,
            nextReviewAt = nextReviewAt,
            reviewCount = card.reviewCount + 1,
            learningStep = step,
            easeFactor = ease,
            interval = interval,
            repetitions = reps,
            lapses = lapses,
            difficulty = difficulty,
            status = status
        )
    }

    fun previewIntervalLabel(
        card: FlashcardEntity,
        rating: SrsRating,
        settings: UserSettings,
        now: Long = System.currentTimeMillis()
    ): String {
        val simulated = applyRating(card, rating, settings, now)
        val deltaMs = max(60_000L, simulated.nextReviewAt - now)
        val minutes = (deltaMs / MINUTE_MS).toInt()
        return when {
            minutes < 60 -> "${minutes}m"
            minutes < 60 * 24 -> "${minutes / 60}h"
            else -> {
                val days = max(1, (deltaMs.toDouble() / DAY_MS).roundToInt())
                if (days >= 30) "${days / 30}mo" else "${days}d"
            }
        }
    }
}
