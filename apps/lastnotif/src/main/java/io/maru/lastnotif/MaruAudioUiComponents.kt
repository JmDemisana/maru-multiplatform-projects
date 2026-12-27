package io.maru.lastnotif

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun MaruArtworkFallback(
    modifier: Modifier = Modifier,
    iconSize: Int = 28
) {
    Box(
        modifier = modifier.background(MaruPanelAlt),
        contentAlignment = Alignment.Center
    ) {
        MaruCassetteMark(modifier = Modifier.size(iconSize.dp))
    }
}

@Composable
fun MaruNetworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackIconSize: Int = 28
) {
    val renderer = LocalMaruRemoteImage.current
    if (!url.isNullOrBlank()) {
        renderer(url, contentDescription, modifier) {
            MaruArtworkFallback(modifier = Modifier.fillMaxSize(), iconSize = fallbackIconSize)
        }
    } else {
        MaruArtworkFallback(modifier = modifier, iconSize = fallbackIconSize)
    }
}

@Composable
fun AutoArtworkImage(
    title: String,
    artist: String,
    initialUrl: String?,
    modifier: Modifier = Modifier,
    fallbackIconSize: Int = 24
) {
    var resolvedUrl by remember(title, artist, initialUrl) { mutableStateOf(initialUrl) }

    LaunchedEffect(title, artist) {
        if (resolvedUrl.isNullOrBlank() && (title.isNotBlank() || artist.isNotBlank())) {
            val match = withContext(Dispatchers.IO) {
                ItunesClient.searchSong(title, artist)
            }
            if (!match?.artworkUrl.isNullOrBlank()) {
                resolvedUrl = match?.artworkUrl
            }
        }
    }

    MaruNetworkImage(
        url = resolvedUrl,
        contentDescription = "Artwork for $title by $artist",
        modifier = modifier,
        fallbackIconSize = fallbackIconSize
    )
}

@Composable
fun EqualizerVisualizer(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "Equalizer")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 4f, targetValue = 14f,
        animationSpec = infiniteRepeatable(animation = tween(420, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "Bar1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 14f, targetValue = 5f,
        animationSpec = infiniteRepeatable(animation = tween(320, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "Bar2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 6f, targetValue = 15f,
        animationSpec = infiniteRepeatable(animation = tween(520, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "Bar3"
    )
    val bar4 by infiniteTransition.animateFloat(
        initialValue = 12f, targetValue = 3f,
        animationSpec = infiniteRepeatable(animation = tween(380, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse),
        label = "Bar4"
    )

    Canvas(modifier = modifier.size(18.dp, 16.dp)) {
        val barCount = 4
        val barWidth = 2.5.dp.toPx()
        val spacing = 1.8.dp.toPx()
        val corner = CornerRadius(1.2.dp.toPx())
        val totalBarsWidth = (barCount * barWidth) + ((barCount - 1) * spacing)
        val startX = (size.width - totalBarsWidth) / 2f

        val heights = listOf(bar1.dp.toPx(), bar2.dp.toPx(), bar3.dp.toPx(), bar4.dp.toPx())
        val colors = listOf(MaruAccent, MaruAccent.copy(alpha = 0.85f), MaruAccent, MaruSuccess)

        heights.forEachIndexed { i, h ->
            val clampedH = h.coerceIn(2.dp.toPx(), size.height)
            val x = startX + i * (barWidth + spacing)
            drawRoundRect(
                color = colors[i % colors.size],
                topLeft = Offset(x, size.height - clampedH),
                size = Size(barWidth, clampedH),
                cornerRadius = corner
            )
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    border: Color = MaruBorderSoft,
    glowColor: Color? = null,
    background: Color = MaruPanel,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaruCardShape,
        color = background,
        border = BorderStroke(1.dp, border)
    ) {
        content()
    }
}

@Composable
fun GlassSectionHeader(title: String, icon: ImageVector) {
    Row(
        modifier = Modifier.padding(start = 2.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaruAccent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = MaruAccent
        )
    }
}

@Composable
fun GlassMasterTile(
    title: String,
    description: String,
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    GlassCard(
        border = if (isEnabled) MaruAccent.copy(alpha = 0.6f) else MaruBorderSoft
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = MaruTextStrong, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(description, color = MaruTextMuted, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(16.dp))
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MaruAccent,
                    uncheckedThumbColor = MaruTextMuted,
                    uncheckedTrackColor = MaruPanelAlt
                )
            )
        }
    }
}

@Composable
fun GlassFeatureRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = MaruTextStrong, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = MaruTextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaruAccent,
                uncheckedThumbColor = MaruTextMuted,
                uncheckedTrackColor = MaruPanelAlt
            )
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = MaruAccent,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
        Surface(
            shape = MaruInputShape,
            color = MaruPanelDeep,
            border = BorderStroke(1.dp, MaruBorderSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(placeholder, color = MaruTextMuted.copy(alpha = 0.6f)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = MaruTextStrong,
                    unfocusedTextColor = MaruTextStrong,
                    cursorColor = MaruAccent
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = MaruAccent.copy(alpha = 0.6f),
    background: Color = MaruPanelAlt,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaruInputShape,
        color = background,
        border = BorderStroke(1.dp, if (enabled) borderColor else MaruBorderSoft.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
fun StreamingPlatformButton(
    platform: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (accent, icon) = when (platform) {
        "Apple Music" -> Color(0xFFFA243C) to Icons.Default.MusicNote
        "Cider" -> Color(0xFFF43F5E) to Icons.Default.Album
        "Spotify" -> Color(0xFF1DB954) to Icons.Default.GraphicEq
        "YouTube Music" -> Color(0xFFFF0033) to Icons.Default.PlayCircle
        "Tidal" -> Color(0xFF00FFFF) to Icons.Default.LibraryMusic
        else -> MaruAccent to Icons.Default.Radio
    }

    Surface(
        onClick = onClick,
        shape = MaruShape,
        color = if (isSelected) accent.copy(alpha = 0.16f) else MaruPanelDeep,
        border = BorderStroke(1.dp, if (isSelected) accent else MaruBorderSoft),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (isSelected) accent else MaruTextMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                platform,
                color = if (isSelected) MaruTextStrong else MaruTextMuted,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LastFmBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(LastFmRed)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "last.fm",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
fun GlassRecommendationCard(
    item: LastFmRecommendationsEngine.RecommendedTrackItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        border = MaruBorderSoft,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(MaruCardShape)
                    .background(MaruPanelAlt)
            ) {
                MaruNetworkImage(
                    url = item.effectiveArtworkUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    fallbackIconSize = 24
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (item.reason.isNotEmpty() && item.reason != "Same artist") {
                    Text(
                        text = item.reason,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = MaruAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaruTextStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaruTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.ChevronRight, contentDescription = "Details", tint = MaruAccent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun GlassRecommendationGridCard(
    item: LastFmRecommendationsEngine.RecommendedTrackItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        border = MaruBorderSoft,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(MaruShape)
                    .background(MaruPanelAlt)
            ) {
                MaruNetworkImage(
                    url = item.effectiveArtworkUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    fallbackIconSize = 36
                )
                if (item.reason.isNotEmpty() && item.reason != "Same artist") {
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.TopStart)
                            .background(MaruPanelDeep, MaruPillShape)
                            .border(BorderStroke(1.dp, MaruAccent.copy(alpha = 0.6f)), MaruPillShape)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.reason,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = MaruAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = MaruTextStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.artist,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaruTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GlassMusicSearchItem(match: ItunesClient.ItunesSongMatch, onClick: () -> Unit) {
    GlassCard(
        border = MaruBorderSoft,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(MaruShape)
                    .background(MaruPanelAlt)
            ) {
                MaruNetworkImage(
                    url = match.artworkUrl,
                    contentDescription = match.trackName,
                    modifier = Modifier.fillMaxSize(),
                    fallbackIconSize = 20
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    match.trackName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaruTextStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${match.artistName}${if (match.collectionName.isNotEmpty()) " • ${match.collectionName}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaruTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaruAccent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun GlassProfileResultCard(
    profile: LastNotifApiClient.UserProfile,
    recentTracks: List<LastNotifApiClient.ScrobbleItem>,
    onOpen: () -> Unit
) {
    GlassCard(
        border = MaruAccent.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(MaruShape)
                        .background(MaruPanelAlt)
                        .border(1.5.dp, MaruAccent, MaruShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!profile.avatarUrl.isNullOrBlank()) {
                        MaruNetworkImage(url = profile.avatarUrl, contentDescription = profile.username, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Default.Person, null, tint = MaruAccent, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.username, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong)
                    Text("%,d scrobbles".format(profile.playcount), style = MaterialTheme.typography.labelSmall, color = MaruAccent)
                }
                Icon(Icons.Default.ChevronRight, null, tint = MaruAccent)
            }

            if (recentTracks.isNotEmpty()) {
                HorizontalDivider(color = MaruBorderSoft)
                Text("RECENT ACTIVITY", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = MaruTextMuted)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    recentTracks.take(2).forEach { t ->
                        Text("• ${t.title} - ${t.artist}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationMirrorBottomBar(
    liveTrack: ActiveTrackState?,
    mainFmt: String,
    subFmt: String,
    showDesktopControls: Boolean,
    onControlPlayback: (String) -> Unit,
    onClick: (String, String, String, String?) -> Unit
) {
    AnimatedVisibility(
        visible = liveTrack != null && (liveTrack.title.isNotBlank() || liveTrack.artist.isNotBlank()),
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it }
        ) + fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
        exit = slideOutVertically(
            animationSpec = spring(dampingRatio = 1.0f, stiffness = Spring.StiffnessMedium),
            targetOffsetY = { it }
        ) + fadeOut(animationSpec = tween(160, easing = FastOutLinearInEasing))
    ) {
        val track = liveTrack ?: return@AnimatedVisibility
        val titleText = remember(track, mainFmt) {
            if (mainFmt.isNotBlank()) {
                LastNotifFormat.applyFormat(mainFmt, track.title, track.artist, track.album, track.pollingMethod)
            } else track.title
        }
        val subText = remember(track, subFmt) {
            if (subFmt.isNotBlank()) {
                LastNotifFormat.applyFormat(subFmt, track.title, track.artist, track.album, track.pollingMethod)
            } else "${track.artist}${if (track.album.isNotBlank()) " • ${track.album}" else ""}"
        }

        var tick by remember(track.timestamp) { mutableIntStateOf(0) }
        LaunchedEffect(track.timestamp, track.isPlaying) {
            if (track.isPlaying) {
                while (true) {
                    delay(1000)
                    tick++
                }
            }
        }

        val durationMs = track.durationMs
        val hasProgress = durationMs > 0L
        val positionMs = remember(track.timestamp, tick, hasProgress) {
            if (!hasProgress) 0L else {
                val drift = if (track.isPlaying) System.currentTimeMillis() - track.timestamp else 0L
                (track.positionMs + drift).coerceIn(0L, durationMs)
            }
        }

        Surface(
            color = MaruPanelDeepSolid,
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .clickable { onClick(track.title, track.artist, track.album, track.artworkUrl) }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = MaruBorderSoft, thickness = 1.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MaruPanelDeep)
                ) {
                    if (hasProgress) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                .height(2.dp)
                                .background(MaruAccent)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaruPanelAlt)
                            .border(1.dp, MaruBorderSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        if (track.artworkBitmap != null) {
                            Image(
                                bitmap = track.artworkBitmap,
                                contentDescription = track.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            AutoArtworkImage(
                                title = track.title,
                                artist = track.artist,
                                initialUrl = track.artworkUrl,
                                modifier = Modifier.fillMaxSize(),
                                fallbackIconSize = 20
                            )
                        }
                        if (track.isPlaying) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(2.dp)
                                    .background(MaruPageBottom.copy(alpha = 0.85f), MaruShape)
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            ) {
                                EqualizerVisualizer(modifier = Modifier.size(14.dp, 12.dp))
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                titleText.ifEmpty { "Unknown track" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                color = MaruTextStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (track.pollingMethod.isNotBlank() && track.pollingMethod != "Idle") {
                                MaruTagLabel(track.pollingMethod, color = if (track.isPlaying) MaruAccent else MaruTextMuted)
                            }
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            subText.ifEmpty { track.artist },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaruTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasProgress) {
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(formatPlaybackTime(positionMs), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaruTextFaint)
                                Text("•", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaruTextFaint)
                                Text("-${formatPlaybackTime((durationMs - positionMs).coerceAtLeast(0L))}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaruTextFaint)
                            }
                        }
                    }

                    if (showDesktopControls) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(onClick = { onControlPlayback("previous") }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipPrevious, "Previous", tint = MaruTextStrong, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onControlPlayback("toggle") }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    if (track.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    if (track.isPlaying) "Pause" else "Play",
                                    tint = MaruAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(onClick = { onControlPlayback("next") }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.SkipNext, "Next", tint = MaruTextStrong, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
fun SongDetailDialog(
    song: SongDetailState,
    preferredPlatform: String,
    platform: MaruAudioPlatform,
    onDismiss: () -> Unit,
    onSelectSimilarSong: (SongDetailState) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    var artworkUrl by remember(song) { mutableStateOf(song.artworkUrl) }
    var appleMusicUrl by remember(song) { mutableStateOf(song.appleMusicUrl) }
    var artistTopTracks by remember(song) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var similarTracks by remember(song) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isLoading by remember(song) { mutableStateOf(true) }

    LaunchedEffect(song) {
        withContext(Dispatchers.IO) {
            if (artworkUrl == null || appleMusicUrl == null) {
                val match = ItunesClient.searchSong(song.title, song.artist)
                if (artworkUrl == null) artworkUrl = match?.artworkUrl
                if (appleMusicUrl == null) appleMusicUrl = match?.appleMusicUrl
            }
            val moreFromArtist = LastNotifApiClient.getArtistTopTracks(song.artist, limit = 5)
            val similar = LastNotifApiClient.getSimilarTracks(song.artist, song.title, limit = 6)
            artistTopTracks = moreFromArtist.filterNot { it.name.equals(song.title, ignoreCase = true) }.take(4)
            val shownTitles = artistTopTracks.map { it.name.lowercase() }.toSet()
            similarTracks = similar
                .filterNot { it.first.equals(song.title, ignoreCase = true) }
                .filterNot { it.first.lowercase() in shownTitles }
                .distinctBy { it.first.lowercase() }
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 760.dp),
            shape = MaruShape,
            color = MaruPanelSolid,
            border = BorderStroke(1.dp, MaruBorderStrong)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaruPanelDeepSolid)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "TRACK DETAILS",
                        color = MaruAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, "Close", tint = MaruTextMuted, modifier = Modifier.size(18.dp))
                    }
                }
                MaruDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(176.dp)
                            .clip(MaruShape)
                            .background(MaruPanelAlt)
                            .border(1.5.dp, MaruAccent.copy(alpha = 0.6f), MaruShape),
                        contentAlignment = Alignment.Center
                    ) {
                        MaruNetworkImage(
                            url = artworkUrl,
                            contentDescription = song.title,
                            modifier = Modifier.fillMaxSize(),
                            fallbackIconSize = 56
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaruTextStrong,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            onClick = { onOpenArtist(song.artist) },
                            shape = MaruPillShape,
                            color = MaruAccent.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, MaruAccent.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Person, null, tint = MaruAccent, modifier = Modifier.size(14.dp))
                                Text(
                                    song.artist,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                                    color = MaruAccent
                                )
                                Icon(Icons.Default.ChevronRight, null, tint = MaruAccent, modifier = Modifier.size(14.dp))
                            }
                        }
                        if (song.album.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                song.album,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaruTextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            platform.openInPreferredPlayer(
                                platform = preferredPlatform,
                                trackName = song.title,
                                artistName = song.artist,
                                appleMusicUrl = appleMusicUrl
                            )
                        },
                        shape = MaruShape,
                        color = MaruAccent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "PLAY ON ${preferredPlatform.uppercase()}",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }

                    if (artistTopTracks.isNotEmpty()) {
                        HorizontalDivider(color = MaruBorderSoft)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MicExternalOn, null, tint = MaruAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("MORE BY ${song.artist.uppercase()}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaruAccent)
                            }
                            Text(
                                "View All →",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                color = MaruAccent,
                                modifier = Modifier.clickable { onOpenArtist(song.artist) }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            artistTopTracks.forEach { track ->
                                GlassCard(
                                    border = MaruBorderSoft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectSimilarSong(SongDetailState(title = track.name, artist = song.artist))
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = MaruAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaruTextMuted, maxLines = 1)
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = MaruTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        HorizontalDivider(color = MaruBorderSoft)
                        Box(modifier = Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaruAccent, modifier = Modifier.size(24.dp))
                        }
                    } else if (similarTracks.isNotEmpty()) {
                        HorizontalDivider(color = MaruBorderSoft)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = MaruAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("SIMILAR TO \"${song.title.uppercase()}\"", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaruAccent)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            similarTracks.forEach { (simTitle, simArtist) ->
                                GlassCard(
                                    border = MaruBorderSoft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectSimilarSong(SongDetailState(title = simTitle, artist = simArtist))
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, tint = MaruAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(simTitle, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(simArtist, style = MaterialTheme.typography.bodySmall, color = MaruTextMuted, maxLines = 1)
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = MaruTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlassAppSelectionTile(
    allApps: List<SelectableAppItem>,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDialog = true }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("SELECTED APPS", color = MaruAccent, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold)
                Text(
                    if (selectedIds.isEmpty()) "All Media Apps (Default)" else "${selectedIds.size} Apps Selected",
                    color = MaruTextStrong,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = MaruTextMuted)
        }
    }

    if (showDialog) {
        AppSelectionDialog(
            allApps = allApps,
            initialSelection = selectedIds,
            onDismiss = { showDialog = false },
            onAppsSelected = {
                onSelectionChange(it)
                showDialog = false
            }
        )
    }
}

@Composable
fun ManualSessionKeyDialog(
    currentKey: String,
    currentUsername: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyText by remember { mutableStateOf(currentKey) }
    var userText by remember { mutableStateOf(currentUsername) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaruShape,
        containerColor = MaruPanelSolid,
        title = { Text("Last.fm Session Credentials", color = MaruTextStrong, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(value = userText, onValueChange = { userText = it }, placeholder = "Username", label = "USERNAME")
                GlassTextField(value = keyText, onValueChange = { keyText = it }, placeholder = "32-character Session Key", label = "SESSION KEY")
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(keyText.trim(), userText.trim()) }) {
                Text("SAVE", color = MaruAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = MaruTextMuted) }
        }
    )
}

@Composable
fun AppSelectionDialog(
    allApps: List<SelectableAppItem>,
    initialSelection: Set<String>,
    onDismiss: () -> Unit,
    onAppsSelected: (Set<String>) -> Unit
) {
    var currentSelection by remember { mutableStateOf(initialSelection) }
    var showMediaOnly by remember { mutableStateOf(true) }

    val hasNonMedia = remember(allApps) { allApps.any { !it.isMedia } }
    val filteredApps = remember(allApps, showMediaOnly, hasNonMedia) {
        if (showMediaOnly && hasNonMedia) allApps.filter { it.isMedia } else allApps
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaruShape,
        containerColor = MaruPanelSolid,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Media Apps", color = MaruTextStrong, fontWeight = FontWeight.Bold)
                if (hasNonMedia) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (showMediaOnly) MaruAccent.copy(alpha = 0.2f) else MaruPanelAlt, MaruPillShape)
                                .border(BorderStroke(1.dp, if (showMediaOnly) MaruAccent else MaruBorderSoft), MaruPillShape)
                                .clickable { showMediaOnly = true }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("MEDIA APPS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, color = if (showMediaOnly) MaruAccent else MaruTextMuted)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (!showMediaOnly) MaruAccent.copy(alpha = 0.2f) else MaruPanelAlt, MaruPillShape)
                                .border(BorderStroke(1.dp, if (!showMediaOnly) MaruAccent else MaruBorderSoft), MaruPillShape)
                                .clickable { showMediaOnly = false }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("ALL APPS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, color = if (!showMediaOnly) MaruAccent else MaruTextMuted)
                        }
                    }
                }
            }
        },
        text = {
            if (filteredApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    Text("No apps found.", color = MaruTextMuted, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(filteredApps, key = { it.id }) { app ->
                        val isChecked = currentSelection.contains(app.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    currentSelection = if (isChecked) currentSelection - app.id else currentSelection + app.id
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (app.icon != null) {
                                Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(32.dp).clip(MaruShape))
                            } else {
                                Icon(Icons.Default.Apps, null, tint = MaruAccent, modifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (app.id != app.label) {
                                    Text(app.id, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaruTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    currentSelection = if (checked) currentSelection + app.id else currentSelection - app.id
                                },
                                colors = CheckboxDefaults.colors(checkedColor = MaruAccent, checkmarkColor = Color.White)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onAppsSelected(currentSelection) }) {
                Text("DONE", color = MaruAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { currentSelection = emptySet() }) {
                    Text("ALLOW ALL", color = MaruTextMuted)
                }
                TextButton(onClick = onDismiss) { Text("CANCEL", color = MaruTextMuted) }
            }
        }
    )
}

@Composable
fun NotificationAccessWarningBanner(platform: MaruAudioPlatform) {
    if (platform.isDesktop || platform.hasNotificationAccess) return

    GlassCard(
        border = MaruAccent.copy(alpha = 0.8f),
        background = MaruDanger.copy(alpha = 0.18f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaruAccent, modifier = Modifier.size(22.dp))
                Text(
                    "NOTIFICATION ACCESS REQUIRED",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp),
                    color = MaruAccent
                )
            }
            Text(
                "Maru Audio needs Notification Access to detect active media playback from Spotify, Apple Music, Cider, YouTube Music, and other players.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaruTextStrong
            )
            GlassButton(
                onClick = { platform.openNotificationAccessSettings() },
                borderColor = MaruAccent,
                background = MaruAccent.copy(alpha = 0.22f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, null, tint = MaruAccent, modifier = Modifier.size(16.dp))
                    Text("GRANT NOTIFICATION ACCESS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaruAccent)
                }
            }
        }
    }
}
