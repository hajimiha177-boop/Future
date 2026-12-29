package com.future.vpn.core

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ClashApiClient(
    private val baseUrl: String = "http://${ClashConfigFactory.CONTROLLER}",
    private val secret: String,
    private val http: OkHttpClient = defaultClient(),
) {
    fun patchMode(mode: ClashMode) {
        val body = JSONObject().put("mode", mode.wire).toString()
        request("PATCH", "/configs", body)
    }

    fun getConfigsMode(): ClashMode {
        val json = JSONObject(request("GET", "/configs"))
        return ClashMode.fromWire(json.optString("mode"))
    }

    fun getProxies(): ClashSnapshot {
        val root = JSONObject(request("GET", "/proxies"))
        val proxies = root.optJSONObject("proxies") ?: JSONObject()
        val groups = mutableListOf<ProxyGroup>()
        val leafs = mutableMapOf<String, JSONObject>()
        val keys = proxies.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val obj = proxies.optJSONObject(name) ?: continue
            val type = obj.optString("type")
            val allJson = obj.optJSONArray("all")
            if (allJson != null && allJson.length() > 0) {
                val all = buildList {
                    for (i in 0 until allJson.length()) add(allJson.optString(i))
                }
                groups += ProxyGroup(
                    name = name,
                    type = type,
                    now = obj.optString("now").ifBlank { null },
                    all = all,
                )
            } else {
                leafs[name] = obj
            }
        }
        val primary = pickPrimaryGroup(groups)
        val current = primary?.now
        val nodes = (primary?.all ?: leafs.keys.toList()).map { nodeName ->
            val leaf = leafs[nodeName] ?: proxies.optJSONObject(nodeName)
            val history = leaf?.optJSONArray("history")
            val delay = if (history != null && history.length() > 0) {
                history.optJSONObject(history.length() - 1)?.optInt("delay")
            } else {
                null
            }
            ProxyNode(
                name = nodeName,
                type = leaf?.optString("type") ?: "节点",
                group = primary?.name.orEmpty(),
                delayMs = delay?.takeIf { it > 0 },
                selected = nodeName == current,
            )
        }
        return ClashSnapshot(
            groups = groups,
            nodes = nodes,
            primaryGroup = primary?.name,
            currentNode = current,
        )
    }

    fun selectProxy(group: String, node: String) {
        val encoded = encode(group)
        val body = JSONObject().put("name", node).toString()
        request("PUT", "/proxies/$encoded", body)
    }

    fun testDelay(name: String, timeoutMs: Int = 5000): Int {
        val encoded = encode(name)
        val url = "/proxies/$encoded/delay?timeout=$timeoutMs&url=" +
            encode("https://www.gstatic.com/generate_204")
        val json = JSONObject(request("GET", url, timeoutMs = timeoutMs + 1500L))
        if (json.has("delay")) return json.optInt("delay", -1)
        throw IllegalStateException(json.optString("message", "测速失败"))
    }

    fun isAlive(): Boolean {
        return try {
            request("GET", "/version", timeoutMs = 1200)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun request(
        method: String,
        path: String,
        jsonBody: String? = null,
        timeoutMs: Long = 8000,
    ): String {
        val builder = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Authorization", "Bearer $secret")
        val media = "application/json; charset=utf-8".toMediaType()
        when (method) {
            "GET" -> builder.get()
            "PATCH" -> builder.patch((jsonBody ?: "{}").toRequestBody(media))
            "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(media))
            else -> error("unsupported method $method")
        }
        val client = http.newBuilder()
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Clash API ${response.code}: ${text.ifBlank { response.message }}")
            }
            return text.ifBlank { "{}" }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()

        fun pickPrimaryGroup(groups: List<ProxyGroup>): ProxyGroup? {
            val preferred = listOf("节点选择", "PROXY", "Proxy", "代理", "节点", "GLOBAL")
            preferred.forEach { name ->
                groups.firstOrNull { it.name.equals(name, ignoreCase = true) && it.all.isNotEmpty() }
                    ?.let { return it }
            }
            return groups.firstOrNull { it.type.equals("Selector", true) || it.type.equals("select", true) }
                ?: groups.firstOrNull { it.all.isNotEmpty() }
        }

        private fun encode(value: String): String =
            URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
    }
}
