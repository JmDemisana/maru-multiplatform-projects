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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
    var detectedPdfHasText by remember { mutableStateOf(false) }
    var customCourseTitle by remember { mutableStateOf("") }
    var pdfStartPage by remember { mutableStateOf("1") }
    var pdfEndPage by remember { mutableStateOf("6") }
    var appendTargetId by remember { mutableStateOf<String?>(null) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val customCourses = courses.filterNot { it.builtIn }

    fun runOfflineImport(pf: PickedStudyFile) {
        scope.launch {
            busyMessage = "Building lessons offline..."
            val isPdf = pf.extension.equals("pdf", ignoreCase = true)
            val rawText = if (isPdf) platform.extractPdfText(pf) else pf.textContent.orEmpty()
            if (rawText.isBlank()) {
                busyMessage = null
                statusBanner = false to "This PDF is image-scanned (no selectable text). Tap 'Generate Lessons with Nanami AI' instead."
                return@launch
            }
            val res = LocalStudyParser.parseFile(pf.name, pf.extension, rawText, customCourseTitle.trim())
            busyMessage = null
            res.onSuccess { course ->
                val saved = repository.addOrAppendCourse(course, appendTargetId)
                statusBanner = true to "Done! Created ${course.allExercises().size} exercises in '${saved.title}'. Tap it below to study."
                platform.showToast("Imported ${course.allExercises().size} exercises!")
            }.onFailure { err ->
                statusBanner = false to (err.message ?: "Local import could not find structured notes. Try Nanami AI instead.")
            }
        }
    }

    fun runAiImport(pf: PickedStudyFile) {
        scope.launch {
            val ext = pf.extension.lowercase()
            val isPdf = ext == "pdf"
            val isImage = ext in setOf("png", "jpg", "jpeg", "webp")

            busyMessage = "Preparing file..."
            val pageImages: List<RenderedPageImage>
            val pageLabel: String
            var textExtra: String? = pf.textContent

            if (isPdf) {
                val start = (pdfStartPage.toIntOrNull() ?: 1).coerceAtLeast(1)
                val maxP = pf.pageCount.coerceAtLeast(start)
                val end = (pdfEndPage.toIntOrNull() ?: start).coerceIn(start, (start + 9).coerceAtMost(maxP))
                pageLabel = "Pages $start to $end"
                busyMessage = "Rendering PDF pages $start to $end..."
                val rast = platform.rasterizePdfPages(pf, start, end)
                if (rast.isFailure) {
                    busyMessage = null
                    statusBanner = false to "Could not read PDF pages: ${rast.exceptionOrNull()?.message}"
                    return@launch
                }
                pageImages = rast.getOrThrow()
                textExtra = if (detectedPdfHasText) platform.extractPdfText(pf).takeIf { it.length > 100 } else null
            } else if (isImage) {
                pageLabel = "Photo Note"
                val prep = platform.prepareImageAttachment(pf)
                if (prep.isFailure) {
                    busyMessage = null
                    statusBanner = false to "Could not read photo: ${prep.exceptionOrNull()?.message}"
                    return@launch
                }
                pageImages = listOf(prep.getOrThrow())
                textExtra = null
            } else {
                pageLabel = "Full Notes"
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
                statusBanner = true to "Ready! Nanami AI created ${course.allExercises().size} textbook drills and ${course.formulas.size} formulas in '${saved.title}'."
                platform.showToast("Deck ready: ${saved.title}")
                if (isPdf && pf.pageCount > 0) {
                    val prevEnd = pdfEndPage.toIntOrNull() ?: 6
                    if (prevEnd < pf.pageCount) {
                        pdfStartPage = (prevEnd + 1).toString()
                        pdfEndPage = (prevEnd + 6).coerceAtMost(pf.pageCount).toString()
                        appendTargetId = saved.id
                    }
                }
            }.onFailure { err ->
                statusBanner = false to (err.message ?: "AI import failed. Check internet connection and try a 4-page batch.")
            }
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Step-by-Step Guided File Importer
        item {
            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ADD YOUR OWN FILES", color = ReviewAccentText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Step 1: Pick any study file (.md, .pdf, .csv, .txt, or photo). Nanami Review auto-detects whether to import instantly offline or read scanned pages with AI.",
                        color = ReviewTextMuted,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewPrimaryButton(
                            text = "Choose Study File",
                            enabled = busyMessage == null,
                            onClick = {
                                scope.launch {
                                    val picked = platform.pickStudyFile()
                                    if (picked != null) {
                                        pickedFile = picked
                                        appendTargetId = null
                                        customCourseTitle = picked.name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
                                        if (picked.extension.equals("pdf", ignoreCase = true)) {
                                            pdfStartPage = "1"
                                            pdfEndPage = picked.pageCount.coerceAtMost(6).toString()
                                            busyMessage = "Checking PDF type..."
                                            val sample = platform.extractPdfText(picked)
                                            detectedPdfHasText = sample.length > 150
                                            busyMessage = null
                                            statusBanner = true to if (detectedPdfHasText) {
                                                "Text PDF loaded (${picked.pageCount} pages). Ready for instant offline or AI import."
                                            } else {
                                                "Scanned PDF detected (${picked.pageCount} pages). Nanami AI will read pages visually in 6-page batches."
                                            }
                                        } else {
                                            detectedPdfHasText = false
                                            statusBanner = true to "Loaded ${picked.name}."
                                        }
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
                                        busyMessage = "Importing folder..."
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
                                            statusBanner = true to "Imported ${files.size} file(s) with $totalAdded textbook drills!"
                                            platform.showToast("Folder imported ($totalAdded drills)")
                                        } else {
                                            statusBanner = false to "No readable .md, .txt, .csv, or .json files found in that folder."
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
                        val recommendAi = isImage || (isPdf && !detectedPdfHasText)

                        Box(Modifier.fillMaxWidth().background(ReviewPanelDeep).border(1.dp, ReviewBorder).padding(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Step 2: ${pf.name}", color = ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                                    ReviewTag(
                                        text = when {
                                            isPdf && !detectedPdfHasText -> "SCANNED PDF (${pf.pageCount}p)"
                                            isPdf -> "TEXT PDF (${pf.pageCount}p)"
                                            isImage -> "PHOTO"
                                            else -> "OFFLINE READY"
                                        },
                                        color = if (recommendAi) ReviewPurple else ReviewSuccess
                                    )
                                }

                                OutlinedTextField(
                                    value = customCourseTitle,
                                    onValueChange = { customCourseTitle = it },
                                    singleLine = true,
                                    label = { Text("Deck Name") },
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
                                    Text("Pick a 4 to 6 page batch (after importing, this auto-advances to the next pages):", color = ReviewTextMuted, fontSize = 12.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = pdfStartPage,
                                            onValueChange = { pdfStartPage = it.filter(Char::isDigit) },
                                            singleLine = true,
                                            label = { Text("From Page") },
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
                                            label = { Text("To Page (max ${pf.pageCount.coerceAtLeast(1)})") },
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

                                if (customCourses.isNotEmpty()) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Save into:", color = ReviewTextMuted, fontSize = 12.sp)
                                        ReviewSecondaryButton(
                                            text = if (appendTargetId == null) "Brand New Course" else "Add to: ${customCourses.firstOrNull { it.id == appendTargetId }?.title?.take(20) ?: "Course"}",
                                            onClick = {
                                                val ids = listOf<String?>(null) + customCourses.map { it.id }
                                                appendTargetId = ids[(ids.indexOf(appendTargetId) + 1) % ids.size]
                                            }
                                        )
                                    }
                                }

                                // Smart Primary Button based on file type (zero guesswork!)
                                if (recommendAi) {
                                    ReviewPrimaryButton(
                                        text = if (isPdf) "Generate Lessons (Pages $pdfStartPage-$pdfEndPage via AI)" else "Generate Lessons from Photo (AI)",
                                        enabled = busyMessage == null,
                                        onClick = { runAiImport(pf) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReviewPrimaryButton(
                                            text = "Import Instantly (Offline)",
                                            enabled = busyMessage == null,
                                            onClick = { runOfflineImport(pf) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReviewSecondaryButton(
                                            text = "Use Nanami AI",
                                            enabled = busyMessage == null,
                                            onClick = { runAiImport(pf) }
                                        )
                                    }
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

        // Installed Courses List
        item {
            Text("YOUR COURSES (${courses.size}) — TAP TO STUDY", color = ReviewAccentText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
    var showAdvancedAi by remember { mutableStateOf(settings.aiUseProEndpoint) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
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

        // Study Preferences
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DAILY STUDY GOAL", color = ReviewAccentText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
                                    Text("$goal XP", color = if (active) ReviewAccentText else ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(label, color = ReviewTextMuted, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Chibi Nami Coaching", color = ReviewTextStrong, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Show playful Nanami reactions during lessons and streaks", color = ReviewTextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = settings.chibiReactionsEnabled,
                            onCheckedChange = { checked -> repository.updateSettings { it.copy(chibiReactionsEnabled = checked) } }
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Show Intuition Tips", color = ReviewTextStrong, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Include quick mental-model analogies under every solution", color = ReviewTextMuted, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = settings.showMentalModelsByDefault,
                            onCheckedChange = { checked -> repository.updateSettings { it.copy(showMentalModelsByDefault = checked) } }
                        )
                    }
                }
            }
        }

        // Phone <-> PC Backup & Transfer
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BACKUP & TRANSFER (PHONE <-> PC)", color = ReviewPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Export your XP, streak, review schedule, and custom decks to one JSON file to move cleanly between Android and Windows.",
                        color = ReviewTextMuted,
                        fontSize = 12.sp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewSecondaryButton(
                            text = "Export Backup JSON",
                            onClick = {
                                scope.launch {
                                    val json = repository.exportBackupJson()
                                    val fname = "nanami-review-backup-${AdaptiveEngine.currentEpochDay()}.json"
                                    platform.exportBackupJson(fname, json).onSuccess { where ->
                                        backupStatus = "Saved backup to: $where"
                                        platform.showToast("Backup exported!")
                                    }.onFailure { err ->
                                        backupStatus = "Export failed: ${err.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ReviewSecondaryButton(
                            text = "Restore Backup JSON",
                            onClick = {
                                scope.launch {
                                    platform.importBackupJson().onSuccess { raw ->
                                        if (raw != null) {
                                            repository.importBackupJson(raw).onSuccess { msg ->
                                                backupStatus = msg
                                                platform.showToast("Backup restored!")
                                            }.onFailure { err ->
                                                backupStatus = "Restore failed: ${err.message}"
                                            }
                                        }
                                    }.onFailure { err ->
                                        backupStatus = "Picker failed: ${err.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    backupStatus?.let { Text(it, color = ReviewSuccess, fontSize = 12.sp) }
                }
            }
        }

        // App Updates
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("APP UPDATES", color = ReviewSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(
                        "Nanami Review ${NanamiReviewVersion.displayVersion(platform.appVersionName)} (${if (platform.isDesktop) "Windows KMP" else "Android"})",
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
                                    updateStatus = "Checking Stable..."
                                    val found = runCatching { platform.checkStableUpdate() }.getOrNull()
                                    updateInfo = found
                                    updateStatus = if (found != null) "Available: ${found.displayLabel}" else "Already on latest Stable."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ReviewSecondaryButton(
                            text = "Check Rotator",
                            enabled = !downloading,
                            onClick = {
                                scope.launch {
                                    updateStatus = "Checking Rotator..."
                                    val found = runCatching { platform.checkRotatorUpdate() }.getOrNull()
                                    updateInfo = found
                                    updateStatus = if (found != null) "Available: ${found.displayLabel}" else "Already on latest Rotator."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    updateInfo?.let { upd ->
                        ReviewPrimaryButton(
                            text = if (downloading) "Downloading ${(downloadProgress * 100).toInt()}%..." else "Install ${upd.displayLabel}",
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

        // Collapsible Optional AI Key Section
        item {
            Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedAi = !showAdvancedAi },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Advanced: Nanami AI Gateway Key (Optional)", color = ReviewTextMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (showAdvancedAi) "Hide" else "Configure", color = ReviewAccentText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (showAdvancedAi) {
                        Text(
                            "PDF ingestion already works out of the box with no key. Turn this on only if you want to route through your personal nmn_... gateway key.",
                            color = ReviewTextMuted,
                            fontSize = 12.sp
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Use /api/v1 Gateway Key", color = ReviewTextStrong, fontSize = 13.sp)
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
                                label = { Text("API Key (nmn_...)") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ReviewAccent,
                                    unfocusedBorderColor = ReviewBorder,
                                    focusedTextColor = ReviewTextStrong,
                                    unfocusedTextColor = ReviewTextStrong
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ReviewPrimaryButton(
                                text = "Save Key",
                                onClick = {
                                    repository.updateSettings { it.copy(aiApiKey = apiKeyInput.trim()) }
                                    platform.showToast("API key saved")
                                }
                            )
                        }
                    }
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
                        Text("Clears XP and review history while keeping your imported courses.", color = ReviewTextMuted, fontSize = 11.5.sp)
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
