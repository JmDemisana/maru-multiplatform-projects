package io.maru.nanamireview.desktop

import io.maru.nanamireview.AdaptiveEngine
import io.maru.nanamireview.BuiltInContent
import io.maru.nanamireview.LocalStudyParser
import io.maru.nanamireview.UserProgressState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopReviewSmokeTest {
    @Test
    fun adaptiveDailySessionPrioritizesLapsedAndUnseen() {
        val course = BuiltInContent.pe4ElectronicsPrelims()
        val today = 20200L
        val lapsed = AdaptiveEngine.updateSm2Card(null, "u1_e1", quality = 1, today = today)
        val prog = UserProgressState(sm2States = mapOf("u1_e1" to lapsed))
        val daily = AdaptiveEngine.buildAdaptiveDailyLesson(course, prog, today = today, maxItems = 8)
        assertEquals(8, daily.exercises.size)
        assertEquals("u1_e1", daily.exercises.first().id)
    }

    @Test
    fun csvParserGeneratesPlayableCourse() {
        val csv = """
            Front,Back,Topic
            Ohms Law,V = I * R,DC Basics
            Power Law,P = V * I,DC Basics
            Capacitor Energy,0.5 * C * V^2,DC Basics
            Inductor Energy,0.5 * L * I^2,DC Basics
        """.trimIndent()
        val parsed = LocalStudyParser.parseFile("cards.csv", "csv", csv).getOrThrow()
        assertTrue(parsed.allExercises().size >= 5) // 4 flashcards + 1 match pairs
    }
}
