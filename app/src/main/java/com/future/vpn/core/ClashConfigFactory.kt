package com.future.vpn.core

object ClashConfigFactory {
    const val MIXED_PORT = 7890
    const val SOCKS_PORT = 7891
    const val CONTROLLER_HOST = "127.0.0.1"
    const val CONTROLLER_PORT = 9090
    const val CONTROLLER = "$CONTROLLER_HOST:$CONTROLLER_PORT"

    fun generateSecret(): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..24).map { alphabet.random() }.joinToString("")
    }

    @Suppress("UNCHECKED_CAST")
    fun prepareRuntimeConfig(
        sourceYaml: String,
        secret: String,
        mode: ClashMode,
    ): String {
        val parsed = ClashYaml.parse(sourceYaml)
        val map = LinkedHashMap<String, Any?>()
        parsed.raw.forEach { (key, value) -> map[key] = value }

        map["mixed-port"] = MIXED_PORT
        map["socks-port"] = SOCKS_PORT
        map["allow-lan"] = false
        map["bind-address"] = "127.0.0.1"
        map["mode"] = mode.wire
        map["external-controller"] = CONTROLLER
        map["secret"] = secret
        map["ipv6"] = false
        if (map["log-level"] == null) map["log-level"] = "info"
        map["unified-delay"] = true

        // TUN is provided by Android VpnService + hev-socks5-tunnel.
        val tun = (map["tun"] as? Map<*, *>)?.entries
            ?.associate { it.key.toString() to it.value }
            ?.toMutableMap()
            ?: mutableMapOf()
        tun["enable"] = false
        map["tun"] = tun

        if (map["dns"] == null) {
            map["dns"] = linkedMapOf(
                "enable" to true,
                "listen" to "127.0.0.1:1053",
                "enhanced-mode" to "fake-ip",
                "nameserver" to listOf("8.8.8.8", "1.1.1.1"),
            )
        }

        return ClashYaml.dump(map)
    }

    fun defaultYaml(): String = DEFAULT_YAML

    val DEFAULT_YAML: String = """
        mixed-port: 7890
        socks-port: 7891
        allow-lan: false
        bind-address: 127.0.0.1
        mode: rule
        log-level: info
        ipv6: false
        unified-delay: true
        tcp-concurrent: true
        external-controller: 127.0.0.1:9090
        secret: ""
        dns:
          enable: true
          listen: 127.0.0.1:1053
          ipv6: false
          enhanced-mode: fake-ip
          nameserver:
            - 8.8.8.8
            - 1.1.1.1
        proxies: []
        proxy-groups:
          - name: 节点选择
            type: select
            proxies:
              - 自动选择
              - 香港 · 演示
              - 日本 · 演示
              - 新加坡 · 演示
              - 美国 · 演示
              - 台湾 · 演示
              - DIRECT
          - name: 自动选择
            type: url-test
            url: https://www.gstatic.com/generate_204
            interval: 300
            proxies:
              - 香港 · 演示
              - 日本 · 演示
              - 新加坡 · 演示
              - 美国 · 演示
              - 台湾 · 演示
          - name: 香港 · 演示
            type: select
            proxies: [DIRECT]
          - name: 日本 · 演示
            type: select
            proxies: [DIRECT]
          - name: 新加坡 · 演示
            type: select
            proxies: [DIRECT]
          - name: 美国 · 演示
            type: select
            proxies: [DIRECT]
          - name: 台湾 · 演示
            type: select
            proxies: [DIRECT]
        rules:
          - IP-CIDR,127.0.0.0/8,DIRECT,no-resolve
          - IP-CIDR,10.0.0.0/8,DIRECT,no-resolve
          - IP-CIDR,172.16.0.0/12,DIRECT,no-resolve
          - IP-CIDR,192.168.0.0/16,DIRECT,no-resolve
          - MATCH,节点选择
    """.trimIndent()
}
