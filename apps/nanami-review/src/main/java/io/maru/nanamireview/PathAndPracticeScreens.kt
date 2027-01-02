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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
    val dailyGoalFrac = (progress.dailyXpToday.toFloat() / progress.dailyGoalXp.coerceAtLeast(10).toFloat()).coerceIn(0f, 1f)

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        // Course switcher strip when multiple courses exist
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
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top Metrics Row
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReviewStatTile(
                    label = "Streak",
                    value = "${progress.streakDays}d (${progress.streakFreezes} freeze)",
                    accent = ReviewWarning,
                    modifier = Modifier.weight(1f)
                )
                ReviewStatTile(
                    label = "Daily XP",
                    value = "${progress.dailyXpToday} / ${progress.dailyGoalXp}",
                    accent = if (dailyGoalFrac >= 1f) ReviewSuccess else ReviewAccentText,
                    modifier = Modifier.weight(1f)
                )
                ReviewStatTile(
                    label = "Level ${progress.level}",
                    value = "${progress.xp} XP",
                    accent = ReviewPurple,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Daily Adaptive Hero Card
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
                            Text("ADAPTIVE DAILY SPRINT", color = ReviewAccentText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(activeCourse.title, color = ReviewTextStrong, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(activeCourse.subtitle, color = ReviewTextMuted, fontSize = 12.sp)
                        }
                        if (dueCount > 0) {
                            ReviewTag("$dueCount DUE", color = ReviewWarning)
                        } else {
                            ReviewTag("SM-2 READY", color = ReviewSuccess)
                        }
                    }

                    ReviewProgressBar(
                        fraction = dailyGoalFrac,
                        color = if (dailyGoalFrac >= 1f) ReviewSuccess else ReviewAccent
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReviewPrimaryButton(
                            text = if (dueCount > 0) "Repair $dueCount Due Cards" else "Start Daily Adaptive Sprint",
                            onClick = onStartAdaptiveDaily,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Optional Chibi Nami Daily Nudge
        item {
            ChibiNamiReactionBanner(
                message = when {
                    progress.dailyXpToday >= progress.dailyGoalXp ->
                        "Daily XP goal smashed! Keep grinding a bonus unit if you want, or rest your brain, Senpai."
                    dueCount > 0 ->
                        "You have $dueCount card(s) due in SM-2 today! Clear your Daily Adaptive Sprint before they go rusty."
                    else ->
                        "Fresh day, fresh streak! Knock out one quick lesson on the path to keep your momentum alive."
                },
                accent = if (progress.dailyXpToday >= progress.dailyGoalXp) ReviewSuccess else ReviewAccent,
                enabled = settings.chibiReactionsEnabled
            )
        }

        // Daily Quests Panel
        if (progress.dailyQuests.isNotEmpty()) {
            item {
                Surface(
                    shape = ReviewShape,
                    color = ReviewPanel,
                    border = BorderStroke(1.dp, ReviewBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DAILY QUESTS", color = ReviewWarning, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        progress.dailyQuests.forEach { quest ->
                            val frac = (quest.progress.toFloat() / quest.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(quest.title, color = ReviewTextStrong, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (quest.completed) "CLAIMED +${quest.xpReward} XP" else "${quest.progress}/${quest.target} (+${quest.xpReward} XP)",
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

        // Winding Duolingo-Style Unit Path
        items(activeCourse.units.sortedBy { it.order }, key = { it.id }) { unit ->
            val unitAccent = Color(unit.accentHex)
            val masteryPct = (AdaptiveEngine.unitMastery(unit, progress) * 100f).roundToInt()

            Surface(
                shape = ReviewShape,
                color = ReviewPanel,
                border = BorderStroke(1.dp, ReviewBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Unit Header Banner
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(ReviewPanelDeep)
                            .border(1.dp, unitAccent)
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(unit.title, color = ReviewTextStrong, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                ReviewTag("$masteryPct% MASTERY", color = unitAccent)
                            }
                            if (unit.subtitle.isNotBlank()) {
                                Text(unit.subtitle, color = ReviewTextMuted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            ReviewProgressBar(fraction = masteryPct / 100f, color = unitAccent)
                        }
                    }

                    // Staggered 0dp Skill Path Nodes
                    val sortedLessons = unit.lessons.sortedBy { it.order }
                    sortedLessons.forEachIndexed { idx, lesson ->
                        val completed = lesson.id in progress.completedLessonIds
                        val needsRepair = AdaptiveEngine.lessonNeedsRepair(lesson, progress)
                        val bestAcc = progress.lessonBestAccuracy[lesson.id]?.let { "${(it * 100f).roundToInt()}%" }

                        val nodeBorder = when {
                            needsRepair -> ReviewWarning
                            completed -> ReviewSuccess
                            else -> unitAccent
                        }
                        val nodeBg = when {
                            needsRepair -> ReviewWarningBg
                            completed -> ReviewSuccessBg
                            else -> ReviewPanelAlt
                        }
                        val startPad = when (idx % 3) {
                            1 -> 26.dp
                            2 -> 48.dp
                            else -> 0.dp
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = startPad),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = ReviewShape,
                                color = nodeBg,
                                border = BorderStroke(1.dp, nodeBorder),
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
                                            .size(38.dp)
                                            .background(ReviewPanelDeep)
                                            .border(1.dp, nodeBorder),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                needsRepair -> Icons.Default.Refresh
                                                completed -> Icons.Default.Check
                                                else -> Icons.Default.PlayArrow
                                            },
                                            contentDescription = null,
                                            tint = nodeBorder,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(lesson.title, color = ReviewTextStrong, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${lesson.subtitle} (${lesson.exercises.size} drills)",
                                            color = ReviewTextMuted,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        if (needsRepair) {
                                            ReviewTag("REPAIR", color = ReviewWarning)
                                        } else if (completed) {
                                            ReviewTag(bestAcc ?: "DONE", color = ReviewSuccess)
                                        } else {
                                            ReviewTag("START", color = unitAccent)
                                        }
                                    }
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

    val filteredFormulas = remember(activeCourse.id, query) {
        val q = query.trim().lowercase()
        activeCourse.formulas.filter { f ->
            q.isBlank() || f.title.lowercase().contains(q) || f.equation.lowercase().contains(q) || f.note.lowercase().contains(q) || f.unitTag.lowercase().contains(q)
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
                    text = "Formulas (${activeCourse.formulas.size})",
                    color = if (!showTrapsTab) ReviewAccent else ReviewPanelAlt,
                    onClick = { showTrapsTab = false },
                    modifier = Modifier.weight(1f)
                )
                ReviewPrimaryButton(
                    text = "PRC Traps (${activeCourse.traps.size})",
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
                label = { Text("Search formulas, traps, or topics...") },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCopyFormula("${f.title}\n${f.equation}") }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(f.title, color = ReviewTextStrong, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                ReviewTag(f.unitTag, color = ReviewAccentText)
                            }
                            ReviewFormulaBox(f.equation)
                            if (f.note.isNotBlank()) {
                                Text(f.note, color = ReviewTextMuted, fontSize = 12.sp)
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
                                Text("Trap: ${t.mistake}", color = ReviewTextMuted, fontSize = 12.5.sp)
                            }
                            Text("Fix: ${t.fix}", color = ReviewSuccess, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
