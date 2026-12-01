package com.nebula.client.net;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * What the build can check about the network layer without a network: the three
 * modes, the hosts that never go through the proxy, and the SOCKS5 handshake
 * against a proxy this file starts.
 *
 * <p>The proxy is a local socket that answers one greeting and one CONNECT, and
 * it records the name it was asked for — which is what remote DNS means. The
 * tunnel's TLS is not checked here: a build cannot hold a certificate for a name,
 * and a self-signed one would prove nothing. What TLS does is asserted instead,
 * from the source: no line of the network layer relaxes it, and the handshake
 * that verifies is the one that is there.</p>
 */
public final class NetworkCheck {

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final int FAILED = 1;

    private static int checks;

    private NetworkCheck() {
    }

    public static void main(String[] args) throws Exception {
        checkOnlyThreeModesAreRead();
        checkMicrosoftAndMinecraftNeverGoThroughTheProxy();
        checkTheProxyResolvesTheName();
        checkARefusingProxyIsAnErrorAndNeverADirectRequest();
        checkAutoFallsBackOnlyWhenTheProxyIsNotRunning();
        checkAnUnreadableModeRefusesEveryRequest();
        checkTLSIsNeverRelaxed();
        System.out.println("nebula: " + checks + " network checks passed");
    }

    private static void checkOnlyThreeModesAreRead() {
        equal("an unset mode", NetMode.DIRECT, NetMode.parse(""));
        equal("direct", NetMode.DIRECT, NetMode.parse("direct"));
        equal("an upper-case mode", NetMode.TOR, NetMode.parse(" TOR "));
        equal("auto", NetMode.AUTO, NetMode.parse("auto"));
        for (String unknown : new String[] {"onion", "socks", "tr", "directt", "tor proxy"}) {
            refusesMode("the mode " + unknown, unknown);
        }
    }

    private static void checkMicrosoftAndMinecraftNeverGoThroughTheProxy() {
        String[] direct = {
            "login.microsoftonline.com",
            "login.live.com",
            "xsts.auth.xboxlive.com",
            "piston-meta.mojang.com",
            "libraries.minecraft.net",
            "resources.download.minecraft.net",
        };
        for (String host : direct) {
            truth(host + " keeps the direct route", DirectHosts.bypassed(host));
        }
        for (String host : new String[] {"nebula.xyz.ci", "installer.nebula.xyz.ci",
                "login.live.com.evil.example", "notnebula.xyz.ci", ""}) {
            falsity(host + " goes through the route", DirectHosts.bypassed(host));
        }
    }

    /** One local SOCKS5 proxy: one greeting, one CONNECT, and the name it was asked for. */
    private static final class Proxy implements Runnable {

        private final ServerSocket server;
        private final byte reply;
        private final boolean grant;
        private final List<String> asked = new ArrayList<String>();

        Proxy(byte reply, boolean grant) throws IOException {
            this.server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
            this.reply = reply;
            this.grant = grant;
            Thread thread = new Thread(this, "nebula-check-proxy");
            thread.setDaemon(true);
            thread.start();
        }

        String address() {
            return "127.0.0.1:" + server.getLocalPort();
        }

        @Override
        public void run() {
            try {
                Socket conn = server.accept();
                try {
                    conn.setSoTimeout(5000);
                    InputStream input = conn.getInputStream();
                    OutputStream output = conn.getOutputStream();
                    byte[] greeting = read(input, 3);
                    if (greeting[0] != 0x05) {
                        return;
                    }
                    output.write(new byte[] {0x05, 0x00});
                    output.flush();
                    byte[] head = read(input, 5);
                    if (head[3] != 0x03) {
                        // Only the name form is answered: this check is about
                        // the proxy resolving a name, which is what ATYP=3 is.
                        return;
                    }
                    int length = read(input, 1)[0] & 0xff;
                    String name = new String(read(input, length), UTF8);
                    read(input, 2);
                    synchronized (asked) {
                        asked.add(name);
                    }
                    if (!grant) {
                        output.write(new byte[] {0x05, reply, 0x00, 0x01, 0, 0, 0, 0, 0, 0});
                        output.flush();
                        return;
                    }
                    output.write(new byte[] {0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0});
                    output.flush();
                } finally {
                    conn.close();
                }
            } catch (IOException ignored) {
                // A proxy this check closed: the test that used it is over.
            }
        }

        List<String> names() {
            synchronized (asked) {
                return new ArrayList<String>(asked);
            }
        }

        void close() throws IOException {
            server.close();
        }
    }

    private static byte[] read(InputStream input, int count) throws IOException {
        byte[] buffer = new byte[count];
        int done = 0;
        while (done < count) {
            int read = input.read(buffer, done, count - done);
            if (read < 0) {
                throw new IOException("the proxy's connection closed");
            }
            done += read;
        }
        return buffer;
    }

    private static void checkTheProxyResolvesTheName() throws Exception {
        Proxy proxy = new Proxy((byte) 0x00, true);
        try {
            Network.configure(NetMode.TOR, proxy.address());
            Socket tunnel = Network.open("nebula.xyz.ci", 443, 4000, 4000);
            tunnel.close();
            List<String> names = proxy.names();
            if (names.isEmpty()) {
                fail("the proxy was never asked for a name");
            }
            equal("the proxy resolved the name", "nebula.xyz.ci", names.get(0));
            equal("the mode in force", NetMode.TOR, Network.mode());
        } finally {
            proxy.close();
        }
    }

    private static void checkARefusingProxyIsAnErrorAndNeverADirectRequest() throws Exception {
        // Auto is the mode that could be tempted to fall back, so the refusal is
        // checked in it: a proxy that answered and refused is not "Tor is down".
        Proxy proxy = new Proxy((byte) 0x05, false);
        try {
            Network.configure(NetMode.AUTO, proxy.address());
            try {
                Network.open("nebula.xyz.ci", 443, 2000, 2000).close();
                fail("a refusing proxy let the request open a direct connection");
            } catch (Socks5.Refused refused) {
                checks++;
            }
        } finally {
            proxy.close();
        }
    }

    private static void checkAutoFallsBackOnlyWhenTheProxyIsNotRunning() throws Exception {
        ServerSocket target = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        ServerSocket closed = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        String address = "127.0.0.1:" + closed.getLocalPort();
        int port = target.getLocalPort();
        closed.close();
        try {
            Network.configure(NetMode.AUTO, address);
            Network.open("127.0.0.1", port, 2000, 2000).close();
            checks++;

            Network.configure(NetMode.TOR, address);
            try {
                Network.open("127.0.0.1", port, 2000, 2000).close();
                fail("tor fell back to a direct connection");
            } catch (Socks5.Unreachable unreachable) {
                checks++;
            }
        } finally {
            target.close();
        }
    }

    private static void checkAnUnreadableModeRefusesEveryRequest() {
        Network.refuse("the launcher named a mode this build does not read");
        try {
            Network.request("GET", "https://nebula.xyz.ci/api/skins/v1/health", null, 1024,
                    2000, 2000);
            fail("an unreadable mode still made a request");
        } catch (IOException refused) {
            checks++;
        }
        Network.configure(NetMode.DIRECT, "");
        equal("the default SOCKS5 address", Network.DEFAULT_SOCKS5, Network.socks5());
    }

    /**
     * The constraint that must not be traded away for a tunnel: no line of the
     * network layer turns certificate checking off, and the handshake that
     * verifies is there. The source is read, because a build has no certificate
     * of its own to test against.
     */
    private static void checkTLSIsNeverRelaxed() throws IOException {
        String network = source(Network.class);
        String socks = source(Socks5.class);
        String[] forbidden = {
            "InsecureSkipVerify", "TrustAll", "setHostnameVerifier",
            "ALLOW_ALL_HOSTNAME_VERIFIER", "NoopHostnameVerifier", "setDefaultHostnameVerifier",
        };
        for (String name : forbidden) {
            absent(Network.class, network, name);
            absent(Socks5.class, socks, name);
        }
        present(Network.class, network, "startHandshake");
        present(Network.class, network, "createSocket(socket, host, port, true)");
        // The name is sent to the proxy, so the DNS query never leaves the
        // machine: ATYP=3 is the domain form of RFC 1928.
        present(Socks5.class, socks, "ATYP_NAME");
    }

    private static String source(Class<?> owner) throws IOException {
        File source = new File("src/main/java/com/nebula/client/net/"
                + owner.getSimpleName() + ".java");
        if (!source.isFile()) {
            fail(source.getPath() + " is missing from the source tree");
        }
        return new String(Files.readAllBytes(source.toPath()), UTF8);
    }

    private static void present(Class<?> owner, String text, String needle) {
        if (!text.contains(needle)) {
            fail(owner.getSimpleName() + " does not carry " + needle);
        }
        checks++;
    }

    private static void absent(Class<?> owner, String text, String needle) {
        if (text.contains(needle)) {
            fail(owner.getSimpleName() + " carries " + needle);
        }
        checks++;
    }

    private static void refusesMode(String what, String value) {
        try {
            NetMode.parse(value);
            fail(what + " was accepted");
        } catch (IllegalArgumentException expected) {
            checks++;
        }
    }

    private static void truth(String what, boolean value) {
        if (!value) {
            fail(what);
        }
        checks++;
    }

    private static void falsity(String what, boolean value) {
        if (value) {
            fail(what);
        }
        checks++;
    }

    private static void equal(String what, Object expected, Object actual) {
        boolean same = expected == null ? actual == null : expected.equals(actual);
        if (!same) {
            fail(what + ": expected " + expected + ", got " + actual);
        }
        checks++;
    }

    private static void fail(String message) {
        System.out.println("nebula: " + message);
        System.exit(FAILED);
    }
}
