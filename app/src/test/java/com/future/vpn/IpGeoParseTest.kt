package com.future.vpn

import com.future.vpn.core.CountryNames
import com.future.vpn.core.IpGeoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IpGeoParseTest {
    @Test
    fun parseIpWhoIsChinesePayload() {
        val json = """
            {
              "ip": "203.0.113.8",
              "success": true,
              "country": "日本",
              "country_code": "JP",
              "city": "东京",
              "connection": { "isp": "Example ISP", "org": "Example Org" },
              "flag": { "emoji": "🇯🇵" }
            }
        """.trimIndent()
        val info = IpGeoParser.parseIpWhoIs(json)
        assertEquals("203.0.113.8", info.ip)
        assertEquals("JP", info.countryCode)
        assertEquals("日本", info.countryNameZh)
        assertEquals("东京", info.city)
        assertEquals("Example ISP", info.isp)
        assertEquals("🇯🇵 日本 · 东京", info.locationLabel)
    }

    @Test
    fun parseIpApiCoAndIpApiCom() {
        val co = IpGeoParser.parseIpApiCo(
            """
            {"ip":"198.51.100.2","country_code":"HK","country_name":"Hong Kong","city":"Hong Kong","org":"HKBN"}
            """.trimIndent(),
        )
        assertEquals("中国香港", co.countryNameZh)
        assertEquals("🇭🇰 中国香港", co.locationLabel)

        val com = IpGeoParser.parseIpApiCom(
            """
            {"status":"success","country":"美国","countryCode":"US","city":"洛杉矶","isp":"Cloudflare","query":"192.0.2.10"}
            """.trimIndent(),
        )
        assertEquals("192.0.2.10", com.ip)
        assertEquals("美国", com.countryNameZh)
        assertEquals("洛杉矶", com.city)
        assertTrue(com.locationLabel.contains("美国"))
    }

    @Test
    fun flagEmojiFromCountryCode() {
        assertEquals("🇯🇵", CountryNames.flagEmoji("JP"))
        assertEquals("🇺🇸", CountryNames.flagEmoji("us"))
        assertEquals("中国香港", CountryNames.chineseName("HK", "Hong Kong"))
    }
}
