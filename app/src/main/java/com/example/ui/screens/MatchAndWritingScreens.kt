package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.FlashcardEntity
import com.example.data.model.StudyModeType
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SetSelectorChipRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.ImportExportParser
import kotlinx.coroutines.delay
import java.util.Locale

private enum class MatchDifficulty(val label: String, val pairs: Int) {
    EASY("Easy (4)", 4),
    MEDIUM("Medium (6)", 6),
    HARD("Hard (8)", 8)
}

private data class MatchTile(
    val tileId: String,
    val cardId: String,
    val text: String,
    val isEnglish: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchGameScreen(
    state: LexiUiState,
    onSelectSet: (String?) -> Unit,
    onSaveMatchRecord: (String, String, Long, Int) -> Unit,
    onRecordAttempt: (FlashcardEntity, Boolean, StudyModeType, Long) -> Unit
) {
    var difficulty by remember { mutableStateOf(MatchDifficulty.EASY) }
    var roundSeed by remember { mutableIntStateOf(0) }

    val pool = remember(state.cards, state.selectedSetIdForMode) {
        if (state.selectedSetIdForMode == null) state.cards
        else state.cards.filter { it.setId == state.selectedSetIdForMode }
    }

    var tiles by remember { mutableStateOf<List<MatchTile>>(emptyList()) }
    var matchedCardIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTile by remember { mutableStateOf<MatchTile?>(null) }
    var errorTileIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var greenFlashCardId by remember { mutableStateOf<String?>(null) }

    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var isRunning by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedSetIdForMode, difficulty, roundSeed, pool.size) {
        val chosen = mutableListOf<FlashcardEntity>()
        val usedWords = mutableSetOf<String>()
        val usedTranslations = mutableSetOf<String>()
        for (card in pool.shuffled()) {
            if (chosen.size >= difficulty.pairs) break
            val wKey = card.word.trim().lowercase()
            val tKey = card.translation.trim().lowercase()
            if (usedWords.add(wKey) && usedTranslations.add(tKey)) {
                chosen.add(card)
            }
        }
        val newTiles = chosen.flatMap { c ->
            listOf(
                MatchTile("en_${c.id}", c.id, c.word, isEnglish = true),
                MatchTile("uz_${c.id}", c.id, c.translation, isEnglish = false)
            )
        }.shuffled()
        tiles = newTiles
        matchedCardIds = emptySet()
        selectedTile = null
        errorTileIds = emptySet()
        greenFlashCardId = null
        score = 0
        streak = 0
        elapsedMs = 0L
        isFinished = false
        isRunning = chosen.isNotEmpty()
    }

    LaunchedEffect(isRunning, isFinished) {
        while (isRunning && !isFinished) {
            delay(100L)
            elapsedMs += 100L
        }
    }

    LaunchedEffect(errorTileIds) {
        if (errorTileIds.isNotEmpty()) {
            delay(450L)
            errorTileIds = emptySet()
        }
    }

    LaunchedEffect(greenFlashCardId) {
        if (greenFlashCardId != null) {
            delay(300L)
            greenFlashCardId = null
        }
    }

    val recordKey = "${state.selectedSetIdForMode ?: "ALL"}_${difficulty.name}"
    val bestRecord = state.matchRecords.firstOrNull { it.id == recordKey }

    fun handleTileClick(tile: MatchTile) {
        if (tile.cardId in matchedCardIds || isFinished) return
        val first = selectedTile
        if (first == null) {
            selectedTile = tile
            return
        }
        if (first.tileId == tile.tileId) {
            selectedTile = null
            return
        }
        if (first.cardId == tile.cardId && first.isEnglish != tile.isEnglish) {
            // Correct match!
            streak++
            score += 100 + (streak * 20)
            greenFlashCardId = tile.cardId
            val newMatched = matchedCardIds + tile.cardId
            matchedCardIds = newMatched
            selectedTile = null
            pool.firstOrNull { it.id == tile.cardId }?.let { card ->
                onRecordAttempt(card, true, StudyModeType.MATCH, 0L)
            }
            val totalPairsInBoard = tiles.map { it.cardId }.distinct().size
            if (newMatched.size >= totalPairsInBoard && totalPairsInBoard > 0) {
                isFinished = true
                isRunning = false
                val timeBonus = ((60_000L - elapsedMs).coerceAtLeast(0L) / 200L).toInt()
                val finalScore = score + timeBonus
                score = finalScore
                onSaveMatchRecord(state.selectedSetIdForMode ?: "ALL", difficulty.name, elapsedMs, finalScore)
            }
        } else {
            // Mismatch
            streak = 0
            score = (score - 25).coerceAtLeast(0)
            errorTileIds = setOf(first.tileId, tile.tileId)
            selectedTile = null
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SetSelectorChipRow(
                sets = state.sets,
                selectedSetId = state.selectedSetIdForMode,
                onSelectSet = onSelectSet
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MatchDifficulty.entries.forEach { d ->
                        FilterChip(
                            selected = difficulty == d,
                            onClick = { difficulty = d },
                            label = { Text(d.label) },
                            modifier = Modifier.testTag("match_diff_${d.name}")
                        )
                    }
                }
                OutlinedButton(
                    onClick = { roundSeed++ },
                    modifier = Modifier.testTag("match_restart_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Restart")
                }
            }

            // Stats Strip
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = String.format(Locale.US, "%.1fs", elapsedMs / 1000.0),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text("Score: $score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = LocalSemanticColors.current.warning)
                        Text("${streak}x", style = MaterialTheme.typography.titleMedium)
                    }
                    if (bestRecord != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = LocalSemanticColors.current.success)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("${bestRecord.bestScore}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (pool.size < 4) {
                EmptyStateView(
                    title = "Add at least 4 words to play Match",
                    subtitle = "Select a set with 4 or more flashcards to unlock the matching board."
                )
            } else if (isFinished) {
                val semantic = LocalSemanticColors.current
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = "Finished",
                            tint = semantic.warning,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("All Pairs Matched!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Time: ${String.format(Locale.US, "%.1fs", elapsedMs / 1000.0)} • Final Score: $score",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { roundSeed++ }, modifier = Modifier.testTag("match_play_again")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Again")
                        }
                    }
                }
            } else {
                val semantic = LocalSemanticColors.current
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cols = if (maxWidth >= 600.dp) 4 else 2
                    val rows = tiles.chunked(cols)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowTiles.forEach { tile ->
                                    val isMatched = tile.cardId in matchedCardIds
                                    val isSelected = selectedTile?.tileId == tile.tileId
                                    val isError = tile.tileId in errorTileIds
                                    val targetBg = when {
                                        isMatched -> semantic.successContainer.copy(alpha = 0.45f)
                                        isError -> MaterialTheme.colorScheme.errorContainer
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                    val animBg by animateColorAsState(targetValue = targetBg, label = "tile_bg_${tile.tileId}")
                                    val borderColor = when {
                                        isMatched -> semantic.success
                                        isError -> MaterialTheme.colorScheme.error
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(84.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(enabled = !isMatched) { handleTileClick(tile) }
                                            .testTag("match_tile_${tile.tileId}"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = animBg),
                                        border = BorderStroke(if (isSelected || isError || isMatched) 2.dp else 1.dp, borderColor)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tile.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (tile.isEnglish) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (isMatched) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.onSurface,
                                                textAlign = TextAlign.Center,
                                                maxLines = 3
                                            )
                                        }
                                    }
                                }
                                repeat(cols - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WritingPracticeScreen(
    state: LexiUiState,
    onSelectSet: (String?) -> Unit,
    onUpdateTolerance: (Int) -> Unit,
    onRecordAttempt: (FlashcardEntity, Boolean, StudyModeType, Long) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    val pool = remember(state.cards, state.selectedSetIdForMode) {
        if (state.selectedSetIdForMode == null) state.cards
        else state.cards.filter { it.setId == state.selectedSetIdForMode }
    }

    val queue = remember { mutableStateListOf<FlashcardEntity>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var typedAnswer by remember { mutableStateOf("") }
    var resultCorrect by remember { mutableStateOf<Boolean?>(null) }
    var hintRevealedCount by remember { mutableIntStateOf(0) }
    var sessionSeed by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var shownAtMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.selectedSetIdForMode, sessionSeed, pool.size) {
        queue.clear()
        queue.addAll(pool.shuffled().take(20))
        currentIndex = 0
        typedAnswer = ""
        resultCorrect = null
        hintRevealedCount = 0
        correctCount = 0
        shownAtMs = System.currentTimeMillis()
    }

    val currentCard = queue.getOrNull(currentIndex)

    fun checkAnswer() {
        val card = currentCard ?: return
        if (resultCorrect != null) return
        val dist = ImportExportParser.levenshteinDistance(typedAnswer, card.word)
        val ok = dist <= state.settings.spellingTolerance
        resultCorrect = ok
        val elapsed = System.currentTimeMillis() - shownAtMs
        onRecordAttempt(card, ok, StudyModeType.WRITING, elapsed)
        if (ok) {
            correctCount++
            onSpeak(card.word, false)
        } else {
            val reinsertAt = (currentIndex + 3).coerceAtMost(queue.size)
            queue.add(reinsertAt, card)
        }
    }

    fun nextCard() {
        currentIndex++
        typedAnswer = ""
        resultCorrect = null
        hintRevealedCount = 0
        shownAtMs = System.currentTimeMillis()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SetSelectorChipRow(
                sets = state.sets,
                selectedSetId = state.selectedSetIdForMode,
                onSelectSet = onSelectSet
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Spelling Tolerance:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Exact", 1 to "1 typo", 2 to "2 typos").forEach { (tol, lbl) ->
                        FilterChip(
                            selected = state.settings.spellingTolerance == tol,
                            onClick = { onUpdateTolerance(tol) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }

            if (pool.isEmpty()) {
                EmptyStateView(
                    title = "No cards available for Writing Practice",
                    subtitle = "Create or select a set with flashcards first."
                )
            } else if (currentCard == null) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Complete",
                            tint = LocalSemanticColors.current.success,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Writing Practice Complete!", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "You mastered $correctCount words in this session.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { sessionSeed++ }, modifier = Modifier.testTag("writing_restart_btn")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Practice Again")
                        }
                    }
                }
            } else {
                Text(
                    text = "Word ${currentIndex + 1} / ${queue.size}",
                    style = MaterialTheme.typography.titleSmall
                )
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / queue.size.coerceAtLeast(1).toFloat()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Write the English word for:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = currentCard.translation,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (currentCard.definition.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = currentCard.definition,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onSpeak(currentCard.word, false) },
                                modifier = Modifier.testTag("writing_listen_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Dictation")
                            }
                            OutlinedButton(
                                onClick = { onSpeak(currentCard.word, true) },
                                modifier = Modifier.testTag("writing_listen_slow_btn")
                            ) {
                                Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Slow")
                            }
                        }
                        if (hintRevealedCount > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val prefix = currentCard.word.take(hintRevealedCount)
                            val mask = "_ ".repeat((currentCard.word.length - hintRevealedCount).coerceAtLeast(0))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Hint: $prefix$mask",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = typedAnswer,
                    onValueChange = { typedAnswer = it },
                    label = { Text("English word") },
                    singleLine = true,
                    enabled = resultCorrect == null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (typedAnswer.isNotBlank() && resultCorrect == null) checkAnswer()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("writing_input")
                )

                if (resultCorrect == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (hintRevealedCount < currentCard.word.length) hintRevealedCount++
                            },
                            modifier = Modifier.testTag("writing_hint_btn")
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hint")
                        }
                        Button(
                            onClick = { checkAnswer() },
                            enabled = typedAnswer.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("writing_check_btn")
                        ) {
                            Text("Check Answer")
                        }
                    }
                } else {
                    val semantic = LocalSemanticColors.current
                    val ok = resultCorrect == true
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (ok) semantic.successContainer else MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (ok) "Correct!" else "Incorrect — repeats soon",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(onClick = { onSpeak(currentCard.word, false) }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Speak")
                                }
                            }
                            Text(
                                text = "Answer: ${currentCard.word}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (currentCard.example.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${currentCard.example}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { nextCard() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("writing_next_btn")
                            ) {
                                Text("Next Word")
                            }
                        }
                    }
                }
            }
        }
    }
}
