package com.future.vpn.core

class ModeController(
    private val persist: (ClashMode) -> Unit,
    private val livePatch: ((ClashMode) -> Unit)? = null,
) {
    fun switchMode(mode: ClashMode, coreRunning: Boolean): ClashMode {
        persist(mode)
        if (coreRunning) {
            livePatch?.invoke(mode)
        }
        return mode
    }
}
