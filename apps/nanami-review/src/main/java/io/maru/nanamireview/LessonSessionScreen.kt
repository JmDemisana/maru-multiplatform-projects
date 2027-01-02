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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive Duolingo-style lesson runner supporting all 5 exercise types:
 * MCQ, FILL_IN (fuzzy numeric + unit check), MATCH_PAIRS, TRAP_SPOTTER, and FLASHCARD (SM-2 rating).
 * Missed items automatically requeue at the end of the session until mastered.
 */
@Composable
fun LessonSessionScreen(
    lesson: ReviewLesson,
    settings: ReviewSettingsState,
    onExit: () -> Unit,
    onFinishLesson: (lessonId: String, qualities: Map<String, Int>, accuracy: Float, maxCombo: Int) -> Int
) {
    val queue = remember(lesson.id) { mutableStateListOf<ExerciseItem>().apply { addAll(lesson.exercises) } }
    val originalCount = lesson.exercises.size.coerceAtLeast(1)

    var cursor by remember(lesson.id) { mutableIntStateOf(0) }
    var masteredUnique by remember(lesson.id) { mutableStateOf(emptySet<String>()) }
    val firstAttemptResults = remember(lesson.id) { mutableMapOf<String, Boolean>() }
    val cardQualities = remember(lesson.id) { mutableMapOf<String, Int>() }

    var combo by remember(lesson.id) { mutableIntStateOf(0) }
    var maxCombo by remember(lesson.id) { mutableIntStateOf(0) }
    var showHint by remember(cursor) { mutableStateOf(false) }

    // Per-card interaction state (reset when cursor changes)
    var submitted by remember(cursor) { mutableStateOf(false) }
    var isCorrect by remember(cursor) { mutableStateOf(false) }
    var selectedMcq by remember(cursor) { mutableIntStateOf(-1) }
    var fillInput by remember(cursor) { mutableStateOf("") }
    var flashcardFlipped by remember(cursor) { mutableStateOf(false) }
    var trapChosenIsTrap by remember(cursor) { mutableStateOf<Boolean?>(null) }

    // Match pairs state
    val currentItem = queue.getOrNull(cursor)
    val shuffledRight = remember(cursor, currentItem?.id) {
        currentItem?.pairs?.map { it.right }?.shuffled().orEmpty()
    }
    var selectedLeft by remember(cursor) { mutableStateOf<String?>(null) }
    var matchedLefts by remember(cursor) { mutableStateOf(emptySet<String>()) }
    var matchedRights by remember(cursor) { mutableStateOf(emptySet<String>()) }
    var matchMistakes by remember(cursor) { mutableIntStateOf(0) }

    // Completion summary state
    var completedSummary by remember(lesson.id) { mutableStateOf<Triple<Int, Int, Int>?>(null) } // earnedXp, accPct, maxCombo

    fun recordAndAdvance(item: ExerciseItem, ok: Boolean, qualityOverride: Int? = null) {
        if (!firstAttemptResults.containsKey(item.id)) {
            firstAttemptResults[item.id] = ok
        }
        val q = qualityOverride ?: if (ok) {
            if (firstAttemptResults[item.id] == true) 4 else 3
        } else 1
        cardQualities[item.id] = q

        if (ok) {
            masteredUnique = masteredUnique + item.id
            combo += 1
            maxCombo = max(maxCombo, combo)
        } else {
            combo = 0
            // Requeue missed exercise for in-session repair (cap total queue so it never spirals)
            if (queue.size < originalCount * 2) {
                queue.add(item)
            }
        }
    }

    fun goNext() {
        if (cursor + 1 < queue.size) {
            cursor += 1
        } else {
            val correctFirst = firstAttemptResults.values.count { it }
            val acc = correctFirst.toFloat() / originalCount.toFloat()
            val earnedXp = onFinishLesson(lesson.id, cardQualities.toMap(), acc, maxCombo)
            completedSummary = Triple(earnedXp, (acc * 100f).roundToInt(), maxCombo)
        }
    }

    ReviewBackground {
        val summary = completedSummary
        if (summary != null) {
            LessonCelebrationView(
                lessonTitle = lesson.title,
                earnedXp = summary.first,
                accuracyPct = summary.second,
                maxCombo = summary.third,
                chibiEnabled = settings.chibiReactionsEnabled,
                onDone = onExit
            )
            return@ReviewBackground
        }

        if (currentItem == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ReviewPrimaryButton("Back to Path", onClick = onExit)
            }
            return@ReviewBackground
        }

        val progressFraction = (masteredUnique.size.toFloat() / originalCount.toFloat()).coerceIn(0f, 1f)
        val scroll = rememberScrollState()

        Column(Modifier.fillMaxSize()) {
            // Top session bar
            Surface(color = ReviewPanelDeep, border = BorderStroke(1.dp, ReviewBorder)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(onClick = onExit, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = ReviewTextMuted)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                lesson.title,
                                color = ReviewTextStrong,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${cursor + 1} / ${queue.size}",
                                color = ReviewTextMuted,
                                fontSize = 12.sp
                            )
                        }
                        ReviewProgressBar(
                            fraction = progressFraction,
                            color = if (combo >= 3) ReviewSuccess else ReviewAccent
                        )
                    }
                    if (combo >= 2) {
                        ReviewTag("${combo}x COMBO", color = ReviewWarning)
                    }
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Tag row + optional hint toggle
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReviewTag(
                            text = when (currentItem.type) {
                                ExerciseType.MCQ -> "Multiple Choice"
                                ExerciseType.FILL_IN -> "Quick Solve"
                                ExerciseType.MATCH_PAIRS -> "Match Pairs"
                                ExerciseType.TRAP_SPOTTER -> "PRC Trap Spotter"
                                ExerciseType.FLASHCARD -> "Active Recall"
                            },
                            color = ReviewAccentText
                        )
                        if (currentItem.topicTag.isNotBlank()) {
                            ReviewTag(currentItem.topicTag, color = ReviewPurple)
                        }
                        if (cursor >= originalCount) {
                            ReviewTag("REPAIR RETRY", color = ReviewWarning)
                        }
                    }

                    if (currentItem.formulaHint.isNotBlank() || currentItem.mentalModel.isNotBlank()) {
                        Row(
                            Modifier
                                .border(1.dp, ReviewBorder)
                                .background(ReviewPanel)
                                .clickable { showHint = !showHint }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = ReviewWarning, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showHint) "Hide Hint" else "Hint", color = ReviewWarning, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Prompt card
                Surface(
                    shape = ReviewShape,
                    color = ReviewPanel,
                    border = BorderStroke(1.dp, ReviewBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = currentItem.prompt,
                            color = ReviewTextStrong,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 23.sp
                        )
                        if (showHint) {
                            if (currentItem.formulaHint.isNotBlank()) {
                                ReviewFormulaBox("Formula Hint: ${currentItem.formulaHint}", accent = ReviewWarning)
                            }
                            if (currentItem.mentalModel.isNotBlank()) {
                                Text(
                                    "Mental Model: ${currentItem.mentalModel}",
                                    color = ReviewTextMuted,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }

                // Exercise Type Interactive Renderer
                when (currentItem.type) {
                    ExerciseType.MCQ -> {
                        val letters = listOf("A", "B", "C", "D", "E", "F")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            currentItem.options.forEachIndexed { idx, opt ->
                                val isChosen = selectedMcq == idx
                                val borderColor = when {
                                    submitted && idx == currentItem.correctIndex -> ReviewSuccess
                                    submitted && isChosen && idx != currentItem.correctIndex -> ReviewDanger
                                    isChosen -> ReviewAccent
                                    else -> ReviewBorder
                                }
                                val bgColor = when {
                                    submitted && idx == currentItem.correctIndex -> ReviewSuccessBg
                                    submitted && isChosen && idx != currentItem.correctIndex -> ReviewDangerBg
                                    isChosen -> ReviewAccentSoft
                                    else -> ReviewPanel
                                }
                                Surface(
                                    shape = ReviewShape,
                                    color = bgColor,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !submitted) { selectedMcq = idx }
                                ) {
                                    Row(
                                        Modifier.padding(13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(26.dp)
                                                .background(ReviewPanelDeep)
                                                .border(1.dp, borderColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                letters.getOrElse(idx) { "${idx + 1}" },
                                                color = if (isChosen || (submitted && idx == currentItem.correctIndex)) Color.White else ReviewTextMuted,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(opt, color = ReviewTextStrong, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }

                    ExerciseType.FILL_IN -> {
                        OutlinedTextField(
                            value = fillInput,
                            onValueChange = { if (!submitted) fillInput = it },
                            enabled = !submitted,
                            singleLine = true,
                            label = {
                                Text(
                                    if (currentItem.unitHint.isNotBlank()) "Type answer (${currentItem.unitHint})"
                                    else "Type your exact answer"
                                )
                            },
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
                        if (submitted && !isCorrect && currentItem.acceptedAnswers.isNotEmpty()) {
                            Text(
                                "Accepted answer: ${currentItem.acceptedAnswers.first()}",
                                color = ReviewSuccess,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    ExerciseType.TRAP_SPOTTER -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(true to "PRC TRAP! (False)", false to "VALID RULE (True)").forEach { (choiceIsTrap, label) ->
                                val selected = trapChosenIsTrap == choiceIsTrap
                                val isActual = currentItem.isTrapStatement == choiceIsTrap
                                val borderColor = when {
                                    submitted && isActual -> ReviewSuccess
                                    submitted && selected && !isActual -> ReviewDanger
                                    selected -> ReviewAccent
                                    else -> ReviewBorder
                                }
                                val bgColor = when {
                                    submitted && isActual -> ReviewSuccessBg
                                    submitted && selected && !isActual -> ReviewDangerBg
                                    selected -> ReviewAccentSoft
                                    else -> ReviewPanel
                                }
                                Surface(
                                    shape = ReviewShape,
                                    color = bgColor,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = !submitted) { trapChosenIsTrap = choiceIsTrap }
                                ) {
                                    Box(Modifier.padding(vertical = 16.dp, horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(label, color = ReviewTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }

                    ExerciseType.MATCH_PAIRS -> {
                        Text(
                            "Tap a Left concept, then tap its matching Right rule (${matchedLefts.size}/${currentItem.pairs.size} matched).",
                            color = ReviewTextMuted,
                            fontSize = 12.sp
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                currentItem.pairs.forEach { pair ->
                                    val done = pair.left in matchedLefts
                                    val sel = selectedLeft == pair.left
                                    Surface(
                                        shape = ReviewShape,
                                        color = when {
                                            done -> ReviewSuccessBg
                                            sel -> ReviewAccentSoft
                                            else -> ReviewPanel
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                done -> ReviewSuccess
                                                sel -> ReviewAccent
                                                else -> ReviewBorder
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !done && !submitted) {
                                                selectedLeft = pair.left
                                            }
                                    ) {
                                        Text(
                                            pair.left,
                                            color = if (done) ReviewSuccess else ReviewTextStrong,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                shuffledRight.forEach { rightText ->
                                    val done = rightText in matchedRights
                                    Surface(
                                        shape = ReviewShape,
                                        color = if (done) ReviewSuccessBg else ReviewPanelAlt,
                                        border = BorderStroke(1.dp, if (done) ReviewSuccess else ReviewBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !done && !submitted && selectedLeft != null) {
                                                val leftPick = selectedLeft ?: return@clickable
                                                val okPair = currentItem.pairs.any { it.left == leftPick && it.right == rightText }
                                                if (okPair) {
                                                    matchedLefts = matchedLefts + leftPick
                                                    matchedRights = matchedRights + rightText
                                                    selectedLeft = null
                                                    if (matchedLefts.size == currentItem.pairs.size) {
                                                        val perfect = matchMistakes == 0
                                                        submitted = true
                                                        isCorrect = perfect
                                                        recordAndAdvance(currentItem, ok = true, qualityOverride = if (perfect) 5 else 3)
                                                    }
                                                } else {
                                                    matchMistakes += 1
                                                    selectedLeft = null
                                                }
                                            }
                                    ) {
                                        Text(
                                            rightText,
                                            color = if (done) ReviewSuccess else ReviewTextStrong,
                                            fontSize = 12.5.sp,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (matchMistakes > 0 && !submitted) {
                            Text("Misses: $matchMistakes (keep going until all pairs lock in!)", color = ReviewWarning, fontSize = 12.sp)
                        }
                    }

                    ExerciseType.FLASHCARD -> {
                        Surface(
                            shape = ReviewShape,
                            color = if (flashcardFlipped) Color(0xFF1A252A) else ReviewPanelAlt,
                            border = BorderStroke(1.dp, if (flashcardFlipped) ReviewSuccess else ReviewAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { flashcardFlipped = !flashcardFlipped }
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (flashcardFlipped) "ANSWER REVEALED" else "TAP CARD TO REVEAL ANSWER",
                                    color = if (flashcardFlipped) ReviewSuccess else ReviewAccentText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                )
                                if (flashcardFlipped) {
                                    Text(
                                        currentItem.backAnswer.ifBlank { currentItem.explanation },
                                        color = ReviewTextStrong,
                                        fontSize = 14.5.sp,
                                        lineHeight = 21.sp
                                    )
                                } else {
                                    Text(
                                        "Try recalling the exact rule or formula out loud first, then tap to check!",
                                        color = ReviewTextMuted,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Feedback & Explanation panel
                if (submitted) {
                    val accent = if (isCorrect) ReviewSuccess else ReviewDanger
                    Surface(
                        shape = ReviewShape,
                        color = if (isCorrect) ReviewSuccessBg else ReviewDangerBg,
                        border = BorderStroke(1.dp, accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    if (isCorrect) Icons.Default.Check else Icons.Default.Close,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    if (isCorrect) "CLEAN HIT!" else "QUEUED FOR REPAIR!",
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            val body = if (currentItem.type == ExerciseType.TRAP_SPOTTER && currentItem.trapFix.isNotBlank()) {
                                currentItem.trapFix
                            } else {
                                currentItem.explanation
                            }
                            if (body.isNotBlank()) {
                                Text(body, color = ReviewTextStrong, fontSize = 13.sp, lineHeight = 19.sp)
                            }
                            if (settings.showMentalModelsByDefault && currentItem.mentalModel.isNotBlank()) {
                                Text(
                                    "Mental Model: ${currentItem.mentalModel}",
                                    color = ReviewTextMuted,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }

                    ChibiNamiReactionBanner(
                        message = if (isCorrect) {
                            when {
                                combo >= 4 -> "Whoa, ${combo}x combo?! Don't get cocky now, Senpai, keep that pace!"
                                combo >= 2 -> "Not bad at all, Senpai! Your board exam instincts are waking up."
                                else -> "Correct! Obviously my coaching is paying off, hmph."
                            }
                        } else {
                            "Ehh, tripped on that one, baka! No worries, I put it at the end of this set so we lock it in."
                        },
                        accent = accent,
                        enabled = settings.chibiReactionsEnabled
                    )
                }
            }

            // Bottom Action Bar
            Surface(color = ReviewPanelDeep, border = BorderStroke(1.dp, ReviewBorder)) {
                Box(Modifier.fillMaxWidth().padding(12.dp)) {
                    if (currentItem.type == ExerciseType.FLASHCARD && !submitted) {
                        if (!flashcardFlipped) {
                            ReviewPrimaryButton(
                                text = "Reveal Answer",
                                onClick = { flashcardFlipped = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReviewPrimaryButton(
                                    text = "Again",
                                    color = ReviewDanger,
                                    onClick = {
                                        submitted = true
                                        isCorrect = false
                                        recordAndAdvance(currentItem, ok = false, qualityOverride = 1)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ReviewPrimaryButton(
                                    text = "Hard",
                                    color = ReviewWarning,
                                    onClick = {
                                        submitted = true
                                        isCorrect = true
                                        recordAndAdvance(currentItem, ok = true, qualityOverride = 3)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ReviewPrimaryButton(
                                    text = "Good",
                                    color = ReviewAccent,
                                    onClick = {
                                        submitted = true
                                        isCorrect = true
                                        recordAndAdvance(currentItem, ok = true, qualityOverride = 4)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ReviewPrimaryButton(
                                    text = "Easy",
                                    color = ReviewSuccess,
                                    onClick = {
                                        submitted = true
                                        isCorrect = true
                                        recordAndAdvance(currentItem, ok = true, qualityOverride = 5)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else if (!submitted) {
                        val canCheck = when (currentItem.type) {
                            ExerciseType.MCQ -> selectedMcq >= 0
                            ExerciseType.FILL_IN -> fillInput.isNotBlank()
                            ExerciseType.TRAP_SPOTTER -> trapChosenIsTrap != null
                            ExerciseType.MATCH_PAIRS -> false
                            ExerciseType.FLASHCARD -> false
                        }
                        if (currentItem.type != ExerciseType.MATCH_PAIRS) {
                            ReviewPrimaryButton(
                                text = "Check Answer",
                                enabled = canCheck,
                                onClick = {
                                    val ok = when (currentItem.type) {
                                        ExerciseType.MCQ -> selectedMcq == currentItem.correctIndex
                                        ExerciseType.FILL_IN -> AdaptiveEngine.isFillInMatch(fillInput, currentItem.acceptedAnswers)
                                        ExerciseType.TRAP_SPOTTER -> trapChosenIsTrap == currentItem.isTrapStatement
                                        else -> true
                                    }
                                    submitted = true
                                    isCorrect = ok
                                    recordAndAdvance(currentItem, ok)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                "Complete all pairs above to continue.",
                                color = ReviewTextMuted,
                                fontSize = 12.5.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    } else {
                        ReviewPrimaryButton(
                            text = if (cursor + 1 < queue.size) "Continue" else "Finish & Claim XP",
                            color = if (isCorrect) ReviewSuccess else ReviewAccent,
                            onClick = { goNext() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonCelebrationView(
    lessonTitle: String,
    earnedXp: Int,
    accuracyPct: Int,
    maxCombo: Int,
    chibiEnabled: Boolean,
    onDone: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Star, contentDescription = null, tint = ReviewWarning, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text("LESSON COMPLETE!", color = ReviewSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text(lessonTitle, color = ReviewTextStrong, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReviewStatTile("XP Earned", "+$earnedXp XP", accent = ReviewAccentText, modifier = Modifier.weight(1f))
            ReviewStatTile("Accuracy", "$accuracyPct%", accent = if (accuracyPct >= 80) ReviewSuccess else ReviewWarning, modifier = Modifier.weight(1f))
            ReviewStatTile("Best Combo", "${maxCombo}x", accent = ReviewWarning, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))

        ChibiNamiReactionBanner(
            message = if (accuracyPct >= 90) {
                "Whoa, $accuracyPct% accuracy?! Fine, I admit it, you are seriously locked in for PRC boards, Senpai!"
            } else {
                "Good session! Any shaky cards are now scheduled in your SM-2 Daily Adaptive Sprint so you crush them tomorrow."
            },
            accent = ReviewSuccess,
            enabled = chibiEnabled
        )

        Spacer(Modifier.height(22.dp))
        ReviewPrimaryButton(
            text = "Back to Skill Path",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
