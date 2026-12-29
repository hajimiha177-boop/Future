package com.future.vpn.core

import org.snakeyaml.engine.v2.api.Dump
import org.snakeyaml.engine.v2.api.DumpSettings
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.common.FlowStyle
import java.util.Base64

data class ParsedClashConfig(
    val raw: Map<String, Any?>,
    val mode: ClashMode,
    val proxies: List<ProxyNode>,
    val groups: List<ProxyGroup>,
    val mixedPort: Int?,
)

object ClashYaml {
    private val loadSettings: LoadSettings by lazy {
        LoadSettings.builder()
            .setLabel("Clash YAML")
            .setCodePointLimit(20 * 1024 * 1024)
            .setAllowDuplicateKeys(true)
            .setMaxAliasesForCollections(1_000)
            .build()
    }

    private val dumpSettings: DumpSettings by lazy {
        DumpSettings.builder()
            .setDefaultFlowStyle(FlowStyle.BLOCK)
            .setIndent(2)
            .build()
    }

    fun decodePossiblyEncoded(text: String): String {
        val trimmed = text.trim()
        if (looksLikeYaml(trimmed)) return trimmed
        val compact = trimmed.replace("\\s".toRegex(), "")
        return try {
            val decoded = String(Base64.getDecoder().decode(compact), Charsets.UTF_8).trim()
            if (looksLikeYaml(decoded) || decoded.contains("proxies:") || decoded.contains("proxy-groups:")) {
                decoded
            } else {
                trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    fun looksLikeYaml(text: String): Boolean {
        val sample = text.trim()
        if (sample.isEmpty()) return false
        return sample.contains("proxies:") ||
            sample.contains("proxy-groups:") ||
            sample.contains("Proxy:") ||
            sample.contains("mixed-port:") ||
            sample.contains("port:") ||
            sample.contains("proxy-providers:") ||
            sample.contains("rule-providers:") ||
            sample.startsWith("{")
    }

    @Suppress("UNCHECKED_CAST")
    fun parse(text: String): ParsedClashConfig {
        val decoded = decodePossiblyEncoded(text)
        val loaded = Load(loadSettings).loadFromString(decoded)
            ?: throw IllegalArgumentException("配置内容为空")
        val map = when (loaded) {
            is Map<*, *> -> loaded.entries.associate { it.key.toString() to it.value } as Map<String, Any?>
            else -> throw IllegalArgumentException("Clash 配置必须是 YAML 对象")
        }
        if (!isClashConfig(map)) {
            throw IllegalArgumentException("未识别到 Clash 配置字段（proxies / proxy-groups）")
        }
        val proxies = parseProxies(map["proxies"] ?: map["Proxy"])
        val groups = parseGroups(map["proxy-groups"] ?: map["Proxy Group"])
        return ParsedClashConfig(
            raw = map,
            mode = ClashMode.fromWire(map["mode"]?.toString()),
            proxies = proxies,
            groups = groups,
            mixedPort = (map["mixed-port"] as? Number)?.toInt()
                ?: (map["port"] as? Number)?.toInt(),
        )
    }

    fun dump(map: Map<String, Any?>): String = Dump(dumpSettings).dumpToString(map)

    fun validate(text: String): ParsedClashConfig = parse(text)

    private fun isClashConfig(map: Map<String, Any?>): Boolean {
        return map.containsKey("proxies") ||
            map.containsKey("proxy-groups") ||
            map.containsKey("proxy-providers") ||
            map.containsKey("Proxy") ||
            map.containsKey("Proxy Group") ||
            map.containsKey("rules")
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseProxies(raw: Any?): List<ProxyNode> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val name = obj["name"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val type = obj["type"]?.toString() ?: "unknown"
            val server = obj["server"]?.toString()
            val port = (obj["port"] as? Number)?.toInt()
            ProxyNode(name = name, type = type, group = "", server = server, port = port)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseGroups(raw: Any?): List<ProxyGroup> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val name = obj["name"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val type = obj["type"]?.toString() ?: "select"
            val all = (obj["proxies"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            ProxyGroup(name = name, type = type, now = all.firstOrNull(), all = all)
        }
    }
}
