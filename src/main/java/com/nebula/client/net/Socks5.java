package com.nebula.client.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

/**
 * The SOCKS5 handshake, and the tunnel it leaves behind.
 *
 * <p>The name is sent to the proxy as a name ({@code ATYP=3}), never resolved
 * here: that is what "remote DNS" means, and even a nebula host's address must
 * not be looked up by the machine that chose Tor. RFC 1928's greeting,
 * {@code CONNECT} and reply are the whole protocol this build needs, and no
 * authentication is offered — the local daemon is the only proxy it talks to,
 * and a proxy that asks for a password is not it.</p>
 *
 * <p>Two failures are told apart on purpose, because the caller treats them
 * differently: {@link Unreachable} is a proxy that is not there, which is the
 * only case {@link NetMode#AUTO} may fall back for, and {@link Refused} is a
 * proxy that answered and refused, which is never a fallback — a quiet direct
 * connection there is the leak the mode exists to prevent. Everything else is a
 * plain {@link IOException}: a proxy that answers nonsense is broken, not
 * absent.</p>
 */
final class Socks5 {

    private static final int VERSION = 0x05;
    private static final int METHOD_NONE = 0x00;
    private static final int COMMAND_CONNECT = 0x01;
    private static final int ATYP_NAME = 0x03;
    private static final int REPLY_OK = 0x00;
    private static final int MAX_NAME = 255;

    private Socks5() {
    }

    /** A proxy that answered, and refused the connection. */
    static final class Refused extends IOException {

        private static final long serialVersionUID = 1L;

        Refused(String message) {
            super(message);
        }
    }

    /** A proxy that is not there at all, which is the one case auto may retry. */
    static final class Unreachable extends IOException {

        private static final long serialVersionUID = 1L;

        Unreachable(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Opens one tunnel to {@code host:port}: {@code proxy} is the SOCKS5
     * address, {@code connectionTimeoutMs} bounds both the connection to the
     * proxy and the proxy's own answer.
     */
    static Socket open(String proxy, String host, int port, int connectionTimeoutMs)
            throws IOException {
        if (host == null || host.isEmpty()) {
            throw new IOException("net: a proxy connection needs a name");
        }
        if (host.length() > MAX_NAME) {
            throw new IOException("net: a name this proxy cannot carry");
        }
        if (port < 1 || port > 65535) {
            throw new IOException("net: " + port + " is not a port");
        }
        String address = proxy == null ? "" : proxy.trim();
        int colon = address.lastIndexOf(':');
        if (colon <= 0 || colon == address.length() - 1) {
            throw new IOException("net: " + proxy + " is not a host:port SOCKS5 address");
        }
        String proxyHost = address.substring(0, colon);
        int proxyPort;
        try {
            proxyPort = Integer.parseInt(address.substring(colon + 1).trim());
        } catch (NumberFormatException notANumber) {
            throw new IOException("net: " + proxy + " is not a host:port SOCKS5 address");
        }
        if (proxyHost.isEmpty() || proxyPort < 1 || proxyPort > 65535) {
            throw new IOException("net: " + proxy + " is not a host:port SOCKS5 address");
        }

        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(proxyHost, proxyPort), connectionTimeoutMs);
            socket.setSoTimeout(connectionTimeoutMs);
        } catch (IOException unreachable) {
            socket.close();
            // The proxy itself could not be reached: this is the case auto is
            // for, and the only one.
            throw new Unreachable("net: the SOCKS5 proxy is not reachable", unreachable);
        }

        try {
            greet(socket);
            connect(socket, host, port);
            socket.setSoTimeout(0);
            return socket;
        } catch (IOException failure) {
            socket.close();
            throw failure;
        }
    }

    /** RFC 1928's greeting: version 5, one method, "no authentication". */
    private static void greet(Socket socket) throws IOException {
        OutputStream output = socket.getOutputStream();
        output.write(new byte[] {VERSION, 0x01, METHOD_NONE});
        output.flush();
        byte[] answer = read(socket, 2);
        if (answer[0] != VERSION) {
            throw new IOException("net: the proxy answered SOCKS version " + (answer[0] & 0xff));
        }
        if (answer[1] != METHOD_NONE) {
            throw new IOException("net: the proxy asks for authentication method "
                    + (answer[1] & 0xff) + ", which this build does not offer");
        }
    }

    /** The CONNECT request, the name as a name, and the reply. */
    private static void connect(Socket socket, String host, int port) throws IOException {
        byte[] name = host.getBytes(java.nio.charset.Charset.forName("UTF-8"));
        byte[] request = new byte[7 + name.length];
        request[0] = VERSION;
        request[1] = COMMAND_CONNECT;
        request[2] = 0x00;
        request[3] = ATYP_NAME;
        request[4] = (byte) name.length;
        System.arraycopy(name, 0, request, 5, name.length);
        request[5 + name.length] = (byte) ((port >> 8) & 0xff);
        request[6 + name.length] = (byte) (port & 0xff);
        OutputStream output = socket.getOutputStream();
        output.write(request);
        output.flush();

        byte[] head = read(socket, 4);
        if (head[0] != VERSION) {
            throw new IOException("net: the proxy answered SOCKS version " + (head[0] & 0xff));
        }
        if (head[1] != REPLY_OK) {
            throw new Refused("net: the SOCKS5 proxy refused the connection: "
                    + replyName(head[1]));
        }
        int skip;
        if (head[3] == 0x01) {
            skip = 4;
        } else if (head[3] == 0x04) {
            skip = 16;
        } else if (head[3] == ATYP_NAME) {
            skip = read(socket, 1)[0] & 0xff;
        } else {
            throw new IOException("net: the proxy answered address type " + (head[3] & 0xff));
        }
        // The bound address is the proxy's own, and it is read and dropped.
        read(socket, skip + 2);
    }

    private static byte[] read(Socket socket, int count) throws IOException {
        InputStream input = socket.getInputStream();
        byte[] buffer = new byte[count];
        int done = 0;
        while (done < count) {
            int read = input.read(buffer, done, count - done);
            if (read < 0) {
                throw new IOException("net: the proxy closed the connection");
            }
            done += read;
        }
        return buffer;
    }

    /** The reply code of RFC 1928 §6, in words a log can read. */
    private static String replyName(byte code) {
        String name;
        switch (code & 0xff) {
            case 0x01:
                name = "general failure";
                break;
            case 0x02:
                name = "not allowed by the ruleset";
                break;
            case 0x03:
                name = "network unreachable";
                break;
            case 0x04:
                name = "host unreachable";
                break;
            case 0x05:
                name = "connection refused";
                break;
            case 0x06:
                name = "TTL expired";
                break;
            case 0x07:
                name = "command not supported";
                break;
            case 0x08:
                name = "address type not supported";
                break;
            default:
                name = "reply " + (code & 0xff);
                break;
        }
        return name.toLowerCase(Locale.ROOT);
    }
}
