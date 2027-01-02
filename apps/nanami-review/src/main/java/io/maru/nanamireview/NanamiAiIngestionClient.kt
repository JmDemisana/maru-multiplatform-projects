package io.maru.nanamireview

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Hybrid Multimodal Ingestion Client backed by Senpai's existing Nanami AI backend:
 * - Default mode (no API key needed): POST https://nanami-ai.pages.dev/api/chat using free `gemini-lite-auto`
 *   with rasterized `attachments.pages[]` (supports scanned PDFs like ELEX-Proj.-Padayon.pdf and photos!).
 * - Optional Pro/Key mode: POST https://nanami-ai.pages.dev/api/v1/chat/completions with Bearer `nmn_...` key.
 */
object NanamiAiIngestionClient {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val accentPalette = listOf(0xFF2A7FFFL, 0xFFA78BFAL, 0xFF2DD4BFL, 0xFFF59E0BL, 0xFF6FCF97L)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun buildExtractionPrompt(courseTitle: String, pageLabel: String, extraText: String?): String = buildString {
        appendLine("You are an expert Philippine ECE Licensure Exam curriculum builder.")
        appendLine("Turn the attached study material ($courseTitle — $pageLabel) into a structured Duolingo-style adaptive lesson deck.")
        appendLine("Return ONLY valid JSON (no markdown commentary outside JSON) using this EXACT schema:")
        appendLine(
            """
            {
              "courseTitle": "$courseTitle",
              "subtitle": "Short summary of topics covered",
              "units": [
                {
                  "title": "Unit title",
                  "subtitle": "Topic summary",
                  "lessons": [
                    {
                      "title": "Lesson title (2-5 words)",
                      "subtitle": "Key concepts",
                      "exercises": [
                        {
                          "type": "MCQ | FILL_IN | MATCH_PAIRS | TRAP_SPOTTER | FLASHCARD",
                          "prompt": "Clear question using LaTeX math like ${'$'}V_{\\text{th}} = 12\\text{ V}${'$'} or ${'$'}${'$'}f_r = \\frac{1}{2\\pi\\sqrt{LC}}${'$'}${'$'}",
                          "options": ["A text", "B text", "C text", "D text"],
                          "correctIndex": 0,
                          "acceptedAnswers": ["42", "42 ohm"],
                          "unitHint": "Ohms",
                          "pairs": [{"left": "Term", "right": "Formula or meaning"}],
                          "isTrapStatement": true,
                          "trapFix": "Why it is a trap + textbook equation in $$...$$",
                          "backAnswer": "Concise answer with display math in $$...$$",
                          "explanation": "Step-by-step verified solution putting each equation step in its own $$...$$ display block",
                          "mentalModel": "One-sentence intuitive engineering analogy",
                          "formulaHint": "LaTeX formula without $ delimiters (e.g. \\frac{V_{\\text{th}}^2}{4 R_{\\text{th}}})",
                          "topicTag": "Short tag"
                        }
                      ]
                    }
                  ]
                }
              ],
              "formulas": [
                {"unitTag": "Unit 1", "title": "Formula name", "equation": "Clean LaTeX using \\frac{a}{b}, \\sqrt{x}, Greek letters (separate multiple equations with \\n)", "note": "When to use it"}
              ],
              "traps": [
                {"title": "Trap title", "mistake": "Common error", "fix": "How to avoid it"}
              ]
            }
            """.trimIndent()
        )
        appendLine("Rules:")
        appendLine("1. Create 1 to 2 Units with 2 to 4 Lessons total, and 4 to 5 varied exercises per lesson (mix MCQ, FILL_IN, MATCH_PAIRS, TRAP_SPOTTER, FLASHCARD).")
        appendLine("2. Verify every numerical calculation carefully before writing the answer.")
        appendLine("3. Extract 4 to 10 key formulas and 3 to 5 common exam traps directly from the pages.")
        appendLine("4. Use textbook LaTeX math (\\frac{a}{b}, \\sqrt{x}, subscripts/superscripts, Greek letters). Put multi-step equations in $$...$$ display blocks, never cramped inline ASCII.")
        if (!extraText.isNullOrBlank()) {
            appendLine("\n--- SOURCE TEXT ---")
            appendLine(extraText.take(24_000))
        }
    }

    suspend fun ingestToCourse(
        courseTitle: String,
        sourceName: String,
        pageLabel: String,
        textContent: String?,
        pageImages: List<RenderedPageImage>,
        settings: ReviewSettingsState,
        onStatus: (String) -> Unit = {}
    ): Result<ReviewCourse> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = buildExtractionPrompt(courseTitle, pageLabel, textContent)
            val useV1 = settings.aiUseProEndpoint && settings.aiApiKey.isNotBlank()

            val rawReply = if (useV1) {
                onStatus("Sending ${pageImages.size} page(s) to Nanami Gateway (/api/v1)...")
                callOpenAiV1Gateway(
                    baseUrl = settings.aiBaseUrl.ifBlank { NanamiReviewEndpoints.DEFAULT_NANAMI_AI_V1_URL },
                    apiKey = settings.aiApiKey.trim(),
                    prompt = prompt,
                    pageImages = pageImages
                )
            } else {
                onStatus("Sending ${pageImages.size} page(s) to Nanami AI backend...")
                callNanamiChatEndpoint(
                    prompt = prompt,
                    sourceName = sourceName,
                    pageImages = pageImages
                )
            }

            onStatus("Parsing generated lessons, formulas, and traps...")
            parseAiJsonToCourse(
                rawReply = rawReply,
                fallbackTitle = courseTitle,
                sourceLabel = "Nanami AI: $sourceName ($pageLabel)"
            )
        }
    }

    private fun callNanamiChatEndpoint(
        prompt: String,
        sourceName: String,
        pageImages: List<RenderedPageImage>
    ): String {
        val body = JSONObject().apply {
            put("message", prompt)
            put("model", "gemini-lite-auto")
            put("behavior", "conventional")
            put("mode", "math")
            put("client", "web")
            put("stream", false)
            if (pageImages.isNotEmpty()) {
                val attachments = JSONArray()
                if (pageImages.size == 1 && !sourceName.endsWith(".pdf", ignoreCase = true)) {
                    val img = pageImages.first()
                    attachments.put(JSONObject().apply {
                        put("type", "image")
                        put("name", sourceName)
                        put("mimeType", img.mimeType)
                        put("dataBase64", img.base64Data)
                    })
                } else {
                    val pagesArr = JSONArray()
                    pageImages.forEach { pg ->
                        pagesArr.put(JSONObject().apply {
                            put("mimeType", pg.mimeType)
                            put("dataBase64", pg.base64Data)
                            put("label", pg.label)
                        })
                    }
                    attachments.put(JSONObject().apply {
                        put("type", "pdf")
                        put("name", sourceName)
                        put("mimeType", "application/pdf")
                        put("pages", pagesArr)
                        put("pageCount", pageImages.size)
                        put("includedCount", pageImages.size)
                    })
                }
                put("attachments", attachments)
            }
        }

        val req = Request.Builder()
            .url(NanamiReviewEndpoints.DEFAULT_NANAMI_AI_CHAT_URL)
            .post(body.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
            .header("User-Agent", "NanamiReview/1.0")
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching { JSONObject(raw).optString("message").ifBlank { JSONObject(raw).optString("error") } }
                    .getOrDefault(raw.take(180))
                error("Nanami AI returned HTTP ${resp.code}: $errMsg")
            }
            val json = JSONObject(raw)
            return json.optString("reply")
                .ifBlank { json.optString("text") }
                .ifBlank { json.optString("content") }
                .ifBlank { raw }
        }
    }

    private fun callOpenAiV1Gateway(
        baseUrl: String,
        apiKey: String,
        prompt: String,
        pageImages: List<RenderedPageImage>
    ): String {
        val contentParts = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "text")
                put("text", prompt)
            })
            pageImages.forEach { pg ->
                put(JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", JSONObject().apply {
                        put("url", "data:${pg.mimeType};base64,${pg.base64Data}")
                    })
                })
            }
        }
        val payload = JSONObject().apply {
            put("model", "gemini-auto")
            put("temperature", 0.25)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "Return strictly valid JSON only with zero markdown fences or extra prose.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", contentParts)
                })
            })
        }

        val req = Request.Builder()
            .url(baseUrl)
            .post(payload.toString().toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer $apiKey")
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Gateway HTTP ${resp.code}: ${raw.take(200)}")
            }
            val json = JSONObject(raw)
            val choices = json.optJSONArray("choices")
            val msg = choices?.optJSONObject(0)?.optJSONObject("message")
            return msg?.optString("content").orEmpty().ifBlank { raw }
        }
    }

    internal fun parseAiJsonToCourse(
        rawReply: String,
        fallbackTitle: String,
        sourceLabel: String
    ): ReviewCourse {
        val jsonText = extractJsonObject(rawReply)
        val root = JSONObject(jsonText)
        val courseId = "ai_${System.currentTimeMillis()}"
        val title = root.optString("courseTitle").ifBlank { fallbackTitle }
        val subtitle = root.optString("subtitle").ifBlank { "AI-generated adaptive deck" }

        val unitsArr = root.optJSONArray("units") ?: JSONArray()
        val units = mutableListOf<ReviewUnit>()
        for (uIdx in 0 until unitsArr.length()) {
            val uObj = unitsArr.optJSONObject(uIdx) ?: continue
            val uId = "${courseId}_u${uIdx + 1}"
            val lessonsArr = uObj.optJSONArray("lessons") ?: JSONArray()
            val lessons = mutableListOf<ReviewLesson>()
            for (lIdx in 0 until lessonsArr.length()) {
                val lObj = lessonsArr.optJSONObject(lIdx) ?: continue
                val lId = "${uId}_l${lIdx + 1}"
                val exArr = lObj.optJSONArray("exercises") ?: JSONArray()
                val exercises = mutableListOf<ExerciseItem>()
                for (eIdx in 0 until exArr.length()) {
                    val eObj = exArr.optJSONObject(eIdx) ?: continue
                    val ex = parseExerciseObject("${lId}_e${eIdx + 1}", eObj)
                    if (ex != null) exercises += ex
                }
                if (exercises.isNotEmpty()) {
                    lessons += ReviewLesson(
                        id = lId,
                        unitId = uId,
                        title = lObj.optString("title").ifBlank { "Lesson ${lIdx + 1}" },
                        subtitle = lObj.optString("subtitle").ifBlank { "${exercises.size} drills" },
                        order = lIdx + 1,
                        exercises = exercises
                    )
                }
            }
            if (lessons.isNotEmpty()) {
                units += ReviewUnit(
                    id = uId,
                    courseId = courseId,
                    title = uObj.optString("title").ifBlank { "Unit ${uIdx + 1}" },
                    subtitle = uObj.optString("subtitle"),
                    order = uIdx + 1,
                    accentHex = accentPalette[uIdx % accentPalette.size],
                    lessons = lessons
                )
            }
        }
        require(units.isNotEmpty()) { "AI response did not contain any playable lessons. Try a smaller page range (e.g. 4 to 6 pages)." }

        val formulas = mutableListOf<FormulaEntry>()
        val fArr = root.optJSONArray("formulas") ?: JSONArray()
        for (i in 0 until fArr.length()) {
            val f = fArr.optJSONObject(i) ?: continue
            val eq = f.optString("equation").trim()
            if (eq.isNotBlank()) {
                formulas += FormulaEntry(
                    id = "${courseId}_f${i + 1}",
                    courseId = courseId,
                    unitTag = f.optString("unitTag").ifBlank { "Core" },
                    title = f.optString("title").ifBlank { "Formula ${i + 1}" },
                    equation = eq,
                    note = f.optString("note")
                )
            }
        }

        val traps = mutableListOf<TrapEntry>()
        val tArr = root.optJSONArray("traps") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val t = tArr.optJSONObject(i) ?: continue
            val fix = t.optString("fix").trim()
            if (fix.isNotBlank()) {
                traps += TrapEntry(
                    id = "${courseId}_t${i + 1}",
                    courseId = courseId,
                    title = t.optString("title").ifBlank { "Exam Trap ${i + 1}" },
                    mistake = t.optString("mistake"),
                    fix = fix
                )
            }
        }

        return ReviewCourse(
            id = courseId,
            title = title,
            subtitle = subtitle,
            sourceLabel = sourceLabel,
            builtIn = false,
            units = units,
            formulas = formulas,
            traps = traps
        )
    }

    private fun parseExerciseObject(id: String, obj: JSONObject): ExerciseItem? {
        val prompt = obj.optString("prompt").trim()
        if (prompt.isBlank()) return null
        val typeStr = obj.optString("type", "MCQ").uppercase()
        val parsedType = runCatching { ExerciseType.valueOf(typeStr) }.getOrDefault(ExerciseType.MCQ)

        val opts = jsonStringList(obj.optJSONArray("options"))
        val accepted = jsonStringList(obj.optJSONArray("acceptedAnswers"))
        val pairs = mutableListOf<MatchPair>()
        val pArr = obj.optJSONArray("pairs")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val p = pArr.optJSONObject(i) ?: continue
                val l = p.optString("left").trim()
                val r = p.optString("right").trim()
                if (l.isNotBlank() && r.isNotBlank()) pairs += MatchPair(l, r)
            }
        }

        // Defensively downgrade malformed types so a session can never soft-lock
        val safeType = when (parsedType) {
            ExerciseType.MCQ -> if (opts.size >= 2) ExerciseType.MCQ else ExerciseType.FLASHCARD
            ExerciseType.FILL_IN -> if (accepted.isNotEmpty()) ExerciseType.FILL_IN else ExerciseType.FLASHCARD
            ExerciseType.MATCH_PAIRS -> if (pairs.size >= 2) ExerciseType.MATCH_PAIRS else ExerciseType.FLASHCARD
            ExerciseType.TRAP_SPOTTER -> ExerciseType.TRAP_SPOTTER
            ExerciseType.FLASHCARD -> ExerciseType.FLASHCARD
        }

        val safeCorrectIdx = if (opts.isNotEmpty()) obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex) else 0
        val back = obj.optString("backAnswer").ifBlank { obj.optString("explanation") }.ifBlank { accepted.firstOrNull().orEmpty() }

        return ExerciseItem(
            id = id,
            type = safeType,
            prompt = prompt,
            options = opts,
            correctIndex = safeCorrectIdx,
            acceptedAnswers = accepted,
            unitHint = obj.optString("unitHint"),
            pairs = pairs.take(4),
            isTrapStatement = obj.optBoolean("isTrapStatement", true),
            trapFix = obj.optString("trapFix").ifBlank { obj.optString("explanation") },
            backAnswer = back,
            explanation = obj.optString("explanation").ifBlank { back },
            mentalModel = obj.optString("mentalModel"),
            formulaHint = obj.optString("formulaHint"),
            topicTag = obj.optString("topicTag").ifBlank { "Concept" }
        )
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i)?.trim()?.takeIf { it.isNotBlank() }
        }
    }

    internal fun extractJsonObject(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("^```(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*```$"), "")
            .trim()
        val first = cleaned.indexOf('{')
        val last = cleaned.lastIndexOf('}')
        require(first >= 0 && last > first) { "No JSON object found in AI response." }
        return cleaned.substring(first, last + 1)
    }
}
