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
    fun parseRealisticClashMetaConfigWithDuplicateKeys() {
        val yaml = """
            mixed-port: 7890
            mode: rule
            mode: global
            dns:
              enable: true
              listen: 0.0.0.0:1053
              enhanced-mode: fake-ip
              nameserver:
                - 8.8.8.8
                - 1.1.1.1
            tun:
              enable: true
              stack: system
              auto-route: true
            sniffer:
              enable: true
              sniff:
                HTTP:
                  ports: [80, 8080]
                TLS:
                  ports: [443]
            ntp:
              enable: true
              server: time.apple.com
            profile:
              store-selected: true
            proxies:
              - name: "🇭🇰 香港 01"
                type: vless
                server: hk.example.com
                port: 443
                uuid: 00000000-0000-0000-0000-000000000001
                tls: true
                client-fingerprint: chrome
                servername: www.example.com
              - name: "🇯🇵 日本 02"
                type: trojan
                server: jp.example.com
                port: 443
                password: secret
                client-fingerprint: firefox
            proxy-groups:
              - name: 节点选择
                type: select
                proxies:
                  - 自动选择
                  - "🇭🇰 香港 01"
                  - "🇯🇵 日本 02"
              - name: 自动选择
                type: url-test
                url: https://www.gstatic.com/generate_204
                interval: 300
                proxies:
                  - "🇭🇰 香港 01"
                  - "🇯🇵 日本 02"
            proxy-providers:
              airport:
                type: http
                url: https://example.com/sub.yaml
                interval: 3600
                path: ./providers/airport.yaml
            rule-providers:
              reject:
                type: http
                behavior: domain
                url: https://example.com/reject.yaml
                path: ./ruleset/reject.yaml
                interval: 86400
            rules:
              - RULE-SET,reject,REJECT
              - GEOIP,CN,DIRECT
              - MATCH,节点选择
        """.trimIndent()
        val parsed = ClashYaml.parse(yaml)
        assertEquals(ClashMode.GLOBAL, parsed.mode)
        assertEquals(2, parsed.proxies.size)
        assertEquals("🇭🇰 香港 01", parsed.proxies[0].name)
        assertEquals("hk.example.com", parsed.proxies[0].server)
        assertEquals(443, parsed.proxies[0].port)
        assertTrue(parsed.groups.any { it.name == "节点选择" })
        assertTrue(parsed.raw.containsKey("dns"))
        assertTrue(parsed.raw.containsKey("tun"))
        assertTrue(parsed.raw.containsKey("sniffer"))
        assertTrue(parsed.raw.containsKey("ntp"))
        assertTrue(parsed.raw.containsKey("profile"))
        assertTrue(parsed.raw.containsKey("rule-providers"))
        assertTrue(parsed.raw.containsKey("proxy-providers"))
        @Suppress("UNCHECKED_CAST")
        val firstProxy = (parsed.raw["proxies"] as List<Map<String, Any?>>).first()
        assertEquals("chrome", firstProxy["client-fingerprint"])
        ClashYaml.validate(yaml)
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
