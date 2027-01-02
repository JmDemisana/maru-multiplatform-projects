package io.maru.nanamireview

import com.google.gson.Gson
import java.util.Locale

/**
 * 100% offline parser turning Markdown reviewers, plain-text notes, Q&A drills, CSV decks,
 * and ReviewCourse JSON exports into structured Duolingo-style units & lessons.
 */
object LocalStudyParser {
    private val gson = Gson()
    private val accentPalette = listOf(0xFF2A7FFFL, 0xFFA78BFAL, 0xFF2DD4BFL, 0xFFF59E0BL, 0xFF6FCF97L)

    fun parseFile(
        fileName: String,
        extension: String,
        rawText: String,
        customTitle: String? = null
    ): Result<ReviewCourse> = runCatching {
        val ext = extension.lowercase(Locale.US).trimStart('.')
        when (ext) {
            "json" -> parseJsonCourse(rawText, customTitle)
            "csv", "tsv" -> parseCsvCourse(fileName, rawText, customTitle)
            else -> parseMarkdownOrText(fileName, rawText, customTitle)
        }
    }

    private fun parseJsonCourse(rawText: String, customTitle: String?): ReviewCourse {
        val trimmed = rawText.trim()
        val parsed = runCatching { gson.fromJson(trimmed, ReviewCourse::class.java) }.getOrNull()
        if (parsed != null && parsed.units.isNotEmpty()) {
            val id = if (parsed.id.isBlank() || parsed.builtIn) {
                "custom_${System.currentTimeMillis()}"
            } else {
                parsed.id
            }
            return parsed.copy(
                id = id,
                title = customTitle?.takeIf { it.isNotBlank() } ?: parsed.title.ifBlank { "Imported JSON Deck" },
                builtIn = false
            )
        }
        error("JSON file did not match the ReviewCourse structure.")
    }

    private fun parseCsvCourse(fileName: String, rawText: String, customTitle: String?): ReviewCourse {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        require(lines.isNotEmpty()) { "CSV file is empty." }
        val delimiter = if (lines.first().contains('\t')) '\t' else ','
        val rows = lines.mapNotNull { line ->
            val parts = splitCsvLine(line, delimiter)
            if (parts.size >= 2) parts else null
        }.let { list ->
            if (list.isNotEmpty() && list.first()[0].equals("question", true) ||
                list.isNotEmpty() && list.first()[0].equals("front", true) ||
                list.isNotEmpty() && list.first()[0].equals("term", true)
            ) list.drop(1) else list
        }
        require(rows.isNotEmpty()) { "No valid Front,Back rows found in CSV." }

        val courseId = "custom_${System.currentTimeMillis()}"
        val byTopic = rows.groupBy { it.getOrNull(2)?.takeIf { t -> t.isNotBlank() } ?: "Core Deck" }
        val units = byTopic.entries.mapIndexed { uIdx, (topic, items) ->
            val unitId = "${courseId}_u${uIdx + 1}"
            val lessons = items.chunked(6).mapIndexed { lIdx, chunk ->
                val lessonId = "${unitId}_l${lIdx + 1}"
                val exs = mutableListOf<ExerciseItem>()
                chunk.forEachIndexed { idx, row ->
                    exs += ExerciseItem(
                        id = "${lessonId}_e${idx + 1}",
                        type = ExerciseType.FLASHCARD,
                        prompt = row[0],
                        backAnswer = row[1],
                        explanation = row.getOrNull(3).orEmpty(),
                        topicTag = topic
                    )
                }
                if (chunk.size >= 4) {
                    exs += ExerciseItem(
                        id = "${lessonId}_match",
                        type = ExerciseType.MATCH_PAIRS,
                        prompt = "Match each term from $topic to its definition:",
                        pairs = chunk.take(4).map { MatchPair(it[0].take(60), it[1].take(80)) },
                        topicTag = topic
                    )
                }
                ReviewLesson(
                    id = lessonId,
                    unitId = unitId,
                    title = if (items.size > 6) "$topic Part ${lIdx + 1}" else topic,
                    subtitle = "${exs.size} recall cards",
                    order = lIdx + 1,
                    exercises = exs
                )
            }
            ReviewUnit(
                id = unitId,
                courseId = courseId,
                title = "Unit ${uIdx + 1}: $topic",
                subtitle = "${items.size} imported cards",
                order = uIdx + 1,
                accentHex = accentPalette[uIdx % accentPalette.size],
                lessons = lessons
            )
        }

        val cleanName = customTitle?.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.').replace('_', ' ')
        return ReviewCourse(
            id = courseId,
            title = cleanName,
            subtitle = "${units.size} Unit(s) | ${rows.size} Cards",
            sourceLabel = "Local CSV: $fileName",
            builtIn = false,
            units = units
        )
    }

    private fun parseMarkdownOrText(fileName: String, rawText: String, customTitle: String?): ReviewCourse {
        val text = rawText.replace("\r\n", "\n")
        val courseId = "custom_${System.currentTimeMillis()}"
        val lines = text.lines()

        val h1Title = lines.firstOrNull { it.trimStart().startsWith("# ") }
            ?.removePrefix("# ")?.trim()
        val courseTitle = customTitle?.takeIf { it.isNotBlank() }
            ?: h1Title?.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.').replace('_', ' ')

        val formulas = extractFormulas(courseId, text)
        val traps = extractTraps(courseId, text)
        val mcqExercises = extractMcqQuestions(courseId, text)
        val drillExercises = extractNumberedDrillAndKey(courseId, text)
        val tableExercises = extractMarkdownTableExercises(courseId, text)
        val headingFlashcards = extractHeadingAndBulletCards(courseId, text)

        val units = mutableListOf<ReviewUnit>()
        var unitOrder = 1

        if (mcqExercises.isNotEmpty()) {
            val uId = "${courseId}_u$unitOrder"
            val lessons = mcqExercises.chunked(5).mapIndexed { idx, chunk ->
                ReviewLesson(
                    id = "${uId}_l${idx + 1}",
                    unitId = uId,
                    title = "Practice Quiz ${idx + 1}",
                    subtitle = "${chunk.size} multiple-choice drills",
                    order = idx + 1,
                    exercises = chunk
                )
            }
            units += ReviewUnit(
                id = uId,
                courseId = courseId,
                title = "Unit $unitOrder: Multiple-Choice Drills",
                subtitle = "${mcqExercises.size} parsed MCQ problems",
                order = unitOrder,
                accentHex = accentPalette[(unitOrder - 1) % accentPalette.size],
                lessons = lessons
            )
            unitOrder++
        }

        if (drillExercises.isNotEmpty()) {
            val uId = "${courseId}_u$unitOrder"
            val lessons = drillExercises.chunked(5).mapIndexed { idx, chunk ->
                ReviewLesson(
                    id = "${uId}_l${idx + 1}",
                    unitId = uId,
                    title = "Active Recall Drill ${idx + 1}",
                    subtitle = "${chunk.size} Q&A problems",
                    order = idx + 1,
                    exercises = chunk
                )
            }
            units += ReviewUnit(
                id = uId,
                courseId = courseId,
                title = "Unit $unitOrder: Active Recall Drills",
                subtitle = "${drillExercises.size} parsed Q&A items",
                order = unitOrder,
                accentHex = accentPalette[(unitOrder - 1) % accentPalette.size],
                lessons = lessons
            )
            unitOrder++
        }

        val conceptPool = mutableListOf<ExerciseItem>()
        conceptPool += tableExercises
        conceptPool += headingFlashcards
        traps.forEachIndexed { idx, trap ->
            conceptPool += ExerciseItem(
                id = "${courseId}_trap_ex_${idx + 1}",
                type = ExerciseType.TRAP_SPOTTER,
                prompt = "Common Mistake Check (${trap.title}): ${trap.mistake}",
                isTrapStatement = true,
                trapFix = trap.fix,
                explanation = trap.fix,
                topicTag = "Trap Check"
            )
        }

        if (conceptPool.isNotEmpty()) {
            val uId = "${courseId}_u$unitOrder"
            val lessons = conceptPool.chunked(5).mapIndexed { idx, chunk ->
                ReviewLesson(
                    id = "${uId}_l${idx + 1}",
                    unitId = uId,
                    title = "Concepts & Match ${idx + 1}",
                    subtitle = "${chunk.size} interactive recall cards",
                    order = idx + 1,
                    exercises = chunk
                )
            }
            units += ReviewUnit(
                id = uId,
                courseId = courseId,
                title = "Unit $unitOrder: Concepts, Tables & Traps",
                subtitle = "${conceptPool.size} cards generated from notes",
                order = unitOrder,
                accentHex = accentPalette[(unitOrder - 1) % accentPalette.size],
                lessons = lessons
            )
        }

        require(units.isNotEmpty()) {
            "Could not extract structured questions or notes locally. Try 'Ingest with Nanami AI' for unstructured files!"
        }

        val totalEx = units.sumOf { u -> u.lessons.sumOf { it.exercises.size } }
        return ReviewCourse(
            id = courseId,
            title = courseTitle,
            subtitle = "${units.size} Unit(s) | $totalEx Exercises",
            sourceLabel = "Local Parse: $fileName",
            builtIn = false,
            units = units,
            formulas = formulas,
            traps = traps
        )
    }

    private fun extractMcqQuestions(courseId: String, text: String): List<ExerciseItem> {
        // Parse **1.** Question ... * A) opt * B) opt ... and Answer Key table or walkthrough
        val answerMap = mutableMapOf<Int, Pair<Int, String>>()
        // Match walkthrough lines like: 1. **(C) 50 ohm**: explanation
        Regex("""(?m)^(\d+)\.\s+\*\*\(([A-D])\)([^*]*)\*\*:?\s*(.+)$""").findAll(text).forEach { m ->
            val qNum = m.groupValues[1].toIntOrNull() ?: return@forEach
            val idx = m.groupValues[2][0] - 'A'
            val exp = (m.groupValues[3].trim() + " " + m.groupValues[4].trim()).trim()
            answerMap[qNum] = idx to cleanMath(exp)
        }
        // Fallback: Answer key table cells like | **1** | **C** |
        Regex("""\|\s*\*\*(\d+)\*\*\s*\|\s*\*\*([A-D])\*\*\s*\|""").findAll(text).forEach { m ->
            val qNum = m.groupValues[1].toIntOrNull() ?: return@forEach
            if (!answerMap.containsKey(qNum)) {
                answerMap[qNum] = (m.groupValues[2][0] - 'A') to ""
            }
        }

        val results = mutableListOf<ExerciseItem>()
        val blockRegex = Regex(
            """(?m)^(?:\*\*)?(\d+)\.(?:\*\*)?\s+(.+?)\n\s*(?:[-*]\s+)?A[).]\s+(.+?)\n\s*(?:[-*]\s+)?B[).]\s+(.+?)\n\s*(?:[-*]\s+)?C[).]\s+(.+?)\n\s*(?:[-*]\s+)?D[).]\s+(.+?)(?=\n\n|\n(?:\*\*)?\d+\.|\Z)""",
            RegexOption.DOT_MATCHES_ALL
        )
        blockRegex.findAll(text).forEach { m ->
            val num = m.groupValues[1].toIntOrNull() ?: return@forEach
            val prompt = cleanMath(m.groupValues[2].replace("\n", " ").trim())
            val opts = listOf(
                cleanMath(m.groupValues[3].trim()),
                cleanMath(m.groupValues[4].trim()),
                cleanMath(m.groupValues[5].trim()),
                cleanMath(m.groupValues[6].trim())
            )
            val ansPair = answerMap[num] ?: (0 to "")
            results += ExerciseItem(
                id = "${courseId}_mcq_$num",
                type = ExerciseType.MCQ,
                prompt = prompt,
                options = opts,
                correctIndex = ansPair.first.coerceIn(0, 3),
                explanation = ansPair.second.ifBlank { "Correct choice: ${('A' + ansPair.first.coerceIn(0, 3))}) ${opts[ansPair.first.coerceIn(0, 3)]}" },
                topicTag = "Quiz Item #$num"
            )
        }
        return results
    }

    private fun extractNumberedDrillAndKey(courseId: String, text: String): List<ExerciseItem> {
        val drillIdx = text.indexOf("Active Recall Drill", ignoreCase = true)
        val keyIdx = text.indexOf("Drill Answer Key", ignoreCase = true)
        if (drillIdx < 0 || keyIdx <= drillIdx) return emptyList()

        val qBlock = text.substring(drillIdx, keyIdx)
        val aBlock = text.substring(keyIdx)

        val qMap = mutableMapOf<Int, String>()
        Regex("""(?m)^(\d+)\.\s+(.+)$""").findAll(qBlock).forEach { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return@forEach
            qMap[n] = cleanMath(m.groupValues[2].trim())
        }
        val aMap = mutableMapOf<Int, String>()
        Regex("""(?m)^(\d+)\.\s+(.+)$""").findAll(aBlock).forEach { m ->
            val n = m.groupValues[1].toIntOrNull() ?: return@forEach
            aMap[n] = cleanMath(m.groupValues[2].trim())
        }

        val items = mutableListOf<ExerciseItem>()
        qMap.keys.sorted().forEach { n ->
            val q = qMap[n] ?: return@forEach
            val a = aMap[n] ?: return@forEach
            val shortAns = a.substringBefore(':').replace("**", "").trim()
            val hasNum = Regex("""\d""").containsMatchIn(shortAns) && shortAns.length <= 28
            if (hasNum) {
                items += ExerciseItem(
                    id = "${courseId}_drill_$n",
                    type = ExerciseType.FILL_IN,
                    prompt = q,
                    acceptedAnswers = listOf(shortAns),
                    explanation = a.replace("**", ""),
                    topicTag = "Drill #$n"
                )
            } else {
                items += ExerciseItem(
                    id = "${courseId}_drill_$n",
                    type = ExerciseType.FLASHCARD,
                    prompt = q,
                    backAnswer = a.replace("**", ""),
                    explanation = a.replace("**", ""),
                    topicTag = "Drill #$n"
                )
            }
        }
        return items
    }

    private fun extractMarkdownTableExercises(courseId: String, text: String): List<ExerciseItem> {
        val out = mutableListOf<ExerciseItem>()
        val lines = text.lines()
        var i = 0
        var tblIdx = 0
        while (i < lines.size) {
            if (lines[i].trim().startsWith("|") &&
                i + 1 < lines.size &&
                lines[i + 1].trim().startsWith("|") &&
                lines[i + 1].contains("---")
            ) {
                val pairs = mutableListOf<MatchPair>()
                var j = i + 2
                while (j < lines.size && lines[j].trim().startsWith("|")) {
                    val cols = lines[j].trim().trim('|').split('|').map { cleanMath(it.replace("**", "").trim()) }
                    if (cols.size >= 2 && cols[0].isNotBlank() && cols[1].isNotBlank() && cols[0].length <= 60) {
                        pairs += MatchPair(cols[0], cols.drop(1).joinToString(" | ").take(90))
                    }
                    j++
                }
                if (pairs.size >= 3) {
                    tblIdx++
                    out += ExerciseItem(
                        id = "${courseId}_tbl_$tblIdx",
                        type = ExerciseType.MATCH_PAIRS,
                        prompt = "Match the corresponding items from table #$tblIdx:",
                        pairs = pairs.take(4),
                        explanation = "Review the table rows to lock in exact pairings.",
                        topicTag = "Table Recall"
                    )
                }
                i = j
            } else {
                i++
            }
        }
        return out
    }

    private fun extractHeadingAndBulletCards(courseId: String, text: String): List<ExerciseItem> {
        val out = mutableListOf<ExerciseItem>()
        var currentSection = "Notes"
        var idx = 0
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("## ") || line.startsWith("### ")) {
                currentSection = line.trimStart('#').trim()
            } else if (line.startsWith("* **") || line.startsWith("- **")) {
                val m = Regex("""^[-*]\s+\*\*([^*]{3,70})\*\*:?\s+(.{10,})$""").find(line)
                if (m != null && !currentSection.contains("Answer Key", true)) {
                    val term = cleanMath(m.groupValues[1].trim().trimEnd(':'))
                    val def = cleanMath(m.groupValues[2].trim())
                    if (!term.startsWith("Trap", true) && !term.startsWith("Step", true)) {
                        idx++
                        out += ExerciseItem(
                            id = "${courseId}_note_$idx",
                            type = ExerciseType.FLASHCARD,
                            prompt = "Define or explain: $term ($currentSection)",
                            backAnswer = def,
                            explanation = def,
                            topicTag = currentSection.take(28)
                        )
                    }
                }
            }
        }
        return out.take(24)
    }

    private fun extractFormulas(courseId: String, text: String): List<FormulaEntry> {
        val list = mutableListOf<FormulaEntry>()
        var currentHeading = "General"
        var idx = 0
        val lines = text.lines()
        lines.forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("## ") || line.startsWith("### ")) {
                currentHeading = line.trimStart('#').trim()
            } else if (line.startsWith("$$") && line.endsWith("$$") && line.length > 6) {
                idx++
                val eq = cleanMath(line.removePrefix("$$").removeSuffix("$$").trim())
                list += FormulaEntry(
                    id = "${courseId}_f_$idx",
                    courseId = courseId,
                    unitTag = currentHeading.take(24),
                    title = currentHeading.take(48),
                    equation = eq,
                    note = "Extracted from $currentHeading"
                )
            }
        }
        return list.take(25)
    }

    private fun extractTraps(courseId: String, text: String): List<TrapEntry> {
        val list = mutableListOf<TrapEntry>()
        var idx = 0
        Regex("""(?m)^[-*]\s+\*\*Trap\s*\d*\*\*:?\s*(.+)$""").findAll(text).forEach { m ->
            idx++
            val body = cleanMath(m.groupValues[1].trim())
            val parts = body.split(".", limit = 2)
            list += TrapEntry(
                id = "${courseId}_trap_$idx",
                courseId = courseId,
                title = "Board Trap #$idx",
                mistake = parts.firstOrNull()?.trim().orEmpty(),
                fix = parts.getOrNull(1)?.trim().orEmpty().ifBlank { body }
            )
        }
        return list
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    out += sb.toString().trim()
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        out += sb.toString().trim()
        return out
    }

    fun cleanMath(raw: String): String = raw
        .replace("$$", "")
        .replace("$", "")
        .replace("\\text{", "")
        .replace("\\mathrm{", "")
        .replace("\\cdot", " * ")
        .replace("\\times", " x ")
        .replace("\\Omega", "ohm")
        .replace("\\mu", "u")
        .replace("\\pi", "pi")
        .replace("\\theta", "theta")
        .replace("\\omega", "w")
        .replace("\\alpha", "alpha")
        .replace("\\beta", "beta")
        .replace("\\Phi", "Phi")
        .replace("\\phi", "phi")
        .replace("\\varepsilon", "eps")
        .replace("\\approx", "~")
        .replace("\\ge", ">=")
        .replace("\\le", "<=")
        .replace("\\implies", "=>")
        .replace("\\parallel", "||")
        .replace("\\circ", " deg")
        .replace("\\frac{", "(")
        .replace("}{", ")/(")
        .replace("\\sqrt{", "sqrt(")
        .replace("\\left", "")
        .replace("\\right", "")
        .replace("\\,", " ")
        .replace("\\;", " ")
        .replace("\\ ", " ")
        .replace("{", "")
        .replace("}", "")
        .replace(Regex("\\s+"), " ")
        .trim()
}
