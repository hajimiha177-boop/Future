package com.future.vpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.future.vpn.MainActivity
import com.future.vpn.R
import com.future.vpn.core.ClashApiClient
import com.future.vpn.core.ClashConfigFactory
import com.future.vpn.core.ClashMode
import com.future.vpn.core.VpnStatus
import com.future.vpn.data.AppPreferences
import com.future.vpn.data.ProfileRepository
import kotlin.concurrent.thread

class FutureVpnService : VpnService() {
    private var tunFd: ParcelFileDescriptor? = null
    private lateinit var core: ClashCoreManager
    private lateinit var tunBridge: TunBridge
    private lateinit var prefs: AppPreferences
    private lateinit var profiles: ProfileRepository
    private var supervisor: Thread? = null

    override fun onCreate() {
        super.onCreate()
        core = ClashCoreManager(this)
        tunBridge = TunBridge(this)
        prefs = AppPreferences(this)
        profiles = ProfileRepository(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                thread { reloadCore() }
                return START_STICKY
            }
            else -> {
                startForegroundInternal(connecting = true)
                thread { startTunnel() }
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    @Synchronized
    private fun startTunnel() {
        try {
            VpnRuntime.setStatus(VpnStatus.CONNECTING, "正在启动 Clash 内核")
            val secret = prefs.apiSecret
            VpnRuntime.apiSecret = secret
            VpnRuntime.mode = prefs.mode
            val yaml = profiles.readYaml(prefs.activeProfileId)
            core.writeRuntimeConfig(yaml, secret, prefs.mode)
            core.start()
            if (!core.waitUntilReady(secret)) {
                throw IllegalStateException("Clash 内核启动超时")
            }

            val builder = Builder()
                .setSession("Future")
                .setMtu(8500)
                .addAddress("198.18.0.1", 30)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("198.18.0.2")
                .addDnsServer("8.8.8.8")
                .setBlocking(false)
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            tunFd = builder.establish() ?: throw IllegalStateException("无法建立 VPN 接口")
            val fd = tunFd!!.fd
            tunBridge.start(fd, ClashConfigFactory.MIXED_PORT)

            prefs.selectedNode?.let { node ->
                try {
                    val api = ClashApiClient(secret = secret)
                    val snapshot = api.getProxies()
                    snapshot.primaryGroup?.let { group ->
                        if (snapshot.nodes.any { it.name == node }) {
                            api.selectProxy(group, node)
                        }
                    }
                } catch (_: Exception) {
                }
            }

            refreshSnapshot()
            VpnRuntime.setStatus(VpnStatus.CONNECTED, "已连接 · Clash 内核")
            startForegroundInternal(connecting = false)
            startSupervisor()
        } catch (e: Exception) {
            Log.e(TAG, "start failed", e)
            VpnRuntime.setStatus(VpnStatus.DISCONNECTED, e.message ?: "连接失败")
            stopTunnel()
            stopSelf()
        }
    }

    private fun reloadCore() {
        if (VpnRuntime.status.value != VpnStatus.CONNECTED) return
        try {
            val secret = prefs.apiSecret
            val yaml = profiles.readYaml(prefs.activeProfileId)
            core.writeRuntimeConfig(yaml, secret, prefs.mode)
            core.start()
            core.waitUntilReady(secret)
            refreshSnapshot()
        } catch (e: Exception) {
            VpnRuntime.setStatus(VpnStatus.CONNECTED, e.message)
        }
    }

    private fun refreshSnapshot() {
        try {
            val api = ClashApiClient(secret = prefs.apiSecret)
            VpnRuntime.setSnapshot(api.getProxies())
        } catch (_: Exception) {
        }
    }

    private fun startSupervisor() {
        supervisor?.interrupt()
        supervisor = thread(name = "clash-supervisor") {
            while (!Thread.currentThread().isInterrupted && VpnRuntime.status.value == VpnStatus.CONNECTED) {
                try {
                    Thread.sleep(2500)
                    if (!core.isAlive()) {
                        Log.w(TAG, "mihomo exited, restarting")
                        core.start()
                        core.waitUntilReady(prefs.apiSecret, 8000)
                    }
                } catch (_: InterruptedException) {
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "supervisor", e)
                }
            }
        }
    }

    @Synchronized
    private fun stopTunnel() {
        VpnRuntime.setStatus(VpnStatus.STOPPING)
        supervisor?.interrupt()
        supervisor = null
        tunBridge.stop()
        try {
            tunFd?.close()
        } catch (_: Exception) {
        }
        tunFd = null
        core.stop()
        VpnRuntime.setSnapshot(null)
        VpnRuntime.setStatus(VpnStatus.DISCONNECTED, "未连接")
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun startForegroundInternal(connecting: Boolean) {
        val notification = buildNotification(connecting)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(connecting: Boolean): Notification {
        val launch = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, FutureVpnService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (connecting) "连接中..." else "已连接 · Clash 内核"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_future)
            .setContentTitle("Future")
            .setContentText(text)
            .setContentIntent(launch)
            .setOngoing(true)
            .addAction(0, "断开", stop)
            .setColor(0xFF22D3EE.toInt())
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.vpn_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_CONNECT = "com.future.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.future.vpn.DISCONNECT"
        const val ACTION_RELOAD = "com.future.vpn.RELOAD"
        private const val CHANNEL_ID = "future_vpn"
        private const val NOTIFICATION_ID = 177
        private const val TAG = "FutureVpnService"
    }
}
