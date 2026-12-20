package io.maru.ditowireless

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DitoView(val label: String) {
    DEVICES("Devices"),
    BLACKLISTS("Blacklists"),
    LOGIN("Router Login"),
}

enum class DeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    WIFI_BLOCKED("WiFi Blocked"),
    INTERNET_BLOCKED("Net Blocked"),
}

data class ResolvedDevice(
    val mac: String,
    val displayName: String,
    val customName: String,
    val rawHostname: String,
    val model: String,
    val category: String,
    val ip: String,
    val ssid: String,
    val connType: String,
    val uptime: Long,
    val online: Boolean,
    val isSelf: Boolean,
    val wifiBlocked: Boolean,
    val internetBlocked: Boolean,
)

data class ConfirmPrompt(
    val eyebrow: String,
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit,
)

data class DashboardData(
    val router: DitoRouterState,
    val devices: List<ResolvedDevice>,
)

data class DitoUiState(
    val view: DitoView = DitoView.LOGIN,
    val filter: DeviceFilter = DeviceFilter.ALL,
    val searchQuery: String = "",
    val routerUrl: String = "http://192.168.8.1",
    val username: String = "admin",
    val password: String = "",
    val rememberCredentials: Boolean = false,
    val connected: Boolean = false,
    val busy: Boolean = false,
    val scanningNames: Boolean = false,
    val rebooting: Boolean = false,
    val autoRefresh: Boolean = true,
    val statusText: String = "Not connected",
    val errorText: String? = null,
    val toastText: String? = null,
    val dashboard: DashboardData? = null,
    val renameTarget: ResolvedDevice? = null,
    val confirmPrompt: ConfirmPrompt? = null,
    val localIp: String = "",
)

class DitoViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ConfigStore(application)
    private val initialConfig = store.load()
    private val client = DitoClient(initialConfig.routerUrl)

    private var config: DitoConfig = initialConfig
    private val lanCache = mutableMapOf<String, DiscoveredDeviceInfo>()
    private var autoJob: Job? = null
    private var toastJob: Job? = null

    private val _ui = MutableStateFlow(
        DitoUiState(
            routerUrl = initialConfig.routerUrl,
            username = initialConfig.username,
            password = initialConfig.password,
            rememberCredentials = initialConfig.rememberCredentials,
            localIp = detectLocalIp(),
        )
    )
    val ui: StateFlow<DitoUiState> = _ui.asStateFlow()

    init {
        startAutoRefreshLoop()
        if (initialConfig.rememberCredentials && initialConfig.password.isNotBlank()) {
            connect(
                url = initialConfig.routerUrl,
                user = initialConfig.username,
                pass = initialConfig.password,
                remember = true,
            )
        }
    }

    fun setView(view: DitoView) {
        _ui.update { it.copy(view = view, errorText = null) }
    }

    fun setFilter(filter: DeviceFilter) {
        _ui.update { it.copy(filter = filter) }
    }

    fun setSearchQuery(query: String) {
        _ui.update { it.copy(searchQuery = query) }
    }

    fun updateRouterUrl(url: String) {
        _ui.update { it.copy(routerUrl = url) }
    }

    fun updateUsername(username: String) {
        _ui.update { it.copy(username = username) }
    }

    fun updatePassword(password: String) {
        _ui.update { it.copy(password = password) }
    }

    fun updateRememberCredentials(remember: Boolean) {
        _ui.update { it.copy(rememberCredentials = remember) }
    }

    fun toggleAutoRefresh() {
        val next = !_ui.value.autoRefresh
        _ui.update { it.copy(autoRefresh = next) }
        showToast(if (next) "Auto-refresh enabled (10s)" else "Auto-refresh paused")
    }

    fun dismissToast() {
        _ui.update { it.copy(toastText = null) }
    }

    fun openRenameDialog(device: ResolvedDevice) {
        _ui.update { it.copy(renameTarget = device) }
    }

    fun dismissRenameDialog() {
        _ui.update { it.copy(renameTarget = null) }
    }

    fun dismissConfirmPrompt() {
        _ui.update { it.copy(confirmPrompt = null) }
    }

    fun confirmAction() {
        val action = _ui.value.confirmPrompt?.onConfirm ?: return
        _ui.update { it.copy(confirmPrompt = null) }
        action()
    }

    fun connect(
        url: String = _ui.value.routerUrl,
        user: String = _ui.value.username,
        pass: String = _ui.value.password,
        remember: Boolean = _ui.value.rememberCredentials,
    ) {
        val cleanUrl = url.trim().trimEnd('/').ifEmpty { "http://192.168.8.1" }
        val cleanUser = user.trim()
        val cleanPass = pass.trim()

        if (cleanUser.isEmpty() || cleanPass.isEmpty()) {
            _ui.update {
                it.copy(
                    errorText = "Enter your DITO router username and password first.",
                    view = DitoView.LOGIN,
                )
            }
            return
        }

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    busy = true,
                    errorText = null,
                    statusText = "Connecting...",
                )
            }
            try {
                val router = client.login(cleanUrl, cleanUser, cleanPass)
                config = config.copy(
                    routerUrl = cleanUrl,
                    username = cleanUser,
                    password = if (remember) cleanPass else "",
                    rememberCredentials = remember,
                )
                store.save(config)
                val dashboard = buildDashboard(router, runDiscovery = true)
                _ui.update {
                    it.copy(
                        routerUrl = cleanUrl,
                        username = cleanUser,
                        connected = true,
                        busy = false,
                        view = DitoView.DEVICES,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(),
                    )
                }
                showToast("Connected to DITO router")
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        busy = false,
                        connected = false,
                        view = DitoView.LOGIN,
                        statusText = "Disconnected",
                        errorText = e.message ?: "Failed to connect to DITO router",
                    )
                }
            }
        }
    }

    fun refresh(manual: Boolean = false, rescanNames: Boolean = false) {
        val current = _ui.value
        if (!current.connected || current.busy || current.rebooting) return

        viewModelScope.launch {
            _ui.update {
                it.copy(
                    busy = manual || rescanNames,
                    scanningNames = rescanNames,
                    statusText = if (rescanNames) "Scanning LAN..." else "Refreshing...",
                )
            }
            try {
                val router = client.getState()
                val dashboard = buildDashboard(router, runDiscovery = rescanNames)
                _ui.update {
                    it.copy(
                        busy = false,
                        scanningNames = false,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(),
                    )
                }
                if (rescanNames) {
                    showToast("LAN name scan complete")
                } else if (manual) {
                    showToast("Device list updated")
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        busy = false,
                        scanningNames = false,
                        statusText = "Refresh failed",
                    )
                }
                if (manual || rescanNames) {
                    showToast(e.message ?: "Refresh failed")
                }
            }
        }
    }

    fun toggleWifi(device: ResolvedDevice, block: Boolean) {
        if (block && device.isSelf) {
            _ui.update {
                it.copy(
                    confirmPrompt = ConfirmPrompt(
                        eyebrow = "SELF LOCKOUT GUARD",
                        title = "Block this phone from WiFi?",
                        message = "${device.displayName} (${device.mac}) appears to be this phone. Blocking it will disconnect you from the router right away.",
                        confirmLabel = "Block WiFi",
                        onConfirm = { applyWifiChanges(listOf(device.mac to true), "${device.displayName} blocked from WiFi") },
                    )
                )
            }
            return
        }
        val msg = if (block) {
            "${device.displayName} blocked from WiFi"
        } else {
            "${device.displayName} allowed on WiFi"
        }
        applyWifiChanges(listOf(device.mac to block), msg)
    }

    fun toggleInternet(device: ResolvedDevice, block: Boolean) {
        val host = device.rawHostname.ifBlank { device.displayName }
        if (block && device.isSelf) {
            _ui.update {
                it.copy(
                    confirmPrompt = ConfirmPrompt(
                        eyebrow = "SELF LOCKOUT GUARD",
                        title = "Block this phone's internet?",
                        message = "${device.displayName} (${device.mac}) appears to be this phone. Blocking its internet keeps WiFi connected locally, but cuts web access.",
                        confirmLabel = "Block Internet",
                        onConfirm = {
                            applyInternetChanges(
                                listOf(Triple(device.mac, host, true)),
                                "${device.displayName} internet blocked"
                            )
                        },
                    )
                )
            }
            return
        }
        val msg = if (block) {
            "${device.displayName} internet blocked"
        } else {
            "${device.displayName} internet restored"
        }
        applyInternetChanges(listOf(Triple(device.mac, host, block)), msg)
    }

    fun toggleAllCamerasWifi(block: Boolean) {
        val cameras = _ui.value.dashboard?.devices?.filter { it.category == "camera" }.orEmpty()
        if (cameras.isEmpty()) return
        val changes = cameras.map { it.mac to block }
        val msg = if (block) {
            "Blocked ${cameras.size} camera(s) from WiFi"
        } else {
            "Allowed ${cameras.size} camera(s) on WiFi"
        }
        applyWifiChanges(changes, msg)
    }

    fun toggleAllCamerasNet(block: Boolean) {
        val cameras = _ui.value.dashboard?.devices?.filter { it.category == "camera" }.orEmpty()
        if (cameras.isEmpty()) return
        val changes = cameras.map { Triple(it.mac, it.rawHostname.ifBlank { it.displayName }, block) }
        val msg = if (block) {
            "Blocked internet for ${cameras.size} camera(s)"
        } else {
            "Restored internet for ${cameras.size} camera(s)"
        }
        applyInternetChanges(changes, msg)
    }

    fun addManualWifi(rawMac: String, onSuccess: () -> Unit = {}) {
        val mac = try {
            normalizeMac(rawMac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address")
            return
        }
        applyWifiChanges(listOf(mac to true), "Added $mac to WiFi blacklist", onSuccess)
    }

    fun unblockWifiMac(mac: String) {
        applyWifiChanges(listOf(mac to false), "Removed $mac from WiFi blacklist")
    }

    fun addManualInternet(rawMac: String, rawName: String, onSuccess: () -> Unit = {}) {
        val mac = try {
            normalizeMac(rawMac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address")
            return
        }
        val host = sanitizeHostname(rawName, mac)
        applyInternetChanges(listOf(Triple(mac, host, true)), "Added $mac to Internet blacklist", onSuccess)
    }

    fun unblockInternetMac(mac: String, hostname: String) {
        applyInternetChanges(listOf(Triple(mac, hostname, false)), "Removed $mac from Internet blacklist")
    }

    fun saveNickname(mac: String, nickname: String) {
        val norm = try {
            normalizeMac(mac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address")
            return
        }
        val trimmed = nickname.trim()
        val updated = config.deviceNames.toMutableMap()
        if (trimmed.isEmpty()) {
            updated.remove(norm)
        } else {
            updated[norm] = trimmed
        }
        config = config.copy(deviceNames = updated)
        store.save(config)
        _ui.update { it.copy(renameTarget = null) }

        val currentRouter = _ui.value.dashboard?.router
        if (currentRouter != null) {
            viewModelScope.launch {
                val router = runCatching { client.getState() }.getOrDefault(currentRouter)
                val dashboard = buildDashboard(router, runDiscovery = false)
                _ui.update { it.copy(dashboard = dashboard) }
                showToast(if (trimmed.isEmpty()) "Nickname cleared" else "Renamed to $trimmed")
            }
        }
    }

    fun requestRestartWifi() {
        val current = _ui.value
        if (!current.connected || current.rebooting) return
        _ui.update {
            it.copy(
                confirmPrompt = ConfirmPrompt(
                    eyebrow = "ROUTER REBOOT",
                    title = "Restart DITO WiFi router?",
                    message = "This will reboot the router at ${current.routerUrl}. WiFi and internet will drop for about 30 to 90 seconds while it restarts, and this app will reconnect automatically.",
                    confirmLabel = "Restart WiFi",
                    onConfirm = { performRestartWifi() },
                )
            )
        }
    }

    private fun performRestartWifi() {
        if (_ui.value.rebooting) return
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    rebooting = true,
                    busy = true,
                    statusText = "Restarting router...",
                    errorText = null,
                )
            }
            try {
                client.rebootRouter()
                showToast("WiFi restart sent. Waiting for router to come back...")
                waitForRouterReconnect()
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        rebooting = false,
                        busy = false,
                        statusText = if (it.connected) "Connected" else "Disconnected",
                    )
                }
                showToast(e.message ?: "Failed to restart WiFi")
            }
        }
    }

    private suspend fun waitForRouterReconnect() {
        val maxAttempts = 30
        _ui.update { it.copy(statusText = "Rebooting WiFi (10s)...") }
        delay(10_000L)
        for (attempt in 1..maxAttempts) {
            _ui.update { it.copy(statusText = "Waiting for router ($attempt/$maxAttempts)...") }
            try {
                val router = client.getState()
                val dashboard = buildDashboard(router, runDiscovery = false)
                _ui.update {
                    it.copy(
                        connected = true,
                        rebooting = false,
                        busy = false,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(),
                    )
                }
                showToast("Router is back online.")
                return
            } catch (_: Exception) {
                if (attempt < maxAttempts) {
                    delay(4_000L)
                }
            }
        }
        _ui.update {
            it.copy(
                rebooting = false,
                busy = false,
                statusText = "Reconnect timed out",
            )
        }
        showToast("Router didn't respond yet. Tap Refresh or Reconnect once WiFi is back.")
    }

    private fun applyWifiChanges(
        changes: List<Pair<String, Boolean>>,
        successMessage: String,
        onSuccess: () -> Unit = {},
    ) {
        if (!_ui.value.connected || _ui.value.busy || _ui.value.rebooting) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, statusText = "Applying WiFi rule...") }
            try {
                val router = client.setWifiBlocks(changes)
                val dashboard = buildDashboard(router, runDiscovery = false)
                _ui.update {
                    it.copy(
                        busy = false,
                        dashboard = dashboard,
                        statusText = "Connected",
                    )
                }
                onSuccess()
                showToast(successMessage)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, statusText = "Connected") }
                showToast(e.message ?: "Failed to update WiFi blacklist")
            }
        }
    }

    private fun applyInternetChanges(
        changes: List<Triple<String, String, Boolean>>,
        successMessage: String,
        onSuccess: () -> Unit = {},
    ) {
        if (!_ui.value.connected || _ui.value.busy || _ui.value.rebooting) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, statusText = "Applying Net rule...") }
            try {
                val router = client.setInternetBlocks(changes)
                val dashboard = buildDashboard(router, runDiscovery = false)
                _ui.update {
                    it.copy(
                        busy = false,
                        dashboard = dashboard,
                        statusText = "Connected",
                    )
                }
                onSuccess()
                showToast(successMessage)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, statusText = "Connected") }
                showToast(e.message ?: "Failed to update Internet blacklist")
            }
        }
    }

    private suspend fun buildDashboard(
        router: DitoRouterState,
        runDiscovery: Boolean,
    ): DashboardData {
        val localIp = detectLocalIp()
        if (runDiscovery) {
            val ips = router.hosts.map { it.ip }
            val fresh = discoverLanNames(getApplication(), ips, localIp)
            lanCache.putAll(fresh)
        }

        val wifiSet = router.wifiBlacklist.map { it.uppercase() }.toSet()
        val netMap = mutableMapOf<String, String>()
        for (entry in router.internetBlacklist) {
            if (entry.enabled) {
                netMap[entry.mac.uppercase()] = entry.hostname
            }
        }

        val byMac = mutableMapOf<String, ResolvedDevice>()
        val cameraMacs = mutableListOf<String>()

        for (h in router.hosts) {
            val mac = h.mac.uppercase()
            val lan = lanCache[h.ip]
            val inferred = inferFromHostnameAndMac(h.hostname, mac)
            val category = lan?.category
                ?.takeIf { it != "device" || inferred.category == "device" }
                ?: inferred.category

            if (category == "camera" && mac !in cameraMacs) {
                cameraMacs.add(mac)
            }

            val custom = config.deviceNames[mac].orEmpty()
            val model = lan?.model?.takeIf { it.isNotEmpty() }
                ?: inferred.model
                ?: ""
            val autoName = lan?.friendlyName?.takeIf { it.isNotEmpty() }
                ?: inferred.friendlyName
                ?: ""

            byMac[mac] = ResolvedDevice(
                mac = mac,
                displayName = custom.ifEmpty { autoName },
                customName = custom,
                rawHostname = h.hostname,
                model = model,
                category = category,
                ip = h.ip,
                ssid = h.ssid,
                connType = h.connType,
                uptime = h.uptime,
                online = true,
                isSelf = localIp.isNotEmpty() && h.ip == localIp,
                wifiBlocked = router.wifiMode == "deny" && mac in wifiSet,
                internetBlocked = router.internetMode == "blacklist" && mac in netMap,
            )
        }

        val allBlockedMacs = (wifiSet + netMap.keys).sorted()
        for (mac in allBlockedMacs) {
            if (mac in byMac) continue
            val rawHost = netMap[mac].orEmpty()
            val inferred = inferFromHostnameAndMac(rawHost, mac)
            if (inferred.category == "camera" && mac !in cameraMacs) {
                cameraMacs.add(mac)
            }
            val custom = config.deviceNames[mac].orEmpty()
            byMac[mac] = ResolvedDevice(
                mac = mac,
                displayName = custom.ifEmpty { inferred.friendlyName.orEmpty() },
                customName = custom,
                rawHostname = rawHost,
                model = inferred.model.orEmpty(),
                category = inferred.category,
                ip = "",
                ssid = "",
                connType = "wifi",
                uptime = 0L,
                online = false,
                isSelf = false,
                wifiBlocked = router.wifiMode == "deny" && mac in wifiSet,
                internetBlocked = router.internetMode == "blacklist" && mac in netMap,
            )
        }

        cameraMacs.sort()

        val sorted = byMac.values.sortedWith(
            compareByDescending<ResolvedDevice> { it.online }
                .thenByDescending { it.category == "camera" }
                .thenByDescending { it.isSelf }
                .thenBy { it.ip }
                .thenBy { it.mac }
        )

        var unknownOnlineIdx = 0
        var unknownBlockedIdx = 0
        val resolved = sorted.map { device ->
            if (device.displayName.isNotEmpty()) {
                device
            } else {
                val fallback = when {
                    device.category == "camera" -> cameraSlotName(device.mac, cameraMacs)
                    device.online -> {
                        unknownOnlineIdx += 1
                        "Unknown Device $unknownOnlineIdx"
                    }
                    else -> {
                        unknownBlockedIdx += 1
                        "Blocked Device $unknownBlockedIdx"
                    }
                }
                device.copy(displayName = fallback)
            }
        }

        return DashboardData(router = router, devices = resolved)
    }

    private fun startAutoRefreshLoop() {
        autoJob?.cancel()
        autoJob = viewModelScope.launch {
            while (true) {
                delay(10_000L)
                val s = _ui.value
                if (s.autoRefresh && s.connected && s.view != DitoView.LOGIN && !s.busy && !s.rebooting) {
                    refresh(manual = false, rescanNames = false)
                }
            }
        }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        _ui.update { it.copy(toastText = message) }
        toastJob = viewModelScope.launch {
            delay(3_200L)
            _ui.update { if (it.toastText == message) it.copy(toastText = null) else it }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoJob?.cancel()
        toastJob?.cancel()
    }
}
