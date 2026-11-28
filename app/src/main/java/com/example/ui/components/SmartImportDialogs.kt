package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ParsedCardDraft
import com.example.ui.theme.LocalSemanticColors
import com.example.util.ImportExportParser

private fun readUriContentAndName(context: Context, uri: Uri): Pair<String?, String?> {
    var displayName: String? = null
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                displayName = cursor.getString(idx)
            }
        }
    } catch (_: Exception) {
        // Fallback to uri last path segment
    }
    if (displayName.isNullOrBlank()) {
        displayName = uri.lastPathSegment?.substringAfterLast('/')
    }
    val text = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            ImportExportParser.decodeBytesSmart(bytes)
        }
    } catch (_: Exception) {
        null
    }
    return text to displayName
}

private fun ParsedCardDraft.swappedLanguages(): ParsedCardDraft = copy(
    word = translation,
    translation = word
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartLibraryImportDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onImportDrafts: (title: String, category: String, drafts: List<ParsedCardDraft>) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("Imported Vocabulary") }
    var titleEditedManually by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(categories.firstOrNull() ?: "General English") }
    var rawText by remember { mutableStateOf("") }
    var loadedFileName by remember { mutableStateOf<String?>(null) }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var deduplicate by remember { mutableStateOf(true) }
    var swapLanguages by remember { mutableStateOf(false) }
    var isPreviewStep by remember { mutableStateOf(false) }
    val previewDrafts = remember { mutableStateListOf<ParsedCardDraft>() }

    val parseReport = remember(rawText, deduplicate, swapLanguages) {
        val base = ImportExportParser.parseBulkDetailed(rawText, deduplicate = deduplicate)
        if (swapLanguages) {
            base.copy(drafts = base.drafts.map { it.swappedLanguages() })
        } else {
            base
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (content, name) = readUriContentAndName(context, uri)
            if (!content.isNullOrBlank()) {
                rawText = content
                loadedFileName = name
                fileReadError = null
                if (!titleEditedManually) {
                    ImportExportParser.suggestTitleFromFileName(name)?.let { suggested ->
                        title = suggested
                    }
                }
            } else {
                fileReadError = "Faylni o'qib bo'lmadi yoki fayl bo'sh (TXT/CSV/TSV/JSON/MD tanlang)."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (!isPreviewStep) "Smart File & Text Import"
                else "Preview & Edit (${previewDrafts.size} words)"
            )
        },
        text = {
            if (!isPreviewStep) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openFileLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "application/json",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_pick_file_btn")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File (.csv, .tsv, .txt, .json, .md)")
                    }

                    loadedFileName?.let { fname ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = fname,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    fileReadError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            titleEditedManually = true
                        },
                        label = { Text("New Set Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.take(12).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Paste or edit content (CSV, TSV, JSON, lists, notes)") },
                        placeholder = { Text("1. Mitigate /ˈmɪt.ɪ.ɡeɪt/ (v.) — Yumshatmoq\n2. Ubiquitous - Hamma joyda mavjud") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_raw_text_input")
                    )

                    if (rawText.isNotBlank()) {
                        ParseSummaryCard(
                            format = parseReport.detectedFormat,
                            validCount = parseReport.drafts.size,
                            duplicateCount = parseReport.duplicateCount,
                            skippedCount = parseReport.skippedLines
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = deduplicate,
                                onClick = { deduplicate = !deduplicate },
                                label = { Text("Remove duplicates") }
                            )
                            FilterChip(
                                selected = swapLanguages,
                                onClick = { swapLanguages = !swapLanguages },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Swap EN ↔ UZ") }
                            )
                        }
                    }
                }
            } else {
                PreviewDraftsEditor(
                    drafts = previewDrafts,
                    onSwapAll = {
                        val swapped = previewDrafts.map { it.swappedLanguages() }
                        previewDrafts.clear()
                        previewDrafts.addAll(swapped)
                    },
                    onRemoveAt = { idx -> previewDrafts.removeAt(idx) },
                    onUpdateAt = { idx, updated -> previewDrafts[idx] = updated }
                )
            }
        },
        confirmButton = {
            if (!isPreviewStep) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            previewDrafts.clear()
                            previewDrafts.addAll(parseReport.drafts)
                            isPreviewStep = true
                        },
                        enabled = parseReport.drafts.isNotEmpty(),
                        modifier = Modifier.testTag("import_preview_btn")
                    ) {
                        Text("Preview")
                    }
                    Button(
                        onClick = {
                            onImportDrafts(title.ifBlank { "Imported Set" }, category, parseReport.drafts)
                        },
                        enabled = parseReport.drafts.isNotEmpty(),
                        modifier = Modifier.testTag("import_confirm_btn")
                    ) {
                        Text("Import (${parseReport.drafts.size})")
                    }
                }
            } else {
                Button(
                    onClick = {
                        val valid = previewDrafts.filter { it.word.isNotBlank() && it.translation.isNotBlank() }
                        onImportDrafts(title.ifBlank { "Imported Set" }, category, valid)
                    },
                    enabled = previewDrafts.any { it.word.isNotBlank() && it.translation.isNotBlank() },
                    modifier = Modifier.testTag("import_save_preview_btn")
                ) {
                    Text("Create Set (${previewDrafts.size})")
                }
            }
        },
        dismissButton = {
            if (isPreviewStep) {
                TextButton(onClick = { isPreviewStep = false }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartBulkAddDialog(
    existingWords: Set<String>,
    onDismiss: () -> Unit,
    onSaveBulk: (List<ParsedCardDraft>) -> Unit
) {
    val context = LocalContext.current
    var rawText by remember {
        mutableStateOf(
            "Nevertheless — Shunga qaramay\nInitially — Dastlab\nWithin — Ichida\nSignificant — Muhim\nApproach — Yondashuv"
        )
    }
    var loadedFileName by remember { mutableStateOf<String?>(null) }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var deduplicate by remember { mutableStateOf(true) }
    var swapLanguages by remember { mutableStateOf(false) }
    val parsedDrafts = remember { mutableStateListOf<ParsedCardDraft>() }
    var isPreviewStep by remember { mutableStateOf(false) }

    val parseReport = remember(rawText, existingWords, deduplicate, swapLanguages) {
        val rawParsed = ImportExportParser.parseBulkDetailed(
            raw = rawText,
            existingWords = if (swapLanguages) emptySet() else existingWords,
            deduplicate = deduplicate
        )
        if (!swapLanguages) {
            rawParsed
        } else {
            val swapped = rawParsed.drafts.map { it.swappedLanguages() }
            if (!deduplicate) {
                rawParsed.copy(drafts = swapped)
            } else {
                val seen = existingWords.map { it.trim().lowercase() }.toMutableSet()
                val filtered = mutableListOf<ParsedCardDraft>()
                var dupes = rawParsed.duplicateCount
                for (d in swapped) {
                    if (seen.add(d.word.trim().lowercase())) filtered.add(d) else dupes++
                }
                rawParsed.copy(drafts = filtered, duplicateCount = dupes)
            }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (content, name) = readUriContentAndName(context, uri)
            if (!content.isNullOrBlank()) {
                rawText = content
                loadedFileName = name
                fileReadError = null
            } else {
                fileReadError = "Faylni o'qib bo'lmadi yoki fayl bo'sh."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (!isPreviewStep) "Bulk Add & File Upload"
                else "Review Parsed Cards (${parsedDrafts.size})"
            )
        },
        text = {
            if (!isPreviewStep) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openFileLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "application/json",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_upload_file_btn")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload File (.csv, .tsv, .txt, .json, .md)")
                    }

                    loadedFileName?.let { fname ->
                        Text(
                            text = "File: $fname",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    fileReadError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Paste vocabulary list or edit file content") },
                        minLines = 6,
                        maxLines = 11,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_paste_input")
                    )

                    if (rawText.isNotBlank()) {
                        ParseSummaryCard(
                            format = parseReport.detectedFormat,
                            validCount = parseReport.drafts.size,
                            duplicateCount = parseReport.duplicateCount,
                            skippedCount = parseReport.skippedLines
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = deduplicate,
                                onClick = { deduplicate = !deduplicate },
                                label = { Text("Skip duplicates") }
                            )
                            FilterChip(
                                selected = swapLanguages,
                                onClick = { swapLanguages = !swapLanguages },
                                leadingIcon = {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Swap EN ↔ UZ") }
                            )
                        }
                    }
                }
            } else {
                PreviewDraftsEditor(
                    drafts = parsedDrafts,
                    onSwapAll = {
                        val swapped = parsedDrafts.map { it.swappedLanguages() }
                        parsedDrafts.clear()
                        parsedDrafts.addAll(swapped)
                    },
                    onRemoveAt = { idx -> parsedDrafts.removeAt(idx) },
                    onUpdateAt = { idx, updated -> parsedDrafts[idx] = updated }
                )
            }
        },
        confirmButton = {
            if (!isPreviewStep) {
                Button(
                    onClick = {
                        parsedDrafts.clear()
                        parsedDrafts.addAll(parseReport.drafts)
                        isPreviewStep = true
                    },
                    enabled = parseReport.drafts.isNotEmpty(),
                    modifier = Modifier.testTag("bulk_parse_preview_btn")
                ) {
                    Text("Preview (${parseReport.drafts.size})")
                }
            } else {
                Button(
                    onClick = {
                        onSaveBulk(parsedDrafts.filter { it.word.isNotBlank() && it.translation.isNotBlank() })
                    },
                    enabled = parsedDrafts.any { it.word.isNotBlank() && it.translation.isNotBlank() },
                    modifier = Modifier.testTag("bulk_save_all_btn")
                ) {
                    Text("Save ${parsedDrafts.size} Cards")
                }
            }
        },
        dismissButton = {
            if (isPreviewStep) {
                TextButton(onClick = { isPreviewStep = false }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun ParseSummaryCard(
    format: String,
    validCount: Int,
    duplicateCount: Int,
    skippedCount: Int
) {
    val semantic = LocalSemanticColors.current
    Surface(
        color = if (validCount > 0) semantic.successContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (validCount > 0) semantic.success else MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Format: $format • $validCount ready",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (duplicateCount > 0 || skippedCount > 0) {
                    Text(
                        text = buildList {
                            if (duplicateCount > 0) add("$duplicateCount duplicates filtered")
                            if (skippedCount > 0) add("$skippedCount unmatched lines skipped")
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewDraftsEditor(
    drafts: List<ParsedCardDraft>,
    onSwapAll: () -> Unit,
    onRemoveAt: (Int) -> Unit,
    onUpdateAt: (Int, ParsedCardDraft) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap any field to adjust before saving",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onSwapAll) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("EN ↔ UZ")
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 330.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(drafts) { idx, item ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = item.word,
                                onValueChange = { onUpdateAt(idx, item.copy(word = it)) },
                                label = { Text("Word") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = item.translation,
                                onValueChange = { onUpdateAt(idx, item.copy(translation = it)) },
                                label = { Text("Uzbek") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveAt(idx) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove row")
                            }
                        }
                        if (item.partOfSpeech.isNotBlank() || item.pronunciation.isNotBlank() || item.example.isNotBlank()) {
                            val meta = listOfNotNull(
                                item.partOfSpeech.takeIf { it.isNotBlank() },
                                item.pronunciation.takeIf { it.isNotBlank() },
                                item.example.takeIf { it.isNotBlank() }?.let { "\"$it\"" }
                            ).joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
