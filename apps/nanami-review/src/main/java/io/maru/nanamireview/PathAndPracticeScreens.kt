package io.maru.nanamireview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun SkillPathScreen(
    courses: List<ReviewCourse>,
    activeCourse: ReviewCourse,
    progress: UserProgressState,
    settings: ReviewSettingsState,
    onSelectCourse: (String) -> Unit,
    onStartLesson: (ReviewLesson) -> Unit,
    onStartAdaptiveDaily: () -> Unit
) {
    val dueCount = remember(activeCourse.id, progress.sm2States) {
        AdaptiveEngine.countDueCards(activeCourse, progress)
    }
    val allLessons = remember(activeCourse.id) { activeCourse.allLessons() }
    val nextUpLesson = remember(allLessons, progress.completedLessonIds) {
        allLessons.firstOrNull { it.id !in progress.completedLessonIds } ?: allLessons.firstOrNull()
    }
    val dailyGoalFrac = (progress.dailyXpToday.toFloat() / progress.dailyGoalXp.coerceAtLeast(10).toFloat()).coerceIn(0f, 1f)
    var showQuests by remember { mutableStateOf(false) }
    val questsDone = progress.dailyQuests.count { it.completed }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Course switcher (only shown if custom courses exist)
        if (courses.size > 1) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    courses.forEach { c ->
                        val active = c.id == activeCourse.id
                        Surface(
                            shape = ReviewShape,
                            color = if (active) ReviewAccentSoft else ReviewPanel,
                            border = BorderStroke(1.dp, if (active) ReviewAccent else ReviewBorder),
                            modifier = Modifier.clickable { onSelectCourse(c.id) }
                        ) {
                            Text(
                                text = c.title,
                                color = if (active) ReviewAccentText else ReviewTextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Single clean "Next Up" Hero Card (clear primary action, zero clutter)
        item {
            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(activeCourse.title, color = ReviewAccentText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            Text(
                                text = nextUpLesson?.let { "Up Next: ${it.title}" } ?: "Course Complete!",
                                color = ReviewTextStrong,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = nextUpLesson?.subtitle ?: activeCourse.subtitle,
                                color = ReviewTextMuted,
                                fontSize = 12.5.sp
                            )
                        }
                        ReviewTag(
                            text = if (dailyGoalFrac >= 1f) "GOAL HIT" else "${progress.dailyXpToday}/${progress.dailyGoalXp} XP",
                            color = if (dailyGoalFrac >= 1f) ReviewSuccess else ReviewAccentText
                        )
                    }

                    ReviewProgressBar(
                        fraction = dailyGoalFrac,
                        color = if (dailyGoalFrac >= 1f) ReviewSuccess else ReviewAccent
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (nextUpLesson != null) {
                            ReviewPrimaryButton(
                                text = "Start Next Lesson",
                                onClick = { onStartLesson(nextUpLesson) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        ReviewSecondaryButton(
                            text = if (dueCount > 0) "Smart Review ($dueCount due)" else "Daily Mix",
                            borderColor = if (dueCount > 0) ReviewWarning else ReviewBorderStrong,
                            textColor = if (dueCount > 0) ReviewWarning else ReviewTextStrong,
                            onClick = onStartAdaptiveDaily,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Compact expandable Daily Goals strip right inside the hero card
                    if (progress.dailyQuests.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(ReviewPanelDeep)
                                .border(1.dp, ReviewBorder)
                                .clickable { showQuests = !showQuests }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Today's Goals: $questsDone / ${progress.dailyQuests.size} done   |   Level ${progress.level}   |   ${progress.streakFreezes} Streak Freezes",
                                color = ReviewTextMuted,
                                fontSize = 11.5.sp
                            )
                            Text(
                                if (showQuests) "Hide" else "Details",
                                color = ReviewAccentText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (showQuests) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .background(ReviewPanelDeep)
                                    .border(1.dp, ReviewBorder)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                progress.dailyQuests.forEach { quest ->
                                    val frac = (quest.progress.toFloat() / quest.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(quest.title, color = ReviewTextStrong, fontSize = 12.sp)
                                            Text(
                                                if (quest.completed) "Done +${quest.xpReward} XP" else "${quest.progress}/${quest.target}",
                                                color = if (quest.completed) ReviewSuccess else ReviewTextMuted,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        ReviewProgressBar(fraction = frac, color = if (quest.completed) ReviewSuccess else ReviewWarning)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional Chibi Nami Nudge
        if (settings.chibiReactionsEnabled) {
            item {
                ChibiNamiReactionBanner(
                    message = when {
                        progress.dailyXpToday >= progress.dailyGoalXp ->
                            "Daily goal cleared! You can call it a win or push ahead to the next lesson, Senpai."
                        dueCount > 0 ->
                            "You have $dueCount card(s) ready for Smart Review today. Knock those out before they fade!"
                        else ->
                            "Hit 'Start Next Lesson' above to keep your streak climbing. Easy 5 minutes!"
                    },
                    accent = if (progress.dailyXpToday >= progress.dailyGoalXp) ReviewSuccess else ReviewAccent,
                    enabled = true
                )
            }
        }

        // Clean Aligned Unit Cards with Numbered Lessons
        items(activeCourse.units.sortedBy { it.order }, key = { it.id }) { unit ->
            val unitAccent = Color(unit.accentHex)
            val masteryPct = (AdaptiveEngine.unitMastery(unit, progress) * 100f).roundToInt()

            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Unit Header
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(unit.title, color = ReviewTextStrong, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            if (unit.subtitle.isNotBlank()) {
                                Text(unit.subtitle, color = ReviewTextMuted, fontSize = 12.sp)
                            }
                        }
                        ReviewTag("$masteryPct%", color = unitAccent)
                    }
                    ReviewProgressBar(fraction = masteryPct / 100f, color = unitAccent)

                    // Clean Numbered Lesson Rows
                    val sortedLessons = unit.lessons.sortedBy { it.order }
                    sortedLessons.forEachIndexed { idx, lesson ->
                        val completed = lesson.id in progress.completedLessonIds
                        val needsRepair = AdaptiveEngine.lessonNeedsRepair(lesson, progress)
                        val isNextUp = lesson.id == nextUpLesson?.id
                        val bestAcc = progress.lessonBestAccuracy[lesson.id]?.let { "${(it * 100f).roundToInt()}%" }

                        val rowBorder = when {
                            needsRepair -> ReviewWarning
                            isNextUp -> unitAccent
                            completed -> ReviewSuccess
                            else -> ReviewBorder
                        }
                        val rowBg = when {
                            needsRepair -> ReviewWarningBg
                            isNextUp -> unitAccent.copy(alpha = 0.12f)
                            completed -> ReviewSuccessBg
                            else -> ReviewPanelAlt
                        }

                        Surface(
                            shape = ReviewShape,
                            color = rowBg,
                            border = BorderStroke(1.dp, rowBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onStartLesson(lesson) }
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .background(ReviewPanelDeep)
                                        .border(1.dp, rowBorder),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (needsRepair) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = ReviewWarning, modifier = Modifier.size(18.dp))
                                    } else if (completed) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = ReviewSuccess, modifier = Modifier.size(18.dp))
                                    } else {
                                        Text("${idx + 1}", color = rowBorder, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(lesson.title, color = ReviewTextStrong, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${lesson.subtitle} (${lesson.exercises.size} drills)",
                                        color = ReviewTextMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                                when {
                                    needsRepair -> ReviewTag("REVIEW", color = ReviewWarning)
                                    completed -> ReviewTag(bestAcc ?: "DONE", color = ReviewSuccess)
                                    isNextUp -> ReviewTag("UP NEXT", color = unitAccent)
                                    else -> Icon(Icons.Default.PlayArrow, contentDescription = "Start", tint = ReviewTextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun FormulasAndTrapsScreen(
    activeCourse: ReviewCourse,
    onCopyFormula: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showTrapsTab by remember { mutableStateOf(false) }
    var selectedUnitTag by remember(activeCourse.id) { mutableStateOf("All") }

    val unitTags = remember(activeCourse.id) {
        listOf("All") + activeCourse.formulas.map { it.unitTag }.distinct()
    }
    val filteredFormulas = remember(activeCourse.id, query, selectedUnitTag) {
        val q = query.trim().lowercase()
        activeCourse.formulas.filter { f ->
            (selectedUnitTag == "All" || f.unitTag == selectedUnitTag) &&
                (q.isBlank() || f.title.lowercase().contains(q) || f.equation.lowercase().contains(q) || f.note.lowercase().contains(q) || f.unitTag.lowercase().contains(q))
        }
    }
    val filteredTraps = remember(activeCourse.id, query) {
        val q = query.trim().lowercase()
        activeCourse.traps.filter { t ->
            q.isBlank() || t.title.lowercase().contains(q) || t.mistake.lowercase().contains(q) || t.fix.lowercase().contains(q)
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReviewPrimaryButton(
                    text = "Textbook Formulas (${activeCourse.formulas.size})",
                    color = if (!showTrapsTab) ReviewAccent else ReviewPanelAlt,
                    onClick = { showTrapsTab = false },
                    modifier = Modifier.weight(1f)
                )
                ReviewPrimaryButton(
                    text = "Exam Traps (${activeCourse.traps.size})",
                    color = if (showTrapsTab) ReviewWarning else ReviewPanelAlt,
                    onClick = { showTrapsTab = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Search formula, topic, or keyword...") },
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
        }

        if (!showTrapsTab && unitTags.size > 2) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    unitTags.forEach { tag ->
                        val active = tag == selectedUnitTag
                        Surface(
                            shape = ReviewShape,
                            color = if (active) ReviewAccentSoft else ReviewPanel,
                            border = BorderStroke(1.dp, if (active) ReviewAccent else ReviewBorder),
                            modifier = Modifier.clickable { selectedUnitTag = tag }
                        ) {
                            Text(
                                tag,
                                color = if (active) ReviewAccentText else ReviewTextMuted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!showTrapsTab) {
            if (filteredFormulas.isEmpty()) {
                item {
                    Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No formulas matched your search in ${activeCourse.title}.",
                            color = ReviewTextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredFormulas, key = { it.id }) { f ->
                    Surface(
                        shape = ReviewShape,
                        color = ReviewPanel,
                        border = BorderStroke(1.dp, ReviewBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(f.title, color = ReviewTextStrong, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                ReviewTag(f.unitTag, color = ReviewAccentText)
                                IconButton(
                                    onClick = { onCopyFormula("${f.title}\n${f.equation}") },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = ReviewTextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                            TextbookEquationCard(equation = f.equation, accent = ReviewAccent, fontSize = 17.sp)
                            if (f.note.isNotBlank()) {
                                TextbookRichText(text = f.note, color = ReviewTextMuted, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        } else {
            if (filteredTraps.isEmpty()) {
                item {
                    Surface(shape = ReviewShape, color = ReviewPanel, border = BorderStroke(1.dp, ReviewBorder), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No exam traps listed yet for ${activeCourse.title}.",
                            color = ReviewTextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredTraps, key = { it.id }) { t ->
                    Surface(
                        shape = ReviewShape,
                        color = ReviewPanel,
                        border = BorderStroke(1.dp, ReviewWarning.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = ReviewWarning, modifier = Modifier.size(16.dp))
                                Text(t.title, color = ReviewWarning, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            if (t.mistake.isNotBlank()) {
                                TextbookRichText(text = "Common Trap: ${t.mistake}", color = ReviewTextMuted, fontSize = 12.5.sp)
                            }
                            TextbookRichText(text = "Fix: ${t.fix}", color = ReviewSuccess, fontSize = 13.sp, accent = ReviewSuccess)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
