# The mod's network layer

Every request the mod makes goes through `com.nebula.client.net.Network`: the two
batch calls of the cosmetics API, the profile of the Minecraft account the launcher
named, and the cosmetic images. Nothing else in the mod opens a connection.

## The route

| `network.mode` in `.nebula/nebula.json` | What a request does |
| --- | --- |
| `direct` (default, and an absent block) | an ordinary connection. `Proxy.NO_PROXY` is named explicitly, so the JVM's own proxy settings are not consulted and "direct" means direct |
| `tor` | the SOCKS5 tunnel of `net.Socks5`, with `ATYP=3`: the name is sent to the proxy, so no DNS query for a Nebula host leaves the machine |
| `auto` | the tunnel, and a direct connection only when the proxy is not running |

`network.socks5` names the proxy and defaults to `127.0.0.1:9050`.

Microsoft's sign-in, Xbox Live, Minecraft's services and Mojang's metadata are
never sent through the proxy, in any mode (`net.DirectHosts`): the game's own
connection is the game's, and this mod does not change it. Nothing about the
game's server connection is touched either.

A `network` block this build cannot read **refuses the network** rather than
quietly becoming direct: `Network.refuse` makes every request fail with the
reason, and the log says which value could not be read. A proxy that answers and
refuses is an error, never a fallback; only a proxy that is not running is
`auto`'s case. TLS is never relaxed: the tunnel is wrapped by
`SSLSocketFactory.createSocket(socket, host, port, true)` and the handshake
verifies the host name and the chain, exactly as a direct connection does.

Java 8 has no SOCKS5 with remote DNS through `HttpURLConnection` — it resolves
the name itself before it connects, which is the leak a proxy is chosen to
prevent — so the tunnel is a real SOCKS5 handshake on a socket, and the request
is written as HTTP/1.1 over the TLS the socket is wrapped in. Answers are capped
and read by their `Content-Length` or their chunks.

## What the build checks

`gradle nebulaNetworkCheck` and `gradle nebulaCosmeticsCheck` run in `build`, so
the `test` job covers both:

* the three modes and the refusal of every other value, the host list, a real
  SOCKS5 handshake against a proxy the check starts (including a refusal and an
  `auto` fallback), and the source assertion that nothing relaxes TLS;
* the widening of a legacy 64x32 skin, and the batch limit of 64 UUIDs.

What these checks cannot do: a real TLS handshake through a real Tor daemon, and
a real answer from the service. Both are manual, and
[docs/MANUAL-TESTING.md](MANUAL-TESTING.md) says what to look at.
