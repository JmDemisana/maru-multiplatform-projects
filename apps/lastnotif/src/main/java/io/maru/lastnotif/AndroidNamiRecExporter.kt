package io.maru.lastnotif

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Native Android 1080x1080 PNG exporter for NamiRec (Overall, Similar 5, Outlier 5).
 * Saves directly to Pictures/Maru Audio via MediaStore without any WebView dependency.
 */
object AndroidNamiRecExporter {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun slug(monthLabel: String): String =
        monthLabel.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "month" }

    suspend fun exportCards(
        context: Context,
        monthLabel: String,
        language: String,
        entries: List<NamiRecEntry>,
        review: LastNotifApiClient.NamiMonthlyReview
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val coverCache = mutableMapOf<String, Bitmap>()
            entries.forEach { entry ->
                val url = entry.artworkUrl?.takeIf { it.isNotBlank() } ?: return@forEach
                if (!coverCache.containsKey(url)) {
                    fetchBitmap(url)?.let { coverCache[url] = it }
                }
            }

            val prefix = "month-in-songs-${slug(monthLabel)}"
            val similarIdx = review.similarGroup?.songIndexes?.toSet() ?: setOf(1, 2, 3, 4, 5)
            val outlierIdx = review.outlierGroup?.songIndexes?.toSet() ?: setOf(6, 7, 8, 9, 10)
            val similarEntries = entries.filter { it.rank in similarIdx }.ifEmpty { entries.take(5) }
            val outlierEntries = entries.filter { it.rank in outlierIdx }.ifEmpty { entries.drop(5).take(5) }

            val specs = listOf(
                CardSpec(
                    fileName = "$prefix-overall.png",
                    eyebrow = if (language == "ja") "ナミの全体コメント" else "NAMI'S COMMENT ON EVERYTHING",
                    countTag = if (language == "ja") "トップ 10" else "TOP 10",
                    title = review.title.ifBlank { monthLabel },
                    comment = review.summary,
                    vibeTags = review.vibeTags,
                    accentColor = Color.parseColor("#FF6EA8"),
                    tracks = entries.take(10)
                ),
                CardSpec(
                    fileName = "$prefix-similar.png",
                    eyebrow = if (language == "ja") "ナミのグループ読み" else "NAMI'S GROUPED READ",
                    countTag = if (language == "ja") "5曲" else "5 SONGS",
                    title = review.similarGroup?.title ?: "Similar 5",
                    comment = review.similarGroup?.comment.orEmpty(),
                    vibeTags = emptyList(),
                    accentColor = Color.parseColor("#37D8FF"),
                    tracks = similarEntries
                ),
                CardSpec(
                    fileName = "$prefix-outliers.png",
                    eyebrow = if (language == "ja") "ナミのグループ読み" else "NAMI'S GROUPED READ",
                    countTag = if (language == "ja") "5曲" else "5 SONGS",
                    title = review.outlierGroup?.title ?: "Outlier 5",
                    comment = review.outlierGroup?.comment.orEmpty(),
                    vibeTags = emptyList(),
                    accentColor = Color.parseColor("#FFD45C"),
                    tracks = outlierEntries
                )
            )

            val savedNames = mutableListOf<String>()
            for (spec in specs) {
                val bmp = renderCardBitmap(monthLabel, spec, coverCache)
                try {
                    val bytes = ByteArrayOutputStream().use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        out.toByteArray()
                    }
                    val savedPath = savePngToPictures(context, spec.fileName, bytes)
                    savedNames.add(savedPath)
                } finally {
                    bmp.recycle()
                }
            }
            coverCache.values.forEach { it.recycle() }
            savedNames
        }
    }

    private data class CardSpec(
        val fileName: String,
        val eyebrow: String,
        val countTag: String,
        val title: String,
        val comment: String,
        val vibeTags: List<String>,
        val accentColor: Int,
        val tracks: List<NamiRecEntry>
    )

    private fun renderCardBitmap(
        monthLabel: String,
        spec: CardSpec,
        covers: Map<String, Bitmap>
    ): Bitmap {
        val size = 1080
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bgPaint.color = Color.parseColor("#111315")
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // 4-color pastel cassette ribbon along top edge
        val stripeColors = listOf("#FF6EA8", "#37D8FF", "#FFD45C", "#8168FF")
        val stripeW = size / 4f
        stripeColors.forEachIndexed { idx, hex ->
            bgPaint.color = Color.parseColor(hex)
            canvas.drawRect(idx * stripeW, 0f, (idx + 1) * stripeW, 10f, bgPaint)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#3A3B3C")
        }
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#202327")
        }
        val deepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#16181B")
        }

        // Header bar
        val pad = 44f
        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E6EB")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(spec.eyebrow, pad, 62f, eyebrowPaint)
        canvas.drawText(monthLabel, pad, 98f, monthPaint)

        // Count tag pill (0dp sharp)
        val tagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tagW = tagTextPaint.measureText(spec.countTag) + 32f
        val tagRect = RectF(size - pad - tagW, 44f, size - pad, 90f)
        canvas.drawRect(tagRect, deepPaint)
        borderPaint.color = spec.accentColor
        canvas.drawRect(tagRect, borderPaint)
        canvas.drawText(spec.countTag, tagRect.left + 16f, 74f, tagTextPaint)

        // Hero review panel
        val heroTop = 122f
        val heroHeight = if (spec.vibeTags.isNotEmpty()) 252f else 210f
        val heroRect = RectF(pad, heroTop, size - pad, heroTop + heroHeight)
        canvas.drawRect(heroRect, panelPaint)
        borderPaint.color = Color.parseColor("#3A3B3C")
        canvas.drawRect(heroRect, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E6EB")
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B3B8")
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        canvas.drawText(truncateText(spec.title, titlePaint, heroRect.width() - 48f), heroRect.left + 24f, heroTop + 52f, titlePaint)
        val commentLines = wrapText(spec.comment, bodyPaint, heroRect.width() - 48f, maxLines = 4)
        var textY = heroTop + 94f
        commentLines.forEach { line ->
            canvas.drawText(line, heroRect.left + 24f, textY, bodyPaint)
            textY += 30f
        }

        if (spec.vibeTags.isNotEmpty()) {
            var tagX = heroRect.left + 24f
            val chipY = heroRect.bottom - 50f
            val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#37D8FF")
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            spec.vibeTags.take(5).forEach { tag ->
                val label = tag.uppercase()
                val cw = chipPaint.measureText(label) + 24f
                if (tagX + cw <= heroRect.right - 20f) {
                    val r = RectF(tagX, chipY, tagX + cw, chipY + 32f)
                    canvas.drawRect(r, deepPaint)
                    borderPaint.color = Color.parseColor("#3A3B3C")
                    canvas.drawRect(r, borderPaint)
                    canvas.drawText(label, tagX + 12f, chipY + 22f, chipPaint)
                    tagX += cw + 10f
                }
            }
        }

        // Cover mosaic row (5 square covers)
        val stripTop = heroRect.bottom + 20f
        val coverGap = 12f
        val coverSize = (size - pad * 2f - coverGap * 4f) / 5f
        spec.tracks.take(5).forEachIndexed { idx, entry ->
            val left = pad + idx * (coverSize + coverGap)
            val dst = RectF(left, stripTop, left + coverSize, stripTop + coverSize)
            val coverBmp = entry.artworkUrl?.let { covers[it] }
            if (coverBmp != null) {
                canvas.drawBitmap(coverBmp, Rect(0, 0, coverBmp.width, coverBmp.height), dst, null)
            } else {
                canvas.drawRect(dst, panelPaint)
            }
            borderPaint.color = Color.parseColor("#3A3B3C")
            canvas.drawRect(dst, borderPaint)
        }

        // Track list grid (2 columns for 10 songs, 1 column for 5 songs)
        val gridTop = stripTop + coverSize + 20f
        val footerTop = size - 54f
        val gridBottom = footerTop - 14f
        val twoCols = spec.tracks.size > 5
        val cols = if (twoCols) 2 else 1
        val rows = if (twoCols) 5 else spec.tracks.size.coerceAtLeast(1)
        val colGap = 14f
        val rowGap = 10f
        val cellW = (size - pad * 2f - if (twoCols) colGap else 0f) / cols
        val cellH = ((gridBottom - gridTop) - rowGap * (rows - 1)) / rows

        val trackTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E4E6EB")
            textSize = if (twoCols) 20f else 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val trackSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B3B8")
            textSize = if (twoCols) 16f else 19f
        }
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            textSize = if (twoCols) 20f else 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        spec.tracks.forEachIndexed { idx, entry ->
            val col = if (twoCols) idx % 2 else 0
            val row = if (twoCols) idx / 2 else idx
            val left = pad + col * (cellW + colGap)
            val top = gridTop + row * (cellH + rowGap)
            val rect = RectF(left, top, left + cellW, top + cellH)
            canvas.drawRect(rect, deepPaint)
            borderPaint.color = Color.parseColor("#3A3B3C")
            canvas.drawRect(rect, borderPaint)

            val thumbSize = (cellH - 14f).coerceIn(36f, 62f)
            val thumbLeft = left + 10f
            val thumbTop = top + (cellH - thumbSize) / 2f
            val thumbRect = RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize)
            val coverBmp = entry.artworkUrl?.let { covers[it] }
            if (coverBmp != null) {
                canvas.drawBitmap(coverBmp, Rect(0, 0, coverBmp.width, coverBmp.height), thumbRect, null)
            } else {
                canvas.drawRect(thumbRect, panelPaint)
                canvas.drawText("#${entry.rank}", thumbLeft + 8f, thumbTop + thumbSize * 0.62f, rankPaint)
            }

            val textX = thumbRect.right + 14f
            val availW = rect.right - textX - 12f
            canvas.drawText(
                truncateText("${entry.rank}. ${entry.trackName}", trackTitlePaint, availW),
                textX,
                top + cellH * 0.44f,
                trackTitlePaint
            )
            val sub = entry.artistName.ifBlank { entry.albumName }
            if (sub.isNotBlank()) {
                canvas.drawText(
                    truncateText(sub, trackSubPaint, availW),
                    textX,
                    top + cellH * 0.78f,
                    trackSubPaint
                )
            }
        }

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#82858B")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("MARU AUDIO • NAMIREC", pad, size - 22f, footerPaint)
        val rightFooter = "maruchan.pages.dev"
        canvas.drawText(rightFooter, size - pad - footerPaint.measureText(rightFooter), size - 22f, footerPaint)

        return bmp
    }

    private fun fetchBitmap(url: String): Bitmap? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val bytes = resp.body?.bytes() ?: return null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }.getOrNull()

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines.add(current)
                if (lines.size >= maxLines) return lines
                current = w
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(truncateText(current, paint, maxWidth))
        }
        return lines
    }

    private fun savePngToPictures(context: Context, fileName: String, bytes: ByteArray): String {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Maru Audio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore could not create $fileName")
        resolver.openOutputStream(uri)?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: error("Could not open output stream for $fileName")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return "Pictures/Maru Audio/$fileName"
    }
}
