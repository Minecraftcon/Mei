package com.shado.localai.tools

import android.content.Context
import android.os.Environment
import java.io.File

object AlpineSandbox {
    private const val ASSET_ROOTFS = "alpine-minirootfs-aarch64.tgz"

    data class SandboxTestResult(
        val success: Boolean,
        val networkOk: Boolean?,
        val storageOk: Boolean?,
        val logs: String
    )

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
    fun ensureInstalled(
        context: Context,
        enableNetworking: Boolean = true,
        onStatus: ((String) -> Unit)? = null
    ): Result<Unit> {
        ensureInit(context)
        if (isInstalled(context)) {
            ensureRuntimeFiles(enableNetworking)
            return Result.success(Unit)
        }
        return runCatching {
            val appCtx = context.applicationContext
            onStatus?.invoke("extracting rootfs...")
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

            ensureRuntimeFiles(enableNetworking)
            File(alpineRootDir, ".installed").writeText("alpine-3.25.0-aarch64\n")
        }
    }

    fun ensureRuntimeFiles(enableNetworking: Boolean = true) {
        File(alpineRootDir, "root/home").mkdirs()
        File(alpineRootDir, "mnt").mkdirs()
        File(alpineRootDir, "etc").mkdirs()
        val etcResolv = File(alpineRootDir, "etc/resolv.conf")
        if (enableNetworking) {
            val dns = "nameserver 1.1.1.1\nnameserver 8.8.8.8\n"
            resolvConfFile.writeText(dns)
            etcResolv.writeText(dns)
        } else {
            resolvConfFile.writeText("")
            etcResolv.writeText("")
        }
    }

    fun androidMountPoints(): List<Pair<File, String>> {
        val ext = Environment.getExternalStorageDirectory()
        return listOf(
            ext to "/mnt/sdcard",
            ext to "/storage/emulated/0",
            ext to "/sdcard",
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) to "/mnt/downloads",
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) to "/mnt/pictures"
        )
    }

    fun artifactDir(context: Context, conversationId: Long): File =
        File(context.applicationContext.filesDir, "Artifact/$conversationId").apply { mkdirs() }

    fun artifactDirForId(conversationId: Long): File =
        File(alpineRootDir.parentFile ?: ToolDaemon.homeDir.parentFile!!, "Artifact/$conversationId").apply { mkdirs() }

    fun resolveSandboxPath(rawPath: String?, mountAndroidDirs: Boolean, conversationId: Long = 0L): File {
        val p = rawPath?.trim().orEmpty()
        val alpineHome = File(alpineRootDir, "root").apply { mkdirs() }
        if (p.isEmpty() || p == "~") return alpineHome
        if (p.startsWith("~/")) return File(alpineHome, p.removePrefix("~/"))
        if (conversationId > 0L && (p == "/artifacts" || p.startsWith("/artifacts/"))) {
            val rel = p.removePrefix("/artifacts").trimStart('/')
            val art = artifactDirForId(conversationId)
            return if (rel.isEmpty()) art else File(art, rel)
        }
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
        mountAndroidDirs: Boolean = false,
        enableNetworking: Boolean = true,
        conversationId: Long = 0L
    ): String {
        ensureRuntimeFiles(enableNetworking)
        val prootBin = File(nativeLibDir, "libproot.so").absolutePath
        val loader = File(nativeLibDir, "libproot_loader.so").absolutePath
        val loader32 = File(nativeLibDir, "libproot_loader32.so").absolutePath

        val binds = buildList {
            add("-b /dev")
            add("-b /proc")
            if (enableNetworking) {
                add("-b ${shQuote(resolvConfFile.absolutePath)}:/etc/resolv.conf")
            }
            add("-b ${shQuote(ToolDaemon.homeDir.absolutePath)}:/root/home")
            if (conversationId > 0L) {
                val artHost = artifactDirForId(conversationId)
                File(alpineRootDir, "artifacts").mkdirs()
                add("-b ${shQuote(artHost.absolutePath)}:/artifacts")
            }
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

    fun runDirectCommand(
        context: Context,
        rawCommand: String,
        mountAndroidDirs: Boolean,
        enableNetworking: Boolean
    ): Pair<Int, String> {
        ensureInit(context)
        val wrapped = wrapCommand(
            rawCommand = rawCommand,
            guestWorkDir = "/root",
            mountAndroidDirs = mountAndroidDirs,
            enableNetworking = enableNetworking
        )
        val proc = ProcessBuilder("/system/bin/sh", "-c", wrapped)
            .directory(ToolDaemon.homeDir.apply { mkdirs() })
            .redirectErrorStream(true)
            .start()
        val out = proc.inputStream.bufferedReader().readText()
        val code = proc.waitFor()
        return code to out
    }

    fun runSelfTest(
        context: Context,
        enableNetworking: Boolean,
        mountAndroidDirs: Boolean,
        onStep: (String) -> Unit
    ): SandboxTestResult {
        val logBuf = StringBuilder()
        fun log(msg: String) {
            logBuf.appendLine(msg)
        }

        val installRes = ensureInstalled(context, enableNetworking) { msg ->
            onStep(msg)
            log(msg)
        }
        if (installRes.isFailure) {
            val err = installRes.exceptionOrNull()?.stackTraceToString() ?: "Unknown extraction error"
            log("Extraction failed:\n$err")
            return SandboxTestResult(success = false, networkOk = null, storageOk = null, logs = logBuf.toString().trim())
        }

        onStep("setting up network...")
        ensureRuntimeFiles(enableNetworking)
        log("Network mode: ${if (enableNetworking) "enabled (DNS 1.1.1.1, 8.8.8.8)" else "disabled"}")

        onStep("setting up storage...")
        if (mountAndroidDirs) {
            for ((hostDir, guestPath) in androidMountPoints()) {
                if (hostDir.exists()) {
                    File(alpineRootDir, guestPath.removePrefix("/")).mkdirs()
                }
            }
            log("Storage mounts prepared (/mnt/sdcard, /storage/emulated/0, /sdcard)")
        } else {
            log("Storage access: isolated")
        }

        onStep("testing...")
        val (shellCode, shellOut) = runCatching {
            runDirectCommand(context, "uname -m && echo SHELL_OK", mountAndroidDirs, enableNetworking)
        }.getOrElse {
            -1 to (it.message ?: "proot execution failed")
        }
        log("Shell test (exit=$shellCode): ${shellOut.trim()}")
        if (shellCode != 0 || !shellOut.contains("SHELL_OK")) {
            return SandboxTestResult(
                success = false,
                networkOk = if (enableNetworking) false else null,
                storageOk = if (mountAndroidDirs) false else null,
                logs = logBuf.toString().trim()
            )
        }

        val networkOk: Boolean? = if (enableNetworking) {
            val (netCode, netOut) = runCatching {
                runDirectCommand(
                    context,
                    "wget -q --spider --timeout=5 http://dl-cdn.alpinelinux.org/alpine/ && echo NET_OK || (nc -z -w 4 1.1.1.1 53 && echo NET_OK)",
                    mountAndroidDirs,
                    enableNetworking = true
                )
            }.getOrElse { -1 to (it.message ?: "network test failed") }
            val ok = netCode == 0 && netOut.contains("NET_OK")
            log("Network test (exit=$netCode): ${if (ok) "OK" else "BAD"} ${netOut.trim()}")
            ok
        } else {
            null
        }

        val storageOk: Boolean? = if (mountAndroidDirs) {
            val (stCode, stOut) = runCatching {
                runDirectCommand(
                    context,
                    "ls -A /storage/emulated/0 >/dev/null 2>&1 && ls -A /mnt/sdcard >/dev/null 2>&1 && echo STORAGE_OK",
                    mountAndroidDirs = true,
                    enableNetworking = enableNetworking
                )
            }.getOrElse { -1 to (it.message ?: "storage test failed") }
            val ok = stCode == 0 && stOut.contains("STORAGE_OK")
            log("Storage test (exit=$stCode): ${if (ok) "OK" else "BAD"} ${stOut.trim()}")
            ok
        } else {
            null
        }

        return SandboxTestResult(
            success = true,
            networkOk = networkOk,
            storageOk = storageOk,
            logs = logBuf.toString().trim()
        )
    }

    private fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
