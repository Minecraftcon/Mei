package com.shado.localai.tools

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object AlpineSandbox : SandboxRuntime {
    @Volatile
    var separateIncognitoSandbox: Boolean = true
    private fun alpineArch(): String = when (Build.SUPPORTED_ABIS.firstOrNull()) {
        "x86_64" -> "x86_64"
        "x86" -> "x86"
        "armeabi-v7a" -> "armv7"
        else -> "aarch64"
    }

    private fun releasesBase(arch: String): String =
        "https://dl-cdn.alpinelinux.org/alpine/latest-stable/releases/$arch/"

    data class SandboxTestResult(
        val success: Boolean,
        val networkOk: Boolean?,
        val storageOk: Boolean?,
        val utilitiesOk: Boolean? = null,
        val pythonOk: Boolean? = null,
        val logs: String
    )

    data class DirStat(
        val name: String,
        val path: String,
        val sizeBytes: Long,
        val fileCount: Long
    )

    data class MountStat(
        val hostPath: String,
        val guestPath: String,
        val exists: Boolean
    )

    /** Host-side inventory of everything the sandbox touches on disk. */
    data class SandboxStats(
        val installed: Boolean,
        val archiveName: String?,
        val hostArch: String,
        val rootfsPath: String,
        val totalSizeBytes: Long,
        val totalFileCount: Long,
        val breakdown: List<DirStat>,
        val workspacePath: String,
        val workspaceSizeBytes: Long,
        val workspaceFileCount: Long,
        val artifactsPath: String,
        val artifactsSizeBytes: Long,
        val artifactsConversationCount: Int,
        val prootTmpSizeBytes: Long,
        val prootBinaryBytes: Long?,
        val prootLoaderBytes: Long?,
        val prootLoader32Bytes: Long?,
        val resolvServers: List<String>,
        val fontsSizeBytes: Long,
        val fontsFileCount: Long,
        val mounts: List<MountStat>,
        val storagePath: String,
        val storageTotalBytes: Long,
        val storageFreeBytes: Long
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

    private fun measureDir(dir: File): Pair<Long, Long> {
        if (!dir.exists()) return 0L to 0L
        var bytes = 0L
        var count = 0L
        runCatching {
            dir.walkTopDown().forEach { f ->
                if (f.isFile) {
                    bytes += f.length()
                    count++
                }
            }
        }
        return bytes to count
    }

    /** Walks the rootfs/workspace/artifacts and snapshots sizes for the stats screen. */
    fun collectStats(context: Context): SandboxStats {
        ensureInit(context)
        val appCtx = context.applicationContext
        runCatching { ToolDaemon.ensureInit(appCtx) }

        val (totalBytes, totalFiles) = measureDir(alpineRootDir)
        val breakdown = alpineRootDir.listFiles()
            ?.filter { it.isDirectory }
            ?.map { child ->
                val (bytes, count) = measureDir(child)
                DirStat(child.name, child.absolutePath, bytes, count)
            }
            ?.filter { it.sizeBytes > 0 || it.fileCount > 0 }
            ?.sortedByDescending { it.sizeBytes }
            .orEmpty()

        val workspaceDir = runCatching { ToolDaemon.homeDir }.getOrElse { File(appCtx.filesDir, "home") }
        val (workspaceBytes, workspaceFiles) = measureDir(workspaceDir)

        val artifactsDir = File(appCtx.filesDir, "Artifact")
        val artifactDirs = artifactsDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        var artifactsBytes = 0L
        artifactDirs.forEach { artifactsBytes += measureDir(it).first }

        fun nativeLibSize(name: String): Long? =
            File(nativeLibDir, name).takeIf { it.exists() }?.length()

        val resolvServers = runCatching {
            resolvConfFile.readLines()
                .filter { it.startsWith("nameserver") }
                .map { it.removePrefix("nameserver").trim() }
                .filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())

        val fontsDir = File(alpineRootDir, "usr/share/fonts/android")
        val (fontsBytes, fontsFiles) = measureDir(fontsDir)

        val statFs = runCatching { StatFs(appCtx.filesDir.path) }.getOrNull()

        return SandboxStats(
            installed = isInstalled(appCtx),
            archiveName = runCatching {
                File(alpineRootDir, ".installed").readText().trim().takeIf { it.isNotEmpty() }
            }.getOrNull(),
            hostArch = alpineArch(),
            rootfsPath = alpineRootDir.absolutePath,
            totalSizeBytes = totalBytes,
            totalFileCount = totalFiles,
            breakdown = breakdown,
            workspacePath = workspaceDir.absolutePath,
            workspaceSizeBytes = workspaceBytes,
            workspaceFileCount = workspaceFiles,
            artifactsPath = artifactsDir.absolutePath,
            artifactsSizeBytes = artifactsBytes,
            artifactsConversationCount = artifactDirs.size,
            prootTmpSizeBytes = measureDir(tmpDir).first,
            prootBinaryBytes = nativeLibSize("libproot.so"),
            prootLoaderBytes = nativeLibSize("libproot_loader.so"),
            prootLoader32Bytes = nativeLibSize("libproot_loader32.so"),
            resolvServers = resolvServers,
            fontsSizeBytes = fontsBytes,
            fontsFileCount = fontsFiles,
            mounts = androidMountPoints().map { (host, guest) ->
                MountStat(host.absolutePath, guest, host.exists())
            },
            storagePath = appCtx.filesDir.path,
            storageTotalBytes = statFs?.totalBytes ?: 0L,
            storageFreeBytes = statFs?.availableBytes ?: 0L
        )
    }

    @Synchronized
    fun ensureInstalled(
        context: Context,
        enableNetworking: Boolean = true,
        onArchiveName: ((String) -> Unit)? = null,
        onStatus: ((String, Float?) -> Unit)? = null
    ): Result<Unit> {
        ensureInit(context)
        if (isInstalled(context)) {
            ensureRuntimeFiles(enableNetworking)
            ensureAndroidFontsInstalled(onStatus)
            return Result.success(Unit)
        }
        return runCatching {
            val appCtx = context.applicationContext
            onStatus?.invoke("checking latest alpine release...", null)

            val arch = alpineArch()
            val releasesBase = releasesBase(arch)
            val yamlConn = (URL("${releasesBase}latest-releases.yaml").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "LocalAI/1.0")
            }
            val yaml = try {
                if (yamlConn.responseCode !in 200..299) {
                    throw IllegalStateException("Failed to fetch release index: HTTP ${yamlConn.responseCode}")
                }
                yamlConn.inputStream.bufferedReader().readText()
            } finally {
                yamlConn.disconnect()
            }

            val fileMatch = Regex("""file:\s*(alpine-minirootfs-[^\s]+-${Regex.escape(arch)}\.tar\.gz)""").find(yaml)
                ?: throw IllegalStateException("Could not find $arch minirootfs in latest-releases.yaml")
            val fileName = fileMatch.groupValues[1]
            onArchiveName?.invoke(fileName)
            val yamlSize = Regex("""file:\s*${Regex.escape(fileName)}[\s\S]*?size:\s*(\d+)""")
                .find(yaml)?.groupValues?.get(1)?.toLongOrNull() ?: -1L

            val tmpTar = File(appCtx.cacheDir, fileName)
            val dlConn = (URL("$releasesBase$fileName").openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", "LocalAI/1.0")
            }
            try {
                if (dlConn.responseCode !in 200..299) {
                    throw IllegalStateException("Download failed: HTTP ${dlConn.responseCode}")
                }
                val totalBytes = dlConn.contentLengthLong.takeIf { it > 0 } ?: yamlSize
                val buf = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastReportMs = 0L
                dlConn.inputStream.use { input ->
                    tmpTar.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L) {
                                lastReportMs = now
                                val pct = if (totalBytes > 0) (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else null
                                val dlMb = String.format("%.1f", downloaded / (1024f * 1024f))
                                val label = if (totalBytes > 0) {
                                    val totMb = String.format("%.1f", totalBytes / (1024f * 1024f))
                                    "$fileName ($dlMb / $totMb MB)"
                                } else {
                                    "$fileName ($dlMb MB)"
                                }
                                onStatus?.invoke(label, pct)
                            }
                        }
                    }
                }
            } finally {
                dlConn.disconnect()
            }

            onStatus?.invoke("extracting rootfs...", null)
            if (alpineRootDir.exists()) {
                alpineRootDir.deleteRecursively()
            }
            alpineRootDir.mkdirs()

            val proc = ProcessBuilder(
                "/system/bin/tar", "-xzf", tmpTar.absolutePath, "-C", alpineRootDir.absolutePath, "--no-same-owner"
            ).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            tmpTar.delete()
            if (code != 0) {
                throw IllegalStateException("tar exited with $code: $out")
            }

            ensureRuntimeFiles(enableNetworking)
            ensureAndroidFontsInstalled(onStatus)
            File(alpineRootDir, ".installed").writeText("$fileName\n")
        }
    }

    /**
     * Wipes the installed Alpine rootfs and re-runs installation (download +
     * extract) from scratch. Used by Settings > Sandbox > Reset Sandbox settings.
     * Callers should kill running sandbox tasks first.
     */
    @Synchronized
    fun resetAndReinstall(
        context: Context,
        enableNetworking: Boolean = true,
        mountAndroidDirs: Boolean = false,
        installUtilities: Boolean = true,
        installPython: Boolean = true,
        onArchiveName: ((String) -> Unit)? = null,
        onStatus: ((String, Float?) -> Unit)? = null
    ): Result<Unit> {
        ensureInit(context)
        onStatus?.invoke("resetting sandbox...", null)
        if (alpineRootDir.exists()) {
            alpineRootDir.deleteRecursively()
        }
        val installed = ensureInstalled(context, enableNetworking, onArchiveName, onStatus)
        if (installed.isFailure) return installed

        if (mountAndroidDirs) {
            for ((hostDir, guestPath) in androidMountPoints()) {
                if (hostDir.exists()) {
                    File(alpineRootDir, guestPath.removePrefix("/")).mkdirs()
                }
            }
        }

        if (installUtilities || installPython) {
            onStatus?.invoke("Updating...", null)
            runCatching {
                runStreamingCommand(context, "apk update --progress", mountAndroidDirs = false, enableNetworking = true) { }
            }
        }
        if (installUtilities) {
            onStatus?.invoke("Installing utilities...", null)
            runCatching {
                runStreamingCommand(
                    context,
                    "apk add --progress --no-cache bash curl wget git jq file coreutils grep sed unzip ca-certificates fontconfig",
                    mountAndroidDirs = false,
                    enableNetworking = true
                ) { }
            }
        }
        if (installPython) {
            onStatus?.invoke("Installing Python...", null)
            runCatching {
                runStreamingCommand(
                    context,
                    "apk add --progress --no-cache python3 py3-pip py3-numpy py3-pillow py3-matplotlib && rm -f /usr/lib/python*/EXTERNALLY-MANAGED",
                    mountAndroidDirs = false,
                    enableNetworking = true
                ) { }
            }
            onStatus?.invoke("Installing doc libraries...", null)
            runCatching {
                runStreamingCommand(
                    context,
                    "pip3 install --quiet --no-cache-dir reportlab pypdf python-docx openpyxl",
                    mountAndroidDirs = false,
                    enableNetworking = true
                ) { }
            }
        }
        return Result.success(Unit)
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

    /**
     * Copies the device's system fonts into the sandbox on startup so document
     * generation (reportlab/PIL/weasyprint/matplotlib) never has to hunt for or
     * download fonts. Copied files land in /usr/share/fonts/android inside the
     * guest, which fontconfig scans by default. Incremental: a signature marker
     * (file names + sizes) makes repeat startups a no-op unless fonts change.
     */
    fun ensureAndroidFontsInstalled(onStatus: ((String, Float?) -> Unit)? = null) {
        runCatching {
            val sourceDirs = listOf(
                "/system/fonts",
                "/product/fonts",
                "/system/product/fonts",
                "/odm/fonts"
            ).map { File(it) }.filter { it.isDirectory }
            if (sourceDirs.isEmpty()) return

            val byName = LinkedHashMap<String, File>()
            for (dir in sourceDirs) {
                for (f in dir.listFiles().orEmpty()) {
                    if (!f.isFile) continue
                    val ext = f.extension.lowercase()
                    if (ext != "ttf" && ext != "otf" && ext != "ttc") continue
                    byName.putIfAbsent(f.name, f)
                }
            }
            if (byName.isEmpty()) return

            // Prefer core families if we ever hit the cap; largest first within
            // a tier so broad-coverage faces win over narrow display ones.
            fun tier(name: String): Int {
                val n = name.lowercase()
                return when {
                    n.startsWith("roboto") || n.startsWith("notosans-") || n.startsWith("notosans.") ||
                        n.startsWith("notoserif-") || n.startsWith("droidsansmono") ||
                        n.startsWith("notomono") -> 0
                    n.startsWith("noto") -> 1
                    else -> 2
                }
            }
            val sorted = byName.values.sortedWith(
                compareBy<File> { tier(it.name) }.thenByDescending { it.length() }
            )
            val capBytes = 400L * 1024 * 1024
            var total = 0L
            val selected = mutableListOf<File>()
            for (f in sorted) {
                val len = runCatching { f.length() }.getOrDefault(0L)
                if (len <= 0L) continue
                if (total + len > capBytes && selected.isNotEmpty()) break
                selected.add(f)
                total += len
            }
            if (selected.isEmpty()) return

            val signature = selected.joinToString("\n") { "${it.name}:${it.length()}" }.hashCode().toString()
            val destDir = File(alpineRootDir, "usr/share/fonts/android").apply { mkdirs() }
            val marker = File(destDir, ".copied-from-android-v1")
            if (marker.exists() && runCatching { marker.readText().trim() }.getOrNull() == signature) return

            onStatus?.invoke("Copy: System fonts...", null)
            for (f in selected) {
                val dest = File(destDir, f.name)
                if (dest.length() != f.length()) {
                    runCatching { f.copyTo(dest, overwrite = true) }
                }
            }
            runCatching { marker.writeText(signature) }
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

    fun resolveArtifactFile(context: Context, conversationId: Long, rawPath: String): File {
        val p = rawPath.trim()
        return if (p.startsWith("/artifacts/")) {
            File(artifactDir(context, conversationId), p.removePrefix("/artifacts/"))
        } else {
            File(p)
        }
    }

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
        // Tool outputs and the artifact editor may hand back real host paths. Treat those as
        // host paths instead of re-rooting them inside the Alpine tree (which silently wrote
        // to a bogus files/alpine/data/... location).
        val hostFilesDir = ToolDaemon.homeDir.parentFile?.absolutePath
        if (hostFilesDir != null && (p == hostFilesDir || p.startsWith("$hostFilesDir/"))) {
            return File(p)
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

    /** Converts a real host file back to the path the sandbox/model should use. */
    fun toGuestPath(file: File, conversationId: Long = 0L): String {
        val p = file.absolutePath
        if (conversationId > 0L) {
            val art = artifactDirForId(conversationId).absolutePath
            when {
                p == art -> return "/artifacts"
                p.startsWith("$art/") -> return "/artifacts/" + p.removePrefix("$art/")
            }
        }
        val home = ToolDaemon.homeDir.absolutePath
        when {
            p == home -> return "/root/home"
            p.startsWith("$home/") -> return "/root/home/" + p.removePrefix("$home/")
        }
        val root = alpineRootDir.absolutePath
        return when {
            p == root -> "/"
            p.startsWith("$root/") -> "/" + p.removePrefix("$root/")
            else -> p
        }
    }

    fun wrapCommand(
        rawCommand: String,
        guestWorkDir: String = "/root",
        mountAndroidDirs: Boolean = false,
        enableNetworking: Boolean = true,
        conversationId: Long = 0L,
        interactive: Boolean = false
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
            if (conversationId < 0L && separateIncognitoSandbox) {
                val baseDir = alpineRootDir.parentFile ?: ToolDaemon.homeDir.parentFile!!
                val incHome = File(baseDir, "incognito_shared/home").apply { mkdirs() }
                val incRoot = File(baseDir, "incognito_$conversationId/root").apply { mkdirs() }
                val incTmp = File(baseDir, "incognito_$conversationId/tmp").apply { mkdirs() }
                add("-b ${shQuote(incHome.absolutePath)}:/root/home")
                add("-b ${shQuote(incRoot.absolutePath)}:/root")
                add("-b ${shQuote(incTmp.absolutePath)}:/tmp")
            } else {
                add("-b ${shQuote(ToolDaemon.homeDir.absolutePath)}:/root/home")
                if (conversationId < 0L) {
                    val baseDir = alpineRootDir.parentFile ?: ToolDaemon.homeDir.parentFile!!
                    val incRoot = File(baseDir, "incognito_$conversationId/root").apply { mkdirs() }
                    val incTmp = File(baseDir, "incognito_$conversationId/tmp").apply { mkdirs() }
                    add("-b ${shQuote(incRoot.absolutePath)}:/root")
                    add("-b ${shQuote(incTmp.absolutePath)}:/tmp")
                }
            }
            if (conversationId != 0L) {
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
        // Interactive mode (TerminalView PTY): export the same environment, then
        // exec an interactive guest shell inheriting the PTY instead of running
        // a one-shot command. rawCommand is ignored in this mode.
        val guestCommand = if (interactive) "exec /bin/sh" else rawCommand
        val innerScript = "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin HOME=/root TERM=xterm-256color PIP_BREAK_SYSTEM_PACKAGES=1; $guestCommand"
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

    fun runStreamingCommand(
        context: Context,
        rawCommand: String,
        mountAndroidDirs: Boolean,
        enableNetworking: Boolean,
        onSnapshot: ((List<String>) -> Unit)? = null,
        onLine: (String) -> Unit
    ): Int {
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
        val reader = proc.inputStream.bufferedReader()
        val sb = StringBuilder()
        // Optional termEmu rendering for the UI: raw chunks feed a persistent
        // emulator so `\r` progress redraws collapse onto their line instead
        // of flooding the setup screen line-by-line. Snapshots are throttled;
        // onLine keeps the legacy split for the diagnostic log.
        val renderer = onSnapshot?.let { TerminalRender.StreamingRenderer() }
        val chunk = StringBuilder()
        var lastSnapshotMs = 0L
        fun flushSnapshot(force: Boolean) {
            if (renderer == null || onSnapshot == null) return
            if (chunk.isNotEmpty()) {
                renderer.append(chunk.toString())
                chunk.setLength(0)
            }
            val now = System.currentTimeMillis()
            if (force || now - lastSnapshotMs >= 250L) {
                lastSnapshotMs = now
                onSnapshot(renderer.snapshotLines())
            }
        }
        while (true) {
            val ch = reader.read()
            if (ch == -1) break
            if (renderer != null) chunk.append(ch.toChar())
            if (ch == '\n'.code || ch == '\r'.code) {
                val line = sb.toString().trim()
                sb.setLength(0)
                if (line.isNotEmpty()) onLine(line)
                flushSnapshot(force = false)
            } else {
                sb.append(ch.toChar())
                if (chunk.length >= 1024) flushSnapshot(force = false)
            }
        }
        val tail = sb.toString().trim()
        if (tail.isNotEmpty()) onLine(tail)
        flushSnapshot(force = true)
        return proc.waitFor()
    }

    fun runSelfTest(
        context: Context,
        enableNetworking: Boolean,
        mountAndroidDirs: Boolean,
        installUtilities: Boolean = false,
        installPython: Boolean = false,
        onArchiveName: (String) -> Unit = {},
        onStage: (String) -> Unit = {},
        onProgress: (Float?) -> Unit = {},
        onStepLine: (String, String) -> Unit = { _, _ -> },
        onStepSnapshot: (String, List<String>) -> Unit = { _, _ -> }
    ): SandboxTestResult {
        val logBuf = StringBuilder()
        fun log(msg: String) {
            logBuf.appendLine(msg)
        }

        var lastLoggedMsg = ""
        onStage("Fetching")
        val installRes = ensureInstalled(
            context = context,
            enableNetworking = true,
            onArchiveName = onArchiveName
        ) { msg, progress ->
            onProgress(progress)
            when {
                msg.startsWith("Copy: System fonts") -> onStage("Copy: System fonts")
                msg.startsWith("extracting") -> onStage("Extracting")
                msg.contains("MB)") -> {
                    onStage("Downloading")
                    val parts = msg.split(" (", limit = 2)
                    if (parts.size == 2) {
                        onArchiveName(parts[0])
                        onStepLine("download_size", "(${parts[1]}")
                    }
                }
            }
            if (!msg.contains("MB)") || lastLoggedMsg != "downloading") {
                log(msg)
                lastLoggedMsg = if (msg.contains("MB)")) "downloading" else msg
            }
        }
        if (installRes.isFailure) {
            val err = installRes.exceptionOrNull()?.stackTraceToString() ?: "Unknown setup error"
            log("Setup failed:\n$err")
            return SandboxTestResult(success = false, networkOk = null, storageOk = null, logs = logBuf.toString().trim())
        }
        onProgress(1f)

        if (installUtilities || installPython) {
            onStage("Updating")
            onProgress(null)
            ensureRuntimeFiles(enableNetworking = true)
            runCatching {
                runStreamingCommand(
                    context,
                    "apk update --progress",
                    mountAndroidDirs = false,
                    enableNetworking = true,
                    onSnapshot = { lines -> onStepSnapshot("updating", lines) },
                    onLine = { line -> log("[updating] $line") }
                )
            }.onFailure {
                val err = it.message ?: "apk update failed"
                onStepSnapshot("updating", listOf(err))
                log("[updating] $err")
            }
        }

        var utilitiesOk: Boolean? = null
        if (installUtilities) {
            onStage("Downloading Utilities")
            onProgress(null)
            ensureRuntimeFiles(enableNetworking = true)
            val uCode = runCatching {
                runStreamingCommand(
                    context,
                    "apk add --progress --no-cache bash curl wget git jq file coreutils grep sed unzip ca-certificates fontconfig",
                    mountAndroidDirs = false,
                    enableNetworking = true,
                    onSnapshot = { lines -> onStepSnapshot("utilities", lines) },
                    onLine = { line -> log("[utilities] $line") }
                )
            }.getOrElse {
                val err = it.message ?: "utilities install failed"
                onStepSnapshot("utilities", listOf(err))
                log("[utilities] $err")
                -1
            }
            val (uCheck, uOut) = runCatching {
                runDirectCommand(context, "curl --version >/dev/null 2>&1 && git --version >/dev/null 2>&1 && echo UTIL_OK", false, true)
            }.getOrElse { -1 to "" }
            utilitiesOk = uCode == 0 && uCheck == 0 && uOut.contains("UTIL_OK")
            log("Utilities check: ${if (utilitiesOk == true) "OK" else "BAD"}")
        }

        var pythonOk: Boolean? = null
        if (installPython) {
            onStage("Downloading Python")
            onProgress(null)
            ensureRuntimeFiles(enableNetworking = true)
            val pCode = runCatching {
                runStreamingCommand(
                    context,
                    "apk add --progress --no-cache python3 py3-pip py3-numpy py3-pillow py3-matplotlib && rm -f /usr/lib/python*/EXTERNALLY-MANAGED",
                    mountAndroidDirs = false,
                    enableNetworking = true,
                    onSnapshot = { lines -> onStepSnapshot("python", lines) },
                    onLine = { line -> log("[python] $line") }
                )
            }.getOrElse {
                val err = it.message ?: "python install failed"
                onStepSnapshot("python", listOf(err))
                log("[python] $err")
                -1
            }
            val (pCheck, pOut) = runCatching {
                runDirectCommand(
                    context,
                    "python3 -c 'import numpy, PIL, matplotlib; print(\"PY_OK\")' >/dev/null 2>&1 && python3 -m pip --version >/dev/null 2>&1 && ! ls /usr/lib/python*/EXTERNALLY-MANAGED >/dev/null 2>&1 && echo PY_OK",
                    false,
                    true
                )
            }.getOrElse { -1 to "" }
            pythonOk = pCode == 0 && pCheck == 0 && pOut.contains("PY_OK")
            log("Python check: ${if (pythonOk == true) "OK" else "BAD"}")

            // Document libraries models reach for constantly (PDF/DOCX/XLSX
            // generation and manipulation). Preinstall so they never burn
            // turns pip-installing — or failing to — mid-task. Non-fatal:
            // a pip/network failure here must not fail the whole setup.
            onStage("Downloading Doc Libraries")
            onProgress(null)
            runCatching {
                runStreamingCommand(
                    context,
                    "pip3 install --quiet --no-cache-dir reportlab pypdf python-docx openpyxl",
                    mountAndroidDirs = false,
                    enableNetworking = true,
                    onSnapshot = { lines -> onStepSnapshot("python", lines) },
                    onLine = { line -> log("[python] $line") }
                )
            }.onFailure {
                val err = it.message ?: "doc libraries install failed"
                onStepSnapshot("python", listOf(err))
                log("[python] $err (continuing without doc libraries)")
            }
            val (dCheck, dOut) = runCatching {
                runDirectCommand(
                    context,
                    "python3 -c 'import reportlab, pypdf, docx, openpyxl; print(\"DOC_OK\")' >/dev/null 2>&1 && echo DOC_OK",
                    false,
                    true
                )
            }.getOrElse { -1 to "" }
            log("Doc libs check: ${if (dCheck == 0 && dOut.contains("DOC_OK")) "OK" else "BAD (model can pip install on demand)"}")
        }

        onStage("Setting up")
        onProgress(null)
        ensureRuntimeFiles(enableNetworking)
        log("Network mode: ${if (enableNetworking) "enabled (DNS 1.1.1.1, 8.8.8.8)" else "disabled"}")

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

        onStage("Testing")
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
                utilitiesOk = utilitiesOk,
                pythonOk = pythonOk,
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
            utilitiesOk = utilitiesOk,
            pythonOk = pythonOk,
            logs = logBuf.toString().trim()
        )
    }

    fun cleanupDisposableContainer(context: Context, sessionId: Long) {
        if (sessionId >= 0L) return
        ensureInit(context)
        val baseDir = alpineRootDir.parentFile ?: ToolDaemon.homeDir.parentFile ?: context.filesDir
        File(baseDir, "incognito_$sessionId").deleteRecursively()
        File(baseDir, "Artifact/$sessionId").deleteRecursively()
    }

    private fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
