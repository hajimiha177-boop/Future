package com.future.vpn.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.system.measureTimeMillis

class LatencyTester(
    private val clashApi: ClashApiClient?,
    private val coreRunning: Boolean,
) {
    suspend fun testAll(nodes: List<ProxyNode>): List<ProxyNode> = coroutineScope {
        nodes.map { node ->
            async { node.copy(delayMs = testOne(node)) }
        }.awaitAll()
    }

    suspend fun testOne(node: ProxyNode): Int = withContext(Dispatchers.IO) {
        if (coreRunning && clashApi != null) {
            try {
                return@withContext clashApi.testDelay(node.name)
            } catch (_: Exception) {
                // fall through to TCP/HTTP fallback
            }
        }
        fallback(node)
    }

    private fun fallback(node: ProxyNode): Int {
        val host = node.server
        val port = node.port
        if (!host.isNullOrBlank() && port != null && port > 0) {
            tcpDelay(host, port)?.let { return it }
        }
        httpDelay("https://www.gstatic.com/generate_204")?.let { return it }
        tcpDelay("1.1.1.1", 443)?.let { return it }
        return -1
    }

    private fun tcpDelay(host: String, port: Int, timeoutMs: Int = 4000): Int? {
        return try {
            var elapsed = 0L
            Socket().use { socket ->
                elapsed = measureTimeMillis {
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                }
            }
            elapsed.toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            null
        }
    }

    private fun httpDelay(url: String, timeoutMs: Int = 4000): Int? {
        return try {
            var code = -1
            val elapsed = measureTimeMillis {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = timeoutMs
                    readTimeout = timeoutMs
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Future/1.0")
                }
                code = conn.responseCode
                conn.disconnect()
            }
            if (code in 200..399) elapsed.toInt().coerceAtLeast(1) else null
        } catch (_: Exception) {
            null
        }
    }
}
