package android.net

import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

class Uri private constructor(private val raw: String) {
    private fun parsedUri(): URI? =
        runCatching { URI(raw) }.getOrNull() ?: runCatching {
            val sanitized = raw
                .replace(" ", "%20")
                .replace("[", "%5B")
                .replace("]", "%5D")
                .replace("|", "%7C")
                .replace("^", "%5E")
                .replace("{", "%7B")
                .replace("}", "%7D")
            URI(sanitized)
        }.getOrNull()

    val scheme: String?
        get() = parsedUri()?.scheme ?: run {
            val idx = raw.indexOf(':')
            if (idx > 0) raw.substring(0, idx).takeIf { it.all { c -> c.isLetterOrDigit() || c in "+.-" } } else null
        }

    val host: String?
        get() = parsedUri()?.host ?: run {
            val after = raw.substringAfter("://", "")
            if (after.isBlank()) null
            else after.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').takeIf { it.isNotBlank() }
        }

    val path: String?
        get() = runCatching {
            val uri = parsedUri()
            if (raw.startsWith("file:", ignoreCase = true) && uri != null) File(uri).absolutePath
            else uri?.path ?: raw.substringAfter("://", raw).substringAfter('/', "").let { if (it.isEmpty()) null else "/${it.substringBefore('?').substringBefore('#')}" }
        }.getOrNull()

    val lastPathSegment: String?
        get() = path?.substringAfterLast('/')?.substringAfterLast('\\')

    fun getQueryParameter(key: String): String? {
        val query = parsedUri()?.rawQuery ?: raw.substringAfter('?', "").substringBefore('#')
        if (query.isBlank()) return null
        for (pair in query.split('&')) {
            val idx = pair.indexOf('=')
            val k = if (idx >= 0) pair.substring(0, idx) else pair
            if (runCatching { URLDecoder.decode(k, "UTF-8") }.getOrDefault(k) == key) {
                val v = if (idx >= 0) pair.substring(idx + 1) else ""
                return runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)
            }
        }
        return null
    }

    fun buildUpon(): Builder = Builder(raw)

    class Builder(private val baseUrl: String) {
        private val extraParams = mutableListOf<Pair<String, String>>()

        fun appendQueryParameter(key: String, value: String): Builder = apply {
            extraParams += key to value
        }

        fun build(): Uri {
            if (extraParams.isEmpty()) return Uri(baseUrl)
            val beforeHash = baseUrl.substringBefore('#')
            val hash = if ('#' in baseUrl) "#" + baseUrl.substringAfter('#') else ""
            val sep = if ('?' in beforeHash) "&" else "?"
            val encoded = extraParams.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            return Uri("$beforeHash$sep$encoded$hash")
        }
    }

    override fun toString(): String = raw

    override fun equals(other: Any?): Boolean = other is Uri && other.raw == raw
    override fun hashCode(): Int = raw.hashCode()

    companion object {
        fun parse(uriString: String): Uri = Uri(uriString)
        fun fromFile(file: File): Uri = Uri(file.toURI().toString())
    }
}

class Network

class NetworkCapabilities(
    private val hasInternet: Boolean = true
) {
    fun hasCapability(cap: Int): Boolean = hasInternet

    companion object {
        const val NET_CAPABILITY_INTERNET = 12
        const val NET_CAPABILITY_VALIDATED = 16
        const val TRANSPORT_WIFI = 1
        const val TRANSPORT_CELLULAR = 0
        const val TRANSPORT_ETHERNET = 3
    }
}

class NetworkRequest private constructor() {
    class Builder {
        fun addCapability(cap: Int): Builder = this
        fun build(): NetworkRequest = NetworkRequest()
    }
}

class ConnectivityManager {
    val activeNetwork: Network? = Network()

    fun getNetworkCapabilities(network: Network?): NetworkCapabilities? =
        NetworkCapabilities(hasInternet = true)

    fun registerNetworkCallback(request: NetworkRequest, callback: NetworkCallback) {}
    fun unregisterNetworkCallback(callback: NetworkCallback) {}

    open class NetworkCallback {
        open fun onAvailable(network: Network) {}
        open fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {}
        open fun onLost(network: Network) {}
    }
}
