package com.shado.localai.tools.browser

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Manages an optional bundled `libtor.so` (in `nativeLibraryDir`) or an existing
 * local Tor/Orbot SOCKS5 proxy on `127.0.0.1:9050`, plus GeckoView proxy prefs.
 */
object TorManager {
    private const val TAG = "TorManager"
    private var torProcess: Process? = null

    @Volatile
    var activeSocksPort: Int = 9050
        private set

    fun isBundledTorAvailable(context: Context): Boolean {
        val libDir = context.applicationInfo.nativeLibraryDir ?: return false
        return File(libDir, "libtor.so").exists()
    }

    suspend fun ensureTorRunning(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        if (isPortOpen("127.0.0.1", activeSocksPort)) {
            return@withContext Result.success(activeSocksPort)
        }
        val torBin = File(context.applicationInfo.nativeLibraryDir ?: "", "libtor.so")
        if (!torBin.exists()) {
            return@withContext Result.failure(
                IllegalStateException("No bundled libtor.so and no Tor/Orbot SOCKS5 proxy on 127.0.0.1:$activeSocksPort")
            )
        }
        runCatching {
            val torDir = File(context.filesDir, "tor").apply { mkdirs() }
            val dataDir = File(torDir, "data").apply { mkdirs() }
            val torrc = File(torDir, "torrc")
            val port = 19050
            torrc.writeText(
                """
                SocksPort 127.0.0.1:$port
                DataDirectory ${dataDir.absolutePath}
                AvoidDiskWrites 1
                """.trimIndent() + "\n"
            )
            torProcess?.destroy()
            val proc = ProcessBuilder(torBin.absolutePath, "-f", torrc.absolutePath)
                .directory(torDir)
                .redirectErrorStream(true)
                .start()
            torProcess = proc
            activeSocksPort = port

            val deadline = System.currentTimeMillis() + 25_000L
            while (System.currentTimeMillis() < deadline) {
                if (isPortOpen("127.0.0.1", port)) {
                    Log.d(TAG, "Tor SOCKS5 ready on 127.0.0.1:$port")
                    return@runCatching port
                }
                Thread.sleep(250)
            }
            error("Tor timed out waiting for SOCKS5 on 127.0.0.1:$port")
        }
    }

    fun stopTor() {
        runCatching { torProcess?.destroy() }
        torProcess = null
    }

    /**
     * Writes GeckoView profile `user.js` proxy preferences for `.onion` SOCKS5h routing.
     * Note: GeckoRuntime reads profile prefs on runtime startup.
     */
    fun writeGeckoProxyPrefs(context: Context, enabled: Boolean, socksPort: Int = activeSocksPort) {
        runCatching {
            val profileDir = File(context.filesDir, "mozilla").apply { mkdirs() }
            val userJs = File(profileDir, "user.js")
            if (enabled) {
                userJs.writeText(
                    """
                    user_pref("network.proxy.type", 1);
                    user_pref("network.proxy.socks", "127.0.0.1");
                    user_pref("network.proxy.socks_port", $socksPort);
                    user_pref("network.proxy.socks_version", 5);
                    user_pref("network.proxy.socks_remote_dns", true);
                    user_pref("network.dns.blockDotOnion", false);
                    """.trimIndent() + "\n"
                )
            } else {
                if (userJs.exists()) userJs.delete()
            }
        }.onFailure {
            Log.w(TAG, "Failed to update Gecko proxy prefs: ${it.message}")
        }
    }

    private fun isPortOpen(host: String, port: Int): Boolean {
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), 350)
                true
            }
        }.getOrDefault(false)
    }
}
