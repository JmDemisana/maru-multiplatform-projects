package io.maru.lastnotif

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MicExternalOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DiscoveryScreen(
    recommendations: List<LastFmRecommendationsEngine.RecommendedTrackItem>,
    selectedCategory: LastFmRecommendationsEngine.RecCategory,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    onSelectCategory: (LastFmRecommendationsEngine.RecCategory) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSongClick: (LastFmRecommendationsEngine.RecommendedTrackItem) -> Unit
) {
    val listState = rememberLazyListState()
    var isGridView by remember { mutableStateOf(false) }

    val shouldLoadMore by remember(recommendations.size, isLoading, isLoadingMore) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && lastVisible >= total - 3 && !isLoading && !isLoadingMore
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gridColumns = when {
            maxWidth >= 960.dp -> 4
            maxWidth >= 680.dp -> 3
            else -> 2
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header") {
                MaruScreenHeader(
                    eyebrow = "DISCOVERY",
                    title = "Nami's picks",
                    subtitle = "Pulled from your Last.fm scrobbles and refreshed on demand.",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = onRefresh,
                                shape = MaruShape,
                                color = MaruPanelDeep,
                                border = BorderStroke(1.dp, MaruBorderSoft)
                            ) {
                                Box(
                                    modifier = Modifier.padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Refresh, "Refresh picks", tint = MaruAccent, modifier = Modifier.size(16.dp))
                                }
                            }
                            Surface(
                                onClick = { isGridView = !isGridView },
                                shape = MaruShape,
                                color = MaruPanelDeep,
                                border = BorderStroke(1.dp, MaruBorderSoft)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                                        contentDescription = if (isGridView) "List view" else "Grid view",
                                        tint = MaruAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        if (isGridView) "LIST" else "GRID",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                                        color = MaruTextStrong
                                    )
                                }
                            }
                        }
                    }
                )
            }

            item(key = "category_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaruPanel, MaruPillShape)
                        .border(BorderStroke(1.dp, MaruBorderSoft), MaruPillShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LastFmRecommendationsEngine.RecCategory.entries.forEach { cat ->
                        val active = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (active) MaruAccent.copy(alpha = 0.22f) else Color.Transparent, MaruPillShape)
                                .border(1.dp, if (active) MaruAccent.copy(alpha = 0.65f) else Color.Transparent, MaruPillShape)
                                .clickable { onSelectCategory(cat) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                cat.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (active) MaruAccent else MaruTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (isLoading && recommendations.isEmpty()) {
                item(key = "loading_full") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("DISCOVERY ENGINE", color = MaruAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text("Nami is digging through your scrobbles...", color = MaruTextMuted, fontSize = 12.sp)
                        MaruSkeletonList(count = 5)
                    }
                }
            } else if (recommendations.isEmpty()) {
                item(key = "empty_state") {
                    MaruEmptyState(
                        title = "Nothing on the turntable yet",
                        subtitle = "Nami has no recommendations to hand you yet, Senpai. Tap refresh or connect your Last.fm account in Scrobbler.",
                        icon = Icons.Default.MusicOff
                    )
                }
            } else if (isGridView) {
                val chunked = recommendations.chunked(gridColumns)
                itemsIndexed(chunked, key = { index, _ -> "grid_${gridColumns}_$index" }) { _, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            GlassRecommendationGridCard(
                                item = item,
                                onClick = { onSongClick(item) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                itemsIndexed(recommendations, key = { index, item -> "rec_${index}_${item.artist}_${item.title}" }) { _, item ->
                    GlassRecommendationCard(item = item, onClick = { onSongClick(item) })
                }
            }

            if (isLoadingMore) {
                item(key = "loading_more_indicator") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = MaruAccent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                "DISCOVERING MORE MUSIC...",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                                color = MaruTextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

object ArtistCanonicalResolver {
    private val KNOWN_ALIASES = mapOf(
        "miku" to "Hatsune Miku",
        "hatsune" to "Hatsune Miku",
        "hatsunemiku" to "Hatsune Miku",
        "初音ミク" to "Hatsune Miku",
        "gumi" to "GUMI",
        "megpoid" to "GUMI",
        "rin" to "Kagamine Rin",
        "kagamine rin" to "Kagamine Rin",
        "len" to "Kagamine Len",
        "kagamine len" to "Kagamine Len",
        "luka" to "Megurine Luka",
        "megurine luka" to "Megurine Luka",
        "kaito" to "KAITO",
        "meiko" to "MEIKO",
        "teto" to "Kasane Teto",
        "kasane teto" to "Kasane Teto",
        "ia" to "IA",
        "deco 27" to "DECO*27",
        "deco27" to "DECO*27",
        "deco*27" to "DECO*27",
        "pinocchio-p" to "PinocchioP",
        "pinocchiop" to "PinocchioP",
        "pasupare" to "Pastel*Palettes",
        "pastel palettes" to "Pastel*Palettes",
        "popipa" to "Poppin'Party",
        "poppin party" to "Poppin'Party",
        "roselia" to "Roselia"
    )

    fun resolveCanonicalName(input: String, bioSummary: String? = null): String {
        val clean = input.trim()
        val lower = clean.lowercase()
        KNOWN_ALIASES[lower]?.let { return it }

        if (bioSummary != null && (bioSummary.contains("Incorrect tag for", ignoreCase = true) || bioSummary.contains("There is more than one artist named", ignoreCase = true))) {
            if (bioSummary.contains("初音ミク") || lower == "miku") return "Hatsune Miku"
            if (bioSummary.contains("Incorrect tag for", ignoreCase = true)) {
                val after = bioSummary.substringAfter("Incorrect tag for", "").trim()
                val candidate = after.substringBefore(".").substringBefore(",").substringBefore("\n").trim()
                if (candidate.isNotBlank() && candidate.length < 50) {
                    return candidate
                }
            }
        }
        return clean
    }
}

enum class SearchScope(val label: String) {
    ARTISTS("Artists & Albums"),
    SONGS("Songs"),
    PROFILES("Profiles")
}

data class ArtistOverviewResult(
    val artistName: String,
    val artistInfo: LastNotifApiClient.ArtistDetailInfo?,
    val highResArtwork: String?,
    val topTracks: List<LastNotifApiClient.TopItem>,
    val topAlbums: List<LastNotifApiClient.TopItem>,
    val albumMatch: ItunesClient.ItunesSongMatch? = null
)

@Composable
fun SearchScreen(
    onSongClick: (ItunesClient.ItunesSongMatch) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    var selectedScope by remember { mutableStateOf(SearchScope.ARTISTS) }
    var searchQuery by remember { mutableStateOf("") }

    var artistOverview by remember { mutableStateOf<ArtistOverviewResult?>(null) }
    var isArtistSearching by remember { mutableStateOf(false) }

    var musicResults by remember { mutableStateOf<List<ItunesClient.ItunesSongMatch>>(emptyList()) }
    var isMusicSearching by remember { mutableStateOf(false) }

    var profileResult by remember { mutableStateOf<LastNotifApiClient.UserProfile?>(null) }
    var profileRecentTracks by remember { mutableStateOf<List<LastNotifApiClient.ScrobbleItem>>(emptyList()) }
    var isProfileSearching by remember { mutableStateOf(false) }
    var profileNotFound by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery, selectedScope) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            artistOverview = null
            musicResults = emptyList()
            profileResult = null
            profileRecentTracks = emptyList()
            profileNotFound = false
            return@LaunchedEffect
        }

        when (selectedScope) {
            SearchScope.ARTISTS -> {
                delay(350)
                isArtistSearching = true
                val result = withContext(Dispatchers.IO) {
                    val canonicalInput = ArtistCanonicalResolver.resolveCanonicalName(q)
                    var info = LastNotifApiClient.getArtistInfo(canonicalInput)
                    val resolvedName = ArtistCanonicalResolver.resolveCanonicalName(
                        info?.name?.ifEmpty { canonicalInput } ?: canonicalInput,
                        info?.bioSummary
                    )
                    if (resolvedName != canonicalInput) {
                        info = LastNotifApiClient.getArtistInfo(resolvedName) ?: info
                    }
                    val itunesArtist = ItunesClient.searchArtist(resolvedName)
                    val tracks = LastNotifApiClient.getArtistTopTracks(resolvedName, limit = 5)
                    val albums = LastNotifApiClient.getArtistTopAlbums(resolvedName, limit = 4)
                    val albumMatch = ItunesClient.searchAlbum(q)
                    val art = itunesArtist?.artworkUrl ?: info?.artworkUrl ?: albumMatch?.artworkUrl

                    if (info != null || itunesArtist != null || albumMatch != null || tracks.isNotEmpty()) {
                        ArtistOverviewResult(
                            artistName = resolvedName,
                            artistInfo = info,
                            highResArtwork = art,
                            topTracks = tracks,
                            topAlbums = albums,
                            albumMatch = albumMatch
                        )
                    } else null
                }
                artistOverview = result
                isArtistSearching = false
            }

            SearchScope.SONGS -> {
                delay(350)
                isMusicSearching = true
                musicResults = withContext(Dispatchers.IO) { ItunesClient.searchInstant(q) }
                isMusicSearching = false
            }

            SearchScope.PROFILES -> {
                delay(400)
                isProfileSearching = true
                profileNotFound = false
                val (user, recents) = withContext(Dispatchers.IO) {
                    val u = LastNotifApiClient.getUserInfo(q)
                    val r = if (u != null) LastNotifApiClient.getRecentTracks(q, limit = 4) else emptyList()
                    u to r
                }
                profileResult = user
                profileRecentTracks = recents
                profileNotFound = (user == null)
                isProfileSearching = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MaruScreenHeader(
            eyebrow = "SEARCH",
            title = "Find artists, songs & listeners",
            subtitle = "Matches iTunes artwork with Last.fm catalog data."
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaruPanel, MaruPillShape)
                .border(BorderStroke(1.dp, MaruBorderSoft), MaruPillShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SearchScope.entries.forEach { scopeItem ->
                val isSelected = selectedScope == scopeItem
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (isSelected) MaruAccent.copy(alpha = 0.22f) else Color.Transparent, MaruPillShape)
                        .border(1.dp, if (isSelected) MaruAccent.copy(alpha = 0.6f) else Color.Transparent, MaruPillShape)
                        .clickable { selectedScope = scopeItem }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        scopeItem.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = if (isSelected) MaruAccent else MaruTextMuted,
                        maxLines = 1
                    )
                }
            }
        }

        GlassCard(border = MaruAccent.copy(alpha = 0.5f), background = MaruPanel) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    when (selectedScope) {
                        SearchScope.ARTISTS -> Icons.Default.MicExternalOn
                        SearchScope.SONGS -> Icons.Default.MusicNote
                        SearchScope.PROFILES -> Icons.Default.PersonSearch
                    },
                    null,
                    tint = MaruAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            when (selectedScope) {
                                SearchScope.ARTISTS -> "Search artist or album (e.g. GUMI, Pastel*Palettes)..."
                                SearchScope.SONGS -> "Search songs & tracks..."
                                SearchScope.PROFILES -> "Enter Last.fm username..."
                            },
                            color = MaruTextMuted.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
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
                    modifier = Modifier.weight(1f)
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Clear, "Clear", tint = MaruTextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        when (selectedScope) {
            SearchScope.ARTISTS -> {
                if (isArtistSearching) {
                    MaruSkeletonList(count = 2)
                } else if (artistOverview != null) {
                    val item = artistOverview!!
                    GlassCard(border = MaruAccent.copy(alpha = 0.5f)) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(MaruShape)
                                        .background(MaruPanelAlt)
                                        .border(1.5.dp, MaruAccent, MaruShape)
                                ) {
                                    MaruNetworkImage(url = item.highResArtwork, contentDescription = item.artistName, modifier = Modifier.fillMaxSize(), fallbackIconSize = 32)
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.artistName,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                                        color = MaruTextStrong,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val listeners = item.artistInfo?.listeners ?: 0L
                                    val playcount = item.artistInfo?.playcount ?: 0L
                                    if (listeners > 0 || playcount > 0) {
                                        Spacer(Modifier.height(2.dp))
                                        Text("%,d listeners • %,d plays".format(listeners, playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaruAccent)
                                    }
                                    if (!item.artistInfo?.tags.isNullOrEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            item.artistInfo!!.tags.take(3).forEach { tag ->
                                                MaruTagLabel(tag, color = MaruTextMuted)
                                            }
                                        }
                                    }
                                }
                            }

                            if (!item.artistInfo?.bioSummary.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    item.artistInfo!!.bioSummary,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = MaruTextMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = { onOpenArtist(item.artistName) },
                                shape = MaruPillShape,
                                color = MaruAccent,
                                modifier = Modifier.fillMaxWidth().height(40.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("EXPLORE ARTIST FEATURE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.6.sp)
                                }
                            }
                        }
                    }

                    if (item.topTracks.isNotEmpty()) {
                        GlassSectionHeader("POPULAR TRACKS", Icons.Default.MusicNote)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            item.topTracks.take(4).forEachIndexed { index, track ->
                                GlassCard(
                                    border = MaruBorderSoft,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSongClick(
                                                ItunesClient.ItunesSongMatch(
                                                    trackId = 0L,
                                                    trackName = track.name,
                                                    artistName = item.artistName,
                                                    collectionName = "",
                                                    artworkUrl = track.artworkUrl ?: item.highResArtwork,
                                                    appleMusicUrl = null,
                                                    previewUrl = null
                                                )
                                            )
                                        }
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("#${index + 1}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaruAccent, modifier = Modifier.width(28.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(item.artistName, style = MaterialTheme.typography.bodySmall, color = MaruTextMuted, maxLines = 1)
                                        }
                                        Icon(Icons.Default.PlayArrow, "Play", tint = MaruAccent, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (item.albumMatch != null && !item.albumMatch.collectionName.equals(item.artistName, ignoreCase = true)) {
                        GlassSectionHeader("MATCHED ALBUM", Icons.Default.Album)
                        GlassCard(
                            border = MaruAccent.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenArtist(item.albumMatch.artistName) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(modifier = Modifier.size(54.dp).clip(MaruCardShape).background(MaruPanelAlt)) {
                                    MaruNetworkImage(url = item.albumMatch.artworkUrl, contentDescription = item.albumMatch.collectionName, modifier = Modifier.fillMaxSize(), fallbackIconSize = 24)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.albumMatch.collectionName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Album by ${item.albumMatch.artistName}", style = MaterialTheme.typography.bodySmall, color = MaruAccent, maxLines = 1)
                                }
                                Icon(Icons.Default.ChevronRight, "View Artist", tint = MaruAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                } else if (searchQuery.length >= 2) {
                    MaruEmptyState(
                        title = "No artist or album found",
                        subtitle = "Try searching by artist name (e.g. GUMI, DECO*27, Yoasobi).",
                        icon = Icons.Default.SearchOff
                    )
                }
            }

            SearchScope.SONGS -> {
                if (isMusicSearching) {
                    MaruSkeletonList(count = 3)
                } else if (musicResults.isNotEmpty()) {
                    GlassSectionHeader("SEARCH RESULTS (${musicResults.size})", Icons.Default.MusicNote)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        musicResults.forEach { match ->
                            GlassMusicSearchItem(match = match, onClick = { onSongClick(match) })
                        }
                    }
                } else if (searchQuery.length >= 2) {
                    MaruEmptyState(
                        title = "No songs found",
                        subtitle = "Try adding the artist name alongside the song title.",
                        icon = Icons.Default.SearchOff
                    )
                }
            }

            SearchScope.PROFILES -> {
                if (isProfileSearching) {
                    MaruSkeletonList(count = 2)
                } else if (profileResult != null) {
                    GlassProfileResultCard(
                        profile = profileResult!!,
                        recentTracks = profileRecentTracks,
                        onOpen = { onOpenProfile(profileResult!!.username) }
                    )
                } else if (profileNotFound && searchQuery.length >= 2) {
                    MaruEmptyState(
                        title = "Profile not found",
                        subtitle = "Check the Last.fm username spelling and try again.",
                        icon = Icons.Default.SearchOff
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistFeatureScreen(
    artistName: String,
    preferredPlatform: String,
    platform: MaruAudioPlatform,
    onBack: () -> Unit,
    onSelectSong: (title: String, artist: String, artworkUrl: String?) -> Unit,
    onSelectArtist: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var artistInfo by remember(artistName) { mutableStateOf<LastNotifApiClient.ArtistDetailInfo?>(null) }
    var topTracks by remember(artistName) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var topAlbums by remember(artistName) { mutableStateOf<List<LastNotifApiClient.TopItem>>(emptyList()) }
    var similarArtists by remember(artistName) { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember(artistName) { mutableStateOf(true) }
    var highResArtwork by remember(artistName) { mutableStateOf<String?>(null) }

    LaunchedEffect(artistName) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val canonical = ArtistCanonicalResolver.resolveCanonicalName(artistName)
            var info = LastNotifApiClient.getArtistInfo(canonical)
            val resolved = ArtistCanonicalResolver.resolveCanonicalName(
                info?.name?.ifEmpty { canonical } ?: canonical,
                info?.bioSummary
            )
            if (resolved != canonical) {
                info = LastNotifApiClient.getArtistInfo(resolved) ?: info
            }
            val tracks = LastNotifApiClient.getArtistTopTracks(resolved, limit = 10)
            val albums = LastNotifApiClient.getArtistTopAlbums(resolved, limit = 8)
            val similar = LastNotifApiClient.getSimilarArtists(resolved, limit = 8)
            val itunes = ItunesClient.searchArtist(resolved)

            artistInfo = info
            topTracks = tracks
            topAlbums = albums
            similarArtists = similar
            highResArtwork = itunes?.artworkUrl ?: info?.artworkUrl
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().background(MaruPanelDeepSolid)) {
                TopAppBar(
                    title = {
                        Text(
                            artistName.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, letterSpacing = 1.sp),
                            color = MaruTextStrong
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaruAccent)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
                MaruDivider()
            }
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        if (isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("LOADING ARTIST", color = MaruAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                MaruSkeletonCard(rows = 3)
                MaruSkeletonList(count = 3)
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val albumCols = if (maxWidth >= 760.dp) 4 else 2
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GlassCard(border = MaruAccent.copy(alpha = 0.5f)) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(130.dp)
                                    .clip(MaruShape)
                                    .background(MaruPanelAlt)
                                    .border(2.dp, MaruAccent, MaruShape)
                            ) {
                                MaruNetworkImage(url = highResArtwork, contentDescription = artistName, modifier = Modifier.fillMaxSize(), fallbackIconSize = 48)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                artistName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                                color = MaruTextStrong,
                                textAlign = TextAlign.Center
                            )
                            val listeners = artistInfo?.listeners ?: 0L
                            val playcount = artistInfo?.playcount ?: 0L
                            if (listeners > 0 || playcount > 0) {
                                Spacer(Modifier.height(4.dp))
                                Text("%,d listeners • %,d scrobbles".format(listeners, playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaruAccent)
                            }
                            if (!artistInfo?.tags.isNullOrEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    artistInfo!!.tags.take(4).forEach { tag ->
                                        MaruTagLabel("#$tag", color = MaruTextMuted)
                                    }
                                }
                            }
                            if (!artistInfo?.bioSummary.isNullOrBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    artistInfo!!.bioSummary,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                    color = MaruTextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = { platform.openInPreferredPlayer(preferredPlatform, "", artistName, null) },
                                shape = MaruShape,
                                color = MaruAccent,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("OPEN ON ${preferredPlatform.uppercase()}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                                }
                            }
                        }
                    }

                    if (topTracks.isNotEmpty()) {
                        GlassSectionHeader("POPULAR TRACKS", Icons.Default.MusicNote)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            topTracks.forEach { track ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSong(track.name, artistName, track.artworkUrl) }
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.size(24.dp).background(MaruAccent.copy(alpha = 0.15f), MaruShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(track.rank.toString(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaruAccent)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(track.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (track.playcount > 0) {
                                                Text("%,d scrobbles".format(track.playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaruTextMuted)
                                            }
                                        }
                                        Icon(Icons.Default.PlayArrow, null, tint = MaruAccent, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (topAlbums.isNotEmpty()) {
                        GlassSectionHeader("ALBUMS & DISCOGRAPHY", Icons.Default.Album)
                        topAlbums.chunked(albumCols).forEach { rowAlbums ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowAlbums.forEach { alb ->
                                    GlassCard(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                scope.launch {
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
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(MaruShape)
                                                    .background(MaruPanelAlt)
                                            ) {
                                                AutoArtworkImage(title = alb.name, artist = artistName, initialUrl = alb.artworkUrl, modifier = Modifier.fillMaxSize())
                                            }
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text(alb.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp), color = MaruTextStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                if (alb.playcount > 0) {
                                                    Text("%,d plays".format(alb.playcount), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaruTextMuted)
                                                }
                                            }
                                        }
                                    }
                                }
                                repeat(albumCols - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }

                    if (similarArtists.isNotEmpty()) {
                        GlassSectionHeader("SIMILAR ARTISTS", Icons.Default.AutoAwesome)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            similarArtists.forEach { simArtist ->
                                Box(
                                    modifier = Modifier
                                        .background(MaruPanel, MaruPillShape)
                                        .border(BorderStroke(1.dp, MaruBorderSoft), MaruPillShape)
                                        .clickable { onSelectArtist(simArtist) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Person, null, tint = MaruAccent, modifier = Modifier.size(14.dp))
                                        Text(simArtist, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp), color = MaruTextStrong)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
