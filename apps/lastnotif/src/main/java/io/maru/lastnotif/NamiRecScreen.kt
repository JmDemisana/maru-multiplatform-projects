package io.maru.lastnotif

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

private enum class NamiRecTab(val label: String) {
    BUILD("Build Tape"),
    RECAP("Nami Recap")
}

private enum class RecapCardKind(val label: String, val accent: Color) {
    OVERALL("Overall Recap", NamiRecPink),
    SIMILAR("Similar 5", NamiRecCyan),
    OUTLIERS("Outlier 5", NamiRecYellow)
}

private fun defaultMonthLabel(language: String): String {
    val locale = if (language == "ja") Locale.JAPANESE else Locale.ENGLISH
    val pattern = if (language == "ja") "yyyy年M月" else "MMMM yyyy"
    return SimpleDateFormat(pattern, locale).format(Date())
}

@Composable
fun NamiRecScreen(
    defaultUsername: String,
    platform: MaruAudioPlatform
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(NamiRecTab.BUILD) }
    var language by remember { mutableStateOf("en") }
    var listenerName by remember(defaultUsername) { mutableStateOf(defaultUsername.ifBlank { "Senpai" }) }
    var lastfmSourceUser by remember(defaultUsername) { mutableStateOf(defaultUsername.ifBlank { "JmDemisana" }) }
    var importPeriod by remember { mutableStateOf("1month") }
    var monthLabel by remember { mutableStateOf(defaultMonthLabel("en")) }

    var entries by remember { mutableStateOf<List<NamiRecEntry>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var searchCandidate by remember { mutableStateOf<ItunesClient.ItunesSongMatch?>(null) }
    var searchExecuted by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var review by remember { mutableStateOf<LastNotifApiClient.NamiMonthlyReview?>(null) }
    var previewCard by remember { mutableStateOf(RecapCardKind.OVERALL) }
    var exportedPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var nextId by remember { mutableIntStateOf(1) }

    fun rerank(list: List<NamiRecEntry>): List<NamiRecEntry> =
        list.mapIndexed { idx, item -> item.copy(rank = idx + 1) }

    fun importFromLastFm() {
        val targetUser = lastfmSourceUser.trim()
        if (targetUser.isEmpty()) {
            errorText = "Type a Last.fm username first, Senpai."
            return
        }
        scope.launch {
            isImporting = true
            errorText = null
            review = null
            exportedPaths = emptyList()
            statusText = "Fetching top 10 tracks for @$targetUser..."
            try {
                val top = withContext(Dispatchers.IO) {
                    LastNotifApiClient.getTopTracks(targetUser, period = importPeriod, limit = 10, forceRefresh = true)
                }
                if (top.isEmpty()) {
                    errorText = "No top tracks found for @$targetUser in this period."
                    statusText = null
                    isImporting = false
                    return@launch
                }
                val matched = mutableListOf<NamiRecEntry>()
                top.take(10).forEachIndexed { idx, item ->
                    statusText = "Matching artwork (${idx + 1}/${minOf(10, top.size)}): ${item.subtext} - ${item.name}"
                    val itunes = ItunesClient.searchSong(item.name, item.subtext)
                    matched.add(
                        NamiRecEntry(
                            id = "lfm_${nextId++}",
                            rank = idx + 1,
                            rawTitle = "${item.subtext} - ${item.name}",
                            trackName = itunes?.trackName ?: item.name,
                            artistName = itunes?.artistName ?: item.subtext,
                            albumName = itunes?.collectionName ?: "",
                            artworkUrl = itunes?.artworkUrl ?: item.artworkUrl,
                            primaryGenreName = itunes?.primaryGenreName,
                            releaseDate = itunes?.releaseDate,
                            matched = itunes != null
                        )
                    )
                }
                entries = rerank(matched)
                statusText = "Loaded ${entries.size} tracks from @$targetUser."
            } catch (e: Exception) {
                errorText = e.message ?: "Failed to import Last.fm tracks."
                statusText = null
            } finally {
                isImporting = false
            }
        }
    }

    fun runManualSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        scope.launch {
            isSearching = true
            searchExecuted = false
            errorText = null
            searchCandidate = ItunesClient.searchInstant(q, limit = 1).firstOrNull()
            searchExecuted = true
            isSearching = false
        }
    }

    fun addManualEntry(useMatch: Boolean) {
        if (entries.size >= 10) return
        val q = searchQuery.trim()
        val match = if (useMatch) searchCandidate else null
        val entry = NamiRecEntry(
            id = "manual_${nextId++}",
            rank = entries.size + 1,
            rawTitle = q,
            trackName = match?.trackName ?: q,
            artistName = match?.artistName ?: "",
            albumName = match?.collectionName ?: "",
            artworkUrl = match?.artworkUrl,
            primaryGenreName = match?.primaryGenreName,
            releaseDate = match?.releaseDate,
            matched = match != null
        )
        entries = rerank(entries + entry)
        searchQuery = ""
        searchCandidate = null
        searchExecuted = false
        review = null
        exportedPaths = emptyList()
        statusText = "Added #${entries.size}: ${entry.trackName}"
    }

    fun generateRecap() {
        if (entries.size < 10) {
            errorText = "Add all 10 songs first (${entries.size}/10), Senpai."
            return
        }
        scope.launch {
            isGenerating = true
            errorText = null
            exportedPaths = emptyList()
            statusText = if (language == "ja") "ナミが10曲のまとめを書いているよ..." else "Nami is reading your top 10 tape..."
            activeTab = NamiRecTab.RECAP
            val payload = entries.take(10).map { e ->
                LastNotifApiClient.NamiRecTrackInput(
                    typed = e.rawTitle,
                    trackName = e.trackName,
                    artistName = e.artistName.ifBlank { null },
                    collectionName = e.albumName.ifBlank { null },
                    primaryGenreName = e.primaryGenreName,
                    releaseDate = e.releaseDate
                )
            }
            val result = withContext(Dispatchers.IO) {
                LastNotifApiClient.generateMonthlyRecap(
                    displayName = listenerName,
                    monthLabel = monthLabel,
                    tracks = payload,
                    language = language
                )
            }
            review = result
            previewCard = RecapCardKind.OVERALL
            statusText = if (result.isFallback) {
                "Online recap server timed out, so Nami generated an offline fallback read."
            } else {
                "Recap ready! Preview all 3 cards below or export crisp 1080x1080 PNGs."
            }
            isGenerating = false
        }
    }

    fun exportPngs() {
        val currentReview = review ?: return
        scope.launch {
            isExporting = true
            errorText = null
            statusText = "Rendering 3 high-res 1080x1080 recap cards..."
            val res = platform.exportNamiRecCards(
                monthLabel = monthLabel,
                language = language,
                entries = entries.take(10),
                review = currentReview
            )
            res.onSuccess { paths ->
                exportedPaths = paths
                statusText = "Saved ${paths.size} PNG cards to Pictures/Maru Audio!"
                platform.showToast("Saved ${paths.size} NamiRec PNG cards to Pictures/Maru Audio")
            }.onFailure { err ->
                errorText = err.message ?: "Failed to render PNG recap cards."
                statusText = null
            }
            isExporting = false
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
            eyebrow = "NAMIREC NATIVE",
            title = "Month in Songs",
            subtitle = "Build your 10-track tape, let Nami comment, and export 3 square PNG cards natively.",
            trailing = { MaruTagLabel("${entries.size}/10 TRACKS", color = NamiRecPink) }
        )

        // Pastel cassette accent header strip
        Surface(
            shape = MaruShape,
            color = MaruPanel,
            border = BorderStroke(1.dp, MaruBorderSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(modifier = Modifier.fillMaxWidth().height(4.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(NamiRecPink))
                    Box(Modifier.weight(1f).fillMaxHeight().background(NamiRecCyan))
                    Box(Modifier.weight(1f).fillMaxHeight().background(NamiRecYellow))
                    Box(Modifier.weight(1f).fillMaxHeight().background(NamiRecPurple))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MaruCassetteLoader(modifier = Modifier.size(54.dp, 34.dp))
                    Column(Modifier.weight(1f)) {
                        Text("CASSETTE ENGINE", color = NamiRecPink, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(
                            "$monthLabel • ${listenerName.ifBlank { "Senpai" }}",
                            color = MaruTextStrong,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("en" to "EN", "ja" to "日本語").forEach { (code, label) ->
                            val selected = language == code
                            Box(
                                modifier = Modifier
                                    .background(if (selected) NamiRecPink.copy(alpha = 0.22f) else MaruPanelDeep, MaruShape)
                                    .border(1.dp, if (selected) NamiRecPink else MaruBorderSoft, MaruShape)
                                    .clickable {
                                        language = code
                                        monthLabel = defaultMonthLabel(code)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(label, color = if (selected) NamiRecPink else MaruTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Mode switcher (Build Tape vs Nami Recap)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaruPanel, MaruShape)
                .border(1.dp, MaruBorderSoft, MaruShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NamiRecTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (selected) MaruAccent.copy(alpha = 0.22f) else Color.Transparent, MaruShape)
                        .border(1.dp, if (selected) MaruAccent else Color.Transparent, MaruShape)
                        .clickable { activeTab = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tab.label.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaruAccent else MaruTextMuted
                    )
                }
            }
        }

        if (!statusText.isNullOrBlank()) {
            GlassCard(border = NamiRecCyan.copy(alpha = 0.55f), background = MaruPanelDeep) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isImporting || isGenerating || isExporting) {
                        CircularProgressIndicator(color = NamiRecCyan, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.AutoAwesome, null, tint = NamiRecCyan, modifier = Modifier.size(16.dp))
                    }
                    Text(statusText!!, color = MaruTextStrong, fontSize = 12.sp, modifier = Modifier.weight(1f))
                }
            }
        }

        if (!errorText.isNullOrBlank()) {
            GlassCard(border = MaruDanger.copy(alpha = 0.7f), background = MaruDanger.copy(alpha = 0.14f)) {
                Text(errorText!!, color = MaruDanger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(12.dp))
            }
        }

        when (activeTab) {
            NamiRecTab.BUILD -> {
                GlassCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader("TAPE DETAILS", Icons.Default.Stars)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            GlassTextField(
                                value = listenerName,
                                onValueChange = { listenerName = it },
                                placeholder = "Senpai",
                                label = "LISTENER NAME",
                                modifier = Modifier.weight(1f)
                            )
                            GlassTextField(
                                value = monthLabel,
                                onValueChange = { monthLabel = it },
                                placeholder = "December 2026",
                                label = "MONTH LABEL",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Auto-populate from Last.fm
                GlassCard(border = MaruAccent.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader("AUTO-POPULATE FROM LAST.FM", Icons.Default.CloudDownload)
                        GlassTextField(
                            value = lastfmSourceUser,
                            onValueChange = { lastfmSourceUser = it },
                            placeholder = "Last.fm username (e.g. JmDemisana)",
                            label = "PUBLIC LAST.FM PROFILE"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("7day" to "7 Days", "1month" to "30 Days", "3month" to "3 Months", "overall" to "All Time").forEach { (pKey, pLabel) ->
                                val active = importPeriod == pKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(if (active) MaruAccent.copy(alpha = 0.2f) else MaruPanelDeep, MaruShape)
                                        .border(1.dp, if (active) MaruAccent else MaruBorderSoft, MaruShape)
                                        .clickable { importPeriod = pKey }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(pLabel, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (active) MaruAccent else MaruTextMuted)
                                }
                            }
                        }
                        GlassButton(
                            onClick = ::importFromLastFm,
                            enabled = !isImporting && !isGenerating,
                            borderColor = MaruAccent,
                            background = MaruAccent.copy(alpha = 0.22f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CloudDownload, null, tint = MaruTextStrong, modifier = Modifier.size(16.dp))
                                Text(
                                    if (isImporting) "IMPORTING TOP 10..." else "IMPORT TOP 10 FROM LAST.FM",
                                    color = MaruTextStrong,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // Manual Song Adder
                if (entries.size < 10) {
                    GlassCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSectionHeader("ADD SONG MANUALLY (${entries.size}/10)", Icons.Default.Search)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                GlassTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = "Song title & artist...",
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    onClick = ::runManualSearch,
                                    enabled = !isSearching && searchQuery.isNotBlank(),
                                    shape = MaruShape,
                                    color = MaruAccent,
                                    modifier = Modifier.height(54.dp)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                        if (isSearching) {
                                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Text("MATCH", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }

                            if (searchExecuted) {
                                val cand = searchCandidate
                                if (cand != null) {
                                    GlassCard(border = NamiRecMint.copy(alpha = 0.6f), background = MaruPanelDeep) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Box(modifier = Modifier.size(48.dp).background(MaruPanelAlt)) {
                                                    MaruNetworkImage(url = cand.artworkUrl, contentDescription = cand.trackName, modifier = Modifier.fillMaxSize())
                                                }
                                                Column(Modifier.weight(1f)) {
                                                    Text(cand.trackName, color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(cand.artistName, color = MaruTextMuted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GlassButton(
                                                    onClick = { addManualEntry(useMatch = true) },
                                                    borderColor = NamiRecMint,
                                                    background = NamiRecMint.copy(alpha = 0.16f),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Icon(Icons.Default.Check, null, tint = NamiRecMint, modifier = Modifier.size(15.dp))
                                                        Text("ADD MATCH", color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                    }
                                                }
                                                GlassButton(
                                                    onClick = { addManualEntry(useMatch = false) },
                                                    borderColor = MaruBorderSoft,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("ADD RAW TEXT", color = MaruTextMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    GlassButton(
                                        onClick = { addManualEntry(useMatch = false) },
                                        borderColor = NamiRecYellow
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Add, null, tint = NamiRecYellow, modifier = Modifier.size(16.dp))
                                            Text("NO ITUNES MATCH • ADD WITHOUT COVER", color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Confirmed Tape List
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassSectionHeader("CONFIRMED TAPE (${entries.size}/10)", Icons.Default.MusicNote)
                    if (entries.isNotEmpty()) {
                        Text(
                            "CLEAR ALL",
                            color = MaruDanger,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                entries = emptyList()
                                review = null
                                exportedPaths = emptyList()
                                statusText = null
                            }
                        )
                    }
                }

                if (entries.isEmpty()) {
                    MaruEmptyState(
                        title = "Tape is empty",
                        subtitle = "Import your Last.fm top 10 above or add songs manually to build this month's NamiRec cassette.",
                        icon = Icons.Default.Stars,
                        accent = NamiRecPink
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        entries.forEach { entry ->
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(26.dp).background(NamiRecPink.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#${entry.rank}", color = NamiRecPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(modifier = Modifier.size(42.dp).background(MaruPanelAlt)) {
                                        MaruNetworkImage(url = entry.artworkUrl, contentDescription = entry.trackName, modifier = Modifier.fillMaxSize(), fallbackIconSize = 18)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.trackName, color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            listOf(entry.artistName, entry.primaryGenreName.orEmpty()).filter { it.isNotBlank() }.joinToString(" • "),
                                            color = MaruTextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            entries = rerank(entries.filterNot { it.id == entry.id })
                                            review = null
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Remove", tint = MaruTextMuted, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = ::generateRecap,
                        enabled = entries.size == 10 && !isGenerating,
                        shape = MaruShape,
                        color = if (entries.size == 10) NamiRecPink else MaruPanelAlt,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = if (entries.size == 10) NamiRecInk else MaruTextMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (entries.size == 10) "GENERATE NAMI'S MONTHLY RECAP" else "ADD ${10 - entries.size} MORE TO GENERATE RECAP",
                                color = if (entries.size == 10) NamiRecInk else MaruTextMuted,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                }
            }

            NamiRecTab.RECAP -> {
                if (isGenerating) {
                    GlassCard(border = NamiRecPink.copy(alpha = 0.6f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MaruCassetteLoader(modifier = Modifier.size(88.dp, 54.dp))
                            Text("Nami is listening through your 10 picks...", color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Sorting similar vibes, spotting outliers, and writing your monthly note.", color = MaruTextMuted, fontSize = 12.sp)
                        }
                    }
                } else if (review == null) {
                    MaruEmptyState(
                        title = "No recap generated yet",
                        subtitle = "Fill your 10-track tape in Build Tape, then tap Generate to get Nami's full review and exportable PNG cards.",
                        icon = Icons.Default.Stars,
                        accent = NamiRecPink
                    )
                } else {
                    val rev = review!!

                    // Export bar
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = ::exportPngs,
                            enabled = !isExporting,
                            shape = MaruShape,
                            color = MaruAccent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Download, null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isExporting) "EXPORTING..." else "SAVE 3 PNG CARDS",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Surface(
                            onClick = ::generateRecap,
                            enabled = !isGenerating,
                            shape = MaruShape,
                            color = MaruPanelDeep,
                            border = BorderStroke(1.dp, MaruBorderSoft)
                        ) {
                            Box(modifier = Modifier.padding(12.dp)) {
                                Icon(Icons.Default.Refresh, "Regenerate", tint = MaruAccent, modifier = Modifier.size(18.dp))
                            }
                        }

                        if (platform.isDesktop && exportedPaths.isNotEmpty()) {
                            Surface(
                                onClick = { platform.openExportsFolder() },
                                shape = MaruShape,
                                color = MaruPanelDeep,
                                border = BorderStroke(1.dp, NamiRecMint)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, null, tint = NamiRecMint, modifier = Modifier.size(16.dp))
                                    Text("OPEN FOLDER", color = NamiRecMint, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // 3-card selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecapCardKind.entries.forEach { kind ->
                            val selected = previewCard == kind
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (selected) kind.accent.copy(alpha = 0.2f) else MaruPanel, MaruShape)
                                    .border(1.dp, if (selected) kind.accent else MaruBorderSoft, MaruShape)
                                    .clickable { previewCard = kind }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    kind.label.uppercase(),
                                    color = if (selected) kind.accent else MaruTextMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Live native card preview
                    val cardEntries = when (previewCard) {
                        RecapCardKind.OVERALL -> entries.take(10)
                        RecapCardKind.SIMILAR -> {
                            val idxSet = rev.similarGroup?.songIndexes?.toSet() ?: setOf(1, 2, 3, 4, 5)
                            entries.filter { it.rank in idxSet }.ifEmpty { entries.take(5) }
                        }
                        RecapCardKind.OUTLIERS -> {
                            val idxSet = rev.outlierGroup?.songIndexes?.toSet() ?: setOf(6, 7, 8, 9, 10)
                            entries.filter { it.rank in idxSet }.ifEmpty { entries.drop(5).take(5) }
                        }
                    }
                    val cardTitle = when (previewCard) {
                        RecapCardKind.OVERALL -> rev.title
                        RecapCardKind.SIMILAR -> rev.similarGroup?.title ?: "Similar 5"
                        RecapCardKind.OUTLIERS -> rev.outlierGroup?.title ?: "Outlier 5"
                    }
                    val cardComment = when (previewCard) {
                        RecapCardKind.OVERALL -> rev.summary
                        RecapCardKind.SIMILAR -> rev.similarGroup?.comment.orEmpty()
                        RecapCardKind.OUTLIERS -> rev.outlierGroup?.comment.orEmpty()
                    }

                    Surface(
                        shape = MaruShape,
                        color = MaruPanelSolid,
                        border = BorderStroke(1.5.dp, previewCard.accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        if (previewCard == RecapCardKind.OVERALL) "NAMI'S COMMENT ON EVERYTHING" else "NAMI'S GROUPED READ",
                                        color = previewCard.accent,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        monthLabel,
                                        color = MaruTextStrong,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                MaruTagLabel(
                                    if (previewCard == RecapCardKind.OVERALL) "TOP 10" else "5 SONGS",
                                    color = previewCard.accent
                                )
                            }

                            HorizontalDivider(color = MaruBorderSoft)

                            Text(
                                cardTitle,
                                color = MaruTextStrong,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                cardComment,
                                color = MaruTextMuted,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )

                            if (previewCard == RecapCardKind.OVERALL && rev.vibeTags.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rev.vibeTags.forEach { tag ->
                                        MaruTagLabel(tag, color = NamiRecCyan)
                                    }
                                }
                            }

                            // Cover strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                cardEntries.take(5).forEach { e ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(MaruShape)
                                            .background(MaruPanelAlt)
                                            .border(1.dp, MaruBorderSoft)
                                    ) {
                                        MaruNetworkImage(url = e.artworkUrl, contentDescription = e.trackName, modifier = Modifier.fillMaxSize(), fallbackIconSize = 20)
                                    }
                                }
                            }

                            // Track list on card
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                cardEntries.forEach { e ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaruPanelDeep)
                                            .border(1.dp, MaruBorderSoft)
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("#${e.rank}", color = previewCard.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(24.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(e.trackName, color = MaruTextStrong, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (e.artistName.isNotBlank()) {
                                                Text(e.artistName, color = MaruTextMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MaruBorderSoft)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("MARU AUDIO • NAMIREC", color = MaruTextFaint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Nami Voice Engine", color = MaruTextFaint, fontSize = 10.sp)
                            }
                        }
                    }

                    if (exportedPaths.isNotEmpty()) {
                        GlassCard(border = NamiRecMint.copy(alpha = 0.6f)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("EXPORTED FILES", color = NamiRecMint, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                                exportedPaths.forEach { path ->
                                    Text("• $path", color = MaruTextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}
