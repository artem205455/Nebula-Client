package com.nebula.client.net;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * What the build can check about the network layer without a network: the three
 * modes, the route the launcher's file puts in force, the hosts that never go
 * through the proxy, and the source of the layer itself, where TLS is never
 * relaxed and the name is sent to the proxy rather than resolved here.
 *
 * <p>The SOCKS5 handshake and TLS through a real proxy are manual checks, not
 * build checks: a build has no certificate for a name, the runner has no Tor
 * daemon, and a self-signed certificate would prove nothing.
 * [docs/MANUAL-TESTING.md](../../../../../../../docs/MANUAL-TESTING.md) says
 * what to look at.</p>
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
        checkTheRouteIsTheLauncherChoice();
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

    private static void checkTheRouteIsTheLauncherChoice() {
        Network.configure(NetMode.TOR, "127.0.0.1:19050");
        equal("the mode in force", NetMode.TOR, Network.mode());
        equal("the proxy in force", "127.0.0.1:19050", Network.socks5());
        Network.configure(NetMode.AUTO, "");
        equal("the default proxy", Network.DEFAULT_SOCKS5, Network.socks5());
        Network.configure(NetMode.DIRECT, "");
        equal("a direct route", NetMode.DIRECT, Network.mode());
        equal("a direct route's proxy", Network.DEFAULT_SOCKS5, Network.socks5());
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
