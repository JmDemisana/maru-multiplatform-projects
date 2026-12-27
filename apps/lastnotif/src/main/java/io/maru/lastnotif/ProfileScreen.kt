package io.maru.lastnotif

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    username: String,
    preferredPlatform: String,
    platform: MaruAudioPlatform,
    onSongClick: (String, String, String?) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    var profile by remember(username) { mutableStateOf<LastNotifApiClient.UserProfile?>(null) }
    var recentTracks by remember(username) { mutableStateOf<List<LastNotifApiClient.ScrobbleItem>>(emptyList()) }
    var topTracks by remember(username) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var topArtists by remember(username) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var topAlbums by remember(username) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var selectedPeriod by remember { mutableStateOf("1month") }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var isLoading by remember(username, selectedPeriod, refreshNonce) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(username, selectedPeriod, refreshNonce) {
        isLoading = true
        val force = refreshNonce > 0
        withContext(Dispatchers.IO) {
            val u = LastNotifApiClient.getUserInfo(username, forceRefresh = force)
            val r = LastNotifApiClient.getRecentTracks(username, limit = 25)
            val tt = LastNotifApiClient.getTopTracks(username, period = selectedPeriod, limit = 8, forceRefresh = force)
            val ta = LastNotifApiClient.getTopArtists(username, period = selectedPeriod, limit = 8, forceRefresh = force)
            val talb = LastNotifApiClient.getTopAlbums(username, period = selectedPeriod, limit = 6, forceRefresh = force)

            profile = u
            recentTracks = r
            topTracks = tt
            topArtists = ta
            topAlbums = talb
            isLoading = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val albumCols = if (maxWidth >= 760.dp) 3 else 2

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MaruScreenHeader(
                eyebrow = "LISTENER PROFILE",
                title = profile?.username ?: username,
                subtitle = if (!profile?.realName.isNullOrBlank()) profile!!.realName else "Last.fm charts & live scrobble log.",
                trailing = {
                    Surface(
                        onClick = { refreshNonce++ },
                        shape = MaruShape,
                        color = MaruPanelDeep,
                        border = BorderStroke(1.dp, MaruBorderSoft)
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            Icon(Icons.Default.Refresh, "Refresh profile", tint = MaruAccent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            )

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                border = MaruAccent.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(MaruShape)
                            .background(MaruPanelAlt)
                            .border(2.dp, MaruAccent, MaruShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.avatarUrl.isNullOrBlank()) {
                            MaruNetworkImage(url = profile!!.avatarUrl, contentDescription = username, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Default.Person, null, tint = MaruAccent, modifier = Modifier.size(36.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "@${profile?.username ?: username}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaruTextStrong
                        )
                        val playcount = profile?.playcount ?: 0L
                        Text(
                            "%,d total scrobbles".format(playcount),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaruAccent
                        )
                        if (recentTracks.firstOrNull()?.isNowPlaying == true) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EqualizerVisualizer(modifier = Modifier.size(14.dp, 12.dp))
                                Text(
                                    "Now playing: ${recentTracks.first().title}",
                                    color = MaruSuccess,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaruPanel, MaruPillShape)
                    .border(BorderStroke(1.dp, MaruBorderSoft), MaruPillShape)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val periods = listOf("7day" to "7D", "1month" to "1M", "3month" to "3M", "12month" to "1Y", "overall" to "ALL")
                periods.forEach { (key, label) ->
                    val isSelected = selectedPeriod == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (isSelected) MaruAccent.copy(alpha = 0.25f) else Color.Transparent, MaruPillShape)
                            .border(1.dp, if (isSelected) MaruAccent else Color.Transparent, MaruPillShape)
                            .clickable { selectedPeriod = key }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.5.sp
                            ),
                            color = if (isSelected) MaruAccent else MaruTextMuted
                        )
                    }
                }
            }

            if (isLoading && recentTracks.isEmpty()) {
                MaruSkeletonList(count = 4)
            } else {
                GlassSectionHeader("RECENT SCROBBLES (${recentTracks.size})", Icons.Default.History)
                if (recentTracks.isEmpty()) {
                    GlassCard {
                        Text(
                            "No scrobbles found for @$username",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaruTextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentTracks.forEach { track ->
                            val timeString = remember(track.timestamp) {
                                if (track.timestamp == null) "" else {
                                    val now = System.currentTimeMillis() / 1000
                                    val diff = (now - track.timestamp).coerceAtLeast(0)
                                    when {
                                        diff < 60 -> "just now"
                                        diff < 3600 -> "${diff / 60}m ago"
                                        diff < 86400 -> "${diff / 3600}h ago"
                                        diff < 604800 -> "${diff / 86400}d ago"
                                        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(track.timestamp * 1000))
                                    }
                                }
                            }

                            GlassCard(
                                border = if (track.isNowPlaying) MaruAccent.copy(alpha = 0.65f) else MaruBorderSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSongClick(track.title, track.artist, track.artworkUrl) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(46.dp).clip(MaruShape).background(MaruPanelAlt)) {
                                        AutoArtworkImage(title = track.title, artist = track.artist, initialUrl = track.artworkUrl, modifier = Modifier.fillMaxSize())
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (track.album.isNotBlank()) "${track.artist} • ${track.album}" else track.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaruTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (track.isNowPlaying) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .background(MaruAccent.copy(alpha = 0.2f), MaruPillShape)
                                                .border(1.dp, MaruAccent.copy(alpha = 0.5f), MaruPillShape)
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            EqualizerVisualizer(modifier = Modifier.size(14.dp, 12.dp))
                                            Text("NOW", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold), color = MaruAccent)
                                        }
                                    } else if (timeString.isNotEmpty()) {
                                        Text(timeString, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaruTextMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                if (topTracks.isNotEmpty()) {
                    GlassSectionHeader("TOP TRACKS (${selectedPeriod.uppercase()})", Icons.Default.Leaderboard)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topTracks.forEach { item ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSongClick(item.name, item.subtext, item.artworkUrl) }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(28.dp).background(MaruAccent.copy(alpha = 0.15f), MaruShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#${item.rank}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = MaruAccent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.subtext, style = MaterialTheme.typography.bodySmall, color = MaruTextMuted, maxLines = 1)
                                    }
                                    if (item.playcount > 0) {
                                        Text("%,d plays".format(item.playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold), color = MaruAccent)
                                    }
                                }
                            }
                        }
                    }
                }

                if (topArtists.isNotEmpty()) {
                    GlassSectionHeader("TOP ARTISTS (${selectedPeriod.uppercase()})", Icons.Default.People)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topArtists.forEach { item ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenArtist(item.name) }
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(28.dp).background(MaruAccent.copy(alpha = 0.15f), MaruShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#${item.rank}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = MaruAccent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    if (item.playcount > 0) {
                                        Text("%,d plays".format(item.playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold), color = MaruAccent)
                                    }
                                }
                            }
                        }
                    }
                }

                if (topAlbums.isNotEmpty()) {
                    GlassSectionHeader("TOP ALBUMS (${selectedPeriod.uppercase()})", Icons.Default.Album)
                    topAlbums.chunked(albumCols).forEach { rowAlbums ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowAlbums.forEach { alb ->
                                GlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            scope.launch {
                                                val artistName = alb.subtext.ifEmpty { username }
                                                val match = ItunesClient.resolveAlbumFirstTrack(alb.name, artistName)
                                                if (match != null) {
                                                    platform.openInPreferredPlayer(preferredPlatform, match.trackName, match.artistName, match.appleMusicUrl)
                                                } else {
                                                    platform.openInPreferredPlayer(preferredPlatform, alb.name, artistName, null)
                                                }
                                            }
                                        }
                                ) {
                                    Column {
                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(MaruShape).background(MaruPanelAlt)) {
                                            AutoArtworkImage(title = alb.name, artist = alb.subtext, initialUrl = alb.artworkUrl, modifier = Modifier.fillMaxSize())
                                        }
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(alb.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(alb.subtext, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MaruTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (alb.playcount > 0) {
                                                Spacer(Modifier.height(2.dp))
                                                Text("%,d plays".format(alb.playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = MaruAccent)
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(albumCols - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
