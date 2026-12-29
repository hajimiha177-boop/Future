package com.future.vpn

import com.future.vpn.core.ClashConfigFactory
import com.future.vpn.core.ClashMode
import com.future.vpn.core.ClashYaml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ClashYamlTest {
    @Test
    fun parseDefaultConfigExtractsGroupsAndMode() {
        val parsed = ClashYaml.parse(ClashConfigFactory.DEFAULT_YAML)
        assertEquals(ClashMode.RULE, parsed.mode)
        assertTrue(parsed.groups.any { it.name == "节点选择" })
        val primary = parsed.groups.first { it.name == "节点选择" }
        assertTrue(primary.all.contains("香港 · 演示"))
        assertTrue(primary.all.contains("DIRECT"))
    }

    @Test
    fun parseRealProxyListReadsServerAndPort() {
        val yaml = """
            mixed-port: 7890
            mode: global
            proxies:
              - name: hk-1
                type: ss
                server: 1.2.3.4
                port: 8388
                cipher: aes-256-gcm
                password: secret
            proxy-groups:
              - name: PROXY
                type: select
                proxies: [hk-1, DIRECT]
            rules:
              - MATCH,PROXY
        """.trimIndent()
        val parsed = ClashYaml.parse(yaml)
        assertEquals(ClashMode.GLOBAL, parsed.mode)
        assertEquals("1.2.3.4", parsed.proxies.single().server)
        assertEquals(8388, parsed.proxies.single().port)
        assertEquals("PROXY", parsed.groups.single().name)
    }

    @Test
    fun decodeBase64Subscription() {
        val yaml = ClashConfigFactory.DEFAULT_YAML
        val encoded = Base64.getEncoder().encodeToString(yaml.toByteArray())
        val decoded = ClashYaml.decodePossiblyEncoded(encoded)
        val parsed = ClashYaml.parse(decoded)
        assertTrue(parsed.groups.isNotEmpty())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectInvalidYaml() {
        ClashYaml.parse("hello: world")
    }

    @Test
    fun generateRuntimeConfigForcesPortsSecretAndMode() {
        val runtime = ClashConfigFactory.prepareRuntimeConfig(
            sourceYaml = ClashConfigFactory.DEFAULT_YAML,
            secret = "unit-secret",
            mode = ClashMode.GLOBAL,
        )
        val parsed = ClashYaml.parse(runtime)
        assertEquals(ClashMode.GLOBAL, parsed.mode)
        assertEquals(7890, parsed.mixedPort)
        assertEquals("unit-secret", parsed.raw["secret"])
        assertEquals("127.0.0.1:9090", parsed.raw["external-controller"])
        assertEquals(false, parsed.raw["allow-lan"])
        @Suppress("UNCHECKED_CAST")
        val tun = parsed.raw["tun"] as Map<String, Any?>
        assertEquals(false, tun["enable"])
    }
}
