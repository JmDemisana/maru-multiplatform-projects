package io.maru.lastnotif

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NavigationScreen(
    val title: String,
    val icon: ImageVector
) {
    DISCOVERY("Discovery", Icons.Default.AutoAwesome),
    SEARCH("Search", Icons.Default.Search),
    PROFILE("Profile", Icons.Default.Person),
    NAMIREC("NamiRec", Icons.Default.Stars),
    ARTIST_DETAIL("Artist Feature", Icons.Default.MicExternalOn),
    SCROBBLING("Scrobbler", Icons.Default.CloudUpload),
    MONITOR("Monitor", Icons.Default.GraphicEq),
    SETTINGS("Settings", Icons.Default.Settings)
}

class MaruAudioBackController {
    var onBack: () -> Boolean = { false }
    fun handleBack(): Boolean = onBack()
}

@Composable
fun MaruAudioApp(
    settings: MaruAudioSettingsState,
    store: MaruAudioSettingsStore,
    platform: MaruAudioPlatform,
    liveTrack: ActiveTrackState?,
    allApps: List<SelectableAppItem>,
    backController: MaruAudioBackController,
    onPendingCountChanged: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var selectedScreen by remember { mutableStateOf(NavigationScreen.DISCOVERY) }
    var previousScreen by remember { mutableStateOf(NavigationScreen.DISCOVERY) }
    var selectedArtistDetail by remember { mutableStateOf<String?>(null) }
    var viewedProfileUsername by remember { mutableStateOf<String?>(null) }
    var selectedSongDetail by remember { mutableStateOf<SongDetailState?>(null) }
    var showManualCredsDialog by remember { mutableStateOf(false) }

    var recommendations by remember { mutableStateOf<List<LastFmRecommendationsEngine.RecommendedTrackItem>>(emptyList()) }
    var isRecommendationsLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var recPage by remember { mutableStateOf(1) }
    var selectedCategory by remember { mutableStateOf(LastFmRecommendationsEngine.RecCategory.ALL) }

    val refreshRecommendations: (LastFmRecommendationsEngine.RecCategory, Boolean) -> Unit = { cat, reset ->
        val targetUser = settings.lastfmUsername.ifEmpty { "JmDemisana" }
        scope.launch {
            if (reset) {
                isRecommendationsLoading = true
                recPage = 1
                recommendations = withContext(Dispatchers.IO) {
                    LastFmRecommendationsEngine.getRecommendations(targetUser, cat, page = 1)
                }
                isRecommendationsLoading = false
            } else {
                isLoadingMore = true
                val nextPage = recPage + 1
                val more = withContext(Dispatchers.IO) {
                    LastFmRecommendationsEngine.getRecommendations(targetUser, cat, page = nextPage)
                }
                if (more.isNotEmpty()) {
                    recPage = nextPage
                    recommendations = (recommendations + more).distinctBy { "${it.artist.lowercase()} - ${it.title.lowercase()}" }
                }
                isLoadingMore = false
            }
        }
    }

    LaunchedEffect(settings.lastfmUsername) {
        refreshRecommendations(selectedCategory, true)
    }

    backController.onBack = {
        when {
            selectedSongDetail != null -> {
                selectedSongDetail = null
                true
            }
            showManualCredsDialog -> {
                showManualCredsDialog = false
                true
            }
            selectedScreen == NavigationScreen.ARTIST_DETAIL -> {
                selectedScreen = previousScreen
                true
            }
            selectedScreen != NavigationScreen.DISCOVERY -> {
                selectedScreen = NavigationScreen.DISCOVERY
                true
            }
            else -> false
        }
    }

    val openSong: (SongDetailState) -> Unit = { song ->
        if (settings.directSongLaunch) {
            platform.openInPreferredPlayer(settings.preferredPlatform, song.title, song.artist, song.appleMusicUrl)
        } else {
            selectedSongDetail = song
        }
    }

    val backgroundGradient = Brush.verticalGradient(
        colors = listOf(MaruPageTop, MaruPageMid, MaruPageBottom)
    )

    Scaffold(
        topBar = {
            if (selectedScreen != NavigationScreen.ARTIST_DETAIL) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaruPageTop.copy(alpha = 0.98f))
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MaruBrandMark(size = 26)
                        Text(
                            "MARU AUDIO",
                            color = MaruTextStrong,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.weight(1f)
                        )
                        MaruTagLabel(
                            MaruAudioVersion.displayVersion(platform.appVersionName),
                            color = if (platform.isRotatorChannel) NamiRecYellow else MaruAccent
                        )
                    }

                    MaruRibbonBar {
                        MaruRibbonButton(
                            Icons.Default.AutoAwesome,
                            "Discovery",
                            active = selectedScreen == NavigationScreen.DISCOVERY
                        ) { selectedScreen = NavigationScreen.DISCOVERY }
                        MaruRibbonButton(
                            Icons.Default.Search,
                            "Search",
                            active = selectedScreen == NavigationScreen.SEARCH
                        ) { selectedScreen = NavigationScreen.SEARCH }
                        MaruRibbonButton(
                            Icons.Default.Person,
                            "Profile",
                            active = selectedScreen == NavigationScreen.PROFILE
                        ) {
                            viewedProfileUsername = null
                            selectedScreen = NavigationScreen.PROFILE
                        }
                        MaruRibbonButton(
                            Icons.Default.Stars,
                            "NamiRec",
                            active = selectedScreen == NavigationScreen.NAMIREC
                        ) { selectedScreen = NavigationScreen.NAMIREC }
                        MaruRibbonSeparator()
                        MaruRibbonButton(
                            Icons.Default.CloudUpload,
                            "Scrobbler",
                            active = selectedScreen == NavigationScreen.SCROBBLING
                        ) { selectedScreen = NavigationScreen.SCROBBLING }
                        MaruRibbonButton(
                            Icons.Default.GraphicEq,
                            "Monitor",
                            active = selectedScreen == NavigationScreen.MONITOR
                        ) { selectedScreen = NavigationScreen.MONITOR }
                        MaruRibbonSeparator()
                        MaruRibbonButton(
                            Icons.Default.Settings,
                            "Settings",
                            active = selectedScreen == NavigationScreen.SETTINGS
                        ) { selectedScreen = NavigationScreen.SETTINGS }
                    }
                }
            }
        },
        bottomBar = {
            NotificationMirrorBottomBar(
                liveTrack = liveTrack,
                mainFmt = settings.notifMainFormat,
                subFmt = settings.notifSubFormat,
                showDesktopControls = platform.isDesktop,
                onControlPlayback = platform::controlPlayback,
                onClick = { title, artist, album, art ->
                    openSong(SongDetailState(title = title, artist = artist, album = album, artworkUrl = art))
                }
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundGradient)
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = selectedScreen,
                transitionSpec = {
                    val enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(220, easing = FastOutSlowInEasing))
                    val exit = fadeOut(animationSpec = tween(150, easing = FastOutLinearInEasing)) +
                        scaleOut(targetScale = 1.01f, animationSpec = tween(150, easing = FastOutLinearInEasing))
                    enter togetherWith exit
                },
                label = "MaruAudioScreenTransition"
            ) { targetScreen ->
                when (targetScreen) {
                    NavigationScreen.DISCOVERY -> DiscoveryScreen(
                        recommendations = recommendations,
                        selectedCategory = selectedCategory,
                        isLoading = isRecommendationsLoading,
                        isLoadingMore = isLoadingMore,
                        onSelectCategory = { cat ->
                            selectedCategory = cat
                            refreshRecommendations(cat, true)
                        },
                        onRefresh = { refreshRecommendations(selectedCategory, true) },
                        onLoadMore = { refreshRecommendations(selectedCategory, false) },
                        onSongClick = { item ->
                            openSong(
                                SongDetailState(
                                    title = item.title,
                                    artist = item.artist,
                                    album = item.album,
                                    artworkUrl = item.effectiveArtworkUrl,
                                    appleMusicUrl = item.itunesMatch?.appleMusicUrl
                                )
                            )
                        }
                    )

                    NavigationScreen.SEARCH -> SearchScreen(
                        onSongClick = { match ->
                            openSong(
                                SongDetailState(
                                    title = match.trackName,
                                    artist = match.artistName,
                                    album = match.collectionName,
                                    artworkUrl = match.artworkUrl,
                                    appleMusicUrl = match.appleMusicUrl
                                )
                            )
                        },
                        onOpenProfile = { profileUser ->
                            viewedProfileUsername = profileUser
                            selectedScreen = NavigationScreen.PROFILE
                        },
                        onOpenArtist = { artistName ->
                            previousScreen = selectedScreen
                            selectedArtistDetail = artistName
                            selectedScreen = NavigationScreen.ARTIST_DETAIL
                        }
                    )

                    NavigationScreen.PROFILE -> ProfileScreen(
                        username = viewedProfileUsername ?: settings.lastfmUsername.ifEmpty { "JmDemisana" },
                        preferredPlatform = settings.preferredPlatform,
                        platform = platform,
                        onSongClick = { title, artist, art ->
                            openSong(SongDetailState(title = title, artist = artist, artworkUrl = art))
                        },
                        onOpenArtist = { artist ->
                            previousScreen = selectedScreen
                            selectedArtistDetail = artist
                            selectedScreen = NavigationScreen.ARTIST_DETAIL
                        }
                    )

                    NavigationScreen.NAMIREC -> NamiRecScreen(
                        defaultUsername = settings.lastfmUsername,
                        platform = platform
                    )

                    NavigationScreen.ARTIST_DETAIL -> ArtistFeatureScreen(
                        artistName = selectedArtistDetail ?: "GUMI",
                        preferredPlatform = settings.preferredPlatform,
                        platform = platform,
                        onBack = { selectedScreen = previousScreen },
                        onSelectSong = { title, artist, art ->
                            openSong(SongDetailState(title = title, artist = artist, artworkUrl = art))
                        },
                        onSelectArtist = { newArtist -> selectedArtistDetail = newArtist }
                    )

                    NavigationScreen.SCROBBLING -> ScrobblingScreen(
                        settings = settings,
                        store = store,
                        platform = platform,
                        allApps = allApps,
                        onShowManualDialog = { showManualCredsDialog = true },
                        onPendingCountChanged = onPendingCountChanged
                    )

                    NavigationScreen.MONITOR -> MonitorScreen(
                        settings = settings,
                        store = store,
                        platform = platform,
                        liveTrack = liveTrack,
                        allApps = allApps
                    )

                    NavigationScreen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        store = store,
                        platform = platform
                    )
                }
            }

            selectedSongDetail?.let { detail ->
                SongDetailDialog(
                    song = detail,
                    preferredPlatform = settings.preferredPlatform,
                    platform = platform,
                    onDismiss = { selectedSongDetail = null },
                    onSelectSimilarSong = { newSong -> selectedSongDetail = newSong },
                    onOpenArtist = { artist ->
                        selectedSongDetail = null
                        selectedArtistDetail = artist
                        previousScreen = selectedScreen
                        selectedScreen = NavigationScreen.ARTIST_DETAIL
                    }
                )
            }

            if (showManualCredsDialog) {
                ManualSessionKeyDialog(
                    currentKey = settings.lastfmSessionKey,
                    currentUsername = settings.lastfmUsername,
                    onSave = { key, user ->
                        store.setLastfmSessionKey(key)
                        store.setLastfmUsername(user)
                        showManualCredsDialog = false
                    },
                    onDismiss = { showManualCredsDialog = false }
                )
            }
        }
    }
}
