package com.future.vpn

import com.future.vpn.data.ProfileRepository
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.file.Files

class ProfileRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: ProfileRepository

    private val clashYaml = """
        mixed-port: 7890
        mode: rule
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

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val dir = Files.createTempDirectory("future-profiles").toFile()
        repo = ProfileRepository(dir)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun decodeBase64ProfileTitle() {
        assertEquals("Kitty Network", ProfileRepository.decodeProfileTitle("base64:S2l0dHkgTmV0d29yaw=="))
        assertEquals("Kitty Network", ProfileRepository.decodeProfileTitle("Kitty Network"))
        assertEquals("机场订阅", ProfileRepository.parseContentDispositionFileName("attachment; filename=\"机场订阅.yaml\""))
        assertEquals(
            "配置",
            ProfileRepository.parseContentDispositionFileName("attachment; filename*=UTF-8''%E9%85%8D%E7%BD%AE.yaml"),
        )
    }

    @Test
    fun importUsesProfileTitleAndFallsBackUserAgentAfter403() {
        server.enqueue(MockResponse().setResponseCode(403).setBody("forbidden"))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("profile-title", "base64:S2l0dHkgTmV0d29yaw==")
                .setBody(clashYaml),
        )

        val url = server.url("/sub/${"ab".repeat(16)}").toString() + "\n"
        val meta = repo.importFromUrl(url)

        assertEquals("Kitty Network", meta.name)
        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("ClashMetaForAndroid/2.11.2.Meta", first.getHeader("User-Agent"))
        assertEquals("clash.meta", second.getHeader("User-Agent"))
        assertTrue(repo.list().any { it.id == meta.id && it.name == "Kitty Network" })
        assertTrue(repo.readYaml(meta.id).contains("hk-1"))
    }

    @Test
    fun importFallsBackThroughAllUserAgentsOnEmptyAnd400() {
        server.enqueue(MockResponse().setResponseCode(400).setBody("bad request"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Disposition", "attachment; filename=\"Airport.yaml\"")
                .setBody(clashYaml),
        )

        val meta = repo.importFromUrl(server.url("/download").toString())
        assertEquals("Airport", meta.name)
        assertEquals("ClashMetaForAndroid/2.11.2.Meta", server.takeRequest().getHeader("User-Agent"))
        assertEquals("clash.meta", server.takeRequest().getHeader("User-Agent"))
        assertEquals("mihomo/1.18.0", server.takeRequest().getHeader("User-Agent"))
    }

    @Test
    fun importReportsHttp403WhenAllUserAgentsRejected() {
        repeat(3) {
            server.enqueue(MockResponse().setResponseCode(403).setBody("no"))
        }
        val error = runCatching { repo.importFromUrl(server.url("/denied").toString()) }.exceptionOrNull()
        requireNotNull(error)
        assertTrue(error.message!!.contains("HTTP 403"))
        assertEquals(3, server.requestCount)
    }
}
