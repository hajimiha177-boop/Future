package com.future.vpn.data

import android.content.Context
import com.future.vpn.core.ClashConfigFactory
import com.future.vpn.core.ClashYaml
import com.future.vpn.core.ProfileMeta
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

class ProfileRepository private constructor(
    private val dir: File,
    httpClient: OkHttpClient?,
) {
    constructor(context: Context) : this(
        File(context.filesDir, "profiles").apply { mkdirs() },
        null,
    )

    internal constructor(storageDir: File) : this(storageDir.apply { mkdirs() }, null)

    private val indexFile = File(dir, "index.json")
    private val http = httpClient ?: defaultHttpClient()

    init {
        dir.mkdirs()
        ensureBuiltin()
    }

    fun list(): List<ProfileMeta> {
        ensureBuiltin()
        return readIndex()
    }

    fun readYaml(id: String): String {
        val file = File(dir, "$id.yaml")
        if (!file.exists()) {
            if (id == BUILTIN_ID) return ClashConfigFactory.DEFAULT_YAML
            throw IllegalArgumentException("配置不存在")
        }
        return file.readText()
    }

    fun saveYaml(name: String, yaml: String, source: String, id: String? = null): ProfileMeta {
        ClashYaml.validate(yaml)
        val profileId = id ?: UUID.randomUUID().toString()
        File(dir, "$profileId.yaml").writeText(yaml)
        val meta = ProfileMeta(
            id = profileId,
            name = name.ifBlank { "未命名配置" },
            source = source,
            updatedAt = System.currentTimeMillis(),
            builtin = profileId == BUILTIN_ID,
        )
        val items = readIndex().filterNot { it.id == profileId } + meta
        writeIndex(items)
        return meta
    }

    fun importFromUrl(url: String, name: String? = null): ProfileMeta {
        val trimmed = sanitizeSubscriptionUrl(url)
        if (trimmed.isBlank()) {
            throw IllegalArgumentException("订阅链接为空，请粘贴完整的 https 地址")
        }
        var lastRetryMessage: String? = null
        USER_AGENTS.forEachIndexed { index, userAgent ->
            val request = try {
                Request.Builder()
                    .url(trimmed)
                    .header("User-Agent", userAgent)
                    .header("Accept", "*/*")
                    .get()
                    .build()
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("订阅链接无效：${e.message ?: trimmed}", e)
            }
            try {
                http.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    val canRetry = index < USER_AGENTS.lastIndex
                    val retryableStatus = response.code == 403 || response.code == 400
                    if ((retryableStatus || body.isBlank()) && canRetry) {
                        lastRetryMessage = httpErrorMessage(response.code, body.isBlank())
                        return@use
                    }
                    if (!response.isSuccessful) {
                        throw IllegalStateException(httpErrorMessage(response.code, body.isBlank()))
                    }
                    if (body.isBlank()) {
                        throw IllegalStateException("订阅内容为空，服务器没有返回 Clash 配置")
                    }
                    val yaml = ClashYaml.decodePossiblyEncoded(body)
                    try {
                        ClashYaml.validate(yaml)
                    } catch (e: Exception) {
                        val notClash = IllegalArgumentException(
                            "服务器返回的内容不是有效的 Clash 配置：${e.message ?: "无法解析 YAML"}",
                            e,
                        )
                        if (canRetry && !ClashYaml.looksLikeYaml(yaml)) {
                            lastRetryMessage = notClash.message
                            return@use
                        }
                        throw notClash
                    }
                    val display = name?.trim()?.ifBlank { null }
                        ?: decodeProfileTitle(response.header("profile-title"))
                        ?: parseContentDispositionFileName(response.header("Content-Disposition"))
                        ?: fallbackProfileName(trimmed)
                    return saveYaml(display, yaml, source = trimmed)
                }
            } catch (e: IOException) {
                throw IllegalStateException(describeNetworkError(e), e)
            }
        }
        throw IllegalStateException(lastRetryMessage ?: "订阅下载失败，请检查链接后重试")
    }

    fun importRaw(yaml: String, name: String = "粘贴配置"): ProfileMeta {
        val decoded = ClashYaml.decodePossiblyEncoded(yaml)
        ClashYaml.validate(decoded)
        return saveYaml(name, decoded, source = "paste")
    }

    fun delete(id: String) {
        if (id == BUILTIN_ID) throw IllegalArgumentException("内置配置不可删除")
        File(dir, "$id.yaml").delete()
        writeIndex(readIndex().filterNot { it.id == id })
    }

    private fun ensureBuiltin() {
        val yamlFile = File(dir, "$BUILTIN_ID.yaml")
        if (!yamlFile.exists()) {
            yamlFile.writeText(ClashConfigFactory.DEFAULT_YAML)
        }
        val items = readIndex()
        if (items.none { it.id == BUILTIN_ID }) {
            writeIndex(
                listOf(
                    ProfileMeta(
                        id = BUILTIN_ID,
                        name = "Future 内置演示",
                        source = "builtin",
                        updatedAt = System.currentTimeMillis(),
                        builtin = true,
                    ),
                ) + items,
            )
        }
    }

    private fun readIndex(): List<ProfileMeta> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val array = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ProfileMeta(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            source = obj.optString("source"),
                            updatedAt = obj.optLong("updatedAt"),
                            builtin = obj.optBoolean("builtin"),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeIndex(items: List<ProfileMeta>) {
        val array = JSONArray()
        items.forEach { meta ->
            array.put(
                JSONObject()
                    .put("id", meta.id)
                    .put("name", meta.name)
                    .put("source", meta.source)
                    .put("updatedAt", meta.updatedAt)
                    .put("builtin", meta.builtin),
            )
        }
        indexFile.writeText(array.toString())
    }

    companion object {
        const val BUILTIN_ID = "builtin"

        val USER_AGENTS = listOf(
            "ClashMetaForAndroid/2.11.2.Meta",
            "clash.meta",
            "mihomo/1.18.0",
        )

        fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }

        fun sanitizeSubscriptionUrl(url: String): String {
            return url.trim().replace("\r", "").replace("\n", "").trim()
        }

        fun decodeProfileTitle(raw: String?): String? {
            val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val decoded = if (value.startsWith("base64:", ignoreCase = true)) {
                val payload = value.substring(7).trim()
                try {
                    String(Base64.getDecoder().decode(payload), Charsets.UTF_8).trim()
                } catch (_: Exception) {
                    try {
                        String(Base64.getMimeDecoder().decode(payload), Charsets.UTF_8).trim()
                    } catch (_: Exception) {
                        value
                    }
                }
            } else {
                value
            }
            return decoded.takeIf { it.isNotBlank() }?.let { cleanProfileName(it) }
        }

        fun parseContentDispositionFileName(header: String?): String? {
            val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val star = Regex("filename\\*\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE).find(value)
            if (star != null) {
                val raw = star.groupValues[1].trim().trim('"')
                val encoded = raw.substringAfter("''", raw)
                val decoded = urlDecode(encoded)
                cleanProfileName(decoded)?.let { return it }
            }
            val quoted = Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(value)
            if (quoted != null) {
                cleanProfileName(urlDecode(quoted.groupValues[1]))?.let { return it }
            }
            val plain = Regex("filename\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE).find(value)
            if (plain != null) {
                cleanProfileName(urlDecode(plain.groupValues[1].trim().trim('"')))?.let { return it }
            }
            return null
        }

        fun fallbackProfileName(url: String): String {
            val last = url.substringAfterLast('/').substringBefore('?').substringBefore('#').trim()
            val cleaned = cleanProfileName(urlDecode(last))
            if (cleaned.isNullOrBlank()) return "订阅配置"
            if (cleaned.matches(Regex("^[0-9a-fA-F]{16,}$"))) return "订阅配置"
            if (cleaned.equals("clash", ignoreCase = true) || cleaned.equals("download", ignoreCase = true)) {
                return "订阅配置"
            }
            return cleaned
        }

        fun describeNetworkError(error: IOException): String {
            val detail = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
            return when (error) {
                is SocketTimeoutException -> "网络超时：$detail"
                is UnknownHostException -> "DNS 解析失败，无法找到服务器：$detail"
                is SSLHandshakeException -> "TLS 握手失败：$detail"
                is SSLException -> "TLS/SSL 错误：$detail"
                is ConnectException -> "无法连接服务器：$detail"
                is SocketException -> "网络连接中断：$detail"
                else -> "网络错误：$detail"
            }
        }

        fun httpErrorMessage(code: Int, emptyBody: Boolean): String {
            return when {
                code == 403 -> "服务器拒绝访问（HTTP 403），请检查订阅链接、User-Agent 或稍后重试"
                code == 400 -> "订阅请求无效（HTTP 400），请检查链接是否完整"
                code == 401 -> "订阅需要授权（HTTP 401），请确认链接是否包含有效令牌"
                code == 404 -> "订阅地址不存在（HTTP 404）"
                code in 500..599 -> "订阅服务器出错（HTTP $code），请稍后重试"
                emptyBody && code in 200..299 -> "订阅内容为空，服务器没有返回 Clash 配置"
                code !in 200..299 -> "下载失败：HTTP $code"
                else -> "订阅下载失败：HTTP $code"
            }
        }

        private fun cleanProfileName(raw: String): String? {
            val trimmed = raw.trim().trim('"', '\'')
            if (trimmed.isBlank()) return null
            val withoutExt = trimmed
                .removeSuffix(".yaml")
                .removeSuffix(".yml")
                .removeSuffix(".YAML")
                .removeSuffix(".YML")
                .trim()
            return withoutExt.takeIf { it.isNotBlank() }
        }

        private fun urlDecode(value: String): String {
            return try {
                URLDecoder.decode(value, StandardCharsets.UTF_8.name())
            } catch (_: Exception) {
                value
            }
        }
    }
}
