package io.maru.movies

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.maru.manime.tv.nanamiFocusHighlight

internal fun formatMoviesVersionLabel(rawVersion: String): String {
    val v = rawVersion.trim()
    if (v.isEmpty()) return ""
    Regex("""^(\d+)-rotator\.(\d+)$""", RegexOption.IGNORE_CASE).matchEntire(v)?.let { m ->
        val rel = m.groupValues[1]
        val rot = m.groupValues[2].toIntOrNull()?.let { "%02d".format(it) } ?: m.groupValues[2]
        return "Rotator $rel-$rot"
    }
    if (Regex("""^\d+$""").matches(v)) {
        return "Release $v"
    }
    return if (v.startsWith("v", ignoreCase = true) || v.startsWith("Release ", ignoreCase = true) || v.startsWith("Rotator ", ignoreCase = true)) v else "v$v"
}

/**
 * Offline-first curated highlights displayed once when a user opens a newly installed update,
 * and always re-readable from Account -> About -> What's New.
 */
internal object MoviesReleaseNotes {
    const val HEADLINE = "Release 25: Persistent catalog cache, Desktop playback & fallback hardening, and cleaner offline downloads"

    val HIGHLIGHTS: List<String> = listOf(
        "Faster catalog browsing with persistent disk caching: shared Cinemeta metadata (20m fresh / 7d stale fallback) and 14-day animation lookups survive restarts and rate limits cleanly on Android and Desktop.",
        "Desktop playback and auto-fallback fixes: hardened shared libmpv rendering during window and fullscreen resizes, clean mpv reset before switching to backup sources, Set-to-Set Next/Previous stepping, and multi-episode SIMKL completion.",
        "More reliable offline downloads and playback services: candidate-isolated HTTP downloads, Windows torrent file-lock move fix, offline subtitle backfill, 2-in-1 coverage tracking, and Android live playback service reuse with cross-protocol redirects.",
        "Desktop quality-of-life upgrades: async Windows media-key hook dispatch, focused-window gamepad guard, preserved tab state, live mature-content close protection, and direct SHA-256 verified updates.",
        "Unified Release N / Rotator N-MM versioning across all Nanami apps so Release updates and optional Rotator testing builds stay cleanly separated."
    )
}

@Composable
internal fun MoviesWhatsNewDialog(
    versionName: String,
    headline: String = MoviesReleaseNotes.HEADLINE,
    highlights: List<String> = MoviesReleaseNotes.HIGHLIGHTS,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(12.dp),
            color = NetflixSurface,
            border = BorderStroke(1.dp, NetflixRed.copy(alpha = 0.70f)),
            shadowElevation = 18.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NetflixRed.copy(alpha = 0.16f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = NetflixRed,
                            modifier = Modifier.padding(8.dp).size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "What's New in This Update",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (versionName.isNotBlank()) {
                            Text(
                                text = "Nanami Movies • ${formatMoviesVersionLabel(versionName)}",
                                color = NetflixRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (headline.isNotBlank()) {
                    Text(
                        text = headline,
                        color = Color(0xFFE3E6F0),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 19.sp,
                    )
                }

                HorizontalDivider(color = NetflixBorder)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    highlights.forEach { item ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = NetflixMatchGreen,
                                modifier = Modifier.padding(top = 2.dp).size(16.dp),
                            )
                            Text(
                                text = item,
                                color = Color(0xFFD5D8E4),
                                fontSize = 13.sp,
                                lineHeight = 18.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .nanamiFocusHighlight(Color.White, cornerRadius = 6.dp),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NetflixRed,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Got it", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
            }
        }
    }
}
