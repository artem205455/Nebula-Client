package com.nebula.client.net

import com.nebula.client.core.Brand
import com.nebula.client.core.Log
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.HashMap
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * The one way this mod reaches Nebula's own hosts.
 *
 * Every request the client makes — the batch API, the profile of the Minecraft
 * account the launcher named, and the cosmetic images — passes through here, so
 * the mode the launcher wrote is the mode of every request rather than a label
 * somewhere else. Three modes, from [NetMode]:
 *
 * - `direct` — an ordinary connection, with no proxy of any kind: the JVM's own
 *   proxy settings are not consulted, so "direct" means direct;
 * - `tor` — the SOCKS5 tunnel of [Socks5], with the name resolved by the proxy;
 * - `auto` — the tunnel, and a direct connection only when the proxy is not
 *   running.
 *
 * Microsoft's sign-in, Xbox Live, Minecraft's services and Mojang's metadata
 * are never sent through the proxy, in any mode ([DirectHosts]): the game's
 * own connection is the game's, and this mod does not change it.
 *
 * Two things are deliberately absent. TLS is never relaxed — the tunnel carries
 * the same certificate check as a direct connection, because a proxy is not a
 * reason to stop verifying the server at the far end. And a proxy that answers
 * and refuses is an error, never a quiet direct request: that fallback is the
 * leak the mode exists to prevent, so only a proxy that is not there is
 * [NetMode.AUTO]'s case.
 *
 * A mode this build cannot read is [refuse]: every request then fails with
 * that reason instead of going somewhere nobody chose.
 */
object Network {

    /** The local Tor daemon's SOCKS5 port, which is the default and needs no setting. */
    const val DEFAULT_SOCKS5 = "127.0.0.1:9050"

    private val UTF8 = Charsets.UTF_8
    private const val MAX_LINE = 8192

    @Volatile
    private var currentMode = NetMode.DIRECT

    @Volatile
    private var proxyAddress = DEFAULT_SOCKS5

    @Volatile
    private var refusalReason = ""

    /** Installs the mode the launcher wrote, and clears any earlier refusal. */
    @JvmStatic
    fun configure(next: NetMode?, address: String?) {
        currentMode = next ?: NetMode.DIRECT
        val named = (address ?: "").trim()
        proxyAddress = if (named.isEmpty()) DEFAULT_SOCKS5 else named
        refusalReason = ""
    }

    /** Refuses every request, with one reason this build can explain. */
    @JvmStatic
    fun refuse(reason: String?) {
        refusalReason = (reason ?: "").trim()
    }

    /** The mode in force. */
    @JvmStatic
    fun mode(): NetMode = currentMode

    /** The SOCKS5 address in force. */
    @JvmStatic
    fun socks5(): String = proxyAddress

    /**
     * One request: `method` against `address`, with an optional body, and at
     * most `cap` bytes of answer.
     */
    @JvmStatic
    @Throws(IOException::class)
    fun request(
        method: String,
        address: String,
        body: ByteArray?,
        cap: Int,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): Answer {
        if (refusalReason.isNotEmpty()) {
            throw IOException(refusalReason)
        }
        val uri = try {
            URI(address)
        } catch (broken: Exception) {
            throw IOException("net: $address is not an address")
        }
        val scheme = (uri.scheme ?: "").lowercase(Locale.ROOT)
        val secure = scheme == "https"
        if (!secure && scheme != "http") {
            throw IOException("net: $address is neither http nor https")
        }
        if (uri.rawUserInfo != null || uri.rawFragment != null) {
            throw IOException("net: $address carries a user or a fragment")
        }
        val host = uri.host ?: ""
        if (host.isEmpty()) {
            throw IOException("net: $address names no host")
        }
        var port = uri.port
        if (port <= 0) {
            port = if (secure) 443 else 80
        }

        val socket = open(host, port, connectTimeoutMs, readTimeoutMs)
        try {
            val stream: Socket = if (secure) secureSocket(socket, host, port, readTimeoutMs) else socket
            return exchange(stream, host, port, target(uri), method, body, cap)
        } finally {
            close(socket)
        }
    }

    /**
     * One connected socket, by the route in force: direct, the tunnel, or the
     * tunnel with the direct route only when the proxy is not running.
     *
     * It is separate from [request] because it is the part a check can
     * exercise without a certificate: the handshake, the choice and the
     * fallback are all here, and the TLS the request adds on top is the same
     * in every mode.
     */
    @JvmStatic
    @Throws(IOException::class)
    fun open(host: String, port: Int, connectTimeoutMs: Int, readTimeoutMs: Int): Socket {
        if (DirectHosts.bypassed(host) || currentMode == NetMode.DIRECT) {
            return direct(host, port, connectTimeoutMs, readTimeoutMs)
        }
        val tunnel: Socket
        try {
            tunnel = Socks5.open(proxyAddress, host, port, connectTimeoutMs)
        } catch (notRunning: Socks5.Unreachable) {
            if (currentMode != NetMode.AUTO) {
                throw notRunning
            }
            // The proxy is not running, which is the only case auto is for:
            // the request goes directly, and the log says so once.
            Log.info("[nebula] net: the SOCKS5 proxy is not running; this request goes directly")
            return direct(host, port, connectTimeoutMs, readTimeoutMs)
        }
        try {
            tunnel.soTimeout = readTimeoutMs
        } catch (broken: IOException) {
            close(tunnel)
            throw broken
        }
        return tunnel
    }

    /** The direct route: the platform's own connection, and no proxy at all. */
    private fun direct(
        host: String,
        port: Int,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): Socket {
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket.soTimeout = readTimeoutMs
            return socket
        } catch (failure: IOException) {
            close(socket)
            throw failure
        }
    }

    /**
     * The tunnel, wrapped in TLS. The host name is checked against the
     * certificate and the chain is verified: nothing here relaxes either, and
     * nothing may — a proxy is where a substituted certificate would be
     * easiest to hide.
     */
    private fun secureSocket(socket: Socket, host: String, port: Int, readTimeoutMs: Int): Socket {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val tls = factory.createSocket(socket, host, port, true) as SSLSocket
        tls.soTimeout = readTimeoutMs
        tls.startHandshake()
        return tls
    }

    /** One HTTP/1.1 exchange over an open socket. */
    private fun exchange(
        socket: Socket,
        host: String,
        port: Int,
        path: String,
        method: String,
        body: ByteArray?,
        cap: Int,
    ): Answer {
        val output = socket.getOutputStream()
        val head = StringBuilder()
        head.append(method).append(' ').append(path).append(" HTTP/1.1\r\n")
        head.append("Host: ").append(host).append(':').append(port).append("\r\n")
        head.append("Accept: application/json\r\n")
        head.append("User-Agent: NebulaClient/").append(Brand.VERSION).append("\r\n")
        head.append("Connection: close\r\n")
        if (body != null) {
            head.append("Content-Type: application/json; charset=utf-8\r\n")
            head.append("Content-Length: ").append(body.size).append("\r\n")
        }
        head.append("\r\n")
        output.write(head.toString().toByteArray(UTF8))
        if (body != null) {
            output.write(body)
        }
        output.flush()

        val input = BufferedInputStream(socket.getInputStream())
        val status = status(input)
        val headers = headers(input)
        return Answer(status, answerBody(input, headers, cap, method, status))
    }

    /** The status of the status line, and nothing about its text. */
    private fun status(input: InputStream): Int {
        val line = readLine(input)
        if (line == null || !line.startsWith("HTTP/")) {
            throw IOException("net: the answer is not HTTP")
        }
        val space = line.indexOf(' ')
        if (space < 0) {
            throw IOException("net: the answer has no status")
        }
        val rest = line.substring(space + 1).trim()
        if (rest.length < 3) {
            throw IOException("net: the answer has no status")
        }
        try {
            return rest.substring(0, 3).toInt()
        } catch (notAStatus: NumberFormatException) {
            throw IOException("net: the answer has no status")
        }
    }

    /** The headers, keyed in lower case, until the empty line. */
    private fun headers(input: InputStream): Map<String, String> {
        val headers = HashMap<String, String>()
        while (true) {
            val line = readLine(input)
                ?: throw IOException("net: the answer stopped inside its headers")
            if (line.isEmpty()) {
                return headers
            }
            val colon = line.indexOf(':')
            if (colon <= 0) {
                continue
            }
            headers[line.substring(0, colon).trim().lowercase(Locale.ROOT)] =
                line.substring(colon + 1).trim()
        }
    }

    /** The body: sized by its header, by its chunks, or by the close of the socket. */
    private fun answerBody(
        input: InputStream,
        headers: Map<String, String>,
        cap: Int,
        method: String,
        status: Int,
    ): ByteArray {
        if (method == "HEAD" || status == 204 || status == 304) {
            return ByteArray(0)
        }
        val encoding = headers["transfer-encoding"]
        if (encoding != null && encoding.lowercase(Locale.ROOT).contains("chunked")) {
            return chunked(input, cap)
        }
        val length = headers["content-length"]
        if (length != null && length.isNotEmpty()) {
            val size: Long
            try {
                size = length.trim().toLong()
            } catch (unclear: NumberFormatException) {
                throw IOException("net: the answer has no usable length")
            }
            if (size < 0 || size > cap) {
                throw IOException("net: the answer is larger than $cap bytes")
            }
            return exactly(input, size.toInt())
        }
        return untilEnd(input, cap)
    }

    private fun chunked(input: InputStream, cap: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        while (true) {
            val line = readLine(input)
                ?: throw IOException("net: a chunked answer stopped before its end")
            val semicolon = line.indexOf(';')
            val sizeText = (if (semicolon < 0) line else line.substring(0, semicolon)).trim()
            val size: Int
            try {
                size = sizeText.toInt(16)
            } catch (unclear: NumberFormatException) {
                throw IOException("net: a chunk has no size")
            }
            if (size < 0) {
                throw IOException("net: a chunk has no size")
            }
            if (size == 0) {
                // The trailers end with an empty line, and they are read and
                // dropped: nothing this build needs is in them.
                while (true) {
                    val trailer = readLine(input)
                    if (trailer == null || trailer.isEmpty()) {
                        return buffer.toByteArray()
                    }
                }
            }
            if (buffer.size() + size > cap) {
                throw IOException("net: the answer is larger than $cap bytes")
            }
            buffer.write(exactly(input, size))
            readLine(input)
        }
    }

    private fun exactly(input: InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var done = 0
        while (done < count) {
            val read = input.read(buffer, done, count - done)
            if (read < 0) {
                throw IOException("net: the answer is shorter than it announced")
            }
            done += read
        }
        return buffer
    }

    private fun untilEnd(input: InputStream, cap: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var read = input.read(chunk)
        while (read > 0) {
            if (buffer.size() + read > cap) {
                throw IOException("net: the answer is larger than $cap bytes")
            }
            buffer.write(chunk, 0, read)
            read = input.read(chunk)
        }
        return buffer.toByteArray()
    }

    /** One line, without its ending, or null at the end of the stream. */
    private fun readLine(input: InputStream): String? {
        val buffer = ByteArrayOutputStream()
        var read = input.read()
        while (read >= 0) {
            if (read == '\n'.code) {
                val raw = buffer.toByteArray()
                var length = raw.size
                if (length > 0 && raw[length - 1] == '\r'.code.toByte()) {
                    length--
                }
                return String(raw, 0, length, UTF8)
            }
            if (buffer.size() >= MAX_LINE) {
                throw IOException("net: a line of the answer is too long")
            }
            buffer.write(read)
            read = input.read()
        }
        if (buffer.size() == 0) {
            return null
        }
        return String(buffer.toByteArray(), UTF8)
    }

    /** The path and the query an origin-form request line carries. */
    private fun target(uri: URI): String {
        val path = if (uri.rawPath == null || uri.rawPath.isEmpty()) "/" else uri.rawPath
        val query = uri.rawQuery
        return if (query == null || query.isEmpty()) path else "$path?$query"
    }

    private fun close(socket: Socket?) {
        if (socket == null) {
            return
        }
        try {
            socket.close()
        } catch (ignored: IOException) {
            // A socket this build is done with: a failed close changes nothing.
        }
    }
}
