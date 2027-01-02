package io.maru.nanamireview

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class NanamiReviewRepository(private val dataDir: File) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val lock = Any()

    private val progressFile = File(dataDir, "progress.json")
    private val settingsFile = File(dataDir, "settings.json")
    private val coursesFile = File(dataDir, "custom_courses.json")

    private val _progress = MutableStateFlow(loadProgress())
    val progress: StateFlow<UserProgressState> = _progress.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<ReviewSettingsState> = _settings.asStateFlow()

    private val _customCourses = MutableStateFlow(loadCustomCourses())
    val customCourses: StateFlow<List<ReviewCourse>> = _customCourses.asStateFlow()

    fun allCourses(): List<ReviewCourse> = BuiltInContent.defaultCourses() + _customCourses.value

    fun activeCourse(): ReviewCourse {
        val list = allCourses()
        return list.firstOrNull { it.id == _progress.value.activeCourseId } ?: list.first()
    }

    fun selectActiveCourse(courseId: String) {
        synchronized(lock) {
            val next = _progress.value.copy(activeCourseId = courseId)
            _progress.value = next
            saveProgressLocked(next)
        }
    }

    fun completeLesson(
        lessonId: String?,
        cardQualities: Map<String, Int>,
        accuracy: Float,
        maxCombo: Int
    ): Int {
        synchronized(lock) {
            val (next, earnedXp) = AdaptiveEngine.applyLessonCompletion(
                progress = _progress.value,
                lessonId = lessonId,
                cardQualities = cardQualities,
                accuracy = accuracy,
                maxCombo = maxCombo
            )
            _progress.value = next
            saveProgressLocked(next)
            return earnedXp
        }
    }

    fun addOrAppendCourse(course: ReviewCourse, appendToCourseId: String? = null): ReviewCourse {
        synchronized(lock) {
            val list = _customCourses.value.toMutableList()
            val result: ReviewCourse
            if (appendToCourseId != null) {
                val existingIdx = list.indexOfFirst { it.id == appendToCourseId }
                if (existingIdx >= 0) {
                    val existing = list[existingIdx]
                    val offset = existing.units.size
                    val reorderedNewUnits = course.units.mapIndexed { idx, u ->
                        u.copy(courseId = existing.id, order = offset + idx + 1)
                    }
                    val merged = existing.copy(
                        units = existing.units + reorderedNewUnits,
                        formulas = existing.formulas + course.formulas.map { it.copy(courseId = existing.id) },
                        traps = existing.traps + course.traps.map { it.copy(courseId = existing.id) },
                        subtitle = "${existing.units.size + reorderedNewUnits.size} Units | ${existing.allExercises().size + course.allExercises().size} Exercises"
                    )
                    list[existingIdx] = merged
                    result = merged
                } else {
                    list.add(0, course)
                    result = course
                }
            } else {
                list.add(0, course)
                result = course
            }
            _customCourses.value = list
            saveCoursesLocked(list)
            val nextProg = _progress.value.copy(activeCourseId = result.id)
            _progress.value = nextProg
            saveProgressLocked(nextProg)
            return result
        }
    }

    fun deleteCustomCourse(courseId: String) {
        synchronized(lock) {
            val list = _customCourses.value.filterNot { it.id == courseId }
            _customCourses.value = list
            saveCoursesLocked(list)
            if (_progress.value.activeCourseId == courseId) {
                val next = _progress.value.copy(activeCourseId = BuiltInContent.PE4_COURSE_ID)
                _progress.value = next
                saveProgressLocked(next)
            }
        }
    }

    fun updateSettings(transform: (ReviewSettingsState) -> ReviewSettingsState) {
        synchronized(lock) {
            val next = transform(_settings.value)
            _settings.value = next
            saveSettingsLocked(next)
            if (next.dailyGoalXp != _progress.value.dailyGoalXp) {
                val updatedQuests = _progress.value.dailyQuests.map { q ->
                    if (q.id == "quest_xp") q.copy(title = "Earn ${next.dailyGoalXp} XP Today", target = next.dailyGoalXp)
                    else q
                }
                val nextProg = _progress.value.copy(dailyGoalXp = next.dailyGoalXp, dailyQuests = updatedQuests)
                _progress.value = nextProg
                saveProgressLocked(nextProg)
            }
        }
    }

    fun exportBackupJson(): String {
        val backup = NanamiReviewBackup(
            progress = _progress.value,
            settings = _settings.value,
            customCourses = _customCourses.value
        )
        return gson.toJson(backup)
    }

    fun importBackupJson(rawJson: String): Result<String> = runCatching {
        val backup = gson.fromJson(rawJson, NanamiReviewBackup::class.java)
            ?: error("Invalid backup JSON")
        synchronized(lock) {
            val normalizedProg = AdaptiveEngine.ensureDailyQuests(backup.progress)
            _progress.value = normalizedProg
            _settings.value = backup.settings
            _customCourses.value = backup.customCourses.map { it.copy(builtIn = false) }
            saveProgressLocked(normalizedProg)
            saveSettingsLocked(backup.settings)
            saveCoursesLocked(_customCourses.value)
        }
        "Restored ${backup.progress.xp} XP, ${backup.progress.streakDays}d streak, and ${backup.customCourses.size} custom course(s)."
    }

    fun resetProgressOnly() {
        synchronized(lock) {
            val fresh = AdaptiveEngine.ensureDailyQuests(
                UserProgressState(
                    dailyGoalXp = _settings.value.dailyGoalXp,
                    activeCourseId = _progress.value.activeCourseId
                )
            )
            _progress.value = fresh
            saveProgressLocked(fresh)
        }
    }

    private fun loadProgress(): UserProgressState {
        val loaded = runCatching {
            if (progressFile.exists()) gson.fromJson(progressFile.readText(), UserProgressState::class.java)
            else null
        }.getOrNull() ?: UserProgressState()
        return AdaptiveEngine.ensureDailyQuests(loaded)
    }

    private fun loadSettings(): ReviewSettingsState = runCatching {
        if (settingsFile.exists()) gson.fromJson(settingsFile.readText(), ReviewSettingsState::class.java)
        else null
    }.getOrNull() ?: ReviewSettingsState()

    private fun loadCustomCourses(): List<ReviewCourse> = runCatching {
        if (coursesFile.exists()) {
            val type = object : TypeToken<List<ReviewCourse>>() {}.type
            gson.fromJson<List<ReviewCourse>>(coursesFile.readText(), type)
        } else null
    }.getOrNull().orEmpty()

    private fun saveProgressLocked(state: UserProgressState) {
        dataDir.mkdirs()
        progressFile.writeText(gson.toJson(state))
    }

    private fun saveSettingsLocked(state: ReviewSettingsState) {
        dataDir.mkdirs()
        settingsFile.writeText(gson.toJson(state))
    }

    private fun saveCoursesLocked(list: List<ReviewCourse>) {
        dataDir.mkdirs()
        coursesFile.writeText(gson.toJson(list))
    }
}
