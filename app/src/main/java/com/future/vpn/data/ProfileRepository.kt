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
import java.util.UUID
import java.util.concurrent.TimeUnit

class ProfileRepository(context: Context) {
    private val dir = File(context.filesDir, "profiles").apply { mkdirs() }
    private val indexFile = File(dir, "index.json")
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    init {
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
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "clash.meta/Future")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("下载失败：HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val yaml = ClashYaml.decodePossiblyEncoded(body)
            ClashYaml.validate(yaml)
            val display = name?.ifBlank { null }
                ?: url.substringAfterLast('/').substringBefore('?').ifBlank { "订阅配置" }
            return saveYaml(display, yaml, source = url)
        }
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
    }
}
