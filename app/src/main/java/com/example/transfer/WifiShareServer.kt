package com.example.transfer

import com.example.model.WifiServerState
import com.example.model.WifiSharedItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

class WifiShareServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val downloadCounter = AtomicInteger(0)
    private var currentItems: List<WifiSharedItem> = emptyList()
    private var currentIp: String = "127.0.0.1"
    private var currentPort: Int = 0

    private val _state = MutableStateFlow<WifiServerState>(WifiServerState.Stopped)
    val state: StateFlow<WifiServerState> = _state.asStateFlow()

    fun start(items: List<WifiSharedItem>) {
        stop()
        if (items.isEmpty()) return

        currentItems = items
        downloadCounter.set(0)

        try {
            val socket = ServerSocket(0)
            serverSocket = socket
            val port = socket.localPort
            val ip = findLocalIpv4Address() ?: "127.0.0.1"
            currentIp = ip
            currentPort = port
            val url = "http://$ip:$port"

            _state.value = WifiServerState.Running(
                url = url,
                ipAddress = ip,
                port = port,
                items = items,
                downloadCount = 0
            )

            acceptJob = scope.launch {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }
        } catch (e: Exception) {
            _state.value = WifiServerState.Error(e.message ?: "Gagal memulai server Wi-Fi")
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        currentItems = emptyList()
        _state.value = WifiServerState.Stopped
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine() ?: return
            // Drain headers
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }

            val parts = requestLine.split(" ")
            val path = parts.getOrNull(1) ?: "/"
            val out = BufferedOutputStream(socket.getOutputStream())

            when {
                path == "/" || path.startsWith("/?") -> {
                    val html = buildPortalHtml(currentItems).toByteArray(Charsets.UTF_8)
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: text/html; charset=utf-8\r\n")
                        append("Content-Length: ${html.size}\r\n")
                        append("Connection: close\r\n\r\n")
                    }.toByteArray(Charsets.US_ASCII)
                    out.write(headers)
                    out.write(html)
                    out.flush()
                }
                path.startsWith("/download/") -> {
                    val idxStr = path.removePrefix("/download/").substringBefore("?").substringBefore("/")
                    val index = idxStr.toIntOrNull()
                    val item = index?.let { currentItems.getOrNull(it) }
                    if (item == null || !item.file.exists()) {
                        sendNotFound(out)
                        return
                    }
                    val file = item.file
                    val encodedName = URLEncoder.encode(file.name, "UTF-8").replace("+", "%20")
                    val mimeType = if (file.name.endsWith(".apks", true)) {
                        "application/octet-stream"
                    } else {
                        "application/vnd.android.package-archive"
                    }
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: $mimeType\r\n")
                        append("Content-Length: ${file.length()}\r\n")
                        append("Content-Disposition: attachment; filename=\"${file.name}\"; filename*=UTF-8''$encodedName\r\n")
                        append("Connection: close\r\n\r\n")
                    }.toByteArray(Charsets.US_ASCII)
                    out.write(headers)

                    BufferedInputStream(FileInputStream(file), 64 * 1024).use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                    out.flush()

                    val newCount = downloadCounter.incrementAndGet()
                    val current = _state.value
                    if (current is WifiServerState.Running) {
                        _state.value = current.copy(downloadCount = newCount)
                    }
                }
                else -> sendNotFound(out)
            }
        }
    }

    private fun sendNotFound(out: BufferedOutputStream) {
        val body = "404 Not Found".toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 404 Not Found\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            .toByteArray(Charsets.US_ASCII)
        out.write(headers)
        out.write(body)
        out.flush()
    }

    private fun buildPortalHtml(items: List<WifiSharedItem>): String {
        val cards = items.mapIndexed { idx, item ->
            val sizeLabel = formatBytes(item.sizeBytes)
            """
            <div class="card">
              <div class="meta">
                <div class="title">${escapeHtml(item.displayName)}</div>
                <div class="sub">${escapeHtml(item.packageName)} • v${escapeHtml(item.versionName)} • $sizeLabel</div>
              </div>
              <a class="btn" href="/download/$idx">Unduh APK</a>
            </div>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html lang="id">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <title>KirimAPK • Unduh File APK</title>
          <style>
            body { font-family: system-ui, -apple-system, sans-serif; background: #f4f7f5; color: #10211c; margin: 0; padding: 20px; }
            .wrap { max-width: 520px; margin: 0 auto; }
            .hero { background: linear-gradient(135deg, #074e3c, #00a878); color: #fff; padding: 22px; border-radius: 20px; margin-bottom: 18px; }
            .hero h1 { margin: 0 0 6px; font-size: 22px; }
            .hero p { margin: 0; opacity: 0.9; font-size: 14px; }
            .card { background: #fff; border-radius: 16px; padding: 16px; margin-bottom: 12px; box-shadow: 0 4px 14px rgba(0,0,0,0.06); display: flex; justify-content: space-between; align-items: center; gap: 12px; }
            .title { font-weight: 700; font-size: 16px; margin-bottom: 4px; }
            .sub { font-size: 12px; color: #52635d; word-break: break-all; }
            .btn { background: #00a878; color: #fff; text-decoration: none; font-weight: 700; padding: 11px 16px; border-radius: 12px; white-space: nowrap; font-size: 14px; }
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="hero">
              <h1>KirimAPK</h1>
              <p>Pilih aplikasi di bawah untuk langsung mengunduh file APK ke perangkat Anda.</p>
            </div>
            $cards
          </div>
        </body>
        </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }

    private fun findLocalIpv4Address(): String? {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null
        val candidates = ArrayList<Pair<String, String>>()
        for (ni in interfaces) {
            if (!ni.isUp || ni.isLoopback) continue
            for (addr in ni.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    candidates.add(ni.name.lowercase() to (addr.hostAddress ?: continue))
                }
            }
        }
        val preferred = candidates.firstOrNull { (name, _) ->
            name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan")
        }
        return (preferred ?: candidates.firstOrNull())?.second
    }
}
