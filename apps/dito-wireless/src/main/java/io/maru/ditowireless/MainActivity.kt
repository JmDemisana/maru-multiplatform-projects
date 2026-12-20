package io.maru.ditowireless

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tablet
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GENERIC_MODELS = setOf(
    "linklemo wifi camera",
    "android device",
    "smartphone",
    "tablet",
    "computer",
    "smart tv",
    "brother printer",
    "device",
)

class MainActivity : ComponentActivity() {
    private val viewModel: DitoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DitoWirelessTheme {
                val state by viewModel.ui.collectAsState()
                DitoAppRoot(state = state, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun DitoAppRoot(state: DitoUiState, viewModel: DitoViewModel) {
    val context = LocalContext.current

    fun openRawAdmin() {
        val url = "${state.routerUrl.trim().trimEnd('/').ifEmpty { "http://192.168.8.1" }}/common/home.html"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    MaruBackground {
        Box(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(MaruAccent))

                HeaderBar(state = state)
                MaruDivider()

                RibbonBar {
                    RibbonButton(
                        icon = Icons.Outlined.Devices,
                        label = "Devices",
                        active = state.view == DitoView.DEVICES,
                        onClick = { viewModel.setView(DitoView.DEVICES) },
                    )
                    RibbonButton(
                        icon = Icons.Outlined.Block,
                        label = "Blacklists",
                        active = state.view == DitoView.BLACKLISTS,
                        onClick = { viewModel.setView(DitoView.BLACKLISTS) },
                    )
                    RibbonButton(
                        icon = Icons.Outlined.Settings,
                        label = "Login",
                        active = state.view == DitoView.LOGIN,
                        onClick = { viewModel.setView(DitoView.LOGIN) },
                    )
                    RibbonSeparator()
                    RibbonButton(
                        icon = Icons.Outlined.Search,
                        label = if (state.scanningNames) "Scanning..." else "Scan",
                        enabled = state.connected && !state.busy && !state.rebooting,
                        onClick = { viewModel.refresh(manual = true, rescanNames = true) },
                    )
                    RibbonButton(
                        icon = Icons.Outlined.RestartAlt,
                        label = if (state.rebooting) "Restarting..." else "Restart WiFi",
                        enabled = state.connected && !state.rebooting,
                        tintOverride = MaruDanger,
                        onClick = { viewModel.requestRestartWifi() },
                    )
                    RibbonButton(
                        icon = Icons.Outlined.OpenInBrowser,
                        label = "Admin",
                        onClick = { openRawAdmin() },
                    )
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (state.view) {
                        DitoView.DEVICES -> DevicesScreen(state = state, viewModel = viewModel)
                        DitoView.BLACKLISTS -> BlacklistsScreen(state = state, viewModel = viewModel)
                        DitoView.LOGIN -> LoginScreen(state = state, viewModel = viewModel)
                    }
                }
            }

            val toast = state.toastText
            if (toast != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .clickable { viewModel.dismissToast() },
                    shape = MaruShape,
                    color = MaruPanelSolid,
                    border = BorderStroke(1.dp, MaruAccentBorder),
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            toast,
                            color = MaruTextStrong,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Dismiss",
                            tint = MaruTextFaint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    val renameTarget = state.renameTarget
    if (renameTarget != null) {
        RenameDeviceDialog(
            device = renameTarget,
            onDismiss = { viewModel.dismissRenameDialog() },
            onSave = { name -> viewModel.saveNickname(renameTarget.mac, name) },
        )
    }

    val prompt = state.confirmPrompt
    if (prompt != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmPrompt() },
            shape = MaruShape,
            containerColor = MaruPanelSolid,
            titleContentColor = MaruTextStrong,
            textContentColor = MaruTextMuted,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        prompt.eyebrow.uppercase(),
                        color = MaruDanger,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(prompt.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(prompt.message, fontSize = 13.5.sp, lineHeight = 19.sp)
            },
            dismissButton = {
                MaruGhostButton(
                    text = "Cancel",
                    onClick = { viewModel.dismissConfirmPrompt() },
                )
            },
            confirmButton = {
                MaruPrimaryButton(
                    text = prompt.confirmLabel,
                    containerColor = MaruDangerSolid,
                    onClick = { viewModel.confirmAction() },
                )
            },
        )
    }
}

@Composable
private fun HeaderBar(state: DitoUiState) {
    val hostText = state.routerUrl
        .removePrefix("http://")
        .removePrefix("https://")
        .trimEnd('/')
        .ifBlank { "192.168.8.1" }

    val statusText = when {
        state.rebooting -> "Rebooting"
        state.connected -> hostText
        else -> "Offline"
    }
    val statusColor = when {
        state.rebooting -> MaruWarn
        state.connected -> MaruSuccess
        else -> MaruTextFaint
    }
    val statusBorder = when {
        state.rebooting -> MaruWarnBorder
        state.connected -> MaruSuccessBorder
        else -> MaruBorderSoft
    }

    Row(
        Modifier
            .fillMaxWidth()
            .background(MaruPanelDeep)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_nami_wifi),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(26.dp),
        )
        Text(
            "Dito Wireless",
            color = MaruTextStrong,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.busy || state.rebooting) {
            CircularProgressIndicator(
                color = MaruAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(14.dp),
            )
        }
        TagLabel(
            text = statusText,
            color = statusColor,
            border = statusBorder,
        )
    }
}

@Composable
private fun DevicesScreen(state: DitoUiState, viewModel: DitoViewModel) {
    val dashboard = state.dashboard
    if (!state.connected || dashboard == null) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Sign in on Login to load devices.",
                        color = MaruTextMuted,
                        fontSize = 13.5.sp,
                    )
                    MaruPrimaryButton(
                        text = "Open Login",
                        onClick = { viewModel.setView(DitoView.LOGIN) },
                    )
                }
            }
        }
        return
    }

    val allDevices = dashboard.devices
    val router = dashboard.router
    val query = state.searchQuery.trim().lowercase()
    val filtered = allDevices.filter { d ->
        val matchFilter = when (state.filter) {
            DeviceFilter.ALL -> true
            DeviceFilter.ONLINE -> d.online
            DeviceFilter.WIFI_BLOCKED -> d.wifiBlocked
            DeviceFilter.INTERNET_BLOCKED -> d.internetBlocked
        }
        val matchQuery = query.isEmpty() ||
            d.displayName.lowercase().contains(query) ||
            d.rawHostname.lowercase().contains(query) ||
            d.model.lowercase().contains(query) ||
            d.ip.lowercase().contains(query) ||
            d.mac.lowercase().contains(query)
        matchFilter && matchQuery
    }

    val totalCount = allDevices.size
    val onlineCount = allDevices.count { it.online }
    val wifiUsed = if (router.wifiMode == "deny") router.wifiBlacklist.size else 0
    val netUsed = router.internetBlacklist.count { it.enabled }

    val cameras = filtered.filter { it.category == "camera" }
    val otherOnline = filtered.filter { it.online && it.category != "camera" }
    val offlineBlocked = filtered.filter { !it.online && it.category != "camera" }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SegmentedRow(
                options = DeviceFilter.entries,
                selected = state.filter,
                label = { f ->
                    when (f) {
                        DeviceFilter.ALL -> "All ($totalCount)"
                        DeviceFilter.ONLINE -> "Online ($onlineCount)"
                        DeviceFilter.WIFI_BLOCKED -> "WiFi ($wifiUsed/${router.wifiMaxSlots})"
                        DeviceFilter.INTERNET_BLOCKED -> "Net ($netUsed/${router.internetMaxSlots})"
                    }
                },
                onSelect = { viewModel.setFilter(it) },
            )
        }

        item {
            MaruTextField(
                value = state.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = "Search devices...",
                trailingIcon = if (state.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = MaruTextFaint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else null,
            )
        }

        if (cameras.isNotEmpty()) {
            val allWifiBlocked = cameras.all { it.wifiBlocked }
            val allNetBlocked = cameras.all { it.internetBlocked }
            item {
                Spacer(Modifier.height(2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(
                        title = "Cameras (${cameras.size})",
                        accent = MaruAccentText,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaruGhostButton(
                            text = if (allWifiBlocked) "Unblock All WiFi" else "Block All WiFi",
                            border = if (allWifiBlocked) MaruBorderStrong else MaruDangerBorder,
                            contentColor = if (allWifiBlocked) MaruTextStrong else MaruDanger,
                            enabled = !state.busy && !state.rebooting,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.toggleAllCamerasWifi(!allWifiBlocked) },
                        )
                        MaruGhostButton(
                            text = if (allNetBlocked) "Unblock All Net" else "Block All Net",
                            border = if (allNetBlocked) MaruBorderStrong else MaruWarnBorder,
                            contentColor = if (allNetBlocked) MaruTextStrong else MaruWarn,
                            enabled = !state.busy && !state.rebooting,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.toggleAllCamerasNet(!allNetBlocked) },
                        )
                    }
                }
            }
            items(cameras, key = { "cam-${it.mac}" }) { device ->
                DeviceCard(
                    device = device,
                    enabled = !state.busy && !state.rebooting,
                    onToggleWifi = { viewModel.toggleWifi(device, !device.wifiBlocked) },
                    onToggleInternet = { viewModel.toggleInternet(device, !device.internetBlocked) },
                    onRename = { viewModel.openRenameDialog(device) },
                )
            }
        }

        if (otherOnline.isNotEmpty()) {
            item {
                Spacer(Modifier.height(2.dp))
                SectionLabel(title = "Online (${otherOnline.size})", accent = MaruSuccess)
            }
            items(otherOnline, key = { "on-${it.mac}" }) { device ->
                DeviceCard(
                    device = device,
                    enabled = !state.busy && !state.rebooting,
                    onToggleWifi = { viewModel.toggleWifi(device, !device.wifiBlocked) },
                    onToggleInternet = { viewModel.toggleInternet(device, !device.internetBlocked) },
                    onRename = { viewModel.openRenameDialog(device) },
                )
            }
        }

        if (offlineBlocked.isNotEmpty()) {
            item {
                Spacer(Modifier.height(2.dp))
                SectionLabel(title = "Blocked / Offline (${offlineBlocked.size})", accent = MaruDanger)
            }
            items(offlineBlocked, key = { "off-${it.mac}" }) { device ->
                DeviceCard(
                    device = device,
                    enabled = !state.busy && !state.rebooting,
                    onToggleWifi = { viewModel.toggleWifi(device, !device.wifiBlocked) },
                    onToggleInternet = { viewModel.toggleInternet(device, !device.internetBlocked) },
                    onRename = { viewModel.openRenameDialog(device) },
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        "No devices match.",
                        color = MaruTextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(52.dp)) }
    }
}

@Composable
private fun DeviceCard(
    device: ResolvedDevice,
    enabled: Boolean,
    onToggleWifi: () -> Unit,
    onToggleInternet: () -> Unit,
    onRename: () -> Unit,
) {
    val bg = if (device.wifiBlocked) MaruWifiBlockedBg else MaruPanel
    val border = when {
        device.wifiBlocked -> MaruDangerBorder
        device.internetBlocked -> MaruWarnBorder
        device.isSelf -> MaruAccentBorder
        else -> MaruBorderSoft
    }

    val modelLower = device.model.trim().lowercase()
    val showModelTag = device.model.isNotBlank() &&
        modelLower != device.displayName.trim().lowercase() &&
        modelLower !in GENERIC_MODELS

    val metaText = if (device.online) {
        buildList {
            if (device.ip.isNotBlank()) add(device.ip)
            add(device.mac)
            if (device.uptime > 0L) add(formatUptime(device.uptime))
        }.joinToString(" · ")
    } else {
        device.mac
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        border = border,
        background = bg,
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(MaruPanelDeep)
                        .border(1.dp, if (device.online) MaruBorderStrong else MaruBorderSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = categoryIcon(device.category),
                        contentDescription = device.category,
                        tint = when {
                            device.wifiBlocked -> MaruDanger
                            device.internetBlocked -> MaruWarn
                            device.isSelf -> MaruAccent
                            device.online -> MaruTextStrong
                            else -> MaruTextFaint
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            device.displayName,
                            color = MaruTextStrong,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (device.isSelf) {
                            TagLabel("THIS PHONE", color = MaruAccentText, border = MaruAccentBorder)
                        }
                        if (showModelTag) {
                            TagLabel(device.model, color = MaruTextMuted, border = MaruBorderSoft)
                        }
                    }
                    Text(
                        metaText,
                        color = MaruTextFaint,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRename, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Rename device",
                        tint = MaruTextMuted,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccessToggleButton(
                    icon = if (device.wifiBlocked) Icons.Outlined.WifiOff else Icons.Outlined.Wifi,
                    label = if (device.wifiBlocked) "WiFi Blocked" else "WiFi Allowed",
                    blocked = device.wifiBlocked,
                    blockedColor = MaruDanger,
                    blockedBg = MaruDangerBg,
                    blockedBorder = MaruDangerBorder,
                    enabled = enabled,
                    onClick = onToggleWifi,
                    modifier = Modifier.weight(1f),
                )
                AccessToggleButton(
                    icon = if (device.internetBlocked) Icons.Outlined.PublicOff else Icons.Outlined.Public,
                    label = if (device.internetBlocked) "Net Blocked" else "Net Allowed",
                    blocked = device.internetBlocked,
                    blockedColor = MaruWarn,
                    blockedBg = MaruWarnBg,
                    blockedBorder = MaruWarnBorder,
                    enabled = enabled,
                    onClick = onToggleInternet,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AccessToggleButton(
    icon: ImageVector,
    label: String,
    blocked: Boolean,
    blockedColor: Color,
    blockedBg: Color,
    blockedBorder: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (blocked) blockedBg else Color.Transparent
    val border = if (blocked) blockedBorder else MaruBorderStrong
    val fg = when {
        !enabled -> MaruTextFaint
        blocked -> blockedColor
        else -> MaruTextStrong
    }
    Row(
        modifier
            .height(36.dp)
            .background(bg)
            .border(1.dp, if (enabled) border else MaruBorderSoft)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BlacklistsScreen(state: DitoUiState, viewModel: DitoViewModel) {
    val router = state.dashboard?.router
    if (!state.connected || router == null) {
        Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Sign in on Login to view blacklists.",
                        color = MaruTextMuted,
                        fontSize = 13.5.sp,
                    )
                    MaruPrimaryButton(
                        text = "Open Login",
                        onClick = { viewModel.setView(DitoView.LOGIN) },
                    )
                }
            }
        }
        return
    }

    var wifiMacInput by remember { mutableStateOf("") }
    var netMacInput by remember { mutableStateOf("") }
    var netNameInput by remember { mutableStateOf("") }

    val nameByMac = state.dashboard.devices.associate { it.mac.uppercase() to it.displayName }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard(Modifier.fillMaxWidth(), border = MaruDangerBorder) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(
                        title = "WiFi Blacklist (${router.wifiBlacklist.size}/${router.wifiMaxSlots})",
                        accent = MaruDanger,
                    ) {
                        if (router.wifiMode == "deny") {
                            TagLabel("Active", color = MaruDanger, border = MaruDangerBorder)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaruTextField(
                            value = wifiMacInput,
                            onValueChange = { wifiMacInput = it },
                            placeholder = "MAC address",
                            modifier = Modifier.weight(1f),
                        )
                        MaruPrimaryButton(
                            text = "Block",
                            containerColor = MaruDangerSolid,
                            enabled = !state.busy && !state.rebooting && wifiMacInput.isNotBlank(),
                            onClick = {
                                viewModel.addManualWifi(wifiMacInput) { wifiMacInput = "" }
                            },
                        )
                    }
                    if (router.wifiBlacklist.isEmpty()) {
                        Text(
                            "No blocked devices",
                            color = MaruTextFaint,
                            fontSize = 12.5.sp,
                        )
                    } else {
                        router.wifiBlacklist.forEach { mac ->
                            MaruDivider()
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        nameByMac[mac.uppercase()] ?: mac,
                                        color = MaruTextStrong,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        mac,
                                        color = MaruTextMuted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                MaruGhostButton(
                                    text = "Unblock",
                                    border = MaruSuccessBorder,
                                    contentColor = MaruSuccess,
                                    enabled = !state.busy && !state.rebooting,
                                    onClick = { viewModel.unblockWifiMac(mac) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(Modifier.fillMaxWidth(), border = MaruWarnBorder) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val activeCount = router.internetBlacklist.count { it.enabled }
                    SectionLabel(
                        title = "Internet Blacklist ($activeCount/${router.internetMaxSlots})",
                        accent = MaruWarn,
                    ) {
                        if (router.internetMode == "blacklist") {
                            TagLabel("Active", color = MaruWarn, border = MaruWarnBorder)
                        }
                    }
                    MaruTextField(
                        value = netMacInput,
                        onValueChange = { netMacInput = it },
                        placeholder = "MAC address",
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaruTextField(
                            value = netNameInput,
                            onValueChange = { netNameInput = it },
                            placeholder = "Label",
                            modifier = Modifier.weight(1f),
                        )
                        MaruPrimaryButton(
                            text = "Block",
                            enabled = !state.busy && !state.rebooting && netMacInput.isNotBlank(),
                            onClick = {
                                viewModel.addManualInternet(netMacInput, netNameInput) {
                                    netMacInput = ""
                                    netNameInput = ""
                                }
                            },
                        )
                    }
                    if (router.internetBlacklist.isEmpty()) {
                        Text(
                            "No blocked devices",
                            color = MaruTextFaint,
                            fontSize = 12.5.sp,
                        )
                    } else {
                        router.internetBlacklist.forEach { entry ->
                            MaruDivider()
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        nameByMac[entry.mac.uppercase()]
                                            ?: entry.hostname.ifBlank { entry.mac },
                                        color = MaruTextStrong,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${entry.mac} · #${entry.id}",
                                        color = MaruTextMuted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                MaruGhostButton(
                                    text = "Unblock",
                                    border = MaruSuccessBorder,
                                    contentColor = MaruSuccess,
                                    enabled = !state.busy && !state.rebooting,
                                    onClick = { viewModel.unblockInternetMac(entry.mac, entry.hostname) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(52.dp)) }
    }
}

@Composable
private fun LoginScreen(
    state: DitoUiState,
    viewModel: DitoViewModel,
) {
    var showPassword by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionLabel(title = "Router Login", accent = MaruAccent)

                val err = state.errorText
                if (err != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(MaruDangerBg)
                            .border(1.dp, MaruDangerBorder)
                            .padding(10.dp)
                    ) {
                        Text(err, color = MaruDanger, fontSize = 12.5.sp, lineHeight = 17.sp)
                    }
                }

                MaruTextField(
                    value = state.routerUrl,
                    onValueChange = { viewModel.updateRouterUrl(it) },
                    label = "Router URL",
                    placeholder = "http://192.168.8.1",
                    keyboardType = KeyboardType.Uri,
                )
                MaruTextField(
                    value = state.username,
                    onValueChange = { viewModel.updateUsername(it) },
                    label = "Username",
                    placeholder = "admin",
                )
                MaruTextField(
                    value = state.password,
                    onValueChange = { viewModel.updatePassword(it) },
                    label = "Password",
                    placeholder = "Router password",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = MaruTextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.updateRememberCredentials(!state.rememberCredentials) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = state.rememberCredentials,
                        onCheckedChange = { viewModel.updateRememberCredentials(it) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaruAccent,
                            uncheckedColor = MaruBorderStrong,
                            checkmarkColor = Color.White,
                        ),
                    )
                    Text(
                        "Remember login",
                        color = MaruTextStrong,
                        fontSize = 13.sp,
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    MaruPrimaryButton(
                        text = if (state.busy) "Connecting..." else "Connect",
                        enabled = !state.busy && !state.rebooting,
                        onClick = { viewModel.connect() },
                    )
                }
            }
        }
        Spacer(Modifier.height(52.dp))
    }
}

@Composable
private fun RenameDeviceDialog(
    device: ResolvedDevice,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(device.mac) { mutableStateOf(device.customName.ifBlank { device.displayName }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaruShape,
        containerColor = MaruPanelSolid,
        titleContentColor = MaruTextStrong,
        textContentColor = MaruTextMuted,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "RENAME DEVICE",
                    color = MaruAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Text(device.mac, fontSize = 12.sp, color = MaruTextMuted, fontFamily = FontFamily.Monospace)
            }
        },
        text = {
            MaruTextField(
                value = text,
                onValueChange = { text = it },
                label = "Nickname",
                placeholder = "e.g. Camera 1, House TV",
            )
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MaruGhostButton(text = "Reset", onClick = { onSave("") })
                MaruGhostButton(text = "Cancel", onClick = onDismiss)
            }
        },
        confirmButton = {
            MaruPrimaryButton(text = "Save", onClick = { onSave(text) })
        },
    )
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    "camera" -> Icons.Outlined.Videocam
    "phone" -> Icons.Outlined.Smartphone
    "tablet" -> Icons.Outlined.Tablet
    "pc" -> Icons.Outlined.Laptop
    "tv" -> Icons.Outlined.Tv
    "printer" -> Icons.Outlined.Print
    else -> Icons.Outlined.Router
}

private fun formatUptime(seconds: Long): String {
    if (seconds <= 0L) return "0m"
    val d = seconds / 86_400L
    val h = (seconds % 86_400L) / 3_600L
    val m = (seconds % 3_600L) / 60L
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}
