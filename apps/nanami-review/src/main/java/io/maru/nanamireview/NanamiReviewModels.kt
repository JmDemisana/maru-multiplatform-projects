package io.maru.nanamireview

enum class ExerciseType {
    MCQ,
    FILL_IN,
    MATCH_PAIRS,
    TRAP_SPOTTER,
    FLASHCARD
}

data class MatchPair(
    val left: String,
    val right: String
)

data class ExerciseItem(
    val id: String,
    val type: ExerciseType,
    val prompt: String,
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val acceptedAnswers: List<String> = emptyList(),
    val unitHint: String = "",
    val pairs: List<MatchPair> = emptyList(),
    val isTrapStatement: Boolean = true,
    val trapFix: String = "",
    val backAnswer: String = "",
    val explanation: String = "",
    val mentalModel: String = "",
    val formulaHint: String = "",
    val topicTag: String = "",
    val difficulty: Int = 1
)

data class ReviewLesson(
    val id: String,
    val unitId: String,
    val title: String,
    val subtitle: String,
    val order: Int,
    val exercises: List<ExerciseItem>
)

data class ReviewUnit(
    val id: String,
    val courseId: String,
    val title: String,
    val subtitle: String,
    val order: Int,
    val accentHex: Long = 0xFF2A7FFFL,
    val lessons: List<ReviewLesson>
)

data class FormulaEntry(
    val id: String,
    val courseId: String,
    val unitTag: String,
    val title: String,
    val equation: String,
    val note: String
)

data class TrapEntry(
    val id: String,
    val courseId: String,
    val title: String,
    val mistake: String,
    val fix: String
)

data class ReviewCourse(
    val id: String,
    val title: String,
    val subtitle: String,
    val sourceLabel: String,
    val builtIn: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val units: List<ReviewUnit> = emptyList(),
    val formulas: List<FormulaEntry> = emptyList(),
    val traps: List<TrapEntry> = emptyList()
) {
    fun allLessons(): List<ReviewLesson> =
        units.sortedBy { it.order }.flatMap { u -> u.lessons.sortedBy { it.order } }

    fun allExercises(): List<ExerciseItem> = allLessons().flatMap { it.exercises }
}

data class Sm2CardState(
    val exerciseId: String,
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val nextDueDay: Long = 0L,
    val lastReviewedDay: Long = 0L,
    val totalCorrect: Int = 0,
    val totalAttempts: Int = 0
) {
    val accuracy: Float
        get() = if (totalAttempts <= 0) 0f else totalCorrect.toFloat() / totalAttempts.toFloat()
}

data class DailyQuestState(
    val id: String,
    val title: String,
    val target: Int,
    val progress: Int = 0,
    val xpReward: Int = 25,
    val claimed: Boolean = false
) {
    val completed: Boolean get() = progress >= target
}

data class UserProgressState(
    val xp: Int = 0,
    val streakDays: Int = 0,
    val bestStreak: Int = 0,
    val streakFreezes: Int = 2,
    val lastActiveDay: Long = 0L,
    val dailyXpToday: Int = 0,
    val dailyGoalXp: Int = 50,
    val lessonsCompletedToday: Int = 0,
    val cardsReviewedToday: Int = 0,
    val maxComboToday: Int = 0,
    val totalLessonsCompleted: Int = 0,
    val activeCourseId: String = BuiltInContent.PE4_COURSE_ID,
    val completedLessonIds: Set<String> = emptySet(),
    val lessonBestAccuracy: Map<String, Float> = emptyMap(),
    val sm2States: Map<String, Sm2CardState> = emptyMap(),
    val dailyQuests: List<DailyQuestState> = emptyList(),
    val questsDayKey: Long = 0L,
    val activeDaysHistory: Set<Long> = emptySet()
) {
    val level: Int get() = (xp / 150) + 1
    val xpInCurrentLevel: Int get() = xp % 150
}

data class ReviewSettingsState(
    val dailyGoalXp: Int = 50,
    val chibiReactionsEnabled: Boolean = true,
    val showMentalModelsByDefault: Boolean = true,
    val aiApiKey: String = "",
    val aiBaseUrl: String = NanamiReviewEndpoints.DEFAULT_NANAMI_AI_V1_URL,
    val aiUseProEndpoint: Boolean = false
)

data class NanamiReviewBackup(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val progress: UserProgressState,
    val settings: ReviewSettingsState,
    val customCourses: List<ReviewCourse>
)

data class PickedStudyFile(
    val name: String,
    val extension: String,
    val textContent: String? = null,
    val localPath: String? = null,
    val bytes: ByteArray? = null,
    val pageCount: Int = 0
)

data class RenderedPageImage(
    val pageNumber: Int,
    val mimeType: String,
    val base64Data: String,
    val label: String
)
