# LocalAI — Future Plans

## Alpine `proot` + Tool Execution Sandbox

### Goal
Integrate a lightweight, unprivileged **Alpine Linux `proot`** userland inside LocalAI so models with **Tools** enabled (`supportsTools = true`) can execute shell/Python/CLI commands safely on-device without Termux or root.

### Architecture
1. **Native Binaries (`jniLibs/arm64-v8a/`)**
   - Bundle `proot` (and `libtalloc` / loader if needed) as `.so` files in `app/src/main/jniLibs/arm64-v8a/` (`libproot.so`, `libproot-loader.so`) so Android 10+ `W^X` / SELinux allows `execve()` from `nativeLibraryDir`.
2. **Alpine Minirootfs Setup**
   - Download or bundle `alpine-minirootfs-*-aarch64.tar.gz` (~3–5 MB) and extract on first tool enable into `context.filesDir/alpine/`.
   - Configure `/etc/resolv.conf` (`1.1.1.1` / `8.8.8.8`) and `PROOT_TMP_DIR` pointing to `context.cacheDir`.
3. **Tool Schema & Execution Loop**
   - Extend `LocalAiClient` (`OPENAI_COMPATIBLE`, `GEMINI`, `ANTHROPIC`, `COHERE`) to send `tools` definitions (e.g., `run_shell(command: String)`) when `activeModel.supportsTools == true` and parse `tool_calls` / `tool_use` / `functionCall`.
   - Run `proot` commands inside `ChatViewModel` on `Dispatchers.IO` with:
     - Hard timeout (e.g., 20s)
     - Output truncation (e.g., max 8 KB `stdout` + `stderr`)
     - Isolated `filesDir/alpine` root (no `/sdcard` bind mount unless explicitly opted in)
4. **UI Integration**
   - Collapsible tool-call / terminal output block inside assistant messages (similar to `ReasoningBuffer`) with optional confirmation toggle in Settings.
