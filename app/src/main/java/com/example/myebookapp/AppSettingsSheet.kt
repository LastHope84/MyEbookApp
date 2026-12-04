package com.example.myebookapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsBottomSheet(
    themeMode: AppThemeMode,
    accent: AppAccent,
    amoledDark: Boolean,
    autoOpenLastBook: Boolean,
    kindleEmail: String,
    convertedOutputUri: String?,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentChange: (AppAccent) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onAutoOpenChange: (Boolean) -> Unit,
    onKindleEmailSave: (String) -> Unit,
    onPickConvertedFolder: () -> Unit,
    onResetConvertedFolder: () -> Unit,
    onCleanDuplicates: () -> Unit,
    onActivityLog: () -> Unit,
    onRemovedBooks: () -> Unit,
    onConvertedVisibility: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onCredits: () -> Unit,
    onReadingStats: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var emailDraft by remember(kindleEmail) { mutableStateOf(kindleEmail) }
    var indexStatus by remember { mutableStateOf<String?>(null) }
    var buildingIndex by remember { mutableStateOf(false) }
    var storageSummary by remember { mutableStateOf("Calculating storage...") }
    var cacheClearedMsg by remember { mutableStateOf<String?>(null) }
    var translationEnabled by remember { mutableStateOf(ThemePrefs.isOfflineTranslationEnabled(context)) }
    var autoScan by remember { mutableStateOf(ThemePrefs.isAutoScanOnOpen(context)) }
    var autoOpen by remember { mutableStateOf(autoOpenLastBook) }
    // null is the everyday sheet; "features" is everything that is not the basic reader.
    var openSection by remember { mutableStateOf<String?>(null) }
    var advancedEditing by remember { mutableStateOf(ThemePrefs.isAdvancedBookEditingEnabled(context)) }
    var pdfMetadata by remember { mutableStateOf(ThemePrefs.isPdfMetadataEnabled(context)) }
    var pdfRefreshStatus by remember { mutableStateOf<String?>(null) }
    var pdfRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        storageSummary = withContext(Dispatchers.IO) { computeStorageSummary(context) }
    }

    // Sub-sections are pages, not sheets: a sheet leaves the library showing
    // above it, which made them feel like a peek rather than a place.
    if (openSection != null) {
        val title = when (openSection) {
            "maintenance" -> "Library maintenance"
            else -> "Additional features"
        }
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { openSection = null }) { Text("\u2039 Back") }
                        Spacer(Modifier.weight(1f))
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss) { Text("Done") }
                    }
                    HorizontalDivider()
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 12.dp, bottom = 28.dp)
                    ) {
                        when (openSection) {
                            "maintenance" -> {
                                            SectionLabel("Library Maintenance")
                                            OutlinedButton(onClick = onReadingStats, modifier = Modifier.fillMaxWidth()) {
                                                Text("Reading Statistics")
                                            }
                                            Spacer(Modifier.height(8.dp))

                                            Text(storageSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(modifier = Modifier.height(8.dp))

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(onClick = onCleanDuplicates, modifier = Modifier.weight(1f)) {
                                                    Text("Clean Duplicates")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        scope.launch(Dispatchers.IO) {
                                                            clearTempCache(context)
                                                            val updated = computeStorageSummary(context)
                                                            withContext(Dispatchers.Main) {
                                                                storageSummary = updated
                                                                cacheClearedMsg = "Temp cache cleared!"
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Clear Temp Cache")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        val result = CoverCleanup.pruneOrphans(context, AppDatabase.getInstance(context))
                                                        val updated = withContext(Dispatchers.IO) { computeStorageSummary(context) }
                                                        withContext(Dispatchers.Main) {
                                                            storageSummary = updated
                                                            cacheClearedMsg = if (result.deleted == 0) {
                                                                "No unused covers to remove."
                                                            } else {
                                                                "Removed ${result.deleted} unused covers (${formatMb(result.freedBytes)})."
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                            ) { Text("Clean Unused Covers") }
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        val removed = QuoteCleanup.pruneDuplicates(context, AppDatabase.getInstance(context))
                                                        withContext(Dispatchers.Main) {
                                                            cacheClearedMsg = if (removed == 0) {
                                                                "No duplicate quotes to remove."
                                                            } else {
                                                                "Removed $removed duplicate ${if (removed == 1) "quote" else "quotes"}."
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                            ) { Text("Remove Duplicate Highlights") }

                                            // Full text search is opt-in: it costs real space, so it is built here on request.
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                indexStatus ?: "Full text search indexes the words of every EPUB and PDF so you can search inside books.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    enabled = !buildingIndex,
                                                    onClick = {
                                                        buildingIndex = true
                                                        indexStatus = "Indexing…"
                                                        scope.launch {
                                                            val count = buildTextIndex(context) { progress -> indexStatus = progress }
                                                            val bytes = TextIndex.databaseBytes(context)
                                                            withContext(Dispatchers.Main) {
                                                                buildingIndex = false
                                                                indexStatus = "Indexed $count books. The library database is now ${formatMb(bytes)}."
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text(if (buildingIndex) "Indexing…" else "Build Text Index") }
                                                OutlinedButton(
                                                    enabled = !buildingIndex,
                                                    onClick = {
                                                        scope.launch {
                                                            TextIndex.clear(context)
                                                            val bytes = TextIndex.databaseBytes(context)
                                                            withContext(Dispatchers.Main) {
                                                                indexStatus = "Text index deleted. The library database is now ${formatMb(bytes)}."
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Delete Index") }
                                            }

                                            cacheClearedMsg?.let { msg ->
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))
                                            OutlinedButton(onClick = onRemovedBooks, modifier = Modifier.fillMaxWidth()) {
                                                Text("Removed books")
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            OutlinedButton(onClick = onActivityLog, modifier = Modifier.fillMaxWidth()) {
                                                Text("Activity log")
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            OutlinedButton(onClick = onConvertedVisibility, modifier = Modifier.fillMaxWidth()) {
                                                Text("Converted original visibility")
                                            }

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            }
                            else -> {
                                            SectionLabel("Read Aloud (TTS)")
                                            TtsSettingsSection()

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            SectionLabel("Offline Translation")
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Enable offline translation", style = MaterialTheme.typography.bodyLarge)
                                                    Text(
                                                        if (TranslationAvailability.isAvailable)
                                                            "Experimental, on-device. Models download only when requested."
                                                        else "Not available yet in this build.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = translationEnabled,
                                                    onCheckedChange = { enabled ->
                                                        ThemePrefs.saveOfflineTranslationEnabled(context, enabled)
                                                        translationEnabled = ThemePrefs.isOfflineTranslationEnabled(context)
                                                    },
                                                    enabled = TranslationAvailability.isAvailable
                                                )
                                            }

                                            if (TranslationAvailability.isAvailable) TranslationPackSettings(enabled = translationEnabled)

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            SectionLabel("Book editor")
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Enable book editor", style = MaterialTheme.typography.bodyLarge)
                                                    Text(
                                                        "Adds Fix text and Chapters to the reader menu: correct words inside an EPUB, " +
                                                            "and remove or reorder its chapters. This changes the book file itself, with no undo, " +
                                                            "so back up first. Off unless you ask for it.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = advancedEditing,
                                                    onCheckedChange = {
                                                        ThemePrefs.saveAdvancedBookEditingEnabled(context, it)
                                                        advancedEditing = ThemePrefs.isAdvancedBookEditingEnabled(context)
                                                    }
                                                )
                                            }

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            SectionLabel("PDF details")
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Use PDF titles", style = MaterialTheme.typography.bodyLarge)
                                                    Text(
                                                        "Read the title and author a PDF carries inside the file, instead of naming it after the file. Values that look like a file name or a program's placeholder are ignored. Off by default; books you edit by hand are never overwritten.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = pdfMetadata,
                                                    onCheckedChange = {
                                                        ThemePrefs.savePdfMetadataEnabled(context, it)
                                                        pdfMetadata = ThemePrefs.isPdfMetadataEnabled(context)
                                                        pdfRefreshStatus = null
                                                    }
                                                )
                                            }
                                            if (pdfMetadata) {
                                                Spacer(Modifier.height(8.dp))
                                                OutlinedButton(
                                                    onClick = {
                                                        pdfRefreshing = true
                                                        pdfRefreshStatus = "Reading PDFs…"
                                                        scope.launch(Dispatchers.IO) {
                                                            val applied = runCatching { PdfParser.refreshLibrary(context) }.getOrDefault(0)
                                                            withContext(Dispatchers.Main) {
                                                                pdfRefreshing = false
                                                                pdfRefreshStatus = when {
                                                                    applied == 0 -> "No PDF carried a usable title or author."
                                                                    applied == 1 -> "1 value read from the PDFs."
                                                                    else -> "$applied values read from the PDFs."
                                                                }
                                                            }
                                                        }
                                                    },
                                                    enabled = !pdfRefreshing,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Re-read PDFs already in the library") }
                                                pdfRefreshStatus?.let {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Text(
                                                    "Books whose details you edited by hand are left alone.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                                            SectionLabel("Send to Kindle Email")

                                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                OutlinedTextField(
                                                    value = emailDraft,
                                                    onValueChange = { emailDraft = it },
                                                    placeholder = { Text("yourname@kindle.com") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Button(onClick = { onKindleEmailSave(emailDraft) }) { Text("Save") }
                                            }
                            }
                        }
                    }
                }
            }
        }
    }

    if (openSection == null) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            // Reading the settings means scrolling; a downward drag must not close the sheet.
            sheetGesturesEnabled = false,
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
                            Spacer(modifier = Modifier.height(12.dp))
                            SectionLabel("Appearance & Material You")

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppThemeMode.entries.forEach { m ->
                                    FilterChip(
                                        selected = themeMode == m,
                                        onClick = { onThemeModeChange(m) },
                                        label = { Text(m.label) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppAccent.entries.forEach { acc ->
                                    val isSelected = accent == acc
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { onAccentChange(acc) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(acc.swatchColor)
                                                .border(
                                                    width = if (isSelected) 3.dp else 1.dp,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Gray.copy(alpha = 0.4f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(acc.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }


                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("AMOLED Pitch-Black Dark UI", style = MaterialTheme.typography.bodyLarge)
                                    Text("Pure black backgrounds in Dark Mode", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = amoledDark, onCheckedChange = onAmoledChange)
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            SectionLabel("E-Reader Behavior")

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Reopen Last Book on Launch", style = MaterialTheme.typography.bodyLarge)
                                    Text("Wake straight into your current book like a Kindle", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = autoOpen,
                                    onCheckedChange = {
                                        autoOpen = it
                                        onAutoOpenChange(it)
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Check for new books on open", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "At most once a day",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoScan,
                                    onCheckedChange = {
                                        ThemePrefs.saveAutoScanOnOpen(context, it)
                                        autoScan = it
                                    }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            SectionLabel("Converted EPUB folder")

                            Text(
                                text = convertedOutputUri?.let { FileOpener.formatReadablePath(it) }
                                    ?: "App storage (default)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Converted books are saved here. If the folder becomes unavailable, app storage is used.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onPickConvertedFolder, modifier = Modifier.weight(1f)) {
                                    Text("Choose folder")
                                }
                                if (convertedOutputUri != null) {
                                    TextButton(onClick = onResetConvertedFolder) { Text("Use app storage") }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            SectionLabel("Added files")
                            Text(
                                "Files added with Add File or opened from another app are copied into the app and also saved in Downloads/MyEbookApp.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { openSection = "maintenance" },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Library maintenance", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Reading statistics, duplicates, covers, cache, activity log, removed books",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { openSection = "features" },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Additional features", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Read aloud, offline translation, book editor, PDF details, Send to Kindle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            SectionLabel("Backup & Restore")
                            Text(
                                "Save your library entries, reading progress, favorites, shelves, covers and settings to a .zip file. Restore it on this phone or a new one. Book files stored in the app are optional.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onBackup, modifier = Modifier.weight(1f)) {
                                    Text("Back up")
                                }
                                OutlinedButton(onClick = onRestore, modifier = Modifier.weight(1f)) {
                                    Text("Restore")
                                }
                            }

            
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            SectionLabel("Updates")
                            var updateCheck by remember { mutableStateOf(ThemePrefs.isUpdateCheckEnabled(context)) }
                            val updateState by UpdateChecker.state.collectAsState()
                            fun checkNow() {
                                scope.launch {
                                    UpdateChecker.check(context)
                                    ThemePrefs.saveLastUpdateCheck(context, System.currentTimeMillis())
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Check for updates", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Asks this project's server once a day for the newest build. Nothing about your library is sent.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = updateCheck,
                                    onCheckedChange = { enabled ->
                                        updateCheck = enabled
                                        ThemePrefs.saveUpdateCheckEnabled(context, enabled)
                                        if (enabled) checkNow()
                                    }
                                )
                            }
                            if (updateCheck) {
                                Spacer(Modifier.height(4.dp))
                                val current = updateState.current.ifBlank { UpdateChecker.currentVersion(context) }
                                when {
                                    updateState.checking -> Text("Checking…", style = MaterialTheme.typography.labelSmall)
                                    updateState.error != null -> Text(
                                        updateState.error ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    updateState.latest != null -> {
                                        Text(
                                            if (updateState.newer) "Version ${updateState.latest} is available."
                                            else "You have the newest version ($current).",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        val download = updateState.url
                                        if (updateState.newer && download != null) {
                                            val host = runCatching { Uri.parse(download).host.orEmpty() }.getOrDefault("")
                                            Button(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(download)))
                                                    }
                                                },
                                                modifier = Modifier.padding(top = 6.dp)
                                            ) {
                                                // Name the destination: an APK from an unfamiliar
                                                // domain is exactly what a careful reader refuses.
                                                Text(
                                                    when {
                                                        host.endsWith("github.com") -> "Download from GitHub"
                                                        host.isNotBlank() -> "Download from $host"
                                                        else -> "Open download page"
                                                    }
                                                )
                                            }
                                            if (host.isNotBlank()) {
                                                Text(
                                                    "The download opens on $host.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                TextButton(enabled = !updateState.checking, onClick = { checkNow() }) { Text("Check now") }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // The version lives at the bottom of the side menu.
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCredits) { Text("Credits") }
                }
            }
        }
    }

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

private fun dirSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format("%.1f MB", mb)
}

private fun computeStorageSummary(context: Context): String {
    val coversMb = formatMb(dirSizeBytes(File(context.filesDir, "covers")))
    val convertedMb = formatMb(dirSizeBytes(File(context.filesDir, "converted_epubs")))
    val cacheMb = formatMb(dirSizeBytes(context.cacheDir))
    return "Covers: $coversMb • Converted EPUBs: $convertedMb • Temp cache: $cacheMb"
}

private fun clearTempCache(context: Context) {
    context.cacheDir.listFiles()?.forEach { child ->
        if (child.name == "shared_books" ||
            child.name.startsWith("mobi_work_") ||
            child.name.startsWith("epub_edit_") ||
            child.name == "current_book.epub"
        ) {
            runCatching { child.deleteRecursively() }
        }
    }
}
