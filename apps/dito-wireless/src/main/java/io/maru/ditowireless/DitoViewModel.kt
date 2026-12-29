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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class DitoView(val label: String) {
    DEVICES("Devices"),
    LOGIN("Login"),
}

enum class DeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    WIFI_BLOCKED("WiFi"),
    INTERNET_BLOCKED("Net"),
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
    val reachable: Boolean = false,
    val busy: Boolean = false,
    val scanningNames: Boolean = false,
    val rebooting: Boolean = false,
    val statusText: String = "Offline",
    val errorText: String? = null,
    val toastText: String? = null,
    val toastIsError: Boolean = false,
    val dashboard: DashboardData? = null,
    val renameTarget: ResolvedDevice? = null,
    val confirmPrompt: ConfirmPrompt? = null,
    val localIp: String = "",
)

private fun pickRicherCategory(primary: String?, secondary: String?, fallback: String?): String {
    for (c in listOf(primary, secondary, fallback)) {
        if (!c.isNullOrBlank() && c != "device") return c
    }
    return "device"
}

class DitoViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ConfigStore(application)
    private val initialConfig = store.load()
    private val client = DitoClient(initialConfig.routerUrl)
    private val stateMutex = Mutex()

    private var config: DitoConfig = initialConfig
    private val lanCache = mutableMapOf<String, DiscoveredDeviceInfo>()
    private var autoJob: Job? = null
    private var toastJob: Job? = null
    private var refreshingBackground = false
    private var refreshFailCount = 0

    private val _ui = MutableStateFlow(
        DitoUiState(
            routerUrl = initialConfig.routerUrl,
            username = initialConfig.username,
            password = initialConfig.password,
            rememberCredentials = initialConfig.rememberCredentials,
            localIp = detectLocalIp(initialConfig.routerUrl),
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

    fun dismissToast() {
        _ui.update { it.copy(toastText = null, toastIsError = false) }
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
        val cleanUrl = normalizeRouterUrl(url)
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
                stateMutex.withLock {
                    config = config.copy(
                        routerUrl = cleanUrl,
                        username = cleanUser,
                        password = if (remember) cleanPass else "",
                        rememberCredentials = remember,
                    )
                    store.save(config)
                }
                val dashboard = buildDashboard(router, runDiscovery = true)
                refreshFailCount = 0
                _ui.update {
                    it.copy(
                        routerUrl = cleanUrl,
                        username = cleanUser,
                        connected = true,
                        reachable = true,
                        busy = false,
                        view = DitoView.DEVICES,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(cleanUrl),
                    )
                }
                showToast("Connected")
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        busy = false,
                        connected = false,
                        reachable = false,
                        view = DitoView.LOGIN,
                        statusText = "Login Failed",
                        errorText = e.message ?: "Failed to connect to DITO router",
                    )
                }
            }
        }
    }

    fun refresh(manual: Boolean = false, rescanNames: Boolean = false) {
        val current = _ui.value
        if (!current.connected || current.busy || current.rebooting || refreshingBackground) return

        viewModelScope.launch {
            if (manual || rescanNames) {
                _ui.update {
                    it.copy(
                        busy = true,
                        scanningNames = rescanNames,
                        statusText = if (rescanNames) "Scanning LAN..." else "Refreshing...",
                    )
                }
            } else {
                refreshingBackground = true
            }
            try {
                val router = client.getState()
                val dashboard = buildDashboard(router, runDiscovery = rescanNames)
                refreshFailCount = 0
                _ui.update {
                    it.copy(
                        busy = false,
                        scanningNames = false,
                        reachable = true,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(router.routerUrl),
                    )
                }
                if (rescanNames) {
                    showToast("Names refreshed")
                } else if (manual) {
                    showToast("Refreshed")
                }
            } catch (e: Exception) {
                refreshFailCount += 1
                val offlineNow = manual || rescanNames || refreshFailCount >= 2
                _ui.update {
                    it.copy(
                        busy = false,
                        scanningNames = false,
                        reachable = if (offlineNow) false else it.reachable,
                        statusText = if (offlineNow) "Offline" else it.statusText,
                    )
                }
                if (manual || rescanNames) {
                    showToast(e.message ?: "Refresh failed", isError = true)
                }
            } finally {
                refreshingBackground = false
            }
        }
    }

    fun toggleWifi(device: ResolvedDevice, block: Boolean) {
        if (block && device.isSelf) {
            _ui.update {
                it.copy(
                    confirmPrompt = ConfirmPrompt(
                        eyebrow = "SELF LOCKOUT",
                        title = "Block this phone?",
                        message = "This will disconnect your phone from WiFi immediately.",
                        confirmLabel = "Block",
                        onConfirm = { applyWifiChanges(listOf(device.mac to true), "WiFi blocked") },
                    )
                )
            }
            return
        }
        val msg = if (block) "WiFi blocked" else "WiFi allowed"
        applyWifiChanges(listOf(device.mac to block), msg)
    }

    fun toggleInternet(device: ResolvedDevice, block: Boolean) {
        val host = device.customName.ifBlank { device.displayName }.ifBlank { device.rawHostname }
        if (block && device.isSelf) {
            _ui.update {
                it.copy(
                    confirmPrompt = ConfirmPrompt(
                        eyebrow = "SELF LOCKOUT",
                        title = "Block this phone's internet?",
                        message = "This will cut internet access on your phone.",
                        confirmLabel = "Block",
                        onConfirm = {
                            applyInternetChanges(
                                listOf(Triple(device.mac, host, true)),
                                "Internet blocked"
                            )
                        },
                    )
                )
            }
            return
        }
        val msg = if (block) "Internet blocked" else "Internet allowed"
        applyInternetChanges(listOf(Triple(device.mac, host, block)), msg)
    }

    fun toggleAllCamerasWifi(block: Boolean) {
        val cameras = _ui.value.dashboard?.devices?.filter { it.category == "camera" }.orEmpty()
        if (cameras.isEmpty()) return
        val changes = cameras.map { it.mac to block }
        val msg = if (block) "Cameras WiFi blocked" else "Cameras WiFi allowed"
        applyWifiChanges(changes, msg)
    }

    fun toggleAllCamerasNet(block: Boolean) {
        val cameras = _ui.value.dashboard?.devices?.filter { it.category == "camera" }.orEmpty()
        if (cameras.isEmpty()) return
        val changes = cameras.map {
            val host = it.customName.ifBlank { it.displayName }.ifBlank { it.rawHostname }
            Triple(it.mac, host, block)
        }
        val msg = if (block) "Cameras net blocked" else "Cameras net allowed"
        applyInternetChanges(changes, msg)
    }

    fun addManualWifi(rawMac: String, rawLabel: String = "", onSuccess: () -> Unit = {}) {
        val mac = try {
            normalizeMac(rawMac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address", isError = true)
            return
        }
        val label = rawLabel.trim()
        applyWifiChanges(
            changes = listOf(mac to true),
            successMessage = "WiFi blocked",
            labelToSave = if (label.isNotEmpty() && !isPlaceholderName(label, mac)) mac to label else null,
            onSuccess = onSuccess,
        )
    }

    fun addManualInternet(rawMac: String, rawName: String, onSuccess: () -> Unit = {}) {
        val mac = try {
            normalizeMac(rawMac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address", isError = true)
            return
        }
        val label = rawName.trim()
        val host = sanitizeHostname(label, mac)
        applyInternetChanges(
            changes = listOf(Triple(mac, host, true)),
            successMessage = "Internet blocked",
            labelToSave = if (label.isNotEmpty() && !isPlaceholderName(label, mac)) mac to label else null,
            onSuccess = onSuccess,
        )
    }

    fun saveNickname(mac: String, nickname: String) {
        val norm = try {
            normalizeMac(mac)
        } catch (e: Exception) {
            showToast(e.message ?: "Invalid MAC address", isError = true)
            return
        }
        val trimmed = nickname.trim()
        _ui.update { it.copy(renameTarget = null) }

        viewModelScope.launch {
            stateMutex.withLock {
                val updated = config.deviceNames.toMutableMap()
                if (trimmed.isEmpty()) {
                    updated.remove(norm)
                } else {
                    updated[norm] = trimmed
                }
                config = config.copy(deviceNames = updated)
                store.save(config)
            }
            val currentRouter = _ui.value.dashboard?.router
            if (currentRouter != null) {
                val router = runCatching { client.getState() }.getOrDefault(currentRouter)
                val dashboard = buildDashboard(router, runDiscovery = false)
                _ui.update { it.copy(dashboard = dashboard) }
            }
            showToast(if (trimmed.isEmpty()) "Nickname cleared" else "Renamed to $trimmed")
        }
    }

    fun requestRestartWifi() {
        val current = _ui.value
        if (!current.connected || current.rebooting) return
        _ui.update {
            it.copy(
                confirmPrompt = ConfirmPrompt(
                    eyebrow = "ROUTER",
                    title = "Restart WiFi?",
                    message = "Reboot ${current.routerUrl} now? Devices will reconnect in about 30 to 60 seconds.",
                    confirmLabel = "Restart",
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
                    statusText = "Restarting...",
                    errorText = null,
                )
            }
            try {
                client.rebootRouter()
                showToast("Restarting...")
                waitForRouterReconnect()
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        rebooting = false,
                        busy = false,
                        statusText = if (it.connected) "Connected" else "Offline",
                    )
                }
                showToast(e.message ?: "Failed to restart WiFi", isError = true)
            }
        }
    }

    private suspend fun waitForRouterReconnect() {
        val maxAttempts = 30
        delay(10_000L)
        for (attempt in 1..maxAttempts) {
            _ui.update { it.copy(statusText = "Rebooting...") }
            try {
                val router = client.getState()
                val dashboard = buildDashboard(router, runDiscovery = false)
                refreshFailCount = 0
                _ui.update {
                    it.copy(
                        connected = true,
                        reachable = true,
                        rebooting = false,
                        busy = false,
                        dashboard = dashboard,
                        statusText = "Connected",
                        errorText = null,
                        localIp = detectLocalIp(router.routerUrl),
                    )
                }
                showToast("Back online")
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
                reachable = false,
                statusText = "Offline",
            )
        }
        showToast("Reconnect timed out", isError = true)
    }

    private fun applyWifiChanges(
        changes: List<Pair<String, Boolean>>,
        successMessage: String,
        labelToSave: Pair<String, String>? = null,
        onSuccess: () -> Unit = {},
    ) {
        if (!_ui.value.connected || _ui.value.busy || _ui.value.rebooting) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, statusText = "Applying WiFi rule...") }
            try {
                if (labelToSave != null) {
                    stateMutex.withLock {
                        val updated = config.deviceNames.toMutableMap()
                        updated[labelToSave.first] = labelToSave.second
                        config = config.copy(deviceNames = updated)
                        store.save(config)
                    }
                }
                val router = client.setWifiBlocks(changes)
                val dashboard = buildDashboard(router, runDiscovery = false)
                refreshFailCount = 0
                _ui.update {
                    it.copy(
                        busy = false,
                        reachable = true,
                        dashboard = dashboard,
                        statusText = "Connected",
                    )
                }
                onSuccess()
                showToast(successMessage)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, statusText = "Connected") }
                showToast(e.message ?: "Failed to update WiFi blacklist", isError = true)
            }
        }
    }

    private fun applyInternetChanges(
        changes: List<Triple<String, String, Boolean>>,
        successMessage: String,
        labelToSave: Pair<String, String>? = null,
        onSuccess: () -> Unit = {},
    ) {
        if (!_ui.value.connected || _ui.value.busy || _ui.value.rebooting) return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, statusText = "Applying Net rule...") }
            try {
                if (labelToSave != null) {
                    stateMutex.withLock {
                        val updated = config.deviceNames.toMutableMap()
                        updated[labelToSave.first] = labelToSave.second
                        config = config.copy(deviceNames = updated)
                        store.save(config)
                    }
                }
                val localIp = detectLocalIp(_ui.value.routerUrl)
                val outcome = client.setInternetBlocks(changes, selfIp = localIp)
                val dashboard = buildDashboard(outcome.state, runDiscovery = false)
                refreshFailCount = 0
                _ui.update {
                    it.copy(
                        busy = false,
                        reachable = true,
                        dashboard = dashboard,
                        statusText = "Connected",
                        localIp = localIp,
                    )
                }
                onSuccess()
                val blockingAny = changes.any { it.third }
                val noticeMsg = outcome.notice?.takeIf { it.isNotBlank() }
                val finalMsg = when {
                    noticeMsg != null -> noticeMsg
                    blockingAny && outcome.sessionsReset -> "$successMessage (sessions reset)"
                    else -> successMessage
                }
                showToast(finalMsg)
            } catch (e: Exception) {
                _ui.update { it.copy(busy = false, statusText = "Connected") }
                showToast(e.message ?: "Failed to update Internet blacklist", isError = true)
            }
        }
    }

    private suspend fun buildDashboard(
        router: DitoRouterState,
        runDiscovery: Boolean,
    ): DashboardData {
        val localIp = detectLocalIp(router.routerUrl)
        if (runDiscovery) {
            val ips = router.hosts.map { it.ip }
            val fresh = discoverLanNames(getApplication(), ips, localIp)
            stateMutex.withLock {
                lanCache.putAll(fresh)
            }
        }

        val (lanSnapshot, cfgSnapshot) = stateMutex.withLock {
            lanCache.toMap() to config
        }

        // Active blacklists strictly respect router mode flags
        val wifiSet = activeWifiBlacklist(router).toSet()
        val netMap = mutableMapOf<String, String>()
        if (router.internetMode == "blacklist") {
            for (entry in router.internetBlacklist) {
                if (entry.enabled) {
                    netMap[entry.mac.uppercase()] = entry.hostname
                }
            }
        }

        val byMac = mutableMapOf<String, ResolvedDevice>()
        val cameraMacs = mutableListOf<String>()
        val updatedKnown = cfgSnapshot.knownDevices.toMutableMap()
        var knownChanged = false
        val seenNow = System.currentTimeMillis() / 1000L

        for (h in router.hosts) {
            val mac = h.mac.uppercase()
            val lan = lanSnapshot[h.ip]
            val prevKnown = cfgSnapshot.knownDevices[mac]
            val inferred = inferFromHostnameAndMac(h.hostname, mac)
            val isSelf = localIp.isNotEmpty() && h.ip == localIp

            val category = pickRicherCategory(lan?.category, inferred.category, prevKnown?.category)
            if (category == "camera" && mac !in cameraMacs) {
                cameraMacs.add(mac)
            }

            val custom = cfgSnapshot.deviceNames[mac].orEmpty()
            val model = lan?.model?.takeIf { it.isNotEmpty() }
                ?: inferred.model
                ?: prevKnown?.model?.takeIf { it.isNotEmpty() }
                ?: ""

            // On Android, if this phone already reports a real hostname (e.g. "Nanami-Phone"),
            // prefer it over generic Build.MODEL while still keeping Build.MODEL as the model tag.
            val inferredClean = inferred.friendlyName?.takeIf { !isPlaceholderName(it, mac) }
            val lanClean = lan?.friendlyName?.takeIf { !isPlaceholderName(it, mac) }
            val savedClean = prevKnown?.displayName?.takeIf { !isPlaceholderName(it, mac) }
            val autoName = if (isSelf && inferredClean != null) {
                inferredClean
            } else {
                lanClean ?: inferredClean ?: savedClean ?: ""
            }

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
                isSelf = isSelf,
                wifiBlocked = mac in wifiSet,
                internetBlocked = mac in netMap,
            )
        }

        val allBlockedMacs = (wifiSet + netMap.keys).sorted()
        for (mac in allBlockedMacs) {
            if (mac in byMac) continue
            val prevKnown = cfgSnapshot.knownDevices[mac]
            val netHost = netMap[mac].orEmpty()
            val effectiveRaw = if (!isPlaceholderName(netHost, mac)) {
                netHost
            } else {
                prevKnown?.rawHostname?.ifBlank { netHost } ?: netHost
            }
            val inferred = inferFromHostnameAndMac(effectiveRaw, mac)
            val category = pickRicherCategory(prevKnown?.category, inferred.category, "device")
            if (category == "camera" && mac !in cameraMacs) {
                cameraMacs.add(mac)
            }

            val custom = cfgSnapshot.deviceNames[mac].orEmpty()
            val savedName = prevKnown?.displayName?.takeIf { !isPlaceholderName(it, mac) }
            val inferredClean = inferred.friendlyName?.takeIf { !isPlaceholderName(it, mac) }
            val netFallback = netHost.takeIf { !isPlaceholderName(it, mac) }

            val displayName = custom.ifEmpty {
                savedName ?: inferredClean ?: netFallback ?: ""
            }
            val model = prevKnown?.model?.takeIf { it.isNotEmpty() }
                ?: inferred.model
                ?: ""

            byMac[mac] = ResolvedDevice(
                mac = mac,
                displayName = displayName,
                customName = custom,
                rawHostname = effectiveRaw,
                model = model,
                category = category,
                ip = "",
                ssid = prevKnown?.lastSsid.orEmpty(),
                connType = "wifi",
                uptime = 0L,
                online = false,
                isSelf = false,
                wifiBlocked = mac in wifiSet,
                internetBlocked = mac in netMap,
            )
        }

        cameraMacs.sort()

        val sorted = byMac.values.sortedWith(
            compareByDescending<ResolvedDevice> { it.online }
                .thenByDescending { it.category == "camera" }
                .thenByDescending { it.isSelf }
                .thenBy { ipv4SortKey(it.ip) }
                .thenBy { it.mac }
        )

        var unknownOnlineIdx = 0
        var unknownBlockedIdx = 0
        val resolved = sorted.map { device ->
            val finalDevice = if (device.displayName.isNotEmpty()) {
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

            // Persist meaningful identity for online devices so names/icons survive blocking!
            if (finalDevice.online) {
                val prev = updatedKnown[finalDevice.mac]
                val bestPersistName = when {
                    finalDevice.customName.isNotEmpty() -> finalDevice.customName
                    !isPlaceholderName(finalDevice.displayName, finalDevice.mac) -> finalDevice.displayName
                    else -> prev?.displayName.orEmpty()
                }
                val bestRaw = if (!isPlaceholderName(finalDevice.rawHostname, finalDevice.mac)) {
                    finalDevice.rawHostname
                } else {
                    prev?.rawHostname.orEmpty()
                }
                val candidate = KnownDevice(
                    displayName = bestPersistName,
                    rawHostname = bestRaw,
                    model = finalDevice.model,
                    category = finalDevice.category,
                    lastIp = finalDevice.ip,
                    lastSsid = finalDevice.ssid,
                    lastSeen = prev?.lastSeen ?: seenNow,
                )
                val meaningfulDiff = if (prev == null) {
                    candidate.displayName.isNotEmpty() ||
                        candidate.rawHostname.isNotEmpty() ||
                        candidate.model.isNotEmpty() ||
                        candidate.category != "device"
                } else {
                    prev.displayName != candidate.displayName ||
                        prev.rawHostname != candidate.rawHostname ||
                        prev.model != candidate.model ||
                        prev.category != candidate.category ||
                        prev.lastIp != candidate.lastIp ||
                        prev.lastSsid != candidate.lastSsid
                }
                if (meaningfulDiff) {
                    updatedKnown[finalDevice.mac] = candidate.copy(lastSeen = seenNow)
                    knownChanged = true
                }
            }

            finalDevice
        }

        if (knownChanged) {
            stateMutex.withLock {
                val merged = config.knownDevices.toMutableMap()
                merged.putAll(updatedKnown)
                config = config.copy(knownDevices = merged)
                store.save(config)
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
                if (s.connected && s.view != DitoView.LOGIN && !s.busy && !s.rebooting && !refreshingBackground) {
                    refresh(manual = false, rescanNames = false)
                }
            }
        }
    }

    private fun showToast(message: String, isError: Boolean = false) {
        toastJob?.cancel()
        _ui.update { it.copy(toastText = message, toastIsError = isError) }
        toastJob = viewModelScope.launch {
            delay(if (isError) 4_500L else 3_200L)
            _ui.update {
                if (it.toastText == message) it.copy(toastText = null, toastIsError = false) else it
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoJob?.cancel()
        toastJob?.cancel()
    }
}
