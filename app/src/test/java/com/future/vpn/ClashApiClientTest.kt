package com.future.vpn

import com.future.vpn.core.ClashApiClient
import com.future.vpn.core.ClashMode
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClashApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: ClashApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = ClashApiClient(baseUrl = server.url("/").toString().trimEnd('/'), secret = "s3cret")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun patchModeSendsBearerAndBody() {
        server.enqueue(MockResponse().setBody("{}"))
        client.patchMode(ClashMode.GLOBAL)
        val recorded = server.takeRequest()
        assertEquals("PATCH", recorded.method)
        assertEquals("/configs", recorded.path)
        assertEquals("Bearer s3cret", recorded.getHeader("Authorization"))
        assertTrue(recorded.body.readUtf8().contains("global"))
    }

    @Test
    fun getProxiesParsesGroupsAndCurrentNode() {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "proxies": {
                    "节点选择": {
                      "type": "Selector",
                      "now": "日本 · 演示",
                      "all": ["香港 · 演示", "日本 · 演示", "DIRECT"]
                    },
                    "日本 · 演示": { "type": "Selector", "now": "DIRECT", "all": ["DIRECT"] },
                    "DIRECT": { "type": "Direct", "history": [{"delay": 42}] }
                  }
                }
                """.trimIndent(),
            ),
        )
        val snapshot = client.getProxies()
        assertEquals("节点选择", snapshot.primaryGroup)
        assertEquals("日本 · 演示", snapshot.currentNode)
        assertEquals(3, snapshot.nodes.size)
        assertTrue(snapshot.nodes.any { it.name == "日本 · 演示" && it.selected })
        val recorded = server.takeRequest()
        assertEquals("/proxies", recorded.path)
    }

    @Test
    fun selectProxyPutsEncodedGroup() {
        server.enqueue(MockResponse().setBody("{}"))
        client.selectProxy("节点选择", "香港 · 演示")
        val recorded = server.takeRequest()
        assertEquals("PUT", recorded.method)
        assertTrue(recorded.path!!.startsWith("/proxies/"))
        assertTrue(recorded.body.readUtf8().contains("香港 · 演示"))
    }

    @Test
    fun delayTestReadsDelayField() {
        server.enqueue(MockResponse().setBody("""{"delay": 88}"""))
        val delay = client.testDelay("hk-1")
        assertEquals(88, delay)
        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertTrue(recorded.path!!.contains("/delay"))
        assertTrue(recorded.path!!.contains("timeout=5000"))
        assertTrue(recorded.path!!.contains("gstatic.com"))
    }
}
