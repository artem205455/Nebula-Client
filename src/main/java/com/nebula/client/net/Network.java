package com.nebula.client.net;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Log;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * The one way this mod reaches Nebula's own hosts.
 *
 * <p>Every request the client makes — the batch API, the profile of the Minecraft
 * account the launcher named, and the cosmetic images — passes through here, so
 * the mode the launcher wrote is the mode of every request rather than a label
 * somewhere else. Three modes, from {@link NetMode}:</p>
 *
 * <ul>
 *   <li>{@code direct} — an ordinary connection, with no proxy of any kind: the
 *       JVM's own proxy settings are not consulted, so "direct" means direct;</li>
 *   <li>{@code tor} — the SOCKS5 tunnel of {@link Socks5}, with the name
 *       resolved by the proxy;</li>
 *   <li>{@code auto} — the tunnel, and a direct connection only when the proxy
 *       is not running.</li>
 * </ul>
 *
 * <p>Microsoft's sign-in, Xbox Live, Minecraft's services and Mojang's metadata
 * are never sent through the proxy, in any mode ({@link DirectHosts}): the game's
 * own connection is the game's, and this mod does not change it.</p>
 *
 * <p>Two things are deliberately absent. TLS is never relaxed — the tunnel
 * carries the same certificate check as a direct connection, because a proxy is
 * not a reason to stop verifying the server at the far end. And a proxy that
 * answers and refuses is an error, never a quiet direct request: that fallback
 * is the leak the mode exists to prevent, so only a proxy that is not there is
 * {@link NetMode#AUTO}'s case.</p>
 *
 * <p>A mode this build cannot read is {@link #refuse}: every request then fails
 * with that reason instead of going somewhere nobody chose.</p>
 */
public final class Network {

    /** The local Tor daemon's SOCKS5 port, which is the default and needs no setting. */
    public static final String DEFAULT_SOCKS5 = "127.0.0.1:9050";

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int MAX_LINE = 8 << 10;

    private static volatile NetMode mode = NetMode.DIRECT;
    private static volatile String socks5 = DEFAULT_SOCKS5;
    private static volatile String refusal = "";

    private Network() {
    }

    /** Installs the mode the launcher wrote, and clears any earlier refusal. */
    public static void configure(NetMode next, String address) {
        mode = next == null ? NetMode.DIRECT : next;
        String named = address == null ? "" : address.trim();
        socks5 = named.isEmpty() ? DEFAULT_SOCKS5 : named;
        refusal = "";
    }

    /** Refuses every request, with one reason this build can explain. */
    public static void refuse(String reason) {
        refusal = reason == null ? "" : reason.trim();
    }

    /** The mode in force. */
    public static NetMode mode() {
        return mode;
    }

    /** The SOCKS5 address in force. */
    public static String socks5() {
        return socks5;
    }

    /**
     * One request: {@code method} against {@code address}, with an optional
     * body, and at most {@code cap} bytes of answer.
     */
    public static Answer request(String method, String address, byte[] body, int cap,
            int connectTimeoutMs, int readTimeoutMs) throws IOException {
        if (!refusal.isEmpty()) {
            throw new IOException(refusal);
        }
        URI uri;
        try {
            uri = new URI(address);
        } catch (Exception broken) {
            throw new IOException("net: " + address + " is not an address");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean secure = "https".equals(scheme);
        if (!secure && !"http".equals(scheme)) {
            throw new IOException("net: " + address + " is neither http nor https");
        }
        if (uri.getRawUserInfo() != null || uri.getRawFragment() != null) {
            throw new IOException("net: " + address + " carries a user or a fragment");
        }
        String host = uri.getHost() == null ? "" : uri.getHost();
        if (host.isEmpty()) {
            throw new IOException("net: " + address + " names no host");
        }
        int port = uri.getPort();
        if (port <= 0) {
            port = secure ? 443 : 80;
        }

        Socket socket = open(host, port, connectTimeoutMs, readTimeoutMs);
        try {
            Socket stream = socket;
            if (secure) {
                stream = secure(socket, host, port, readTimeoutMs);
            }
            return exchange(stream, host, port, target(uri), method, body, cap);
        } finally {
            close(socket);
        }
    }

    /**
     * One connected socket, by the route in force: direct, the tunnel, or the
     * tunnel with the direct route only when the proxy is not running.
     *
     * <p>It is separate from {@link #request} because it is the part a check can
     * exercise without a certificate: the handshake, the choice and the
     * fallback are all here, and the TLS the request adds on top is the same in
     * every mode.</p>
     */
    static Socket open(String host, int port, int connectTimeoutMs, int readTimeoutMs)
            throws IOException {
        if (DirectHosts.bypassed(host) || mode == NetMode.DIRECT) {
            return direct(host, port, connectTimeoutMs, readTimeoutMs);
        }
        Socket tunnel;
        try {
            tunnel = Socks5.open(socks5, host, port, connectTimeoutMs);
        } catch (Socks5.Unreachable notRunning) {
            if (mode != NetMode.AUTO) {
                throw notRunning;
            }
            // The proxy is not running, which is the only case auto is for: the
            // request goes directly, and the log says so once.
            Log.info("[nebula] net: the SOCKS5 proxy is not running; this request goes directly");
            return direct(host, port, connectTimeoutMs, readTimeoutMs);
        }
        try {
            tunnel.setSoTimeout(readTimeoutMs);
        } catch (IOException broken) {
            close(tunnel);
            throw broken;
        }
        return tunnel;
    }

    /** The direct route: the platform's own connection, and no proxy at all. */
    private static Socket direct(String host, int port, int connectTimeoutMs, int readTimeoutMs)
            throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            socket.setSoTimeout(readTimeoutMs);
            return socket;
        } catch (IOException failure) {
            close(socket);
            throw failure;
        }
    }

    /**
     * The tunnel, wrapped in TLS. The host name is checked against the
     * certificate and the chain is verified: nothing here relaxes either, and
     * nothing may — a proxy is where a substituted certificate would be
     * easiest to hide.
     */
    private static Socket secure(Socket socket, String host, int port, int readTimeoutMs)
            throws IOException {
        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        SSLSocket tls = (SSLSocket) factory.createSocket(socket, host, port, true);
        tls.setSoTimeout(readTimeoutMs);
        tls.startHandshake();
        return tls;
    }

    /** One HTTP/1.1 exchange over an open socket. */
    private static Answer exchange(Socket socket, String host, int port, String path,
            String method, byte[] body, int cap) throws IOException {
        OutputStream output = socket.getOutputStream();
        StringBuilder head = new StringBuilder();
        head.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
        head.append("Host: ").append(host).append(':').append(port).append("\r\n");
        head.append("Accept: application/json\r\n");
        head.append("User-Agent: NebulaClient/").append(Brand.VERSION).append("\r\n");
        head.append("Connection: close\r\n");
        if (body != null) {
            head.append("Content-Type: application/json; charset=utf-8\r\n");
            head.append("Content-Length: ").append(body.length).append("\r\n");
        }
        head.append("\r\n");
        output.write(head.toString().getBytes(UTF8));
        if (body != null) {
            output.write(body);
        }
        output.flush();

        InputStream input = new BufferedInputStream(socket.getInputStream());
        int status = status(input);
        Map<String, String> headers = headers(input);
        return new Answer(status, body(input, headers, cap, method, status));
    }

    /** The status of the status line, and nothing about its text. */
    private static int status(InputStream input) throws IOException {
        String line = line(input);
        if (line == null || !line.startsWith("HTTP/")) {
            throw new IOException("net: the answer is not HTTP");
        }
        int space = line.indexOf(' ');
        if (space < 0) {
            throw new IOException("net: the answer has no status");
        }
        String rest = line.substring(space + 1).trim();
        if (rest.length() < 3) {
            throw new IOException("net: the answer has no status");
        }
        try {
            return Integer.parseInt(rest.substring(0, 3));
        } catch (NumberFormatException notAStatus) {
            throw new IOException("net: the answer has no status");
        }
    }

    /** The headers, keyed in lower case, until the empty line. */
    private static Map<String, String> headers(InputStream input) throws IOException {
        Map<String, String> headers = new HashMap<String, String>();
        while (true) {
            String line = line(input);
            if (line == null) {
                throw new IOException("net: the answer stopped inside its headers");
            }
            if (line.isEmpty()) {
                return headers;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            headers.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT),
                    line.substring(colon + 1).trim());
        }
    }

    /** The body: sized by its header, by its chunks, or by the close of the socket. */
    private static byte[] body(InputStream input, Map<String, String> headers, int cap,
            String method, int status) throws IOException {
        if ("HEAD".equals(method) || status == 204 || status == 304) {
            return new byte[0];
        }
        String encoding = headers.get("transfer-encoding");
        if (encoding != null && encoding.toLowerCase(Locale.ROOT).contains("chunked")) {
            return chunked(input, cap);
        }
        String length = headers.get("content-length");
        if (length != null && !length.isEmpty()) {
            long size;
            try {
                size = Long.parseLong(length.trim());
            } catch (NumberFormatException unclear) {
                throw new IOException("net: the answer has no usable length");
            }
            if (size < 0 || size > cap) {
                throw new IOException("net: the answer is larger than " + cap + " bytes");
            }
            return exactly(input, (int) size);
        }
        return untilEnd(input, cap);
    }

    private static byte[] chunked(InputStream input, int cap) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        while (true) {
            String line = line(input);
            if (line == null) {
                throw new IOException("net: a chunked answer stopped before its end");
            }
            int semicolon = line.indexOf(';');
            String sizeText = (semicolon < 0 ? line : line.substring(0, semicolon)).trim();
            int size;
            try {
                size = Integer.parseInt(sizeText, 16);
            } catch (NumberFormatException unclear) {
                throw new IOException("net: a chunk has no size");
            }
            if (size < 0) {
                throw new IOException("net: a chunk has no size");
            }
            if (size == 0) {
                // The trailers end with an empty line, and they are read and
                // dropped: nothing this build needs is in them.
                while (true) {
                    String trailer = line(input);
                    if (trailer == null || trailer.isEmpty()) {
                        return buffer.toByteArray();
                    }
                }
            }
            if (buffer.size() + size > cap) {
                throw new IOException("net: the answer is larger than " + cap + " bytes");
            }
            buffer.write(exactly(input, size));
            line(input);
        }
    }

    private static byte[] exactly(InputStream input, int count) throws IOException {
        byte[] buffer = new byte[count];
        int done = 0;
        while (done < count) {
            int read = input.read(buffer, done, count - done);
            if (read < 0) {
                throw new IOException("net: the answer is shorter than it announced");
            }
            done += read;
        }
        return buffer;
    }

    private static byte[] untilEnd(InputStream input, int cap) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read = input.read(chunk);
        while (read > 0) {
            if (buffer.size() + read > cap) {
                throw new IOException("net: the answer is larger than " + cap + " bytes");
            }
            buffer.write(chunk, 0, read);
            read = input.read(chunk);
        }
        return buffer.toByteArray();
    }

    /** One line, without its ending, or null at the end of the stream. */
    private static String line(InputStream input) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int read = input.read();
        while (read >= 0) {
            if (read == '\n') {
                byte[] raw = buffer.toByteArray();
                int length = raw.length;
                if (length > 0 && raw[length - 1] == '\r') {
                    length--;
                }
                return new String(raw, 0, length, UTF8);
            }
            if (buffer.size() >= MAX_LINE) {
                throw new IOException("net: a line of the answer is too long");
            }
            buffer.write(read);
            read = input.read();
        }
        if (buffer.size() == 0) {
            return null;
        }
        return new String(buffer.toByteArray(), UTF8);
    }

    /** The path and the query an origin-form request line carries. */
    private static String target(URI uri) {
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty()
                ? "/" : uri.getRawPath();
        String query = uri.getRawQuery();
        return query == null || query.isEmpty() ? path : path + "?" + query;
    }

    private static void close(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // A socket this build is done with: a failed close changes nothing.
        }
    }
}
