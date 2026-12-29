package com.future.vpn

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.future.vpn.core.VpnStatus
import com.future.vpn.ui.FutureRoot
import com.future.vpn.ui.FutureViewModel
import com.future.vpn.ui.theme.FutureTheme
import com.future.vpn.vpn.FutureVpnService
import com.future.vpn.vpn.VpnRuntime

class MainActivity : ComponentActivity() {
    private val viewModel: FutureViewModel by viewModels()

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            startVpn()
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        maybeAskNotificationPermission()
        setContent {
            FutureTheme {
                FutureRoot(
                    viewModel = viewModel,
                    onToggleConnect = { toggleConnect() },
                )
            }
        }
    }

    private fun toggleConnect() {
        when (VpnRuntime.status.value) {
            VpnStatus.CONNECTED, VpnStatus.CONNECTING -> stopVpn()
            else -> prepareAndStart()
        }
    }

    private fun prepareAndStart() {
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            vpnPermission.launch(prepare)
        } else {
            startVpn()
        }
    }

    private fun startVpn() {
        val intent = Intent(this, FutureVpnService::class.java).setAction(FutureVpnService.ACTION_CONNECT)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopVpn() {
        val intent = Intent(this, FutureVpnService::class.java).setAction(FutureVpnService.ACTION_DISCONNECT)
        startService(intent)
    }

    private fun maybeAskNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
