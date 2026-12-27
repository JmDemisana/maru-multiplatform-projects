package io.maru.lastnotif

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ScrobblingScreen(
    settings: MaruAudioSettingsState,
    store: MaruAudioSettingsStore,
    platform: MaruAudioPlatform,
    allApps: List<SelectableAppItem>,
    onShowManualDialog: () -> Unit,
    onPendingCountChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var flushing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MaruScreenHeader(
            eyebrow = "LAST.FM SCROBBLER",
            title = "Automatic scrobbling",
            subtitle = if (platform.isDesktop) {
                "Scrobbles active Windows SMTC and Cider 4 playback silently, even from the system tray."
            } else {
                "Automatically submit local Android media playback to your Last.fm profile."
            }
        )

        NotificationAccessWarningBanner(platform)

        GlassMasterTile(
            title = "LAST.FM SCROBBLING",
            description = "Send Now Playing updates and scrobble tracks once you hit your threshold.",
            isEnabled = settings.scrobbleEnabled,
            onToggle = store::setScrobbleEnabled
        )

        AnimatedVisibility(
            visible = settings.scrobbleEnabled,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically(spring()) + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                GlassSectionHeader("ACCOUNT", Icons.Default.Person)
                if (settings.lastfmSessionKey.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            onClick = {
                                val url = "https://www.last.fm/api/auth/?api_key=${LastFmScrobbler.API_KEY}&cb=${MaruAudioEndpoints.LASTFM_AUTH_CALLBACK}"
                                platform.openUrl(url)
                            },
                            borderColor = LastFmRed.copy(alpha = 0.75f),
                            background = LastFmRed.copy(alpha = 0.14f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LastFmBadge()
                                Text("CONNECT VIA BROWSER", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaruTextStrong)
                            }
                        }

                        GlassButton(onClick = onShowManualDialog, borderColor = MaruBorderSoft) {
                            Text("ENTER SESSION KEY MANUALLY", fontSize = 11.5.sp, color = MaruTextMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    GlassCard(border = MaruSuccess.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LastFmBadge()
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(settings.lastfmUsername, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaruTextStrong)
                                Text("Connected & Authorized", style = MaterialTheme.typography.labelSmall, color = MaruSuccess)
                            }
                            IconButton(onClick = {
                                store.setLastfmSessionKey("")
                                store.setLastfmUsername("")
                            }) {
                                Icon(Icons.Default.Logout, "Disconnect", tint = MaruDanger)
                            }
                        }
                    }
                }

                if (settings.pendingScrobbleCount > 0) {
                    GlassCard(border = MaruWarning.copy(alpha = 0.65f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("OFFLINE SCROBBLE QUEUE", color = MaruWarning, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                                Text("${settings.pendingScrobbleCount} queued tracks waiting to sync", color = MaruTextStrong, fontSize = 12.5.sp)
                            }
                            Surface(
                                onClick = {
                                    if (!flushing && settings.lastfmSessionKey.isNotBlank()) {
                                        scope.launch {
                                            flushing = true
                                            val count = withContext(Dispatchers.IO) {
                                                LastFmScrobbler.flushPendingScrobbles(settings.lastfmSessionKey)
                                            }
                                            onPendingCountChanged()
                                            platform.showToast(if (count > 0) "Synced $count queued scrobbles!" else "Queue still offline.")
                                            flushing = false
                                        }
                                    }
                                },
                                shape = MaruShape,
                                color = MaruAccent
                            ) {
                                Text(
                                    if (flushing) "SYNCING..." else "FLUSH",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                GlassSectionHeader("SCROBBLE THRESHOLD", Icons.Default.Tune)
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Trigger Percentage", style = MaterialTheme.typography.bodyMedium, color = MaruTextStrong)
                            Text("${settings.scrobblePercentage}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaruAccent)
                        }
                        Slider(
                            value = settings.scrobblePercentage.toFloat(),
                            onValueChange = { store.setScrobblePercentage(it.toInt()) },
                            valueRange = 10f..90f,
                            steps = 7,
                            colors = SliderDefaults.colors(thumbColor = MaruAccent, activeTrackColor = MaruAccent)
                        )
                    }
                }

                GlassSectionHeader("APP FILTER", Icons.Default.Apps)
                GlassAppSelectionTile(
                    allApps = allApps,
                    selectedIds = settings.scrobbleApps,
                    onSelectionChange = store::setScrobbleApps
                )
            }
        }
    }
}

@Composable
fun MonitorScreen(
    settings: MaruAudioSettingsState,
    store: MaruAudioSettingsStore,
    platform: MaruAudioPlatform,
    liveTrack: ActiveTrackState?,
    allApps: List<SelectableAppItem>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MaruScreenHeader(
            eyebrow = "LIVE MONITOR & RECEIVER",
            title = "Active playback sources",
            subtitle = if (platform.isDesktop) {
                "Inspect live Windows SMTC and Cider 4 sessions, plus optional remote Last.fm watching."
            } else {
                "Mirror local Android media notifications and remote Last.fm sessions to your smart band."
            }
        )

        NotificationAccessWarningBanner(platform)

        // Live Session Inspector Card
        GlassCard(border = if (liveTrack?.isPlaying == true) MaruAccent.copy(alpha = 0.7f) else MaruBorderSoft) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaruStatusDot(active = liveTrack?.isPlaying == true)
                        Text(
                            if (liveTrack?.isPlaying == true) "ACTIVE SESSION" else "WAITING FOR PLAYBACK",
                            color = if (liveTrack?.isPlaying == true) MaruSuccess else MaruTextMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    if (!liveTrack?.pollingMethod.isNullOrBlank() && liveTrack?.pollingMethod != "Idle") {
                        MaruTagLabel(liveTrack!!.pollingMethod, color = MaruAccent)
                    }
                }

                if (liveTrack != null && (liveTrack.title.isNotBlank() || liveTrack.artist.isNotBlank())) {
                    Text(liveTrack.title.ifBlank { "Unknown track" }, color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(liveTrack.artist, liveTrack.album).filter { it.isNotBlank() }.joinToString(" • "),
                        color = MaruTextMuted,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (platform.isDesktop) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(onClick = { platform.controlPlayback("previous") }, shape = MaruShape, color = MaruPanelDeep, border = BorderStroke(1.dp, MaruBorderSoft)) {
                                Box(Modifier.padding(10.dp)) { Icon(Icons.Default.SkipPrevious, "Previous", tint = MaruTextStrong, modifier = Modifier.size(18.dp)) }
                            }
                            Surface(onClick = { platform.controlPlayback("toggle") }, shape = MaruShape, color = MaruAccent) {
                                Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Icon(if (liveTrack.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(onClick = { platform.controlPlayback("next") }, shape = MaruShape, color = MaruPanelDeep, border = BorderStroke(1.dp, MaruBorderSoft)) {
                                Box(Modifier.padding(10.dp)) { Icon(Icons.Default.SkipNext, "Next", tint = MaruTextStrong, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                } else {
                    Text(
                        if (platform.isDesktop) "Play music in Apple Music, Cider, Spotify, or a browser to see live metadata here."
                        else "Start a player and enable Local Monitor below to mirror track notifications.",
                        color = MaruTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        GlassMasterTile(
            title = if (platform.isDesktop) "WINDOWS SMTC LISTENER" else "LOCAL MEDIA MONITOR",
            description = if (platform.isDesktop) {
                "Watch Windows Global System Media Transport Controls for active music sessions."
            } else {
                "Intercept active Android media notifications and mirror them into Maru Audio alerts."
            },
            isEnabled = settings.localEnabled,
            onToggle = store::setLocalEnabled
        )

        AnimatedVisibility(
            visible = settings.localEnabled,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically(spring()) + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassSectionHeader("MONITOR APP FILTER", Icons.Default.Apps)
                GlassAppSelectionTile(
                    allApps = allApps,
                    selectedIds = settings.localApps,
                    onSelectionChange = store::setLocalApps
                )
            }
        }

        if (platform.isDesktop) {
            GlassSectionHeader("CIDER 4 LOCAL RPC (PORT 10767)", Icons.Default.Album)
            GlassCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassFeatureRow(
                        label = "Prefer Cider 4 Local API",
                        subtitle = "Polls http://127.0.0.1:10767/api/v1/playback/now-playing for exact Apple Music artwork and timeline.",
                        checked = settings.ciderEnabled,
                        onCheckedChange = store::setCiderEnabled
                    )
                    if (settings.ciderEnabled) {
                        HorizontalDivider(color = MaruBorderSoft)
                        GlassTextField(
                            value = settings.ciderAppToken,
                            onValueChange = store::setCiderAppToken,
                            placeholder = "Optional Cider apptoken header",
                            label = "CIDER APP TOKEN (OPTIONAL)"
                        )
                    }
                }
            }
        }

        GlassSectionHeader("REMOTE LAST.FM RECEIVER", Icons.Default.Sensors)
        GlassMasterTile(
            title = "REMOTE RECEIVER",
            description = "Watch another device's Last.fm Now Playing status directly via Last.fm when nothing plays locally.",
            isEnabled = settings.receiverEnabled,
            onToggle = store::setReceiverEnabled
        )

        AnimatedVisibility(
            visible = settings.receiverEnabled,
            enter = expandVertically(spring()) + fadeIn(),
            exit = shrinkVertically(spring()) + fadeOut()
        ) {
            GlassCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    GlassTextField(
                        value = settings.receiverUsername.ifEmpty { settings.lastfmUsername },
                        onValueChange = store::setReceiverUsername,
                        placeholder = "Last.fm username",
                        label = "TARGET LAST.FM USERNAME"
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: MaruAudioSettingsState,
    store: MaruAudioSettingsStore,
    platform: MaruAudioPlatform
) {
    val scope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var installingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var foundStable by remember { mutableStateOf<MaruAudioUpdate?>(null) }
    var foundRotator by remember { mutableStateOf<MaruAudioUpdate?>(null) }

    fun checkAllChannels() {
        scope.launch {
            checkingUpdate = true
            updateStatus = "Checking GitHub Releases..."
            val stable = runCatching { platform.checkStableUpdate() }.getOrNull()
            val rotator = runCatching { platform.checkRotatorUpdate() }.getOrNull()
            foundStable = stable
            foundRotator = rotator
            updateStatus = when {
                stable != null && rotator != null -> "Updates available on both Stable and Rotator channels."
                stable != null -> "Stable ${stable.displayLabel} is ready."
                rotator != null -> "Rotator ${rotator.displayLabel} is ready."
                else -> "You are up to date on ${MaruAudioVersion.displayVersion(platform.appVersionName)}."
            }
            checkingUpdate = false
        }
    }

    fun installUpdate(update: MaruAudioUpdate) {
        scope.launch {
            installingUpdate = true
            downloadProgress = 0f
            updateStatus = "Downloading & verifying SHA-256 for ${update.displayLabel}..."
            val res = platform.downloadAndInstallUpdate(
                update = update,
                allowSameCode = true,
                onProgress = { downloadProgress = it }
            )
            res.onSuccess { msg ->
                updateStatus = msg
            }.onFailure { err ->
                updateStatus = "Update failed: ${err.message}"
            }
            installingUpdate = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MaruScreenHeader(
            eyebrow = "SETTINGS",
            title = "Preferences & updates",
            subtitle = "Configure players, bar formatting, background behavior, and Option 1 dual-channel updates."
        )

        GlassSectionHeader("PLAYER & LAUNCH BEHAVIOR", Icons.Default.PlayCircle)
        GlassCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Preferred streaming service:", style = MaterialTheme.typography.bodySmall, color = MaruTextMuted)
                val platforms = listOf("Apple Music", "Cider", "Spotify", "YouTube Music", "Tidal")
                platforms.chunked(3).forEach { rowPlatforms ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowPlatforms.forEach { plat ->
                            StreamingPlatformButton(
                                platform = plat,
                                isSelected = settings.preferredPlatform == plat,
                                modifier = Modifier.weight(1f),
                                onClick = { store.setPreferredPlatform(plat) }
                            )
                        }
                        repeat(3 - rowPlatforms.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                HorizontalDivider(color = MaruBorderSoft, modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { store.setDirectSongLaunch(!settings.directSongLaunch) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Direct Player Launch", color = MaruTextStrong, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("Clicking a song opens your preferred player immediately instead of track details.", color = MaruTextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = settings.directSongLaunch,
                        onCheckedChange = store::setDirectSongLaunch,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MaruAccent, uncheckedThumbColor = MaruTextMuted, uncheckedTrackColor = MaruPanelAlt)
                    )
                }
            }
        }

        GlassSectionHeader("NOW PLAYING & ALERT FORMAT", Icons.Default.TextFields)
        GlassCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassTextField(value = settings.notifMainFormat, onValueChange = store::setNotifMainFormat, placeholder = "{song_name}", label = "MAIN LINE (TITLE)")
                GlassTextField(value = settings.notifSubFormat, onValueChange = store::setNotifSubFormat, placeholder = "{artist}", label = "SUB LINE (BODY)")
                Text(
                    "Placeholders: {title}, {song_name}, {artist}, {album}, {source}, {media_player}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaruTextMuted
                )
                val previewMain = LastNotifFormat.applyFormat(settings.notifMainFormat, "Tell Your World", "kz (livetune)", "Tell Your World EP", "Apple Music")
                val previewSub = LastNotifFormat.applyFormat(settings.notifSubFormat, "Tell Your World", "kz (livetune)", "Tell Your World EP", "Apple Music")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaruPanelDeep)
                        .border(1.dp, MaruBorderSoft)
                        .padding(10.dp)
                ) {
                    Text("LIVE PREVIEW", color = MaruAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(previewMain, color = MaruTextStrong, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text(previewSub, color = MaruTextMuted, fontSize = 11.sp)
                }
            }
        }

        if (platform.isDesktop) {
            GlassSectionHeader("WINDOWS DESKTOP & SYSTEM TRAY", Icons.Default.DesktopWindows)
            GlassCard {
                Column {
                    GlassFeatureRow(
                        label = "Minimize to System Tray on Close",
                        subtitle = "Keep background Last.fm scrobbling running when closing the window.",
                        checked = settings.minimizeToTray,
                        onCheckedChange = store::setMinimizeToTray
                    )
                    HorizontalDivider(color = MaruBorderSoft)
                    GlassFeatureRow(
                        label = "Launch Minimized on Windows Startup",
                        subtitle = "Registers Maru Audio in HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run.",
                        checked = settings.launchAtStartup,
                        onCheckedChange = store::setLaunchAtStartup
                    )
                }
            }
        } else {
            GlassSectionHeader("SYNC ALERTS & TRIGGERS", Icons.Default.NotificationsActive)
            GlassCard {
                Column {
                    GlassFeatureRow(label = "Song Change Alerts", checked = settings.notifySongUpdate, onCheckedChange = store::setNotifySongUpdate)
                    HorizontalDivider(color = MaruBorderSoft)
                    GlassFeatureRow(label = "Interval Sync Reminders", checked = settings.intervalEnabled, onCheckedChange = store::setIntervalEnabled)
                    AnimatedVisibility(visible = settings.intervalEnabled) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text("Alert every ${settings.intervalMinutes} minutes while playing", style = MaterialTheme.typography.bodySmall, color = MaruTextStrong)
                            Slider(
                                value = settings.intervalMinutes.toFloat(),
                                onValueChange = { store.setIntervalMinutes(it.toInt()) },
                                valueRange = 1f..30f,
                                colors = SliderDefaults.colors(thumbColor = MaruAccent, activeTrackColor = MaruAccent)
                            )
                        }
                    }
                }
            }
        }

        // Option 1 Dual-Channel Updater
        GlassSectionHeader("APP UPDATES (OPTION 1 DUAL-CHANNEL)", Icons.Default.SystemUpdate)
        GlassCard(border = MaruAccent.copy(alpha = 0.5f)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            MaruAudioVersion.displayVersion(platform.appVersionName),
                            color = MaruTextStrong,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Version ${platform.appVersionName} • Code ${platform.appVersionCode}",
                            color = MaruTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    MaruTagLabel(
                        if (platform.isRotatorChannel) "ROTATOR CHANNEL" else "STABLE CHANNEL",
                        color = if (platform.isRotatorChannel) NamiRecYellow else MaruSuccess
                    )
                }

                if (!updateStatus.isNullOrBlank()) {
                    Text(updateStatus!!, color = MaruTextMuted, fontSize = 12.sp)
                }

                if (installingUpdate) {
                    LinearProgressIndicator(
                        progress = { downloadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = MaruAccent,
                        trackColor = MaruPanelDeep
                    )
                }

                GlassButton(
                    onClick = ::checkAllChannels,
                    enabled = !checkingUpdate && !installingUpdate,
                    borderColor = MaruAccent,
                    background = MaruAccent.copy(alpha = 0.2f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (checkingUpdate) {
                            CircularProgressIndicator(color = MaruAccent, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, null, tint = MaruAccent, modifier = Modifier.size(16.dp))
                        }
                        Text(if (checkingUpdate) "CHECKING..." else "CHECK FOR UPDATES", color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                foundStable?.let { stable ->
                    GlassButton(
                        onClick = { installUpdate(stable) },
                        enabled = !installingUpdate,
                        borderColor = MaruSuccess,
                        background = MaruSuccess.copy(alpha = 0.16f)
                    ) {
                        Text(
                            "INSTALL STABLE (${stable.displayLabel})",
                            color = MaruTextStrong,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                foundRotator?.let { rot ->
                    GlassButton(
                        onClick = { installUpdate(rot) },
                        enabled = !installingUpdate,
                        borderColor = NamiRecYellow,
                        background = NamiRecYellow.copy(alpha = 0.16f)
                    ) {
                        Text(
                            "INSTALL ROTATOR (${rot.displayLabel})",
                            color = MaruTextStrong,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        GlassSectionHeader("ACTIONS & DIAGNOSTICS", Icons.Default.Build)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (!platform.isDesktop) {
                GlassButton(
                    onClick = {
                        val title = LastNotifFormat.applyFormat(settings.notifMainFormat, "Tell Your World", "kz (livetune)", "Tell Your World EP", "Test")
                        val body = LastNotifFormat.applyFormat(settings.notifSubFormat, "Tell Your World", "kz (livetune)", "Tell Your World EP", "Test")
                        platform.sendTestNotification(title, body)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Send, null, modifier = Modifier.size(15.dp), tint = MaruAccent)
                        Spacer(Modifier.width(6.dp))
                        Text("TEST ALERT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaruAccent)
                    }
                }
                GlassButton(onClick = { platform.restartBackgroundService() }, modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp), tint = MaruAccent)
                        Spacer(Modifier.width(6.dp))
                        Text("RESTART", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaruAccent)
                    }
                }
            }
            GlassButton(
                onClick = {
                    MaruAudioDiskCache.clear()
                    ItunesClient.clearMemoryCache()
                    platform.showToast("Cleared cached metadata and artwork lookups.")
                },
                borderColor = MaruBorderSoft,
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Delete, null, modifier = Modifier.size(15.dp), tint = MaruTextMuted)
                    Spacer(Modifier.width(6.dp))
                    Text("CLEAR CACHE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaruTextMuted)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
