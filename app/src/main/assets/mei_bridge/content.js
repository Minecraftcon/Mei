(() => {
  if (window.__meiBridgeInitialized) return;
  window.__meiBridgeInitialized = true;

  let port = null;
  function connect() {
    try {
      port = browser.runtime.connectNative("mei_bridge");
      try {
        port.postMessage({
          type: "hello",
          isTop: window === window.top,
          url: location.href
        });
      } catch (_) {}
      port.onMessage.addListener(async (msg) => {
        if (!msg || !msg.id) return;
        try {
          if (msg.type === "upload_file") {
            const el = document.querySelector(msg.selector);
            if (!el) {
              port.postMessage({ id: msg.id, error: "File input not found" });
              return;
            }
            const binStr = atob(msg.base64 || "");
            const bytes = new Uint8Array(binStr.length);
            for (let i = 0; i < binStr.length; i++) bytes[i] = binStr.charCodeAt(i);
            const file = new File([bytes], msg.filename || "file", {
              type: msg.mime || "application/octet-stream"
            });
            const dt = new DataTransfer();
            dt.items.add(file);
            el.files = dt.files;
            el.dispatchEvent(new Event("input", { bubbles: true }));
            el.dispatchEvent(new Event("change", { bubbles: true }));
            port.postMessage({ id: msg.id, result: JSON.stringify({ uploaded: true, filename: file.name, size: file.size }) });
            return;
          }
          const fn = new Function("return (async () => {\n" + (msg.script || "") + "\n})()");
          const out = await fn();
          port.postMessage({
            id: msg.id,
            result: out === undefined ? "null" : JSON.stringify(out)
          });
        } catch (err) {
          port.postMessage({
            id: msg.id,
            error: String(err && err.message ? err.message : err)
          });
        }
      });
      port.onDisconnect.addListener(() => {
        port = null;
        setTimeout(connect, 300);
      });
    } catch (_) {
      port = null;
      setTimeout(connect, 300);
    }
  }
  connect();
})();
