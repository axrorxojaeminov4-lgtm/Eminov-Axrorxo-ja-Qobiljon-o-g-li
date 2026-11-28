package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.FlashcardEntity
import com.example.data.model.SrsRating
import com.example.data.srs.SrsEngine
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SetSelectorChipRow
import com.example.ui.components.SpeakButtonRow
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.roundToInt

private enum class StudyQueueMode(val label: String) {
    SMART_SRS("SRS Queue"),
    DUE_ONLY("Due Only"),
    NEW_ONLY("New Only"),
    DIFFICULT("Difficult"),
    FAVORITES("Favorites"),
    ALL_CARDS("All Cards")
}

@Composable
fun StudyScreen(
    state: LexiUiState,
    onSelectSet: (String?) -> Unit,
    onRateCard: (FlashcardEntity, SrsRating, Long) -> Unit,
    onToggleFavorite: (FlashcardEntity) -> Unit,
    onSpeak: (String, Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit = {},
    onUpsertCard: (FlashcardEntity) -> Unit = {}
) {
    var queueMode by remember { mutableStateOf(StudyQueueMode.SMART_SRS) }
    var showDefinition by remember { mutableStateOf(true) }
    var showExample by remember { mutableStateOf(true) }
    var reverseOrder by remember { mutableStateOf(false) }
    var sessionSeed by remember { mutableIntStateOf(0) }
    var isShuffled by remember { mutableStateOf(false) }
    var quickEditingCard by remember { mutableStateOf<FlashcardEntity?>(null) }

    val poolCards = remember(state.cards, state.selectedSetIdForMode) {
        if (state.selectedSetIdForMode == null) state.cards
        else state.cards.filter { it.setId == state.selectedSetIdForMode }
    }

    val sessionQueue = remember { mutableStateListOf<FlashcardEntity>() }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var completedCount by remember { mutableIntStateOf(0) }
    var cardShownAtMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.selectedSetIdForMode, queueMode, sessionSeed, isShuffled, poolCards.size) {
        val queues = SrsEngine.buildQueues(
            cards = poolCards,
            settings = state.settings,
            todayNewStudied = state.stats.todayNewCount,
            todayReviewsStudied = state.stats.todayReviewCount
        )
        val built = when (queueMode) {
            StudyQueueMode.SMART_SRS -> queues.combinedQueue.ifEmpty { poolCards }
            StudyQueueMode.DUE_ONLY -> queues.dueReviews
            StudyQueueMode.NEW_ONLY -> queues.newCards
            StudyQueueMode.DIFFICULT -> poolCards.filter {
                it.lapses > 0 || (it.reviewCount > 0 && it.easeFactor < 2.15)
            }
            StudyQueueMode.FAVORITES -> poolCards.filter { it.isFavorite }
            StudyQueueMode.ALL_CARDS -> poolCards
        }
        sessionQueue.clear()
        sessionQueue.addAll(if (isShuffled) built.shuffled() else built)
        currentIndex = 0
        isFlipped = false
        completedCount = 0
        cardShownAtMs = System.currentTimeMillis()
    }

    val currentCard = sessionQueue.getOrNull(currentIndex)?.let { qCard ->
        state.cards.firstOrNull { it.id == qCard.id } ?: qCard
    }

    LaunchedEffect(currentCard?.id, currentIndex, isFlipped, state.settings.autoSpeakInStudy, reverseOrder) {
        val card = currentCard ?: return@LaunchedEffect
        if (state.settings.autoSpeakInStudy) {
            if (!reverseOrder && !isFlipped) {
                onSpeak(card.word, false)
            } else if (reverseOrder && isFlipped) {
                onSpeak(card.word, false)
            }
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    fun submitRating(rating: SrsRating) {
        val card = currentCard ?: return
        val elapsed = System.currentTimeMillis() - cardShownAtMs
        onRateCard(card, rating, elapsed)
        if (rating == SrsRating.AGAIN) {
            // Re-insert shortly in the same session!
            val insertPos = (currentIndex + 3).coerceAtMost(sessionQueue.size)
            sessionQueue.add(insertPos, card)
        } else {
            completedCount++
        }
        isFlipped = false
        currentIndex++
        cardShownAtMs = System.currentTimeMillis()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || currentCard == null) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.Spacebar -> {
                        isFlipped = !isFlipped
                        true
                    }
                    Key.One -> {
                        if (isFlipped) submitRating(SrsRating.AGAIN)
                        true
                    }
                    Key.Two -> {
                        if (isFlipped) submitRating(SrsRating.HARD)
                        true
                    }
                    Key.Three -> {
                        if (isFlipped) submitRating(SrsRating.GOOD)
                        true
                    }
                    Key.Four -> {
                        if (isFlipped) submitRating(SrsRating.EASY)
                        true
                    }
                    Key.DirectionRight -> {
                        if (currentIndex < sessionQueue.lastIndex) {
                            currentIndex++
                            isFlipped = false
                            cardShownAtMs = System.currentTimeMillis()
                        }
                        true
                    }
                    Key.DirectionLeft -> {
                        if (currentIndex > 0) {
                            currentIndex--
                            isFlipped = false
                            cardShownAtMs = System.currentTimeMillis()
                        }
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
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

            // Queue mode + Direction + Auto-speak row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudyQueueMode.entries.forEach { m ->
                    FilterChip(
                        selected = queueMode == m,
                        onClick = { queueMode = m },
                        label = { Text(m.label) }
                    )
                }
                FilterChip(
                    selected = reverseOrder,
                    onClick = { reverseOrder = !reverseOrder },
                    leadingIcon = {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(if (reverseOrder) "UZ → EN" else "EN → UZ") },
                    modifier = Modifier.testTag("study_reverse_chip")
                )
                FilterChip(
                    selected = state.settings.autoSpeakInStudy,
                    onClick = { onToggleAutoSpeak(!state.settings.autoSpeakInStudy) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Auto-Speak") },
                    modifier = Modifier.testTag("study_autospeak_chip")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val total = sessionQueue.size.coerceAtLeast(1)
                val shownIdx = currentIndex.coerceAtMost(sessionQueue.size)
                Text(
                    text = "Card $shownIdx / ${sessionQueue.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showDefinition = !showDefinition },
                        modifier = Modifier.testTag("study_toggle_def")
                    ) {
                        Icon(
                            if (showDefinition) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle definition"
                        )
                    }
                    IconButton(
                        onClick = { showExample = !showExample },
                        modifier = Modifier.testTag("study_toggle_example")
                    ) {
                        Text(
                            text = if (showExample) "Ex✓" else "Ex✕",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { isShuffled = !isShuffled },
                        modifier = Modifier.testTag("study_shuffle_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle cards",
                            tint = if (isShuffled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { sessionSeed++ },
                        modifier = Modifier.testTag("study_restart_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Restart session")
                    }
                }
            }

            if (sessionQueue.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { (currentIndex.toFloat() / sessionQueue.size.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            if (sessionQueue.isEmpty()) {
                EmptyStateView(
                    title = "No cards in this queue",
                    subtitle = "Switch queue mode to 'All Cards' or add flashcards to study.",
                    action = {
                        Button(onClick = { queueMode = StudyQueueMode.ALL_CARDS }) {
                            Text("Study All Cards")
                        }
                    }
                )
            } else if (currentCard == null) {
                // Session completed
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Session complete",
                            tint = LocalSemanticColors.current.success,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Session Complete!",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "You reviewed $completedCount cards. The SRS scheduler has planned your next optimal review times.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { sessionSeed++ },
                            modifier = Modifier.testTag("study_again_btn")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Study Again")
                        }
                    }
                }
            } else {
                // 3D Flippable + Swipeable Flashcard
                var dragOffsetX by remember(currentCard.id, currentIndex) { mutableFloatStateOf(0f) }
                val rotation by animateFloatAsState(
                    targetValue = if (isFlipped) 180f else 0f,
                    animationSpec = tween(durationMillis = if (state.settings.animationsEnabled) 360 else 0),
                    label = "card_flip"
                )
                val density = LocalDensity.current.density

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 310.dp, max = 390.dp)
                        .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                        .graphicsLayer {
                            rotationY = rotation
                            cameraDistance = 14f * density
                        }
                        .pointerInput(currentCard.id, currentIndex) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetX < -110f && currentIndex < sessionQueue.lastIndex) {
                                        currentIndex++
                                        isFlipped = false
                                        cardShownAtMs = System.currentTimeMillis()
                                    } else if (dragOffsetX > 110f && currentIndex > 0) {
                                        currentIndex--
                                        isFlipped = false
                                        cardShownAtMs = System.currentTimeMillis()
                                    }
                                    dragOffsetX = 0f
                                },
                                onDragCancel = { dragOffsetX = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-180f, 180f)
                                }
                            )
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { isFlipped = !isFlipped }
                        .testTag("study_flashcard"),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    if (rotation <= 90f) {
                        // FRONT SIDE
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 310.dp)
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = currentCard.partOfSpeech.ifBlank { currentCard.status.key.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!reverseOrder) {
                                        SpeakButtonRow(
                                            onSpeakNormal = { onSpeak(currentCard.word, false) },
                                            onSpeakSlow = { onSpeak(currentCard.word, true) }
                                        )
                                    }
                                    IconButton(
                                        onClick = { quickEditingCard = currentCard },
                                        modifier = Modifier.testTag("study_edit_card_btn")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Quick edit card")
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(currentCard) },
                                        modifier = Modifier.testTag("study_favorite_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (currentCard.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                            contentDescription = "Favorite",
                                            tint = if (currentCard.isFavorite) LocalSemanticColors.current.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (reverseOrder) currentCard.translation else currentCard.word,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (!reverseOrder && currentCard.pronunciation.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = currentCard.pronunciation,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (showDefinition && currentCard.definition.isNotBlank() && !reverseOrder) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = currentCard.definition,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Text(
                                text = "Tap to flip • Swipe left/right • Space",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    } else {
                        // BACK SIDE - counter-rotate text!
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 310.dp)
                                .graphicsLayer { rotationY = 180f }
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (reverseOrder) currentCard.translation else currentCard.word,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (reverseOrder) {
                                        SpeakButtonRow(
                                            onSpeakNormal = { onSpeak(currentCard.word, false) },
                                            onSpeakSlow = { onSpeak(currentCard.word, true) },
                                            compact = true
                                        )
                                    }
                                    if (currentCard.example.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { onSpeak(currentCard.example, false) },
                                            modifier = Modifier.testTag("study_speak_example")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Example")
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(top = 36.dp)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (reverseOrder) currentCard.word else currentCard.translation,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (reverseOrder && currentCard.pronunciation.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = currentCard.pronunciation,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (showDefinition && currentCard.definition.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = currentCard.definition,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (showExample && currentCard.example.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = "\"${currentCard.example}\"",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontStyle = FontStyle.Italic,
                                                textAlign = TextAlign.Center
                                            )
                                            if (currentCard.exampleTranslation.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = currentCard.exampleTranslation,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                                if (currentCard.synonyms.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Synonyms: ${currentCard.synonyms.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (currentCard.antonyms.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Antonyms: ${currentCard.antonyms.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (currentCard.notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Note: ${currentCard.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Action Bar
                if (!isFlipped) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (currentIndex > 0) {
                                    currentIndex--
                                    isFlipped = false
                                    cardShownAtMs = System.currentTimeMillis()
                                }
                            },
                            enabled = currentIndex > 0,
                            modifier = Modifier.testTag("study_prev_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous")
                        }
                        Button(
                            onClick = { isFlipped = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("study_flip_btn")
                        ) {
                            Text("Show Answer")
                        }
                        OutlinedButton(
                            onClick = {
                                if (currentIndex < sessionQueue.lastIndex) {
                                    currentIndex++
                                    isFlipped = false
                                    cardShownAtMs = System.currentTimeMillis()
                                }
                            },
                            enabled = currentIndex < sessionQueue.lastIndex,
                            modifier = Modifier.testTag("study_next_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next")
                        }
                    }
                } else {
                    val semantic = LocalSemanticColors.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SrsRatingButton(
                            label = "Again",
                            interval = SrsEngine.previewIntervalLabel(currentCard, SrsRating.AGAIN, state.settings),
                            color = MaterialTheme.colorScheme.error,
                            onClick = { submitRating(SrsRating.AGAIN) },
                            modifier = Modifier.weight(1f).testTag("srs_again_btn")
                        )
                        SrsRatingButton(
                            label = "Hard",
                            interval = SrsEngine.previewIntervalLabel(currentCard, SrsRating.HARD, state.settings),
                            color = semantic.warning,
                            onClick = { submitRating(SrsRating.HARD) },
                            modifier = Modifier.weight(1f).testTag("srs_hard_btn")
                        )
                        SrsRatingButton(
                            label = "Good",
                            interval = SrsEngine.previewIntervalLabel(currentCard, SrsRating.GOOD, state.settings),
                            color = MaterialTheme.colorScheme.primary,
                            onClick = { submitRating(SrsRating.GOOD) },
                            modifier = Modifier.weight(1f).testTag("srs_good_btn")
                        )
                        SrsRatingButton(
                            label = "Easy",
                            interval = SrsEngine.previewIntervalLabel(currentCard, SrsRating.EASY, state.settings),
                            color = semantic.success,
                            onClick = { submitRating(SrsRating.EASY) },
                            modifier = Modifier.weight(1f).testTag("srs_easy_btn")
                        )
                    }
                }
            }
        }
    }

    quickEditingCard?.let { cardToEdit ->
        var editWord by remember(cardToEdit.id) { mutableStateOf(cardToEdit.word) }
        var editTrans by remember(cardToEdit.id) { mutableStateOf(cardToEdit.translation) }
        var editExample by remember(cardToEdit.id) { mutableStateOf(cardToEdit.example) }
        var editNotes by remember(cardToEdit.id) { mutableStateOf(cardToEdit.notes) }
        AlertDialog(
            onDismissRequest = { quickEditingCard = null },
            title = { Text("Quick Edit Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editWord,
                        onValueChange = { editWord = it },
                        label = { Text("Word") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editTrans,
                        onValueChange = { editTrans = it },
                        label = { Text("Translation") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editExample,
                        onValueChange = { editExample = it },
                        label = { Text("Example") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Notes") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertCard(
                            cardToEdit.copy(
                                word = editWord.trim(),
                                translation = editTrans.trim(),
                                example = editExample.trim(),
                                notes = editNotes.trim()
                            )
                        )
                        quickEditingCard = null
                    },
                    enabled = editWord.isNotBlank() && editTrans.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { quickEditingCard = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SrsRatingButton(
    label: String,
    interval: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, style = MaterialTheme.typography.labelLarge)
            Text(text = interval, style = MaterialTheme.typography.labelSmall)
        }
    }
}
