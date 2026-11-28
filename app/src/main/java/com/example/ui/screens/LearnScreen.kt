package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

private enum class LearnQuestionKind {
    EN_TO_UZ_MC,
    UZ_TO_EN_MC,
    TYPE_ANSWER,
    FILL_BLANK,
    LISTEN_IDENTIFY
}

private data class LearnPrompt(
    val card: FlashcardEntity,
    val kind: LearnQuestionKind,
    val promptText: String,
    val hintText: String,
    val choices: List<String>,
    val expectedAnswer: String
)

@Composable
fun LearnScreen(
    state: LexiUiState,
    onSelectSet: (String?) -> Unit,
    onRecordAttempt: (FlashcardEntity, Boolean, StudyModeType, Long) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    val pool = remember(state.cards, state.selectedSetIdForMode) {
        if (state.selectedSetIdForMode == null) state.cards
        else state.cards.filter { it.setId == state.selectedSetIdForMode }
    }

    val queue = remember { mutableStateListOf<FlashcardEntity>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var masteredInSession by remember { mutableIntStateOf(0) }
    var totalAttempts by remember { mutableIntStateOf(0) }
    var correctAttempts by remember { mutableIntStateOf(0) }
    var sessionSeed by remember { mutableIntStateOf(0) }

    var typedInput by remember { mutableStateOf("") }
    var selectedChoice by remember { mutableStateOf<String?>(null) }
    var feedbackCorrect by remember { mutableStateOf<Boolean?>(null) }
    var questionShownAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.selectedSetIdForMode, sessionSeed, pool.size) {
        queue.clear()
        queue.addAll(pool.sortedBy { it.repetitions }.take(15).shuffled())
        currentIndex = 0
        masteredInSession = 0
        totalAttempts = 0
        correctAttempts = 0
        typedInput = ""
        selectedChoice = null
        feedbackCorrect = null
        questionShownAt = System.currentTimeMillis()
    }

    val currentCard = queue.getOrNull(currentIndex)
    val currentPrompt = remember(currentCard?.id, currentIndex, pool) {
        currentCard?.let { card ->
            buildLearnPrompt(card, pool, state.cards, indexSeed = currentIndex)
        }
    }

    LaunchedEffect(currentPrompt?.card?.id, currentPrompt?.kind) {
        if (currentPrompt?.kind == LearnQuestionKind.LISTEN_IDENTIFY) {
            onSpeak(currentPrompt.card.word, false)
        }
    }

    fun submitAnswer(answer: String) {
        val prompt = currentPrompt ?: return
        if (feedbackCorrect != null) return
        val elapsed = System.currentTimeMillis() - questionShownAt
        val isCorrect = when (prompt.kind) {
            LearnQuestionKind.EN_TO_UZ_MC, LearnQuestionKind.UZ_TO_EN_MC, LearnQuestionKind.LISTEN_IDENTIFY ->
                answer.equals(prompt.expectedAnswer, ignoreCase = true)
            LearnQuestionKind.TYPE_ANSWER, LearnQuestionKind.FILL_BLANK ->
                ImportExportParser.levenshteinDistance(answer, prompt.expectedAnswer) <= state.settings.spellingTolerance
        }
        feedbackCorrect = isCorrect
        totalAttempts++
        if (isCorrect) {
            correctAttempts++
            masteredInSession++
        } else {
            // Re-queue wrong answer later in this session
            val reinsertAt = (currentIndex + 3).coerceAtMost(queue.size)
            queue.add(reinsertAt, prompt.card)
        }
        onRecordAttempt(prompt.card, isCorrect, StudyModeType.LEARN, elapsed)
    }

    fun advance() {
        currentIndex++
        typedInput = ""
        selectedChoice = null
        feedbackCorrect = null
        questionShownAt = System.currentTimeMillis()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SetSelectorChipRow(
                sets = state.sets,
                selectedSetId = state.selectedSetIdForMode,
                onSelectSet = onSelectSet
            )

            if (pool.size < 2) {
                EmptyStateView(
                    title = "Add at least 2 words to start Learn Mode",
                    subtitle = "Learn Mode adapts question types using multiple choice, fill-in-the-blank, listening, and written recall."
                )
            } else if (currentPrompt == null) {
                val accuracy = if (totalAttempts == 0) 100 else (correctAttempts * 100) / totalAttempts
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
                            contentDescription = "Completed",
                            tint = LocalSemanticColors.current.success,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Learn Round Complete!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Accuracy: $accuracy% • $correctAttempts / $totalAttempts correct",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { sessionSeed++ }, modifier = Modifier.testTag("learn_restart_btn")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Practice Another Round")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Question ${currentIndex + 1} / ${queue.size}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        val badge = when (currentPrompt.kind) {
                            LearnQuestionKind.EN_TO_UZ_MC -> "English → Uzbek"
                            LearnQuestionKind.UZ_TO_EN_MC -> "Uzbek → English"
                            LearnQuestionKind.TYPE_ANSWER -> "Active Typing"
                            LearnQuestionKind.FILL_BLANK -> "Fill in the Blank"
                            LearnQuestionKind.LISTEN_IDENTIFY -> "Listen & Identify"
                        }
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / queue.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = currentPrompt.hintText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (currentPrompt.kind == LearnQuestionKind.LISTEN_IDENTIFY) {
                            Button(
                                onClick = { onSpeak(currentPrompt.card.word, false) },
                                modifier = Modifier.testTag("learn_listen_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play Pronunciation")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { onSpeak(currentPrompt.card.word, true) }) {
                                Text("Play Slowly")
                            }
                        } else {
                            Text(
                                text = currentPrompt.promptText,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            if (currentPrompt.kind == LearnQuestionKind.EN_TO_UZ_MC) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = { onSpeak(currentPrompt.card.word, false) }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Listen")
                                }
                            }
                        }
                    }
                }

                // Input / Choices
                val semantic = LocalSemanticColors.current
                when (currentPrompt.kind) {
                    LearnQuestionKind.EN_TO_UZ_MC,
                    LearnQuestionKind.UZ_TO_EN_MC,
                    LearnQuestionKind.LISTEN_IDENTIFY -> {
                        currentPrompt.choices.forEachIndexed { idx, choice ->
                            val isSelected = selectedChoice == choice
                            val isExpected = choice.equals(currentPrompt.expectedAnswer, ignoreCase = true)
                            val containerColor = when {
                                feedbackCorrect == null -> MaterialTheme.colorScheme.surface
                                isExpected -> semantic.successContainer
                                isSelected && feedbackCorrect == false -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                            Card(
                                onClick = {
                                    if (feedbackCorrect == null) {
                                        selectedChoice = choice
                                        submitAnswer(choice)
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = containerColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("learn_choice_$idx")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}. $choice",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    LearnQuestionKind.TYPE_ANSWER, LearnQuestionKind.FILL_BLANK -> {
                        OutlinedTextField(
                            value = typedInput,
                            onValueChange = { typedInput = it },
                            label = { Text("Type the English word") },
                            singleLine = true,
                            enabled = feedbackCorrect == null,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (typedInput.isNotBlank() && feedbackCorrect == null) {
                                        submitAnswer(typedInput)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("learn_type_input")
                        )
                        if (feedbackCorrect == null) {
                            Button(
                                onClick = { submitAnswer(typedInput) },
                                enabled = typedInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("learn_submit_typed")
                            ) {
                                Text("Check Answer")
                            }
                        }
                    }
                }

                // Feedback & Explanation card
                feedbackCorrect?.let { correct ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (correct) semantic.successContainer else MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (correct) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = if (correct) semantic.success else MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (correct) "Correct!" else "Incorrect — this word will reappear soon",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${currentPrompt.card.word} — ${currentPrompt.card.translation}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (currentPrompt.card.definition.isNotBlank()) {
                                Text(
                                    text = currentPrompt.card.definition,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (currentPrompt.card.example.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "\"${currentPrompt.card.example}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { advance() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("learn_continue_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (correct) semantic.success else MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text("Continue")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildLearnPrompt(
    card: FlashcardEntity,
    pool: List<FlashcardEntity>,
    allCards: List<FlashcardEntity>,
    indexSeed: Int
): LearnPrompt {
    val availableKinds = mutableListOf(
        LearnQuestionKind.EN_TO_UZ_MC,
        LearnQuestionKind.UZ_TO_EN_MC,
        LearnQuestionKind.TYPE_ANSWER,
        LearnQuestionKind.LISTEN_IDENTIFY
    )
    if (card.example.contains(card.word, ignoreCase = true)) {
        availableKinds.add(LearnQuestionKind.FILL_BLANK)
    }
    val kind = availableKinds[(indexSeed + card.reviewCount) % availableKinds.size]
    val distractorSource = (pool + allCards).distinctBy { it.id }.filter { it.id != card.id }

    return when (kind) {
        LearnQuestionKind.EN_TO_UZ_MC -> {
            val distractors = distractorSource.map { it.translation }
                .filter { !it.equals(card.translation, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3)
            LearnPrompt(
                card = card,
                kind = kind,
                promptText = card.word,
                hintText = "Choose the Uzbek translation",
                choices = (distractors + card.translation).shuffled(),
                expectedAnswer = card.translation
            )
        }
        LearnQuestionKind.UZ_TO_EN_MC -> {
            val distractors = distractorSource.map { it.word }
                .filter { !it.equals(card.word, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3)
            LearnPrompt(
                card = card,
                kind = kind,
                promptText = card.translation,
                hintText = "Choose the English word",
                choices = (distractors + card.word).shuffled(),
                expectedAnswer = card.word
            )
        }
        LearnQuestionKind.LISTEN_IDENTIFY -> {
            val distractors = distractorSource.map { it.translation }
                .filter { !it.equals(card.translation, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3)
            LearnPrompt(
                card = card,
                kind = kind,
                promptText = "",
                hintText = "Listen carefully and choose the Uzbek meaning",
                choices = (distractors + card.translation).shuffled(),
                expectedAnswer = card.translation
            )
        }
        LearnQuestionKind.FILL_BLANK -> {
            val regex = Regex(Regex.escape(card.word), RegexOption.IGNORE_CASE)
            val blanked = card.example.replace(regex, "_____")
            LearnPrompt(
                card = card,
                kind = kind,
                promptText = "$blanked\n(${card.translation})",
                hintText = "Fill in the missing English word",
                choices = emptyList(),
                expectedAnswer = card.word
            )
        }
        LearnQuestionKind.TYPE_ANSWER -> {
            LearnPrompt(
                card = card,
                kind = kind,
                promptText = card.translation,
                hintText = "Type the matching English word",
                choices = emptyList(),
                expectedAnswer = card.word
            )
        }
    }
}
