package com.future.vpn.vpn

import com.future.vpn.core.ClashMode
import com.future.vpn.core.ClashSnapshot
import com.future.vpn.core.VpnStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object VpnRuntime {
    private val _status = MutableStateFlow(VpnStatus.DISCONNECTED)
    val status: StateFlow<VpnStatus> = _status.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _snapshot = MutableStateFlow<ClashSnapshot?>(null)
    val snapshot: StateFlow<ClashSnapshot?> = _snapshot.asStateFlow()

    @Volatile
    var apiSecret: String = ""

    @Volatile
    var mode: ClashMode = ClashMode.RULE

    fun setStatus(status: VpnStatus, message: String? = null) {
        _status.value = status
        _message.value = message
    }

    fun setSnapshot(snapshot: ClashSnapshot?) {
        _snapshot.value = snapshot
    }

    val isRunning: Boolean
        get() = _status.value == VpnStatus.CONNECTED || _status.value == VpnStatus.CONNECTING
}
