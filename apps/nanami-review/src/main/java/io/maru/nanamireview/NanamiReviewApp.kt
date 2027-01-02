package io.maru.nanamireview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ReviewTab(val title: String, val icon: ImageVector) {
    PATH("Skill Path", Icons.Default.School),
    FORMULAS("Formulas & Traps", Icons.Default.MenuBook),
    LIBRARY("Import & Library", Icons.Default.AddCircle),
    SETTINGS("Settings", Icons.Default.Settings)
}

class NanamiReviewBackController {
    var onBack: () -> Boolean = { false }
    fun handleBack(): Boolean = onBack()
}

@Composable
fun NanamiReviewApp(
    repository: NanamiReviewRepository,
    platform: NanamiReviewPlatform,
    backController: NanamiReviewBackController = remember { NanamiReviewBackController() }
) {
    val progress by repository.progress.collectAsState()
    val settings by repository.settings.collectAsState()
    val customCourses by repository.customCourses.collectAsState()

    val allCourses = remember(customCourses) { BuiltInContent.defaultCourses() + customCourses }
    val activeCourse = remember(allCourses, progress.activeCourseId) {
        allCourses.firstOrNull { it.id == progress.activeCourseId } ?: allCourses.first()
    }

    var activeTab by remember { mutableStateOf(ReviewTab.PATH) }
    var activeLesson by remember { mutableStateOf<ReviewLesson?>(null) }

    backController.onBack = {
        when {
            activeLesson != null -> {
                activeLesson = null
                true
            }
            activeTab != ReviewTab.PATH -> {
                activeTab = ReviewTab.PATH
                true
            }
            else -> false
        }
    }

    NanamiReviewTheme {
        val currentLesson = activeLesson
        if (currentLesson != null) {
            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                LessonSessionScreen(
                    lesson = currentLesson,
                    settings = settings,
                    onExit = { activeLesson = null },
                    onFinishLesson = { lessonId, qualities, acc, maxCombo ->
                        repository.completeLesson(lessonId, qualities, acc, maxCombo)
                    }
                )
            }
        } else {
            ReviewBackground {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    // Top Ribbon Bar (dark_corporate)
                    ReviewRibbonBar {
                        ReviewTag(
                            text = "NANAMI REVIEW",
                            color = ReviewAccentText,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        ReviewRibbonSeparator()
                        ReviewTab.entries.forEach { tab ->
                            ReviewRibbonButton(
                                icon = tab.icon,
                                label = tab.title,
                                active = activeTab == tab,
                                onClick = { activeTab = tab }
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        ReviewRibbonSeparator()
                        ReviewTag(
                            text = "${progress.streakDays}d STREAK",
                            color = ReviewWarning,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        ReviewTag(
                            text = "${progress.xp} XP",
                            color = ReviewSuccess
                        )
                    }

                    Box(Modifier.weight(1f)) {
                        when (activeTab) {
                            ReviewTab.PATH -> SkillPathScreen(
                                courses = allCourses,
                                activeCourse = activeCourse,
                                progress = progress,
                                settings = settings,
                                onSelectCourse = { repository.selectActiveCourse(it) },
                                onStartLesson = { lesson -> activeLesson = lesson },
                                onStartAdaptiveDaily = {
                                    val adaptive = AdaptiveEngine.buildAdaptiveDailyLesson(activeCourse, progress)
                                    if (adaptive.exercises.isNotEmpty()) {
                                        activeLesson = adaptive
                                    } else {
                                        platform.showToast("No exercises in this course yet.")
                                    }
                                }
                            )

                            ReviewTab.FORMULAS -> FormulasAndTrapsScreen(
                                activeCourse = activeCourse,
                                onCopyFormula = { text ->
                                    platform.copyToClipboard("Formula", text)
                                    platform.showToast("Formula copied to clipboard")
                                }
                            )

                            ReviewTab.LIBRARY -> LibraryAndImportScreen(
                                courses = allCourses,
                                activeCourseId = activeCourse.id,
                                settings = settings,
                                platform = platform,
                                repository = repository,
                                onCourseOpened = { activeTab = ReviewTab.PATH }
                            )

                            ReviewTab.SETTINGS -> SettingsAndUpdatesScreen(
                                settings = settings,
                                platform = platform,
                                repository = repository
                            )
                        }
                    }
                }
            }
        }
    }
}
