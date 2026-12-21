package com.nebula.client.net

import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

/**
 * The SOCKS5 handshake, and the tunnel it leaves behind.
 *
 * The name is sent to the proxy as a name (`ATYP=3`), never resolved here:
 * that is what "remote DNS" means, and even a nebula host's address must not
 * be looked up by the machine that chose Tor. RFC 1928's greeting, `CONNECT`
 * and reply are the whole protocol this build needs, and no authentication is
 * offered — the local daemon is the only proxy it talks to, and a proxy that
 * asks for a password is not it.
 *
 * Two failures are told apart on purpose, because the caller treats them
 * differently: [Unreachable] is a proxy that is not there, which is the only
 * case [NetMode.AUTO] may fall back for, and [Refused] is a proxy that
 * answered and refused, which is never a fallback — a quiet direct connection
 * there is the leak the mode exists to prevent. Everything else is a plain
 * [IOException]: a proxy that answers nonsense is broken, not absent.
 */
object Socks5 {

    private const val VERSION = 0x05
    private const val METHOD_NONE = 0x00
    private const val COMMAND_CONNECT = 0x01
    private const val ATYP_NAME = 0x03
    private const val REPLY_OK = 0x00
    private const val MAX_NAME = 255

    /** A proxy that answered, and refused the connection. */
    class Refused(message: String) : IOException(message)

    /** A proxy that is not there at all, which is the one case auto may retry. */
    class Unreachable(message: String, cause: Throwable?) : IOException(message, cause)

    /**
     * Opens one tunnel to `host:port`: `proxy` is the SOCKS5 address,
     * `connectionTimeoutMs` bounds both the connection to the proxy and the
     * proxy's own answer.
     */
    @JvmStatic
    @Throws(IOException::class)
    fun open(proxy: String?, host: String?, port: Int, connectionTimeoutMs: Int): Socket {
        if (host == null || host.isEmpty()) {
            throw IOException("net: a proxy connection needs a name")
        }
        if (host.length > MAX_NAME) {
            throw IOException("net: a name this proxy cannot carry")
        }
        if (port < 1 || port > 65535) {
            throw IOException("net: $port is not a port")
        }
        val address = (proxy ?: "").trim()
        val colon = address.lastIndexOf(':')
        if (colon <= 0 || colon == address.length - 1) {
            throw IOException("net: $proxy is not a host:port SOCKS5 address")
        }
        val proxyHost = address.substring(0, colon)
        val proxyPort = try {
            address.substring(colon + 1).trim().toInt()
        } catch (notANumber: NumberFormatException) {
            throw IOException("net: $proxy is not a host:port SOCKS5 address")
        }
        if (proxyHost.isEmpty() || proxyPort < 1 || proxyPort > 65535) {
            throw IOException("net: $proxy is not a host:port SOCKS5 address")
        }

        val socket = Socket()
        try {
            socket.connect(InetSocketAddress(proxyHost, proxyPort), connectionTimeoutMs)
            socket.soTimeout = connectionTimeoutMs
        } catch (unreachable: IOException) {
            socket.close()
            // The proxy itself could not be reached: this is the case auto is
            // for, and the only one.
            throw Unreachable("net: the SOCKS5 proxy is not reachable", unreachable)
        }

        try {
            greet(socket)
            connect(socket, host, port)
            socket.soTimeout = 0
            return socket
        } catch (failure: IOException) {
            socket.close()
            throw failure
        }
    }

    /** RFC 1928's greeting: version 5, one method, "no authentication". */
    private fun greet(socket: Socket) {
        val output = socket.getOutputStream()
        output.write(
            byteArrayOf(
                VERSION.toByte(),
                0x01,
                METHOD_NONE.toByte(),
            ),
        )
        output.flush()
        val answer = read(socket, 2)
        if (answer[0].toInt() != VERSION) {
            throw IOException("net: the proxy answered SOCKS version " + (answer[0].toInt() and 0xff))
        }
        if (answer[1].toInt() != METHOD_NONE) {
            throw IOException(
                "net: the proxy asks for authentication method " +
                    (answer[1].toInt() and 0xff) + ", which this build does not offer",
            )
        }
    }

    /** The CONNECT request, the name as a name, and the reply. */
    private fun connect(socket: Socket, host: String, port: Int) {
        val name = host.toByteArray(Charsets.UTF_8)
        val request = ByteArray(7 + name.size)
        request[0] = VERSION.toByte()
        request[1] = COMMAND_CONNECT.toByte()
        request[2] = 0x00
        request[3] = ATYP_NAME.toByte()
        request[4] = name.size.toByte()
        System.arraycopy(name, 0, request, 5, name.size)
        request[5 + name.size] = ((port shr 8) and 0xff).toByte()
        request[6 + name.size] = (port and 0xff).toByte()
        val output = socket.getOutputStream()
        output.write(request)
        output.flush()

        val head = read(socket, 4)
        if (head[0].toInt() != VERSION) {
            throw IOException("net: the proxy answered SOCKS version " + (head[0].toInt() and 0xff))
        }
        if (head[1].toInt() != REPLY_OK) {
            throw Refused(
                "net: the SOCKS5 proxy refused the connection: " + replyName(head[1]),
            )
        }
        val skip: Int
        when (head[3].toInt()) {
            0x01 -> skip = 4
            0x04 -> skip = 16
            ATYP_NAME -> skip = read(socket, 1)[0].toInt() and 0xff
            else -> {
                throw IOException("net: the proxy answered address type " + (head[3].toInt() and 0xff))
            }
        }
        // The bound address is the proxy's own, and it is read and dropped.
        read(socket, skip + 2)
    }

    private fun read(socket: Socket, count: Int): ByteArray {
        val input: InputStream = socket.getInputStream()
        val buffer = ByteArray(count)
        var done = 0
        while (done < count) {
            val read = input.read(buffer, done, count - done)
            if (read < 0) {
                throw IOException("net: the proxy closed the connection")
            }
            done += read
        }
        return buffer
    }

    /** The reply code of RFC 1928 §6, in words a log can read. */
    private fun replyName(code: Byte): String {
        val name: String
        when (code.toInt() and 0xff) {
            0x01 -> name = "general failure"
            0x02 -> name = "not allowed by the ruleset"
            0x03 -> name = "network unreachable"
            0x04 -> name = "host unreachable"
            0x05 -> name = "connection refused"
            0x06 -> name = "TTL expired"
            0x07 -> name = "command not supported"
            0x08 -> name = "address type not supported"
            else -> name = "reply " + (code.toInt() and 0xff)
        }
        return name.lowercase(Locale.ROOT)
    }
}
