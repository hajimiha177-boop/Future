package com.future.vpn

import com.future.vpn.core.ClashMode
import com.future.vpn.core.ModeController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeSwitchTest {
    @Test
    fun persistModeWhenCoreStopped() {
        var persisted: ClashMode? = null
        var patched = false
        val controller = ModeController(
            persist = { persisted = it },
            livePatch = { patched = true },
        )
        val result = controller.switchMode(ClashMode.DIRECT, coreRunning = false)
        assertEquals(ClashMode.DIRECT, result)
        assertEquals(ClashMode.DIRECT, persisted)
        assertFalse(patched)
    }

    @Test
    fun persistAndPatchWhenCoreRunning() {
        var persisted: ClashMode? = null
        var patched: ClashMode? = null
        val controller = ModeController(
            persist = { persisted = it },
            livePatch = { patched = it },
        )
        controller.switchMode(ClashMode.GLOBAL, coreRunning = true)
        assertEquals(ClashMode.GLOBAL, persisted)
        assertEquals(ClashMode.GLOBAL, patched)
        assertTrue(patched != null)
    }

    @Test
    fun modeLabelsAreChinese() {
        assertEquals("直连", ClashMode.DIRECT.labelZh)
        assertEquals("规则", ClashMode.RULE.labelZh)
        assertEquals("全局", ClashMode.GLOBAL.labelZh)
        assertEquals(ClashMode.RULE, ClashMode.fromWire("rule"))
        assertEquals(ClashMode.DIRECT, ClashMode.fromWire("DIRECT"))
    }
}
