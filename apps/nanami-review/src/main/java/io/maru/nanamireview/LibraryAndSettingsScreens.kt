package io.maru.nanamireview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun LibraryAndImportScreen(
    courses: List<ReviewCourse>,
    activeCourseId: String,
    settings: ReviewSettingsState,
    platform: NanamiReviewPlatform,
    repository: NanamiReviewRepository,
    onCourseOpened: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pickedFile by remember { mutableStateOf<PickedStudyFile?>(null) }
    var customCourseTitle by remember { mutableStateOf("") }
    var pdfStartPage by remember { mutableStateOf("1") }
    var pdfEndPage by remember { mutableStateOf("6") }
    var appendTargetId by remember { mutableStateOf<String?>(null) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val customCourses = courses.filterNot { it.builtIn }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Hybrid Importer Card
        item {
            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ADD YOUR OWN FILES (HYBRID INGESTION)", color = ReviewAccentText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Import Markdown (.md), TXT, CSV, JSON courses 100% offline, OR ingest scanned PDFs (like ELEX-Proj.-Padayon.pdf) and lecture photos via Nanami AI into adaptive lessons.",
                        color = ReviewTextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewPrimaryButton(
                            text = "Pick File (.md / .pdf / .png / .csv)",
                            enabled = busyMessage == null,
                            onClick = {
                                scope.launch {
                                    val picked = platform.pickStudyFile()
                                    if (picked != null) {
                                        pickedFile = picked
                                        customCourseTitle = picked.name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
                                        if (picked.pageCount > 0) {
                                            pdfStartPage = "1"
                                            pdfEndPage = picked.pageCount.coerceAtMost(6).toString()
                                        }
                                        statusBanner = true to "Loaded ${picked.name}" + if (picked.pageCount > 0) " (${picked.pageCount} pages)" else ""
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (platform.isDesktop) {
                            ReviewSecondaryButton(
                                text = "Import Folder (.md)",
                                enabled = busyMessage == null,
                                onClick = {
                                    scope.launch {
                                        busyMessage = "Scanning folder..."
                                        val files = platform.pickStudyFolderFiles()
                                        if (files.isEmpty()) {
                                            busyMessage = null
                                            return@launch
                                        }
                                        var targetId: String? = null
                                        var totalAdded = 0
                                        files.forEach { f ->
                                            val txt = f.textContent.orEmpty()
                                            if (txt.isNotBlank()) {
                                                LocalStudyParser.parseFile(f.name, f.extension, txt).onSuccess { parsed ->
                                                    val saved = repository.addOrAppendCourse(parsed, appendToCourseId = targetId)
                                                    targetId = saved.id
                                                    totalAdded += parsed.allExercises().size
                                                }
                                            }
                                        }
                                        busyMessage = null
                                        if (targetId != null) {
                                            statusBanner = true to "Imported ${files.size} file(s) ($totalAdded exercises) offline!"
                                            platform.showToast("Folder imported ($totalAdded exercises)")
                                        } else {
                                            statusBanner = false to "No parseable .md/.txt/.csv/.json files found in that folder."
                                        }
                                    }
                                }
                            )
                        }
                    }

                    val pf = pickedFile
                    if (pf != null) {
                        val ext = pf.extension.lowercase()
                        val isPdf = ext == "pdf"
                        val isImage = ext in setOf("png", "jpg", "jpeg", "webp")

                        Box(Modifier.fillMaxWidth().background(ReviewPanelDeep).border(1.dp, ReviewBorder).padding(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(pf.name, color = ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                                    ReviewTag(if (isPdf) "PDF ${pf.pageCount}p" else ext.uppercase(), color = ReviewPurple)
                                }

                                OutlinedTextField(
                                    value = customCourseTitle,
                                    onValueChange = { customCourseTitle = it },
                                    singleLine = true,
                                    label = { Text("Course / Deck Title") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ReviewAccent,
                                        unfocusedBorderColor = ReviewBorder,
                                        focusedTextColor = ReviewTextStrong,
                                        unfocusedTextColor = ReviewTextStrong,
                                        focusedContainerColor = ReviewPanel,
                                        unfocusedContainerColor = ReviewPanel
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (isPdf) {
                                    Text(
                                        "Scanned PDF Page Chunk (recommended 4 to 8 pages per AI pass for crisp accuracy):",
                                        color = ReviewTextMuted,
                                        fontSize = 12.sp
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = pdfStartPage,
                                            onValueChange = { pdfStartPage = it.filter(Char::isDigit) },
                                            singleLine = true,
                                            label = { Text("Start Page") },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ReviewAccent,
                                                unfocusedBorderColor = ReviewBorder,
                                                focusedTextColor = ReviewTextStrong,
                                                unfocusedTextColor = ReviewTextStrong
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = pdfEndPage,
                                            onValueChange = { pdfEndPage = it.filter(Char::isDigit) },
                                            singleLine = true,
                                            label = { Text("End Page (max ${pf.pageCount.coerceAtLeast(1)})") },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ReviewAccent,
                                                unfocusedBorderColor = ReviewBorder,
                                                focusedTextColor = ReviewTextStrong,
                                                unfocusedTextColor = ReviewTextStrong
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Optional: Append to an existing custom course (great for ingesting multi-part PDFs like Padayon!)
                                if (customCourses.isNotEmpty()) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("Target:", color = ReviewTextMuted, fontSize = 12.sp)
                                        ReviewSecondaryButton(
                                            text = if (appendTargetId == null) "New Course" else "Append -> ${customCourses.firstOrNull { it.id == appendTargetId }?.title?.take(18) ?: "Deck"}",
                                            onClick = {
                                                val ids = listOf<String?>(null) + customCourses.map { it.id }
                                                val nextIdx = (ids.indexOf(appendTargetId) + 1) % ids.size
                                                appendTargetId = ids[nextIdx]
                                            }
                                        )
                                    }
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!isImage) {
                                        ReviewSecondaryButton(
                                            text = "Parse Offline (Fast)",
                                            enabled = busyMessage == null,
                                            onClick = {
                                                scope.launch {
                                                    busyMessage = "Parsing locally..."
                                                    val rawText = if (isPdf) platform.extractPdfText(pf) else pf.textContent.orEmpty()
                                                    if (rawText.isBlank()) {
                                                        busyMessage = null
                                                        statusBanner = false to "No selectable text found (this PDF looks scanned!). Click 'Ingest with Nanami AI' instead."
                                                        return@launch
                                                    }
                                                    val res = LocalStudyParser.parseFile(pf.name, pf.extension, rawText, customCourseTitle.trim())
                                                    busyMessage = null
                                                    res.onSuccess { course ->
                                                        val saved = repository.addOrAppendCourse(course, appendTargetId)
                                                        statusBanner = true to "Offline import complete: ${course.allExercises().size} exercises added to ${saved.title}!"
                                                        platform.showToast("Added ${course.allExercises().size} exercises")
                                                    }.onFailure { err ->
                                                        statusBanner = false to (err.message ?: "Local parse failed.")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    ReviewPrimaryButton(
                                        text = "Ingest with Nanami AI",
                                        enabled = busyMessage == null,
                                        onClick = {
                                            scope.launch {
                                                busyMessage = "Preparing document pages..."
                                                val pageImages: List<RenderedPageImage>
                                                val pageLabel: String
                                                var textExtra: String? = pf.textContent

                                                if (isPdf) {
                                                    val start = (pdfStartPage.toIntOrNull() ?: 1).coerceAtLeast(1)
                                                    val maxP = pf.pageCount.coerceAtLeast(start)
                                                    val end = (pdfEndPage.toIntOrNull() ?: start).coerceIn(start, (start + 9).coerceAtMost(maxP))
                                                    pageLabel = "Pages $start to $end"
                                                    busyMessage = "Rasterizing PDF pages $start..$end..."
                                                    val rast = platform.rasterizePdfPages(pf, start, end)
                                                    if (rast.isFailure) {
                                                        busyMessage = null
                                                        statusBanner = false to "PDF render failed: ${rast.exceptionOrNull()?.message}"
                                                        return@launch
                                                    }
                                                    pageImages = rast.getOrThrow()
                                                    textExtra = platform.extractPdfText(pf).takeIf { it.length > 100 }
                                                } else if (isImage) {
                                                    pageLabel = "Image Note"
                                                    val prep = platform.prepareImageAttachment(pf)
                                                    if (prep.isFailure) {
                                                        busyMessage = null
                                                        statusBanner = false to "Image prep failed: ${prep.exceptionOrNull()?.message}"
                                                        return@launch
                                                    }
                                                    pageImages = listOf(prep.getOrThrow())
                                                    textExtra = null
                                                } else {
                                                    pageLabel = "Full Document"
                                                    pageImages = emptyList()
                                                }

                                                val res = NanamiAiIngestionClient.ingestToCourse(
                                                    courseTitle = customCourseTitle.ifBlank { pf.name },
                                                    sourceName = pf.name,
                                                    pageLabel = pageLabel,
                                                    textContent = textExtra,
                                                    pageImages = pageImages,
                                                    settings = settings,
                                                    onStatus = { msg -> busyMessage = msg }
                                                )
                                                busyMessage = null
                                                res.onSuccess { course ->
                                                    val saved = repository.addOrAppendCourse(course, appendTargetId)
                                                    statusBanner = true to "Nanami AI generated ${course.allExercises().size} exercises, ${course.formulas.size} formulas, and ${course.traps.size} traps!"
                                                    platform.showToast("Deck ready: ${saved.title}")
                                                    // Auto-advance page range for smooth next batch of scanned PDF!
                                                    if (isPdf && pf.pageCount > 0) {
                                                        val prevEnd = pdfEndPage.toIntOrNull() ?: 6
                                                        if (prevEnd < pf.pageCount) {
                                                            pdfStartPage = (prevEnd + 1).toString()
                                                            pdfEndPage = (prevEnd + 6).coerceAtMost(pf.pageCount).toString()
                                                            appendTargetId = saved.id
                                                        }
                                                    }
                                                }.onFailure { err ->
                                                    statusBanner = false to (err.message ?: "AI ingestion failed.")
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    if (busyMessage != null) {
                        Text("Working: $busyMessage", color = ReviewWarning, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    statusBanner?.let { (ok, msg) ->
                        Surface(
                            shape = ReviewShape,
                            color = if (ok) ReviewSuccessBg else ReviewDangerBg,
                            border = BorderStroke(1.dp, if (ok) ReviewSuccess else ReviewDanger),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(msg, color = if (ok) ReviewSuccess else ReviewDanger, fontSize = 12.5.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        }

        // Backup & Transfer Card (Phone <-> Desktop offline JSON transfer)
        item {
            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BACKUP & TRANSFER (PHONE <-> PC)", color = ReviewPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Export your XP, streak, SM-2 card schedules, and all imported courses to a single JSON file to move cleanly between Android and Windows.",
                        color = ReviewTextMuted,
                        fontSize = 12.sp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewSecondaryButton(
                            text = "Export JSON Backup",
                            onClick = {
                                scope.launch {
                                    val json = repository.exportBackupJson()
                                    val fname = "nanami-review-backup-${AdaptiveEngine.currentEpochDay()}.json"
                                    platform.exportBackupJson(fname, json).onSuccess { where ->
                                        statusBanner = true to "Backup saved to: $where"
                                        platform.showToast("Backup exported!")
                                    }.onFailure { err ->
                                        statusBanner = false to "Export failed: ${err.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ReviewSecondaryButton(
                            text = "Restore JSON Backup",
                            onClick = {
                                scope.launch {
                                    platform.importBackupJson().onSuccess { raw ->
                                        if (raw != null) {
                                            repository.importBackupJson(raw).onSuccess { msg ->
                                                statusBanner = true to msg
                                                platform.showToast("Backup restored!")
                                            }.onFailure { err ->
                                                statusBanner = false to "Restore failed: ${err.message}"
                                            }
                                        }
                                    }.onFailure { err ->
                                        statusBanner = false to "Picker failed: ${err.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Installed Courses List
        item {
            Text("YOUR COURSES (${courses.size})", color = ReviewAccentText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        items(courses, key = { it.id }) { course ->
            val isActive = course.id == activeCourseId
            Surface(
                shape = ReviewShape,
                color = if (isActive) ReviewAccentSoft else ReviewPanel,
                border = BorderStroke(1.dp, if (isActive) ReviewAccent else ReviewBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        repository.selectActiveCourse(course.id)
                        onCourseOpened(course.id)
                    }
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(course.title, color = ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            if (course.builtIn) ReviewTag("BUILT-IN", color = ReviewSuccess)
                            if (isActive) ReviewTag("ACTIVE", color = ReviewAccentText)
                        }
                        Text(course.subtitle, color = ReviewTextMuted, fontSize = 12.sp)
                        Text(course.sourceLabel, color = ReviewTextFaint, fontSize = 11.sp)
                    }
                    if (!course.builtIn) {
                        IconButton(onClick = { repository.deleteCustomCourse(course.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete course", tint = ReviewDanger)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SettingsAndUpdatesScreen(
    settings: ReviewSettingsState,
    platform: NanamiReviewPlatform,
    repository: NanamiReviewRepository
) {
    val scope = rememberCoroutineScope()
    var apiKeyInput by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var updateInfo by remember { mutableStateOf<NanamiReviewUpdate?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloading by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Daily Goal & Learning Preferences
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DAILY STUDY HABITS", color = ReviewAccentText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Daily XP Goal (${settings.dailyGoalXp} XP/day):", color = ReviewTextStrong, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "Casual", 50 to "Regular", 80 to "Board Grind", 120 to "Intense").forEach { (goal, label) ->
                            val active = settings.dailyGoalXp == goal
                            Surface(
                                shape = ReviewShape,
                                color = if (active) ReviewAccentSoft else ReviewPanelAlt,
                                border = BorderStroke(1.dp, if (active) ReviewAccent else ReviewBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { repository.updateSettings { it.copy(dailyGoalXp = goal) } }
                            ) {
                                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$goal", color = if (active) ReviewAccentText else ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(label, color = ReviewTextMuted, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Chibi Nami Reactions", color = ReviewTextStrong, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show expressive Nanami coaching banners on streaks and lessons", color = ReviewTextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = settings.chibiReactionsEnabled,
                            onCheckedChange = { checked -> repository.updateSettings { it.copy(chibiReactionsEnabled = checked) } }
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Always Show Mental Models", color = ReviewTextStrong, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Display intuition analogies right under each answer explanation", color = ReviewTextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = settings.showMentalModelsByDefault,
                            onCheckedChange = { checked -> repository.updateSettings { it.copy(showMentalModelsByDefault = checked) } }
                        )
                    }
                }
            }
        }

        // Hybrid AI Ingestion Config
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("NANAMI AI INGESTION ENGINE", color = ReviewPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Default mode works immediately with zero API key via nanami-ai.pages.dev. Optionally enable Pro Gateway with an nmn_... key for heavy multi-page PDF batches.",
                        color = ReviewTextMuted,
                        fontSize = 12.sp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Use /api/v1 Gateway with nmn_ Key", color = ReviewTextStrong, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = settings.aiUseProEndpoint,
                            onCheckedChange = { checked -> repository.updateSettings { it.copy(aiUseProEndpoint = checked) } }
                        )
                    }
                    if (settings.aiUseProEndpoint) {
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            singleLine = true,
                            label = { Text("Nanami Gateway API Key (nmn_...)") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ReviewAccent,
                                unfocusedBorderColor = ReviewBorder,
                                focusedTextColor = ReviewTextStrong,
                                unfocusedTextColor = ReviewTextStrong
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ReviewPrimaryButton(
                            text = "Save API Key",
                            onClick = {
                                repository.updateSettings { it.copy(aiApiKey = apiKeyInput.trim()) }
                                platform.showToast("API key saved locally")
                            }
                        )
                    }
                }
            }
        }

        // Dual-Channel App Updates (Option 1 Stable / Rotator)
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APP UPDATES & BUILD INFO", color = ReviewSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Nanami Review ${NanamiReviewVersion.displayVersion(platform.appVersionName)} (code ${platform.appVersionCode}, ${if (platform.isDesktop) "Windows KMP" else "Android"})",
                        color = ReviewTextStrong,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewSecondaryButton(
                            text = "Check Stable",
                            enabled = !downloading,
                            onClick = {
                                scope.launch {
                                    updateStatus = "Checking Stable release..."
                                    val found = runCatching { platform.checkStableUpdate() }.getOrNull()
                                    updateInfo = found
                                    updateStatus = if (found != null) "Update available: ${found.displayLabel}" else "You are on the latest Stable release."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ReviewSecondaryButton(
                            text = "Check Rotator",
                            enabled = !downloading,
                            onClick = {
                                scope.launch {
                                    updateStatus = "Checking Rotator channel..."
                                    val found = runCatching { platform.checkRotatorUpdate() }.getOrNull()
                                    updateInfo = found
                                    updateStatus = if (found != null) "Rotator available: ${found.displayLabel}" else "You are on the latest Rotator build."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    updateInfo?.let { upd ->
                        ReviewPrimaryButton(
                            text = if (downloading) "Downloading ${(downloadProgress * 100).toInt()}%..." else "Install ${upd.displayLabel} (SHA-256 Verified)",
                            enabled = !downloading,
                            color = ReviewSuccess,
                            onClick = {
                                scope.launch {
                                    downloading = true
                                    val res = platform.downloadAndInstallUpdate(upd, allowSameCode = true) { p -> downloadProgress = p }
                                    downloading = false
                                    updateStatus = res.getOrElse { "Install error: ${it.message}" }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    updateStatus?.let { Text(it, color = ReviewTextMuted, fontSize = 12.sp) }
                }
            }
        }

        // Reset progress
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewDanger.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Reset Progress & Streak", color = ReviewDanger, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Clears XP, streak, and SM-2 card schedules (keeps custom courses).", color = ReviewTextMuted, fontSize = 11.5.sp)
                    }
                    ReviewSecondaryButton(
                        text = "Reset",
                        borderColor = ReviewDanger,
                        textColor = ReviewDanger,
                        onClick = {
                            repository.resetProgressOnly()
                            platform.showToast("Progress reset.")
                        }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
