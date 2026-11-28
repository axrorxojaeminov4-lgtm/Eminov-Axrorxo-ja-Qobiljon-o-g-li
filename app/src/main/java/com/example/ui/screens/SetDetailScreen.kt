package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CardStatus
import com.example.data.model.FlashcardEntity
import com.example.data.model.ParsedCardDraft
import com.example.ui.LexiUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SmartBulkAddDialog
import com.example.ui.components.SpeakButtonRow
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch

private enum class CardFilterOption(val label: String) {
    ALL("All"),
    NEW("New"),
    LEARNING("Learning"),
    MASTERED("Mastered"),
    DIFFICULT("Difficult"),
    FAVORITES("Favorites")
}

private enum class CardSortOption(val label: String) {
    DEFAULT("Order"),
    AZ("A–Z"),
    MOST_MISSED("Most Missed")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetDetailScreen(
    setId: String,
    state: LexiUiState,
    onBack: () -> Unit,
    onStartMode: (route: String, setId: String) -> Unit,
    onUpsertCard: (FlashcardEntity) -> Unit,
    onAddBulkCards: (String, List<ParsedCardDraft>) -> Unit,
    onDeleteCard: (String) -> Unit,
    onToggleCardFavorite: (FlashcardEntity) -> Unit,
    onSpeak: (String, Boolean) -> Unit,
    onExportSet: suspend (String, String) -> String,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val set = state.sets.firstOrNull { it.id == setId }
    val cards = remember(state.cards, setId) { state.cards.filter { it.setId == setId } }
    var searchQuery by remember { mutableStateOf("") }
    var cardFilter by remember { mutableStateOf(CardFilterOption.ALL) }
    var cardSort by remember { mutableStateOf(CardSortOption.DEFAULT) }
    var showCardDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<FlashcardEntity?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    fun writeExportUri(uri: android.net.Uri?, fmt: String) {
        if (uri == null) return
        scope.launch {
            val payload = onExportSet(setId, fmt)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            }
            onToast("Exported set as ${fmt.uppercase()}")
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> writeExportUri(uri, "json") }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> writeExportUri(uri, "csv") }
    val exportTsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/tab-separated-values")
    ) { uri -> writeExportUri(uri, "tsv") }

    if (set == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Set not found")
        }
        return
    }

    val accent = parseHexColor(set.coverColorHex)
    val filteredCards = remember(cards, searchQuery, cardFilter, cardSort) {
        cards.filter { card ->
            val matchesSearch = searchQuery.isBlank() ||
                card.word.contains(searchQuery, true) ||
                card.translation.contains(searchQuery, true) ||
                card.definition.contains(searchQuery, true) ||
                card.example.contains(searchQuery, true) ||
                card.notes.contains(searchQuery, true)
            val matchesFilter = when (cardFilter) {
                CardFilterOption.ALL -> true
                CardFilterOption.NEW -> card.status == CardStatus.NEW
                CardFilterOption.LEARNING -> card.status == CardStatus.LEARNING || card.status == CardStatus.REVIEW
                CardFilterOption.MASTERED -> card.status == CardStatus.MASTERED
                CardFilterOption.DIFFICULT -> card.lapses > 0 || (card.reviewCount > 0 && card.easeFactor < 2.15)
                CardFilterOption.FAVORITES -> card.isFavorite
            }
            matchesSearch && matchesFilter
        }.let { list ->
            when (cardSort) {
                CardSortOption.DEFAULT -> list
                CardSortOption.AZ -> list.sortedBy { it.word.lowercase() }
                CardSortOption.MOST_MISSED -> list.sortedWith(
                    compareByDescending<FlashcardEntity> { it.lapses }.thenBy { it.easeFactor }
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(set.title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("set_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showBulkDialog = true },
                        modifier = Modifier.testTag("btn_bulk_add")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Bulk add cards")
                    }
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("btn_export_set")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export set")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCard = null
                    showCardDialog = true
                },
                modifier = Modifier.testTag("fab_add_card")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add flashcard")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 90.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header card + Practice modes
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = accent.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = set.category,
                                        color = accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${cards.size} cards • ${set.difficulty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (set.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = set.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onStartMode("study", set.id) },
                                    enabled = cards.isNotEmpty(),
                                    modifier = Modifier.testTag("set_launch_study")
                                ) { Text("Study") }
                                OutlinedButton(
                                    onClick = { onStartMode("learn", set.id) },
                                    enabled = cards.isNotEmpty(),
                                    modifier = Modifier.testTag("set_launch_learn")
                                ) { Text("Learn") }
                                OutlinedButton(
                                    onClick = { onStartMode("test", set.id) },
                                    enabled = cards.isNotEmpty(),
                                    modifier = Modifier.testTag("set_launch_test")
                                ) { Text("Test") }
                                OutlinedButton(
                                    onClick = { onStartMode("match", set.id) },
                                    enabled = cards.size >= 4,
                                    modifier = Modifier.testTag("set_launch_match")
                                ) { Text("Match") }
                                OutlinedButton(
                                    onClick = { onStartMode("writing", set.id) },
                                    enabled = cards.isNotEmpty(),
                                    modifier = Modifier.testTag("set_launch_writing")
                                ) { Text("Writing") }
                            }
                        }
                    }
                }

                // Quick Bulk Add & Search row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter cards in this set...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { showBulkDialog = true },
                            modifier = Modifier.testTag("inline_bulk_add_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Upload / Bulk")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CardFilterOption.entries.forEach { opt ->
                            FilterChip(
                                selected = cardFilter == opt,
                                onClick = { cardFilter = opt },
                                label = { Text(opt.label) }
                            )
                        }
                        CardSortOption.entries.forEach { sort ->
                            FilterChip(
                                selected = cardSort == sort,
                                onClick = { cardSort = sort },
                                label = { Text("Sort: ${sort.label}") }
                            )
                        }
                    }
                }

                if (filteredCards.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = if (cards.isEmpty()) "No cards in this set yet" else "No cards match your filter",
                            subtitle = if (cards.isEmpty()) {
                                "Tap + to create a single flashcard or upload a CSV, TSV, TXT, or JSON vocabulary file."
                            } else {
                                "Clear search or switch status filter to see all ${cards.size} cards."
                            },
                            action = {
                                if (cards.isEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = { showBulkDialog = true }) {
                                            Text("Upload / Bulk Add")
                                        }
                                        OutlinedButton(onClick = {
                                            editingCard = null
                                            showCardDialog = true
                                        }) {
                                            Text("Add One Card")
                                        }
                                    }
                                } else {
                                    OutlinedButton(onClick = {
                                        searchQuery = ""
                                        cardFilter = CardFilterOption.ALL
                                    }) {
                                        Text("Reset Filters")
                                    }
                                }
                            }
                        )
                    }
                } else {
                    items(filteredCards, key = { it.id }) { card ->
                        FlashcardRowItem(
                            card = card,
                            onSpeakNormal = { onSpeak(card.word, false) },
                            onSpeakSlow = { onSpeak(card.word, true) },
                            onToggleFavorite = { onToggleCardFavorite(card) },
                            onEdit = {
                                editingCard = card
                                showCardDialog = true
                            },
                            onDelete = { onDeleteCard(card.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCardDialog) {
        CardEditorDialog(
            setId = setId,
            initial = editingCard,
            onDismiss = { showCardDialog = false },
            onSave = { card ->
                onUpsertCard(card)
                showCardDialog = false
            }
        )
    }

    if (showBulkDialog) {
        SmartBulkAddDialog(
            existingWords = remember(cards) { cards.map { it.word.trim().lowercase() }.toSet() },
            onDismiss = { showBulkDialog = false },
            onSaveBulk = { drafts ->
                onAddBulkCards(setId, drafts)
                showBulkDialog = false
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export \"${set.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Save to device storage or copy directly to clipboard:")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("json", "csv", "tsv").forEach { fmt ->
                            Button(onClick = {
                                showExportDialog = false
                                val fileName = "${set.title.replace(" ", "_")}.$fmt"
                                when (fmt) {
                                    "json" -> exportJsonLauncher.launch(fileName)
                                    "csv" -> exportCsvLauncher.launch(fileName)
                                    else -> exportTsvLauncher.launch(fileName)
                                }
                            }) {
                                Text("Save ${fmt.uppercase()}")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val tsv = onExportSet(setId, "tsv")
                                clipboard.setText(AnnotatedString(tsv))
                                onToast("Copied TSV to clipboard")
                                showExportDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy TSV to Clipboard")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun FlashcardRowItem(
    card: FlashcardEntity,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val statusColor = when (card.status) {
        CardStatus.MASTERED -> semantic.success
        CardStatus.LEARNING, CardStatus.REVIEW -> MaterialTheme.colorScheme.primary
        CardStatus.NEW -> MaterialTheme.colorScheme.outline
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = card.word,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (card.partOfSpeech.isNotBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = card.partOfSpeech,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = statusColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = card.status.key.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (card.pronunciation.isNotBlank()) {
                        Text(
                            text = card.pronunciation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = card.translation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                SpeakButtonRow(
                    onSpeakNormal = onSpeakNormal,
                    onSpeakSlow = onSpeakSlow,
                    compact = true
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (card.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite card",
                        tint = if (card.isFavorite) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit card")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete card", tint = MaterialTheme.colorScheme.error)
                }
            }

            if (card.definition.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = card.definition,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (card.example.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"${card.example}\"",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (card.synonyms.isNotEmpty() || card.antonyms.isNotEmpty() || card.notes.isNotBlank() || !card.imageUri.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (card.synonyms.isNotEmpty()) {
                        Text(
                            text = "Synonyms: ${card.synonyms.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (card.antonyms.isNotEmpty()) {
                        Text(
                            text = "Antonyms: ${card.antonyms.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (card.notes.isNotBlank()) {
                        Text(
                            text = "Note: ${card.notes}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!card.imageUri.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Image,
                                contentDescription = "Image attached",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Image attached",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardEditorDialog(
    setId: String,
    initial: FlashcardEntity?,
    onDismiss: () -> Unit,
    onSave: (FlashcardEntity) -> Unit
) {
    val context = LocalContext.current
    var word by remember { mutableStateOf(initial?.word.orEmpty()) }
    var translation by remember { mutableStateOf(initial?.translation.orEmpty()) }
    var definition by remember { mutableStateOf(initial?.definition.orEmpty()) }
    var example by remember { mutableStateOf(initial?.example.orEmpty()) }
    var exampleTranslation by remember { mutableStateOf(initial?.exampleTranslation.orEmpty()) }
    var synonyms by remember { mutableStateOf(initial?.synonyms?.joinToString(", ").orEmpty()) }
    var antonyms by remember { mutableStateOf(initial?.antonyms?.joinToString(", ").orEmpty()) }
    var partOfSpeech by remember { mutableStateOf(initial?.partOfSpeech.orEmpty()) }
    var pronunciation by remember { mutableStateOf(initial?.pronunciation.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var imageUri by remember { mutableStateOf(initial?.imageUri) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Some photo picker providers grant temporary access
            }
            imageUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Flashcard" else "Edit Flashcard") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = word,
                    onValueChange = { word = it },
                    label = { Text("English Word / Phrase *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_word_input")
                )
                OutlinedTextField(
                    value = translation,
                    onValueChange = { translation = it },
                    label = { Text("Uzbek Translation *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_translation_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = partOfSpeech,
                        onValueChange = { partOfSpeech = it },
                        label = { Text("Part of speech") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pronunciation,
                        onValueChange = { pronunciation = it },
                        label = { Text("IPA / Phonetic") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = definition,
                    onValueChange = { definition = it },
                    label = { Text("English Definition") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = example,
                    onValueChange = { example = it },
                    label = { Text("Example Sentence") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = exampleTranslation,
                    onValueChange = { exampleTranslation = it },
                    label = { Text("Example Translation (Uzbek)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = synonyms,
                    onValueChange = { synonyms = it },
                    label = { Text("Synonyms (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = antonyms,
                    onValueChange = { antonyms = it },
                    label = { Text("Antonyms (comma separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (imageUri == null) "Attach Optional Image" else "Image Attached (Change)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val splitList = { s: String -> s.split(",").map { it.trim() }.filter { it.isNotBlank() } }
                    val base = initial ?: FlashcardEntity(setId = setId, word = "", translation = "")
                    onSave(
                        base.copy(
                            word = word.trim(),
                            translation = translation.trim(),
                            definition = definition.trim(),
                            example = example.trim(),
                            exampleTranslation = exampleTranslation.trim(),
                            synonyms = splitList(synonyms),
                            antonyms = splitList(antonyms),
                            partOfSpeech = partOfSpeech.trim(),
                            pronunciation = pronunciation.trim(),
                            notes = notes.trim(),
                            imageUri = imageUri
                        )
                    )
                },
                enabled = word.isNotBlank() && translation.isNotBlank(),
                modifier = Modifier.testTag("save_card_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
