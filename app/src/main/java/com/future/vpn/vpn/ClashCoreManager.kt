package com.future.vpn.vpn

import android.content.Context
import android.util.Log
import com.future.vpn.core.ClashApiClient
import com.future.vpn.core.ClashConfigFactory
import com.future.vpn.core.ClashMode
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class ClashCoreManager(private val context: Context) {
    private var process: Process? = null
    private val running = AtomicBoolean(false)
    private var logThread: Thread? = null

    val workDir: File = File(context.filesDir, "clash").apply { mkdirs() }
    val configFile: File = File(workDir, "config.yaml")

    fun binaryFile(): File {
        val native = File(context.applicationInfo.nativeLibraryDir, "libclash.so")
        if (native.exists()) return native
        throw IllegalStateException("未找到 Clash 内核：${native.absolutePath}")
    }

    fun writeRuntimeConfig(sourceYaml: String, secret: String, mode: ClashMode) {
        val runtime = ClashConfigFactory.prepareRuntimeConfig(sourceYaml, secret, mode)
        configFile.writeText(runtime)
    }

    fun start() {
        stop()
        val binary = binaryFile()
        if (!binary.canExecute()) {
            binary.setExecutable(true, false)
        }
        val command = listOf(
            binary.absolutePath,
            "-d", workDir.absolutePath,
            "-f", configFile.absolutePath,
        )
        Log.i(TAG, "starting mihomo: $command")
        val builder = ProcessBuilder(command)
            .directory(workDir)
            .redirectErrorStream(true)
        val env = builder.environment()
        env["CLASH_HOME_DIR"] = workDir.absolutePath
        process = builder.start()
        running.set(true)
        logThread = Thread({
            try {
                process?.inputStream?.bufferedReader()?.useLines { lines ->
                    lines.forEach { line -> Log.i(TAG, line) }
                }
            } catch (_: Exception) {
            } finally {
                running.set(false)
            }
        }, "clash-log").also { it.start() }
    }

    fun waitUntilReady(secret: String, timeoutMs: Long = 12_000): Boolean {
        val client = ClashApiClient(secret = secret)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (process?.isAlive != true) return false
            if (client.isAlive()) return true
            Thread.sleep(200)
        }
        return client.isAlive()
    }

    fun isAlive(): Boolean = process?.isAlive == true

    fun stop() {
        running.set(false)
        try {
            process?.destroy()
            val p = process
            if (p != null) {
                val exited = p.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS)
                if (!exited) p.destroyForcibly()
            }
        } catch (_: Exception) {
            try {
                process?.destroyForcibly()
            } catch (_: Exception) {
            }
        }
        process = null
        logThread = null
    }

    companion object {
        private const val TAG = "FutureClash"
    }
}
