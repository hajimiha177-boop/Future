package com.future.vpn

import com.future.vpn.core.LatencyBucket
import com.future.vpn.core.LatencyPalette
import com.future.vpn.core.NodeSorter
import com.future.vpn.core.ProxyNode
import org.junit.Assert.assertEquals
import org.junit.Test

class LatencySortTest {
    @Test
    fun sortPutsFastestFirstAndTimeoutsLast() {
        val nodes = listOf(
            node("slow", 320),
            node("timeout", -1),
            node("fast", 45),
            node("mid", 180),
            node("unknown", null),
        )
        val sorted = NodeSorter.byLatency(nodes).map { it.name }
        assertEquals(listOf("fast", "mid", "slow", "timeout", "unknown"), sorted)
    }

    @Test
    fun colorBucketsMatchSpec() {
        assertEquals(LatencyBucket.FAST, LatencyPalette.bucket(99))
        assertEquals(LatencyBucket.MEDIUM, LatencyPalette.bucket(100))
        assertEquals(LatencyBucket.MEDIUM, LatencyPalette.bucket(250))
        assertEquals(LatencyBucket.SLOW, LatencyPalette.bucket(251))
        assertEquals(LatencyBucket.TIMEOUT, LatencyPalette.bucket(-1))
        assertEquals(LatencyBucket.TIMEOUT, LatencyPalette.bucket(null))
    }

    private fun node(name: String, delay: Int?) = ProxyNode(
        name = name,
        type = "ss",
        group = "PROXY",
        delayMs = delay,
    )
}
