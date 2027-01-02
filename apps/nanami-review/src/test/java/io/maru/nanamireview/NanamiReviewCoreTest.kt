package io.maru.nanamireview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NanamiReviewCoreTest {

    @Test
    fun sm2ProgressionAndLapseReset() {
        val day0 = 20000L
        val r1 = AdaptiveEngine.updateSm2Card(null, "u1_e1", quality = 4, today = day0)
        assertEquals(1, r1.repetitions)
        assertEquals(1, r1.intervalDays)
        assertEquals(day0 + 1, r1.nextDueDay)

        val r2 = AdaptiveEngine.updateSm2Card(r1, "u1_e1", quality = 4, today = day0 + 1)
        assertEquals(2, r2.repetitions)
        assertEquals(6, r2.intervalDays)
        assertEquals(day0 + 7, r2.nextDueDay)

        val lapsed = AdaptiveEngine.updateSm2Card(r2, "u1_e1", quality = 1, today = day0 + 7)
        assertEquals(0, lapsed.repetitions)
        assertEquals(1, lapsed.lapses)
        assertEquals(day0 + 7, lapsed.nextDueDay)
    }

    @Test
    fun streakFreezeSavesSingleMissedDay() {
        val day = 20100L
        val p1 = AdaptiveEngine.touchStreak(UserProgressState(streakFreezes = 2), today = day)
        assertEquals(1, p1.streakDays)
        assertEquals(2, p1.streakFreezes)

        // Skip day+1, study on day+2 -> consumes 1 freeze and keeps streak climbing
        val p2 = AdaptiveEngine.touchStreak(p1, today = day + 2)
        assertEquals(2, p2.streakDays)
        assertEquals(1, p2.streakFreezes)
    }

    @Test
    fun fillInMatcherHandlesUnitsAndNumericTolerance() {
        assertTrue(AdaptiveEngine.isFillInMatch("5.0 A", listOf("5", "5A")))
        assertTrue(AdaptiveEngine.isFillInMatch("19.8", listOf("19.83V")))
        assertTrue(AdaptiveEngine.isFillInMatch("36 Ω", listOf("36 ohm")))
        assertFalse(AdaptiveEngine.isFillInMatch("12", listOf("36 ohm")))
    }

    @Test
    fun localMarkdownParserExtractsMcqDrillsFormulasAndTraps() {
        val sampleMd = """
            # Sample Electronics Reviewer

            $$ V_{\text{th}} = 10\text{ V} $$

            * **Trap 1**: Using 0.7 V in a bridge rectifier. Always subtract 1.4 V for two Silicon diodes.

            ## Active Recall Drill
            1. What is the new resistance of an 8 ohm wire stretched 2.5x?
            2. Which impurity makes P-type silicon?

            ### Drill Answer Key
            1. **50 ohm**: 2.5^2 * 8 = 50 ohm.
            2. **Trivalent Group III acceptors (B, Al, Ga, In)**.
        """.trimIndent()

        val course = LocalStudyParser.parseFile("sample.md", "md", sampleMd).getOrThrow()
        assertEquals("Sample Electronics Reviewer", course.title)
        assertTrue(course.allExercises().size >= 3)
        assertTrue(course.formulas.isNotEmpty())
        assertTrue(course.traps.isNotEmpty())
    }

    @Test
    fun aiJsonParserHandlesFencedJsonAndBuildsCourse() {
        val raw = """
            ```json
            {
              "courseTitle": "Padayon Sheets 1-4",
              "subtitle": "DC Circuits & Transients",
              "units": [
                {
                  "title": "Unit 1: DC Laws",
                  "subtitle": "Core basics",
                  "lessons": [
                    {
                      "title": "Ohm & Dividers",
                      "subtitle": "Essentials",
                      "exercises": [
                        {
                          "type": "MCQ",
                          "prompt": "Find R when V=10V and I=2A.",
                          "options": ["2 ohm", "5 ohm", "8 ohm", "20 ohm"],
                          "correctIndex": 1,
                          "explanation": "R = V / I = 10 / 2 = 5 ohm."
                        }
                      ]
                    }
                  ]
                }
              ],
              "formulas": [{"unitTag": "Unit 1", "title": "Ohm's Law", "equation": "V = I * R", "note": "Linear resistor"}],
              "traps": [{"title": "Unit Trap", "mistake": "Forgetting mA to A", "fix": "Multiply mA by 1e-3."}]
            }
            ```
        """.trimIndent()

        val parsed = NanamiAiIngestionClient.parseAiJsonToCourse(raw, "Fallback", "AI Test")
        assertEquals("Padayon Sheets 1-4", parsed.title)
        assertEquals(1, parsed.units.size)
        assertEquals(1, parsed.allExercises().size)
        assertEquals(1, parsed.formulas.size)
        assertEquals(1, parsed.traps.size)
    }

    @Test
    fun builtInCourseHasExpectedStructure() {
        val course = BuiltInContent.pe4ElectronicsPrelims()
        assertEquals(4, course.units.size)
        assertEquals(16, course.allLessons().size)
        assertTrue(course.allExercises().size >= 55)
        assertTrue(course.formulas.size >= 15)
        assertTrue(course.traps.size >= 10)
    }

    @Test
    fun textbookMathParserBuildsFractionsRadicalsAndScripts() {
        val resNode = TextbookMathParser.parse("f_r = \\frac{1}{2\\pi\\sqrt{L C}}")
        assertTrue(resNode is MathNode.RowNode)
        val row = resNode as MathNode.RowNode
        assertTrue(row.items.any { it is MathNode.FractionNode })
        val frac = row.items.first { it is MathNode.FractionNode } as MathNode.FractionNode
        assertTrue(TextbookMathParser.isTallNode(frac))

        val nested = TextbookMathParser.parse("Q_s = \\frac{1}{R}\\sqrt{\\frac{L}{C}}")
        assertTrue(TextbookMathParser.isTallNode(nested))

        val asciiUpgraded = TextbookMathParser.parse("x(t) = x(inf) + [x(0+) - x(inf)] * e^(-t/tau)")
        assertTrue(asciiUpgraded is MathNode.RowNode)

        val split = TextbookMathParser.splitDisplayEquations("a = \\frac{N_1}{N_2}\nZ_1 = a^2 Z_2")
        assertEquals(2, split.size)
    }
}
