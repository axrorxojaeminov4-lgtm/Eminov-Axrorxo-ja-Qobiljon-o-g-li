package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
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

enum class TestQuestionType(val label: String) {
    MULTIPLE_CHOICE("Multiple Choice"),
    WRITTEN("Written"),
    MATCHING("Matching"),
    TRUE_FALSE("True / False"),
    FILL_BLANK("Fill in Blank"),
    LISTENING("Listening")
}

enum class TestDirection(val label: String) {
    EN_TO_UZ("EN → UZ"),
    UZ_TO_EN("UZ → EN"),
    MIXED("Mixed")
}

private enum class TestPhase { CONFIG, RUNNING, RESULTS }

private data class TestMatchPair(
    val cardId: String,
    val word: String,
    val translation: String
)

private data class TestQuestion(
    val id: String,
    val card: FlashcardEntity,
    val type: TestQuestionType,
    val prompt: String,
    val subtitle: String,
    val choices: List<String> = emptyList(),
    val expected: String,
    val tfStatementPair: Pair<String, Boolean>? = null,
    val matchPairs: List<TestMatchPair> = emptyList()
)

private data class TestAnswerResult(
    val question: TestQuestion,
    val userAnswer: String,
    val isCorrect: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestScreen(
    state: LexiUiState,
    onSelectSet: (String?) -> Unit,
    onRecordAttempt: (FlashcardEntity, Boolean, StudyModeType, Long) -> Unit,
    onSpeak: (String, Boolean) -> Unit
) {
    var phase by remember { mutableStateOf(TestPhase.CONFIG) }
    var questionCountOpt by remember { mutableIntStateOf(10) } // 0 = All
    var selectedTypes by remember {
        mutableStateOf(setOf(TestQuestionType.MULTIPLE_CHOICE, TestQuestionType.WRITTEN, TestQuestionType.TRUE_FALSE))
    }
    var direction by remember { mutableStateOf(TestDirection.EN_TO_UZ) }
    var randomizeQuestions by remember { mutableStateOf(true) }
    var randomizeChoices by remember { mutableStateOf(true) }
    var timeLimitMinutes by remember { mutableIntStateOf(0) } // 0 = No limit
    var showImmediateResult by remember { mutableStateOf(true) }

    var questions by remember { mutableStateOf<List<TestQuestion>>(emptyList()) }
    var qIndex by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<TestAnswerResult>>(emptyList()) }
    var testStartedAt by remember { mutableLongStateOf(0L) }
    var questionShownAtMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var remainingSeconds by remember { mutableIntStateOf(0) }

    var writtenInput by remember { mutableStateOf("") }
    var immediateFeedback by remember { mutableStateOf<TestAnswerResult?>(null) }
    var showReviewMistakes by remember { mutableStateOf(false) }

    // Matching question sub-state (keyed by cardId so identical translations never collide)
    var selectedLeftCardId by remember { mutableStateOf<String?>(null) }
    var matchedCardIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var matchMistakeCount by remember { mutableIntStateOf(0) }

    val pool = remember(state.cards, state.selectedSetIdForMode) {
        if (state.selectedSetIdForMode == null) state.cards
        else state.cards.filter { it.setId == state.selectedSetIdForMode }
    }

    LaunchedEffect(phase) {
        if (phase == TestPhase.RUNNING) {
            while (phase == TestPhase.RUNNING) {
                delay(1000L)
                elapsedSeconds++
                if (timeLimitMinutes > 0) {
                    remainingSeconds--
                    if (remainingSeconds <= 0) {
                        phase = TestPhase.RESULTS
                    }
                }
            }
        }
    }

    val activeQuestion = if (phase == TestPhase.RUNNING) questions.getOrNull(qIndex) else null
    LaunchedEffect(phase, activeQuestion?.id) {
        if (phase == TestPhase.RUNNING && activeQuestion?.type == TestQuestionType.LISTENING) {
            onSpeak(activeQuestion.card.word, false)
        }
    }

    fun startTest(customCards: List<FlashcardEntity>? = null) {
        val source = customCards ?: pool
        if (source.isEmpty()) return
        val ordered = if (randomizeQuestions) source.shuffled() else source
        val limit = if (questionCountOpt <= 0) ordered.size else questionCountOpt.coerceAtMost(ordered.size)
        val chosen = ordered.take(limit)
        val types = selectedTypes.ifEmpty { setOf(TestQuestionType.MULTIPLE_CHOICE) }.toList()

        questions = chosen.mapIndexed { idx, card ->
            val t = types[idx % types.size]
            val dir = when (direction) {
                TestDirection.MIXED -> if (idx % 2 == 0) TestDirection.EN_TO_UZ else TestDirection.UZ_TO_EN
                else -> direction
            }
            buildTestQuestion(
                index = idx,
                card = card,
                type = t,
                direction = dir,
                allPool = (pool + state.cards).distinctBy { it.id },
                randomizeChoices = randomizeChoices
            )
        }
        qIndex = 0
        results = emptyList()
        writtenInput = ""
        immediateFeedback = null
        selectedLeftCardId = null
        matchedCardIds = emptySet()
        matchMistakeCount = 0
        elapsedSeconds = 0
        remainingSeconds = timeLimitMinutes * 60
        val nowMs = System.currentTimeMillis()
        testStartedAt = nowMs
        questionShownAtMs = nowMs
        showReviewMistakes = false
        phase = TestPhase.RUNNING
    }

    fun submitAnswer(question: TestQuestion, answer: String, isCorrect: Boolean) {
        val res = TestAnswerResult(question = question, userAnswer = answer, isCorrect = isCorrect)
        results = results + res
        val responseMs = (System.currentTimeMillis() - questionShownAtMs).coerceAtLeast(0L)
        onRecordAttempt(question.card, isCorrect, StudyModeType.TEST, responseMs)
        if (showImmediateResult) {
            immediateFeedback = res
        } else {
            writtenInput = ""
            selectedLeftCardId = null
            matchedCardIds = emptySet()
            matchMistakeCount = 0
            questionShownAtMs = System.currentTimeMillis()
            if (qIndex < questions.lastIndex) qIndex++ else phase = TestPhase.RESULTS
        }
    }

    fun goNextAfterFeedback() {
        immediateFeedback = null
        writtenInput = ""
        selectedLeftCardId = null
        matchedCardIds = emptySet()
        matchMistakeCount = 0
        questionShownAtMs = System.currentTimeMillis()
        if (qIndex < questions.lastIndex) qIndex++ else phase = TestPhase.RESULTS
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 800.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (phase) {
                TestPhase.CONFIG -> {
                    SetSelectorChipRow(
                        sets = state.sets,
                        selectedSetId = state.selectedSetIdForMode,
                        onSelectSet = onSelectSet
                    )

                    if (pool.size < 2) {
                        EmptyStateView(
                            title = "Need at least 2 cards for a Test",
                            subtitle = "Select a set with more cards or add vocabulary first."
                        )
                    } else {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Configure Test", style = MaterialTheme.typography.headlineMedium)

                                Text("Number of Questions", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(10 to "10", 20 to "20", 50 to "50", 0 to "All (${pool.size})").forEach { (count, lbl) ->
                                        FilterChip(
                                            selected = questionCountOpt == count,
                                            onClick = { questionCountOpt = count },
                                            label = { Text(lbl) },
                                            modifier = Modifier.testTag("test_count_$count")
                                        )
                                    }
                                }

                                Text("Question Types", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TestQuestionType.entries.forEach { t ->
                                        val isSel = t in selectedTypes
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                selectedTypes = if (isSel && selectedTypes.size > 1) {
                                                    selectedTypes - t
                                                } else {
                                                    selectedTypes + t
                                                }
                                            },
                                            label = { Text(t.label) }
                                        )
                                    }
                                }

                                Text("Language Direction", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TestDirection.entries.forEach { d ->
                                        FilterChip(
                                            selected = direction == d,
                                            onClick = { direction = d },
                                            label = { Text(d.label) }
                                        )
                                    }
                                }

                                Text("Time Limit", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(0 to "No Limit", 3 to "3 min", 5 to "5 min", 10 to "10 min").forEach { (mins, lbl) ->
                                        FilterChip(
                                            selected = timeLimitMinutes == mins,
                                            onClick = { timeLimitMinutes = mins },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Randomize questions", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = randomizeQuestions, onCheckedChange = { randomizeQuestions = it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Randomize answer choices", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = randomizeChoices, onCheckedChange = { randomizeChoices = it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Show results immediately", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = showImmediateResult, onCheckedChange = { showImmediateResult = it })
                                }

                                Button(
                                    onClick = { startTest() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("start_test_btn")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Start Test")
                                }
                            }
                        }
                    }
                }

                TestPhase.RUNNING -> {
                    val q = questions.getOrNull(qIndex) ?: return@Column
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Question ${qIndex + 1} / ${questions.size}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            val sec = if (timeLimitMinutes > 0) remainingSeconds else elapsedSeconds
                            Text(
                                text = "%02d:%02d".format(sec / 60, sec % 60),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { ((qIndex + 1).toFloat() / questions.size.coerceAtLeast(1).toFloat()) },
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
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = q.type.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = q.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (q.type == TestQuestionType.LISTENING) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = { onSpeak(q.card.word, false) }) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Play Audio")
                                    }
                                    OutlinedButton(onClick = { onSpeak(q.card.word, true) }) {
                                        Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Slow")
                                    }
                                }
                            } else {
                                Text(
                                    text = q.prompt,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (immediateFeedback == null) {
                        when (q.type) {
                            TestQuestionType.MULTIPLE_CHOICE,
                            TestQuestionType.TRUE_FALSE,
                            TestQuestionType.LISTENING -> {
                                q.choices.forEachIndexed { idx, choice ->
                                    Card(
                                        onClick = {
                                            submitAnswer(q, choice, choice.equals(q.expected, ignoreCase = true))
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("test_choice_$idx")
                                    ) {
                                        Text(
                                            text = choice,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            }

                            TestQuestionType.WRITTEN, TestQuestionType.FILL_BLANK -> {
                                val submitWritten = {
                                    if (writtenInput.isNotBlank()) {
                                        val ok = ImportExportParser.levenshteinDistance(
                                            writtenInput,
                                            q.expected
                                        ) <= state.settings.spellingTolerance
                                        submitAnswer(q, writtenInput.trim(), ok)
                                    }
                                }
                                OutlinedTextField(
                                    value = writtenInput,
                                    onValueChange = { writtenInput = it },
                                    label = { Text("Type your answer") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitWritten() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("test_written_input")
                                )
                                Button(
                                    onClick = submitWritten,
                                    enabled = writtenInput.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("test_written_submit")
                                ) {
                                    Text("Submit Answer")
                                }
                            }

                            TestQuestionType.MATCHING -> {
                                val rightList = remember(q.id) { q.matchPairs.shuffled() }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        q.matchPairs.forEach { pair ->
                                            val done = pair.cardId in matchedCardIds
                                            val sel = selectedLeftCardId == pair.cardId
                                            Card(
                                                onClick = { if (!done) selectedLeftCardId = pair.cardId },
                                                colors = CardDefaults.cardColors(
                                                    containerColor = when {
                                                        done -> LocalSemanticColors.current.successContainer
                                                        sel -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> MaterialTheme.colorScheme.surface
                                                    }
                                                )
                                            ) {
                                                Text(
                                                    text = pair.word,
                                                    modifier = Modifier.padding(12.dp),
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rightList.forEach { rightPair ->
                                            val done = rightPair.cardId in matchedCardIds
                                            Card(
                                                onClick = {
                                                    val leftId = selectedLeftCardId
                                                    if (!done && leftId != null) {
                                                        val leftPair = q.matchPairs.firstOrNull { it.cardId == leftId }
                                                        val isExactOrEquivalent = leftId == rightPair.cardId ||
                                                            (leftPair != null && leftPair.translation.equals(rightPair.translation, ignoreCase = true))
                                                        if (isExactOrEquivalent) {
                                                            matchedCardIds = matchedCardIds + rightPair.cardId
                                                            selectedLeftCardId = null
                                                            if (matchedCardIds.size == q.matchPairs.size) {
                                                                submitAnswer(
                                                                    q,
                                                                    "Matched ${q.matchPairs.size} pairs",
                                                                    matchMistakeCount == 0
                                                                )
                                                            }
                                                        } else {
                                                            matchMistakeCount++
                                                            selectedLeftCardId = null
                                                        }
                                                    }
                                                },
                                                colors = CardDefaults.cardColors(
                                                    containerColor = if (done) LocalSemanticColors.current.successContainer
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                            ) {
                                                Text(
                                                    text = rightPair.translation,
                                                    modifier = Modifier.padding(12.dp),
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val fb = immediateFeedback!!
                        val semantic = LocalSemanticColors.current
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (fb.isCorrect) semantic.successContainer else MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = if (fb.isCorrect) "Correct!" else "Incorrect — Answer: ${fb.question.expected}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { goNextAfterFeedback() },
                                    modifier = Modifier.fillMaxWidth().testTag("test_next_btn")
                                ) {
                                    Text(if (qIndex < questions.lastIndex) "Next Question" else "Finish Test")
                                }
                            }
                        }
                    }
                }

                TestPhase.RESULTS -> {
                    val total = results.size.coerceAtLeast(1)
                    val correctCount = results.count { it.isCorrect }
                    val incorrectList = results.filter { !it.isCorrect }
                    val pct = (correctCount * 100) / total
                    val semantic = LocalSemanticColors.current

                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Test Results", style = MaterialTheme.typography.headlineMedium)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.displayLarge,
                                color = if (pct >= 70) semantic.success else semantic.warning,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Score: $correctCount / ${results.size} • Time: %02d:%02d".format(
                                    elapsedSeconds / 60,
                                    elapsedSeconds % 60
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Correct: $correctCount • Incorrect: ${incorrectList.size}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (incorrectList.isNotEmpty()) {
                                    Button(
                                        onClick = { startTest(incorrectList.map { it.question.card }.distinctBy { it.id }) },
                                        modifier = Modifier.testTag("test_retry_incorrect")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry Incorrect (${incorrectList.size})")
                                    }
                                    OutlinedButton(
                                        onClick = { showReviewMistakes = !showReviewMistakes },
                                        modifier = Modifier.testTag("test_review_mistakes")
                                    ) {
                                        Text(if (showReviewMistakes) "Hide Mistakes" else "Review Mistakes")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { phase = TestPhase.CONFIG },
                                    modifier = Modifier.testTag("test_new_config")
                                ) {
                                    Text("New Test")
                                }
                            }
                        }
                    }

                    if (incorrectList.isNotEmpty()) {
                        Text("Weak Vocabulary", style = MaterialTheme.typography.titleLarge)
                        incorrectList.forEach { miss ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${miss.question.card.word} — ${miss.question.card.translation}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (showReviewMistakes) {
                                            Text(
                                                text = "Your answer: ${miss.userAnswer.ifBlank { "(blank)" }} • Expected: ${miss.question.expected}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildTestQuestion(
    index: Int,
    card: FlashcardEntity,
    type: TestQuestionType,
    direction: TestDirection,
    allPool: List<FlashcardEntity>,
    randomizeChoices: Boolean
): TestQuestion {
    val others = allPool.filter { it.id != card.id }
    val enToUz = direction != TestDirection.UZ_TO_EN

    return when (type) {
        TestQuestionType.MULTIPLE_CHOICE -> {
            val prompt = if (enToUz) card.word else card.translation
            val expected = if (enToUz) card.translation else card.word
            val distractors = others.map { if (enToUz) it.translation else it.word }
                .filter { !it.equals(expected, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3)
            val rawChoices = distractors + expected
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = prompt,
                subtitle = if (enToUz) "Select the Uzbek translation" else "Select the English word",
                choices = if (randomizeChoices) rawChoices.shuffled() else rawChoices,
                expected = expected
            )
        }
        TestQuestionType.WRITTEN -> {
            val prompt = if (enToUz) card.word else card.translation
            val expected = if (enToUz) card.translation else card.word
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = prompt,
                subtitle = if (enToUz) "Type the Uzbek translation" else "Type the English word",
                expected = expected
            )
        }
        TestQuestionType.TRUE_FALSE -> {
            val falseCandidates = others.filter { !it.translation.equals(card.translation, ignoreCase = true) }
            val isTrue = index % 2 == 0 || falseCandidates.isEmpty()
            val shownTrans = if (isTrue) card.translation else falseCandidates.random().translation
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = "${card.word}  =  $shownTrans",
                subtitle = "Is this translation pair accurate?",
                choices = listOf("True", "False"),
                expected = if (isTrue) "True" else "False"
            )
        }
        TestQuestionType.FILL_BLANK -> {
            val hasWord = card.example.contains(card.word, ignoreCase = true)
            val prompt = if (hasWord) {
                card.example.replace(Regex(Regex.escape(card.word), RegexOption.IGNORE_CASE), "_____") +
                    "\n(${card.translation})"
            } else {
                card.definition.ifBlank { card.translation }
            }
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = prompt,
                subtitle = "Fill in the English word",
                expected = card.word
            )
        }
        TestQuestionType.LISTENING -> {
            val distractors = others.map { it.translation }
                .filter { !it.equals(card.translation, ignoreCase = true) }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3)
            val rawChoices = distractors + card.translation
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = "",
                subtitle = "Listen and pick the matching Uzbek translation",
                choices = if (randomizeChoices) rawChoices.shuffled() else rawChoices,
                expected = card.translation
            )
        }
        TestQuestionType.MATCHING -> {
            val group = mutableListOf(card)
            val usedWords = mutableSetOf(card.word.trim().lowercase())
            val usedTrans = mutableSetOf(card.translation.trim().lowercase())
            for (cand in others.shuffled()) {
                if (group.size >= 4) break
                val wKey = cand.word.trim().lowercase()
                val tKey = cand.translation.trim().lowercase()
                if (usedWords.add(wKey) && usedTrans.add(tKey)) {
                    group.add(cand)
                }
            }
            TestQuestion(
                id = "q_${index}_${card.id}",
                card = card,
                type = type,
                prompt = "Match all ${group.size} English–Uzbek pairs",
                subtitle = "Tap an English word, then its Uzbek translation",
                expected = "Matched",
                matchPairs = group.map { TestMatchPair(it.id, it.word, it.translation) }
            )
        }
    }
}
