package io.maru.lastnotif.desktop

import io.maru.lastnotif.LastNotifApiClient
import io.maru.lastnotif.MaruAudioEndpoints
import io.maru.lastnotif.NamiRecEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.FontMetrics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

/**
 * Pure Java2D 1080x1080 PNG exporter for NamiRec on KMP Desktop.
 * Mirrors AndroidNamiRecExporter 1:1 and saves to ~/Pictures/Maru Audio/.
 */
object DesktopNamiRecExporter {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun slug(monthLabel: String): String =
        monthLabel.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "month" }

    suspend fun exportCards(
        monthLabel: String,
        language: String,
        entries: List<NamiRecEntry>,
        review: LastNotifApiClient.NamiMonthlyReview
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val coverCache = mutableMapOf<String, BufferedImage>()
            entries.forEach { entry ->
                val url = entry.artworkUrl?.takeIf { it.isNotBlank() } ?: return@forEach
                if (!coverCache.containsKey(url)) {
                    fetchImage(url)?.let { coverCache[url] = it }
                }
            }

            val outDir = DesktopAppPaths.picturesExportDir()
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
                    accent = Color(0xFF, 0x6E, 0xA8),
                    tracks = entries.take(10)
                ),
                CardSpec(
                    fileName = "$prefix-similar.png",
                    eyebrow = if (language == "ja") "ナミのグループ読み" else "NAMI'S GROUPED READ",
                    countTag = if (language == "ja") "5曲" else "5 SONGS",
                    title = review.similarGroup?.title ?: "Similar 5",
                    comment = review.similarGroup?.comment.orEmpty(),
                    vibeTags = emptyList(),
                    accent = Color(0x37, 0xD8, 0xFF),
                    tracks = similarEntries
                ),
                CardSpec(
                    fileName = "$prefix-outliers.png",
                    eyebrow = if (language == "ja") "ナミのグループ読み" else "NAMI'S GROUPED READ",
                    countTag = if (language == "ja") "5曲" else "5 SONGS",
                    title = review.outlierGroup?.title ?: "Outlier 5",
                    comment = review.outlierGroup?.comment.orEmpty(),
                    vibeTags = emptyList(),
                    accent = Color(0xFF, 0xD4, 0x5C),
                    tracks = outlierEntries
                )
            )

            val savedPaths = mutableListOf<String>()
            for (spec in specs) {
                val img = renderCard(monthLabel, spec, coverCache)
                val outFile = File(outDir, spec.fileName)
                ImageIO.write(img, "png", outFile)
                savedPaths.add(outFile.absolutePath)
            }
            savedPaths
        }
    }

    private data class CardSpec(
        val fileName: String,
        val eyebrow: String,
        val countTag: String,
        val title: String,
        val comment: String,
        val vibeTags: List<String>,
        val accent: Color,
        val tracks: List<NamiRecEntry>
    )

    private fun renderCard(
        monthLabel: String,
        spec: CardSpec,
        covers: Map<String, BufferedImage>
    ): BufferedImage {
        val size = 1080
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)

            val bg = Color(0x11, 0x13, 0x15)
            val panel = Color(0x20, 0x23, 0x27)
            val deep = Color(0x16, 0x18, 0x1B)
            val border = Color(0x3A, 0x3B, 0x3C)
            val textStrong = Color(0xE4, 0xE6, 0xEB)
            val textMuted = Color(0xB0, 0xB3, 0xB8)
            val textFaint = Color(0x82, 0x85, 0x8B)

            g.color = bg
            g.fillRect(0, 0, size, size)

            // 4-color pastel cassette ribbon along top edge
            val stripes = listOf(Color(0xFF, 0x6E, 0xA8), Color(0x37, 0xD8, 0xFF), Color(0xFF, 0xD4, 0x5C), Color(0x81, 0x68, 0xFF))
            val stripeW = size / 4
            stripes.forEachIndexed { idx, col ->
                g.color = col
                g.fillRect(idx * stripeW, 0, stripeW + 1, 10)
            }

            val pad = 44
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 19)
            g.color = spec.accent
            g.drawString(spec.eyebrow, pad, 62)

            g.font = Font(Font.SANS_SERIF, Font.BOLD, 30)
            g.color = textStrong
            g.drawString(monthLabel, pad, 98)

            // Count badge
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 19)
            val tagW = g.fontMetrics.stringWidth(spec.countTag) + 32
            val tagX = size - pad - tagW
            g.color = deep
            g.fillRect(tagX, 44, tagW, 44)
            g.color = spec.accent
            g.stroke = BasicStroke(2f)
            g.drawRect(tagX, 44, tagW, 44)
            g.drawString(spec.countTag, tagX + 16, 73)

            // Hero review panel
            val heroTop = 122
            val heroHeight = if (spec.vibeTags.isNotEmpty()) 252 else 210
            val heroW = size - pad * 2
            g.color = panel
            g.fillRect(pad, heroTop, heroW, heroHeight)
            g.color = border
            g.drawRect(pad, heroTop, heroW, heroHeight)

            g.font = Font(Font.SANS_SERIF, Font.BOLD, 36)
            g.color = textStrong
            g.drawString(truncate(spec.title, g.fontMetrics, heroW - 48), pad + 24, heroTop + 52)

            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 22)
            g.color = textMuted
            val lines = wrap(spec.comment, g.fontMetrics, heroW - 48, maxLines = 4)
            var ty = heroTop + 94
            lines.forEach { line ->
                g.drawString(line, pad + 24, ty)
                ty += 30
            }

            if (spec.vibeTags.isNotEmpty()) {
                var tx = pad + 24
                val cy = heroTop + heroHeight - 48
                g.font = Font(Font.SANS_SERIF, Font.BOLD, 17)
                spec.vibeTags.take(5).forEach { tag ->
                    val label = tag.uppercase()
                    val cw = g.fontMetrics.stringWidth(label) + 24
                    if (tx + cw <= pad + heroW - 20) {
                        g.color = deep
                        g.fillRect(tx, cy, cw, 32)
                        g.color = border
                        g.drawRect(tx, cy, cw, 32)
                        g.color = Color(0x37, 0xD8, 0xFF)
                        g.drawString(label, tx + 12, cy + 22)
                        tx += cw + 10
                    }
                }
            }

            // Cover mosaic strip (5 covers)
            val stripTop = heroTop + heroHeight + 20
            val gap = 12
            val coverSize = (heroW - gap * 4) / 5
            spec.tracks.take(5).forEachIndexed { idx, entry ->
                val x = pad + idx * (coverSize + gap)
                val cover = entry.artworkUrl?.let { covers[it] }
                if (cover != null) {
                    g.drawImage(cover, x, stripTop, coverSize, coverSize, null)
                } else {
                    g.color = panel
                    g.fillRect(x, stripTop, coverSize, coverSize)
                }
                g.color = border
                g.drawRect(x, stripTop, coverSize, coverSize)
            }

            // Track list grid
            val gridTop = stripTop + coverSize + 20
            val footerTop = size - 54
            val gridH = footerTop - 14 - gridTop
            val twoCols = spec.tracks.size > 5
            val cols = if (twoCols) 2 else 1
            val rows = if (twoCols) 5 else spec.tracks.size.coerceAtLeast(1)
            val colGap = 14
            val rowGap = 10
            val cellW = (heroW - if (twoCols) colGap else 0) / cols
            val cellH = (gridH - rowGap * (rows - 1)) / rows

            val titleFont = Font(Font.SANS_SERIF, Font.BOLD, if (twoCols) 19 else 23)
            val subFont = Font(Font.SANS_SERIF, Font.PLAIN, if (twoCols) 15 else 18)

            spec.tracks.forEachIndexed { idx, entry ->
                val col = if (twoCols) idx % 2 else 0
                val row = if (twoCols) idx / 2 else idx
                val x = pad + col * (cellW + colGap)
                val y = gridTop + row * (cellH + rowGap)
                g.color = deep
                g.fillRect(x, y, cellW, cellH)
                g.color = border
                g.drawRect(x, y, cellW, cellH)

                val thumbSize = (cellH - 14).coerceIn(36, 62)
                val tx = x + 10
                val tyBox = y + (cellH - thumbSize) / 2
                val cover = entry.artworkUrl?.let { covers[it] }
                if (cover != null) {
                    g.drawImage(cover, tx, tyBox, thumbSize, thumbSize, null)
                } else {
                    g.color = panel
                    g.fillRect(tx, tyBox, thumbSize, thumbSize)
                    g.font = titleFont
                    g.color = spec.accent
                    g.drawString("#${entry.rank}", tx + 6, tyBox + (thumbSize * 0.64).toInt())
                }

                val textX = tx + thumbSize + 14
                val availW = (x + cellW) - textX - 12
                g.font = titleFont
                g.color = textStrong
                g.drawString(truncate("${entry.rank}. ${entry.trackName}", g.fontMetrics, availW), textX, y + (cellH * 0.44).toInt())
                val sub = entry.artistName.ifBlank { entry.albumName }
                if (sub.isNotBlank()) {
                    g.font = subFont
                    g.color = textMuted
                    g.drawString(truncate(sub, g.fontMetrics, availW), textX, y + (cellH * 0.78).toInt())
                }
            }

            // Footer
            g.font = Font(Font.SANS_SERIF, Font.BOLD, 17)
            g.color = textFaint
            g.drawString("MARU AUDIO • NAMIREC", pad, size - 22)
            val rightFooter = "maruchan.pages.dev"
            g.drawString(rightFooter, size - pad - g.fontMetrics.stringWidth(rightFooter), size - 22)
        } finally {
            g.dispose()
        }
        return img
    }

    private fun fetchImage(url: String): BufferedImage? = runCatching {
        val req = Request.Builder().url(url).header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val bytes = resp.body?.bytes() ?: return null
            ImageIO.read(ByteArrayInputStream(bytes))
        }
    }.getOrNull()

    private fun truncate(text: String, fm: FontMetrics, maxWidth: Int): String {
        if (fm.stringWidth(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && fm.stringWidth(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun wrap(text: String, fm: FontMetrics, maxWidth: Int, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (fm.stringWidth(cand) <= maxWidth) {
                cur = cand
            } else {
                if (cur.isNotEmpty()) out.add(cur)
                if (out.size >= maxLines) return out
                cur = w
            }
        }
        if (cur.isNotEmpty() && out.size < maxLines) out.add(truncate(cur, fm, maxWidth))
        return out
    }
}
