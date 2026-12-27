package io.maru.lastnotif.desktop

import com.sun.net.httpserver.HttpServer
import io.maru.lastnotif.LastFmScrobbler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.InetSocketAddress
import java.net.URLDecoder

/**
 * Localhost OAuth callback server (127.0.0.1:48123) matching public/lastnotif-auth.html
 * for zero-click Last.fm authentication on Windows KMP Desktop.
 */
class DesktopAuthServer(
    private val scope: CoroutineScope,
    private val onAuthenticated: (username: String, sessionKey: String) -> Unit
) {
    private var server: HttpServer? = null

    fun start() {
        runCatching {
            val srv = HttpServer.create(InetSocketAddress("127.0.0.1", 48123), 0)
            srv.createContext("/auth") { exchange ->
                exchange.responseHeaders.add("Access-Control-Allow-Origin", "*")
                exchange.responseHeaders.add("Access-Control-Allow-Methods", "GET, OPTIONS")
                exchange.responseHeaders.add("Access-Control-Allow-Headers", "*")

                if (exchange.requestMethod.equals("OPTIONS", ignoreCase = true)) {
                    exchange.sendResponseHeaders(204, -1)
                    exchange.close()
                    return@createContext
                }

                val query = exchange.requestURI.rawQuery.orEmpty()
                val token = query.split('&')
                    .mapNotNull { part ->
                        val eq = part.indexOf('=')
                        if (eq <= 0) null
                        else part.substring(0, eq) to URLDecoder.decode(part.substring(eq + 1), "UTF-8")
                    }
                    .firstOrNull { it.first == "token" }
                    ?.second
                    ?.trim()
                    .orEmpty()

                if (token.isNotEmpty()) {
                    val body = "{\"status\":\"ok\"}".toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }

                    scope.launch(Dispatchers.IO) {
                        val session = LastFmScrobbler.getMobileSession(token)
                        if (session != null) {
                            onAuthenticated(session.username, session.key)
                        }
                    }
                } else {
                    val body = "{\"error\":\"missing_token\"}".toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(400, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
            srv.executor = null
            srv.start()
            server = srv
        }.onFailure {
            System.err.println("[DesktopAuthServer] Could not bind 127.0.0.1:48123: ${it.message}")
        }
    }

    fun stop() {
        runCatching { server?.stop(0) }
        server = null
    }
}
