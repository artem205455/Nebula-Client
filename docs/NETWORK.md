# The mod's network layer and the launch ticket

Two things live here: the one way this mod reaches Nebula's own hosts, and the
licence it verifies itself.

## The route

Every request the mod makes goes through `com.nebula.client.net.Network`: the
two batch calls of the cosmetics API, the profile of the Minecraft account the
launcher named, and the cosmetic images. Nothing else in the mod opens a
connection.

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

## The launch ticket

The launcher activates the licence and writes
`<gamedir>/.nebula/licence.json`:

```json
{"schema":1,"device":"9f2c…","ticket":"<base64url(payload)>.<base64url(signature)>"}
```

`com.nebula.client.licence.Licence` verifies it rather than believing it:

1. the Ed25519 signature with the public key compiled into this build
   (`Licence.PUBLIC_KEY`) — never a key from a file or an answer, because a key
   that arrived with the ticket would let the ticket verify itself;
2. the schema, the account (`subject`) against the Nebula UUID in
   `nebula.json`, the `device` against the one in the same file, and the expiry.

The states are `ACTIVE`, `NOT_ACTIVATED` (no file), `EXPIRED`, `REFUSED` (a
signature, account, device or payload that is not this product's), `UNREADABLE`
and `NO_KEY` (a build whose operator has not set the licence key yet). A
`REFUSED` or `EXPIRED` licence means the Nebula cosmetics are not drawn; the
other states do not block, because the launcher is the gate and a client that
blocked on a file it could not read would break a game the launcher started. A
state is never reported as verified when it was not: `LicenceState.active()` is
true for `ACTIVE` alone, and the log says which state and why.

The expiry is re-checked every tick, so a ticket that runs out mid-session stops
being active without a restart. Nothing here asks the network: a launch is either
licensed by the ticket it holds or not licensed at all.

## Ed25519 on Java 8

`licence.Edwards` and `licence.Ed25519` are a port of the verification half of
RFC 8032's reference implementation (§6, public domain), written in affine
coordinates: a few milliseconds, once or twice per launch. A bundled signature
library would mean shading a jar into a Forge 1.8.9 mod, and a scheme of our own
is exactly what a licence must not rest on. There is no signing code and no key
generation in this build: the private key exists only on the service.

## What the build checks

`gradle nebulaNetworkCheck` and `gradle nebulaLicenceCheck` run in `build`, so
the `test` job covers both:

* the three modes and the refusal of every other value, the host list, a real
  SOCKS5 handshake against a proxy the check starts (including a refusal and an
  `auto` fallback), and the source assertion that nothing relaxes TLS;
* RFC 8032's published vectors (TEST 1, TEST 2, TEST 3) for both verification
  and the test-only signer, a mutated signature, a mutated message, another key,
  an unreduced `S`, and every licence state from a ticket the test signs.

What these checks cannot do: a real TLS handshake through a real Tor daemon, and
a real activation against the service. Both are manual, and
[docs/MANUAL-TESTING.md](MANUAL-TESTING.md) says what to look at.
