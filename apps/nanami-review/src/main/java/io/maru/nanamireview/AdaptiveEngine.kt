package io.maru.nanamireview

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object AdaptiveEngine {
    const val MS_PER_DAY = 86_400_000L

    fun currentEpochDay(nowMs: Long = System.currentTimeMillis()): Long = nowMs / MS_PER_DAY

    fun ensureDailyQuests(progress: UserProgressState, today: Long = currentEpochDay()): UserProgressState {
        if (progress.questsDayKey == today && progress.dailyQuests.isNotEmpty()) {
            return progress
        }
        val goal = progress.dailyGoalXp.coerceIn(20, 200)
        val freshQuests = listOf(
            DailyQuestState(
                id = "quest_lesson",
                title = "Complete 1 Lesson",
                target = 1,
                progress = 0,
                xpReward = 25,
                claimed = false
            ),
            DailyQuestState(
                id = "quest_xp",
                title = "Earn $goal XP Today",
                target = goal,
                progress = 0,
                xpReward = 30,
                claimed = false
            ),
            DailyQuestState(
                id = "quest_cards",
                title = "Clear 10 Review Cards",
                target = 10,
                progress = 0,
                xpReward = 25,
                claimed = false
            )
        )
        return progress.copy(
            dailyXpToday = 0,
            lessonsCompletedToday = 0,
            cardsReviewedToday = 0,
            maxComboToday = 0,
            dailyQuests = freshQuests,
            questsDayKey = today
        )
    }

    /**
     * Updates streak when the user finishes a review card or lesson.
     * Supports automatic Streak Freeze consumption for a single missed day.
     */
    fun touchStreak(progress: UserProgressState, today: Long = currentEpochDay()): UserProgressState {
        val base = ensureDailyQuests(progress, today)
        if (base.lastActiveDay == today) {
            return base.copy(activeDaysHistory = base.activeDaysHistory + today)
        }
        val gap = if (base.lastActiveDay == 0L) 0L else today - base.lastActiveDay
        return when {
            base.lastActiveDay == 0L -> base.copy(
                streakDays = 1,
                bestStreak = max(base.bestStreak, 1),
                lastActiveDay = today,
                activeDaysHistory = base.activeDaysHistory + today
            )
            gap == 1L -> {
                val next = base.streakDays + 1
                base.copy(
                    streakDays = next,
                    bestStreak = max(base.bestStreak, next),
                    lastActiveDay = today,
                    activeDaysHistory = base.activeDaysHistory + today
                )
            }
            gap == 2L && base.streakFreezes > 0 -> {
                val next = base.streakDays + 1
                base.copy(
                    streakDays = next,
                    bestStreak = max(base.bestStreak, next),
                    streakFreezes = base.streakFreezes - 1,
                    lastActiveDay = today,
                    activeDaysHistory = base.activeDaysHistory + today
                )
            }
            else -> base.copy(
                streakDays = 1,
                bestStreak = max(base.bestStreak, 1),
                lastActiveDay = today,
                activeDaysHistory = base.activeDaysHistory + today
            )
        }
    }

    /**
     * Standard SM-2 Spaced Repetition update.
     * quality: 1 = Again/Wrong, 3 = Hard, 4 = Good, 5 = Easy.
     */
    fun updateSm2Card(
        existing: Sm2CardState?,
        exerciseId: String,
        quality: Int,
        today: Long = currentEpochDay()
    ): Sm2CardState {
        val q = quality.coerceIn(1, 5)
        val cur = existing ?: Sm2CardState(exerciseId = exerciseId)
        val correct = q >= 3
        val nextAttempts = cur.totalAttempts + 1
        val nextCorrect = cur.totalCorrect + if (correct) 1 else 0

        val newEase = (cur.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))
            .coerceAtLeast(1.3)

        return if (!correct) {
            cur.copy(
                easeFactor = (cur.easeFactor - 0.2).coerceAtLeast(1.3),
                intervalDays = 1,
                repetitions = 0,
                lapses = cur.lapses + 1,
                nextDueDay = today,
                lastReviewedDay = today,
                totalCorrect = nextCorrect,
                totalAttempts = nextAttempts
            )
        } else {
            val nextReps = cur.repetitions + 1
            val nextInterval = when {
                nextReps == 1 -> if (q == 5) 2 else 1
                nextReps == 2 -> if (q == 3) 3 else 6
                else -> {
                    val mult = when (q) {
                        3 -> max(1.2, newEase * 0.8)
                        5 -> newEase * 1.25
                        else -> newEase
                    }
                    max(cur.intervalDays + 1, (cur.intervalDays * mult).roundToInt())
                }
            }
            cur.copy(
                easeFactor = newEase,
                intervalDays = nextInterval,
                repetitions = nextReps,
                nextDueDay = today + nextInterval,
                lastReviewedDay = today,
                totalCorrect = nextCorrect,
                totalAttempts = nextAttempts
            )
        }
    }

    fun applyLessonCompletion(
        progress: UserProgressState,
        lessonId: String?,
        cardQualities: Map<String, Int>,
        accuracy: Float,
        maxCombo: Int,
        today: Long = currentEpochDay()
    ): Pair<UserProgressState, Int> {
        var next = touchStreak(progress, today)
        val updatedSm2 = next.sm2States.toMutableMap()
        cardQualities.forEach { (exId, q) ->
            updatedSm2[exId] = updateSm2Card(updatedSm2[exId], exId, q, today)
        }

        val baseXp = (cardQualities.size * 5).coerceAtLeast(10)
        val accuracyBonus = if (accuracy >= 0.99f) 15 else if (accuracy >= 0.80f) 8 else 0
        val comboBonus = (maxCombo * 2).coerceAtMost(20)
        var earnedXp = baseXp + accuracyBonus + comboBonus

        val newCompletedIds = if (lessonId != null && !lessonId.startsWith("adaptive_")) {
            next.completedLessonIds + lessonId
        } else {
            next.completedLessonIds
        }
        val bestAccMap = next.lessonBestAccuracy.toMutableMap()
        if (lessonId != null) {
            val prev = bestAccMap[lessonId] ?: 0f
            if (accuracy > prev) bestAccMap[lessonId] = accuracy
        }

        val newLessonsToday = next.lessonsCompletedToday + 1
        val newCardsToday = next.cardsReviewedToday + cardQualities.size
        val prelimDailyXp = next.dailyXpToday + earnedXp

        var questBonusXp = 0
        val updatedQuests = next.dailyQuests.map { quest ->
            val prog = when (quest.id) {
                "quest_lesson" -> newLessonsToday
                "quest_xp" -> prelimDailyXp
                "quest_cards" -> newCardsToday
                else -> quest.progress
            }
            val nowDone = prog >= quest.target
            if (nowDone && !quest.claimed) {
                questBonusXp += quest.xpReward
                quest.copy(progress = prog.coerceAtMost(quest.target), claimed = true)
            } else {
                quest.copy(progress = prog.coerceAtMost(quest.target))
            }
        }
        earnedXp += questBonusXp

        next = next.copy(
            xp = next.xp + earnedXp,
            dailyXpToday = next.dailyXpToday + earnedXp,
            lessonsCompletedToday = newLessonsToday,
            cardsReviewedToday = newCardsToday,
            maxComboToday = max(next.maxComboToday, maxCombo),
            totalLessonsCompleted = next.totalLessonsCompleted + 1,
            completedLessonIds = newCompletedIds,
            lessonBestAccuracy = bestAccMap,
            sm2States = updatedSm2,
            dailyQuests = updatedQuests
        )
        return next to earnedXp
    }

    fun countDueCards(course: ReviewCourse, progress: UserProgressState, today: Long = currentEpochDay()): Int {
        val ids = course.allExercises().map { it.id }.toSet()
        return ids.count { id ->
            val st = progress.sm2States[id]
            st != null && (st.nextDueDay <= today || (st.lapses > 0 && st.accuracy < 0.75f))
        }
    }

    /**
     * Builds a personalized Daily Adaptive Session:
     * 1. Lapsed / Weakest cards first
     * 2. Due SM-2 cards next
     * 3. Unseen cards from the user's current active unit to fill up to maxItems
     */
    fun buildAdaptiveDailyLesson(
        course: ReviewCourse,
        progress: UserProgressState,
        today: Long = currentEpochDay(),
        maxItems: Int = 10
    ): ReviewLesson {
        val all = course.allExercises()
        val scored = all.map { ex ->
            val st = progress.sm2States[ex.id]
            val priority = when {
                st != null && st.lapses > 0 && st.nextDueDay <= today -> 0.0 - st.lapses * 2.0 + st.easeFactor
                st != null && st.nextDueDay <= today -> 10.0 + (st.nextDueDay - today).toDouble() + st.easeFactor
                st != null && st.accuracy < 0.75f -> 20.0 + st.accuracy * 10.0
                st == null -> 30.0
                else -> 50.0 + (st.nextDueDay - today).toDouble()
            }
            ex to priority
        }.sortedBy { it.second }

        val picked = scored.take(maxItems).map { it.first }
        return ReviewLesson(
            id = "adaptive_daily_${course.id}_$today",
            unitId = "adaptive_daily",
            title = "Daily Adaptive Sprint",
            subtitle = "Weak spots + SM-2 due cards tailored to your mastery",
            order = 0,
            exercises = picked
        )
    }

    fun unitMastery(unit: ReviewUnit, progress: UserProgressState): Float {
        val exs = unit.lessons.flatMap { it.exercises }
        if (exs.isEmpty()) return 0f
        var scoreSum = 0f
        exs.forEach { ex ->
            val st = progress.sm2States[ex.id]
            if (st != null && st.totalAttempts > 0) {
                val repFactor = (st.repetitions.coerceAtMost(3) / 3f) * 0.45f
                val accFactor = st.accuracy * 0.55f
                scoreSum += (repFactor + accFactor).coerceIn(0f, 1f)
            }
        }
        return (scoreSum / exs.size).coerceIn(0f, 1f)
    }

    fun lessonNeedsRepair(lesson: ReviewLesson, progress: UserProgressState, today: Long = currentEpochDay()): Boolean {
        if (lesson.id !in progress.completedLessonIds) return false
        return lesson.exercises.any { ex ->
            val st = progress.sm2States[ex.id]
            st != null && (st.nextDueDay <= today || (st.lapses > 0 && st.accuracy < 0.7f))
        }
    }

    /**
     * Flexible answer checker for FILL_IN items:
     * Accepts case/whitespace/unit variations AND numeric values within +/-2.5% tolerance.
     */
    fun isFillInMatch(userInput: String, acceptedAnswers: List<String>): Boolean {
        val cleanUser = normalizeToken(userInput)
        if (cleanUser.isBlank()) return false
        val userNum = extractFirstNumber(userInput)
        for (ans in acceptedAnswers) {
            val cleanAns = normalizeToken(ans)
            if (cleanUser == cleanAns) return true
            if (cleanAns.length >= 4 && (cleanUser.contains(cleanAns) || cleanAns.contains(cleanUser))) {
                return true
            }
            val ansNum = extractFirstNumber(ans)
            if (userNum != null && ansNum != null) {
                val tol = max(0.05, abs(ansNum) * 0.025)
                if (abs(userNum - ansNum) <= tol) return true
            }
        }
        return false
    }

    private fun normalizeToken(raw: String): String = raw
        .trim()
        .lowercase()
        .replace("\u03A9", "ohm")
        .replace("ohms", "ohm")
        .replace("\u03BC", "u")
        .replace("\u00B5", "u")
        .replace("\u00B0", "deg")
        .replace(" ", "")
        .replace("-", "")
        .replace("_", "")

    private fun extractFirstNumber(raw: String): Double? {
        val m = Regex("[-+]?\\d+(?:\\.\\d+)?(?:[eE][-+]?\\d+)?").find(raw.replace(",", ""))
        return m?.value?.toDoubleOrNull()
    }
}
