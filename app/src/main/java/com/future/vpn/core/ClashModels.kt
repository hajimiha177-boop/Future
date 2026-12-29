package com.future.vpn.core

enum class ClashMode(val wire: String, val labelZh: String) {
    DIRECT("direct", "直连"),
    RULE("rule", "规则"),
    GLOBAL("global", "全局");

    companion object {
        fun fromWire(value: String?): ClashMode {
            return entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: RULE
        }
    }
}

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    STOPPING,
}

data class ProxyNode(
    val name: String,
    val type: String,
    val group: String,
    val server: String? = null,
    val port: Int? = null,
    val delayMs: Int? = null,
    val selected: Boolean = false,
)

data class ProxyGroup(
    val name: String,
    val type: String,
    val now: String?,
    val all: List<String>,
)

data class ClashSnapshot(
    val groups: List<ProxyGroup>,
    val nodes: List<ProxyNode>,
    val primaryGroup: String?,
    val currentNode: String?,
)

data class IpGeoInfo(
    val ip: String,
    val countryCode: String,
    val countryNameZh: String,
    val city: String?,
    val isp: String?,
    val flagEmoji: String,
    val source: String,
) {
    val locationLabel: String
        get() {
            val cityPart = city?.takeIf { candidate ->
                candidate.isNotBlank() &&
                    candidate != countryNameZh &&
                    !candidate.equals(countryCode, ignoreCase = true) &&
                    countryCode !in setOf("HK", "MO", "SG")
            }
            return if (cityPart != null) {
                "$flagEmoji $countryNameZh · $cityPart"
            } else {
                "$flagEmoji $countryNameZh"
            }
        }
}

data class ProfileMeta(
    val id: String,
    val name: String,
    val source: String,
    val updatedAt: Long,
    val builtin: Boolean = false,
)

object LatencyPalette {
    fun bucket(delayMs: Int?): LatencyBucket = when {
        delayMs == null || delayMs < 0 -> LatencyBucket.TIMEOUT
        delayMs < 100 -> LatencyBucket.FAST
        delayMs <= 250 -> LatencyBucket.MEDIUM
        else -> LatencyBucket.SLOW
    }
}

enum class LatencyBucket { FAST, MEDIUM, SLOW, TIMEOUT }

object NodeSorter {
    fun byLatency(nodes: List<ProxyNode>): List<ProxyNode> {
        return nodes.sortedWith(
            compareBy<ProxyNode> { node ->
                val delay = node.delayMs
                if (delay == null || delay < 0) Int.MAX_VALUE else delay
            }.thenBy { it.name },
        )
    }
}

object CountryNames {
    private val zh = mapOf(
        "CN" to "中国",
        "HK" to "中国香港",
        "MO" to "中国澳门",
        "TW" to "中国台湾",
        "JP" to "日本",
        "KR" to "韩国",
        "SG" to "新加坡",
        "US" to "美国",
        "GB" to "英国",
        "DE" to "德国",
        "FR" to "法国",
        "NL" to "荷兰",
        "RU" to "俄罗斯",
        "AU" to "澳大利亚",
        "CA" to "加拿大",
        "IN" to "印度",
        "TH" to "泰国",
        "VN" to "越南",
        "MY" to "马来西亚",
        "PH" to "菲律宾",
        "ID" to "印度尼西亚",
        "TR" to "土耳其",
        "BR" to "巴西",
        "IT" to "意大利",
        "ES" to "西班牙",
        "SE" to "瑞典",
        "CH" to "瑞士",
        "AE" to "阿联酋",
    )

    fun chineseName(code: String?, fallback: String?): String {
        val normalized = code?.trim()?.uppercase().orEmpty()
        return zh[normalized] ?: fallback?.takeIf { it.isNotBlank() } ?: normalized.ifBlank { "未知地区" }
    }

    fun flagEmoji(code: String?): String {
        val normalized = code?.trim()?.uppercase().orEmpty()
        if (normalized.length != 2 || normalized.any { it !in 'A'..'Z' }) return "🌐"
        val first = Character.toChars(0x1F1E6 + (normalized[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (normalized[1] - 'A'))
        return String(first) + String(second)
    }
}
