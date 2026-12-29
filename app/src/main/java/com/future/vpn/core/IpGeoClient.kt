package com.future.vpn.core

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

class IpGeoClient(
    private val httpDirect: OkHttpClient = defaultClient(null),
    private val httpProxy: OkHttpClient = defaultClient(
        Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", ClashConfigFactory.MIXED_PORT)),
    ),
) {
    fun lookup(throughProxy: Boolean): IpGeoInfo {
        val client = if (throughProxy) httpProxy else httpDirect
        val errors = mutableListOf<String>()
        for (endpoint in ENDPOINTS) {
            try {
                val body = get(client, endpoint.url)
                return endpoint.parser(body).copy(source = endpoint.name)
            } catch (e: Exception) {
                errors += "${endpoint.name}: ${e.message}"
            }
        }
        throw IllegalStateException("无法获取落地 IP：${errors.joinToString("；")}")
    }

    private fun get(client: OkHttpClient, url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Future/1.0")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            return text
        }
    }

    companion object {
        data class Endpoint(val name: String, val url: String, val parser: (String) -> IpGeoInfo)

        val ENDPOINTS = listOf(
            Endpoint("ipwho.is", "https://ipwho.is/?lang=zh-CN", IpGeoParser::parseIpWhoIs),
            Endpoint("ipapi.co", "https://ipapi.co/json/", IpGeoParser::parseIpApiCo),
            Endpoint("ip-api.com", "http://ip-api.com/json/?lang=zh-CN", IpGeoParser::parseIpApiCom),
        )

        fun defaultClient(proxy: Proxy?): OkHttpClient {
            val builder = OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
            if (proxy != null) builder.proxy(proxy)
            return builder.build()
        }
    }
}

object IpGeoParser {
    fun parseIpWhoIs(json: String): IpGeoInfo {
        val obj = JSONObject(json)
        if (obj.has("success") && !obj.optBoolean("success", true)) {
            throw IllegalArgumentException(obj.optString("message", "ipwho.is 查询失败"))
        }
        val ip = obj.optString("ip").ifBlank { throw IllegalArgumentException("缺少 IP") }
        val code = obj.optString("country_code").ifBlank { obj.optString("countryCode") }
        val country = obj.optString("country")
        val city = obj.optString("city").ifBlank { obj.optString("region") }.ifBlank { null }
        val connection = obj.optJSONObject("connection")
        val isp = connection?.optString("isp")?.ifBlank { null }
            ?: connection?.optString("org")?.ifBlank { null }
            ?: obj.optString("isp").ifBlank { null }
        return IpGeoInfo(
            ip = ip,
            countryCode = code.uppercase(),
            countryNameZh = CountryNames.chineseName(code, country),
            city = city,
            isp = isp,
            flagEmoji = obj.optJSONObject("flag")?.optString("emoji")?.ifBlank { null }
                ?: CountryNames.flagEmoji(code),
            source = "ipwho.is",
        )
    }

    fun parseIpApiCo(json: String): IpGeoInfo {
        val obj = JSONObject(json)
        if (obj.optBoolean("error", false)) {
            throw IllegalArgumentException(obj.optString("reason", "ipapi.co 查询失败"))
        }
        val ip = obj.optString("ip").ifBlank { throw IllegalArgumentException("缺少 IP") }
        val code = obj.optString("country_code").ifBlank { obj.optString("country") }
        val country = obj.optString("country_name")
        val city = obj.optString("city").ifBlank { obj.optString("region") }.ifBlank { null }
        val isp = obj.optString("org").ifBlank { obj.optString("asn") }.ifBlank { null }
        return IpGeoInfo(
            ip = ip,
            countryCode = code.uppercase(),
            countryNameZh = CountryNames.chineseName(code, country),
            city = city,
            isp = isp,
            flagEmoji = CountryNames.flagEmoji(code),
            source = "ipapi.co",
        )
    }

    fun parseIpApiCom(json: String): IpGeoInfo {
        val obj = JSONObject(json)
        if (obj.optString("status") == "fail") {
            throw IllegalArgumentException(obj.optString("message", "ip-api.com 查询失败"))
        }
        val ip = obj.optString("query").ifBlank { obj.optString("ip") }
            .ifBlank { throw IllegalArgumentException("缺少 IP") }
        val code = obj.optString("countryCode")
        val country = obj.optString("country")
        val city = obj.optString("city").ifBlank { obj.optString("regionName") }.ifBlank { null }
        val isp = obj.optString("isp").ifBlank { obj.optString("org") }.ifBlank { null }
        return IpGeoInfo(
            ip = ip,
            countryCode = code.uppercase(),
            countryNameZh = CountryNames.chineseName(code, country),
            city = city,
            isp = isp,
            flagEmoji = CountryNames.flagEmoji(code),
            source = "ip-api.com",
        )
    }
}
