package com.shado.localai.tools

import android.content.Context
import android.os.Environment
import java.io.File

object AlpineSandbox {
    private const val ASSET_ROOTFS = "alpine-minirootfs-aarch64.tar.gz"

    lateinit var nativeLibDir: String
        private set
    lateinit var alpineRootDir: File
        private set
    lateinit var tmpDir: File
        private set
    lateinit var resolvConfFile: File
        private set

    private var pathsInitialized = false

    fun ensureInit(context: Context) {
        if (pathsInitialized) return
        synchronized(this) {
            if (pathsInitialized) return
            val appCtx = context.applicationContext
            nativeLibDir = appCtx.applicationInfo.nativeLibraryDir
            alpineRootDir = File(appCtx.filesDir, "alpine")
            tmpDir = File(appCtx.cacheDir, "proot_tmp").apply { mkdirs() }
            resolvConfFile = File(appCtx.filesDir, "alpine_resolv.conf")
            pathsInitialized = true
        }
    }

    fun isInstalled(context: Context): Boolean {
        ensureInit(context)
        return File(alpineRootDir, ".installed").exists() &&
            File(alpineRootDir, "bin/busybox").exists()
    }

    @Synchronized
    fun ensureInstalled(context: Context): Result<Unit> {
        ensureInit(context)
        if (isInstalled(context)) {
            ensureRuntimeFiles()
            return Result.success(Unit)
        }
        return runCatching {
            val appCtx = context.applicationContext
            val tmpTar = File(appCtx.cacheDir, ASSET_ROOTFS)
            appCtx.assets.open(ASSET_ROOTFS).use { input ->
                tmpTar.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (alpineRootDir.exists()) {
                alpineRootDir.deleteRecursively()
            }
            alpineRootDir.mkdirs()

            val proc = ProcessBuilder(
                "/system/bin/tar", "-xzf", tmpTar.absolutePath, "-C", alpineRootDir.absolutePath
            ).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            tmpTar.delete()
            if (code != 0) {
                throw IllegalStateException("tar exited with $code: $out")
            }

            ensureRuntimeFiles()
            File(alpineRootDir, ".installed").writeText("alpine-3.25.0-aarch64\n")
        }
    }

    private fun ensureRuntimeFiles() {
        File(alpineRootDir, "root/home").mkdirs()
        File(alpineRootDir, "mnt").mkdirs()
        File(alpineRootDir, "etc").mkdirs()
        val dns = "nameserver 1.1.1.1\nnameserver 8.8.8.8\n"
        if (!resolvConfFile.exists()) resolvConfFile.writeText(dns)
        val etcResolv = File(alpineRootDir, "etc/resolv.conf")
        if (!etcResolv.exists()) etcResolv.writeText(dns)
    }

    fun androidMountPoints(): List<Pair<File, String>> = listOf(
        Environment.getExternalStorageDirectory() to "/mnt/sdcard",
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) to "/mnt/downloads",
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) to "/mnt/pictures"
    )

    fun resolveSandboxPath(rawPath: String?, mountAndroidDirs: Boolean): File {
        val p = rawPath?.trim().orEmpty()
        val alpineHome = File(alpineRootDir, "root").apply { mkdirs() }
        if (p.isEmpty() || p == "~") return alpineHome
        if (p.startsWith("~/")) return File(alpineHome, p.removePrefix("~/"))
        if (p == "/root/home" || p.startsWith("/root/home/")) {
            val rel = p.removePrefix("/root/home").trimStart('/')
            return if (rel.isEmpty()) ToolDaemon.homeDir else File(ToolDaemon.homeDir, rel)
        }
        if (mountAndroidDirs) {
            for ((hostDir, guestPath) in androidMountPoints()) {
                if (p == guestPath || p.startsWith("$guestPath/")) {
                    val rel = p.removePrefix(guestPath).trimStart('/')
                    return if (rel.isEmpty()) hostDir else File(hostDir, rel)
                }
            }
        }
        return if (p.startsWith("/")) {
            File(alpineRootDir, p.removePrefix("/"))
        } else {
            File(alpineHome, p)
        }
    }

    fun wrapCommand(
        rawCommand: String,
        guestWorkDir: String = "/root",
        mountAndroidDirs: Boolean = false
    ): String {
        ensureRuntimeFiles()
        val prootBin = File(nativeLibDir, "libproot.so").absolutePath
        val loader = File(nativeLibDir, "libproot_loader.so").absolutePath
        val loader32 = File(nativeLibDir, "libproot_loader32.so").absolutePath

        val binds = buildList {
            add("-b /dev")
            add("-b /proc")
            add("-b ${shQuote(resolvConfFile.absolutePath)}:/etc/resolv.conf")
            add("-b ${shQuote(ToolDaemon.homeDir.absolutePath)}:/root/home")
            if (mountAndroidDirs) {
                for ((hostDir, guestPath) in androidMountPoints()) {
                    if (hostDir.exists()) {
                        File(alpineRootDir, guestPath.removePrefix("/")).mkdirs()
                        add("-b ${shQuote(hostDir.absolutePath)}:$guestPath")
                    }
                }
            }
        }.joinToString(" ")

        val safeWork = guestWorkDir.trim().ifBlank { "/root" }
        val innerScript = "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin HOME=/root TERM=xterm-256color; $rawCommand"
        return buildString {
            append("export LD_LIBRARY_PATH=${shQuote("$nativeLibDir:/system/lib64:/apex/com.android.runtime/lib64")} ")
            append("PROOT_TMP_DIR=${shQuote(tmpDir.absolutePath)} ")
            append("PROOT_LOADER=${shQuote(loader)} ")
            append("PROOT_LOADER_32=${shQuote(loader32)}; ")
            append("exec ${shQuote(prootBin)} --link2symlink -r ${shQuote(alpineRootDir.absolutePath)} -0 ")
            append("-w ${shQuote(safeWork)} $binds ")
            append("/bin/sh -c ${shQuote(innerScript)}")
        }
    }

    private fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
