package com.future.vpn.vpn

import android.content.Context
import android.util.Log
import hev.htproxy.TProxyService
import java.io.File

class TunBridge(private val context: Context) {
    private var worker: Thread? = null

    fun start(tunFd: Int, socksPort: Int, mtu: Int = 8500) {
        stop()
        val config = File(context.filesDir, "hev-socks5-tunnel.yaml")
        config.writeText(
            """
            tunnel:
              mtu: $mtu
              ipv4: 198.18.0.1
            socks5:
              port: $socksPort
              address: 127.0.0.1
              udp: 'udp'
            misc:
              task-stack-size: 20480
              connect-timeout: 5000
              tcp-read-write-timeout: 60000
              udp-read-write-timeout: 60000
              log-level: warn
            """.trimIndent(),
        )
        worker = Thread({
            try {
                val ok = TProxyService.TProxyStartService(config.absolutePath, tunFd)
                Log.i(TAG, "tun bridge stopped, ok=$ok")
            } catch (e: Throwable) {
                Log.e(TAG, "tun bridge failed", e)
            }
        }, "future-tun").also { it.start() }
    }

    fun stop() {
        try {
            TProxyService.TProxyStopService()
        } catch (_: Throwable) {
        }
        worker = null
    }

    companion object {
        private const val TAG = "FutureTun"
    }
}
