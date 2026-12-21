# Build

## The toolchain

| Piece | Version | Why this one |
| --- | --- | --- |
| JDK | 25 | Stein mods are Java 25; Stein Bridge runs 1.8.9 on Java 25 and LWJGL 3 |
| Gradle | 9.8.0 (wrapper) | required by the Stein Gradle plugin; the wrapper is committed |
| Stein Gradle plugin | 0.3.0 | compiles against the named game and the Loader API, then packs the `.steinmod` |
| Stein Loader API | 0.3.0 (`"loader": "0.2.0"` minimum) | typed events, key binds, services and the drawing API |
| MCP mappings | `stable_22` | the SDK downloads them and translates names to the game's |
| Minecraft | 1.8.9 | the game the Bridge patches on the player's machine |

`gradle.properties` holds the version and the group; changing them is a change
to every file, so don't, except when releasing.

## First build

```bash
./gradlew build            # compile, translate, check and pack -> build/libs/NebulaClient.steinmod
./gradlew runClient        # a development client with Stein and this mod
```

The first build runs the SDK's setup on its own: it downloads `stein-sdk.jar`,
the MCP mappings (`mcp-1.8.9-srg.zip`, `mcp_stable-22-1.8.9.zip`) from Forge's
Maven, and — when there is no Minecraft 1.8.9 in `~/.minecraft` — the version
metadata, the client jar and the game's libraries from Mojang's own servers,
each checked by SHA-1. Everything is cached in `~/.stein-sdk/1.8.9` and the
Gradle cache. `-Pstein.minecraftDir=<folder>` points the SDK at another
`.minecraft`; `-Pstein.sdkJar=<file>` uses a local SDK jar.

`runClient` starts **an installed Stein** (one the Stein Client or the Stein
installer made) with the game folder `build/run` and this mod in its `mods`
folder; it does not copy or change the installation. It passes
`-Dsteinbridge.gfx.api=opengl`, so the development game draws through Stein
GFX on OpenGL instead of Vulkan. Install Stein and start the game once before
the first `runClient`, or pass `-Pstein.installDir=<folder>`.

## The checks

```bash
./gradlew build                  # compile + pack; build also depends on checkBrandVersion
./gradlew steinmod                # only the packed mod
./gradlew installMod              # build, then copy into .minecraft/mods (development)
./gradlew nebulaVerify            # source layout + the packed mod (this is CI's `test`)
./gradlew checkBrandVersion       # gradle.properties, steinmod.json and Brand agree
```

The build is one `.steinmod`, `build/libs/NebulaClient.steinmod`: a jar with the
translated classes, its Stein Loader boot (`dev/xavier/stein/loader/Boot.class`),
`steinmod.json`, the Controls language file and the mod's assets, and **no**
`net/minecraft/` classes. The SDK's pack step translates the compiled MCP names
back to the game's, checks every reference to the game and refuses a name that
1.8.9 does not have.

`nebulaVerify` checks the source layout, that no Forge, direct OpenGL, Vulcan
or Vulkan-specific reference has come back, and that the packed file carries
the entry point, the manifest with the version, the Controls translations, and
does not bundle the game.

`checkBrandVersion` runs as part of `build` and fails when `Brand.VERSION`,
`"version"` in `steinmod.json` and `nebula_version` disagree.

## Headless checks

Ten main classes run on the JVM without a game or a display. They are not JUnit
tests: this project has no JUnit harness, and each check drives pure code with
a clock, a mouse or a measuring function of its own.

```bash
./gradlew nebulaAnimationsCheck   nebulaFontCheck       nebulaFrameClockCheck
./gradlew nebulaHudPlacementCheck nebulaHudStateCheck    nebulaClicksCheck
./gradlew nebulaKeyNamesCheck     nebulaSettingsCheck    nebulaCosmeticsCheck
./gradlew nebulaNetworkCheck
```

They load our compiled classes and the named game jar, but start no game: the
animation clock and its bounded deltas, the FPS clock, HUD transforms and
clamping, HUD state round-trips, the click window and its edges, key labels,
every setting type written and read back, the legacy skin widening and the
64-UUID batch limit, and the three network modes with a real SOCKS5 handshake.
No screenshot or rendered pixel is claimed by any of them.

## Smoke test

`runClient` is the only place the drawing can be seen, and it is manual. A
build that compiles can still be broken in ways only the game shows, so look at
exactly these:

1. The game starts with Stein Bridge on **OpenGL** (the log names the OpenGL
   context, not Vulkan) and Stein Loader loads `NebulaClient.steinmod` (from
   `mods/` in this development run, or from the embedded runtime when Nebula
   Launcher installed it).
2. The main menu is the Nebula one: mark, wordmark, version, right-aligned
   buttons, profile name bottom left. `MODS` opens the Stein panel.
3. `RSHIFT` opens the compact Nebula menu: the mark, two tiles, the version.
   `Mods` opens the ClickGUI — one panel, the category rail on the left, a grid
   of cards, the search field top right. A card's switch toggles FPS; a right
   click, the card itself or its gear opens that module's settings; a right click
   never toggles it.
4. Open a HUD module's settings: real settings, and no Key row unless the module
   needs one or has a bound key. The watermark's `Extra text` row opens a field;
   typing into it and pressing Enter keeps the text.
5. Back out, then the menu's pencil (or `RCONTROL`) opens the HUD editor: the
   rail lists every element with its own switch on the right of the screen;
   clicking one selects it, dragging moves it, the bottom-right handle resizes it,
   the bottom-left position panel shows and sets X, Y and the scale by number,
   `RESET` restores the position, `SCALE` the size, `DEFAULTS` every element's,
   Esc saves. No frame is drawn while the editor is closed.
6. The HUD elements are plain text: no plate behind an element, no overlap, and
   the watermark 8 units from the corner. Client settings → `HUD background`
   puts one surface behind all of them at once, and only then.
7. In a world, hold the mouse button down and watch the CPS element count one,
   then click ten times as fast as you can and watch it count ten within the
   second; open the ClickGUI and click there — the count drops instead of rising.
   The keystrokes element shows the same number the CPS element shows.
8. Keystrokes shows WASD, LMB and RMB, the click rate under it, and eases a key
   as it is pressed; its size and spacing settings change the cells, and each of
   its rows can be switched off.
9. Client settings → `Font` switches between Stein's interface face and the
   game's own, and Cyrillic text (a profile named `Новый`) draws in both.
10. `config/nebula/settings.json` exists after a few seconds, and holds the module
    you toggled, the element's `scale`, the watermark's `extra` and the
    interface's `font`.
11. Quit, relaunch: the toggles, the positions, the scales, the font and the
    accent are as you left them.
12. Enter a world: the HUD draws over the game, coordinates and ping update.
13. Options → Controls → Nebula shows the two key binds (from the mod's own
    language file) and lets you rebind them; the new key survives a restart.

If the main menu is vanilla, `SteinBridge` did not load — check step 1 first.
If `SteinBridge`'s `HudDraw.Top` listener is not called, the HUD and ClickGUI
are not drawn; check that the Loader version is at least 0.2.0.

## Failures you will actually see

| Symptom | Cause |
| --- | --- |
| `Java 25 or newer is required` | an older JDK; let Gradle use the toolchain or set `JAVA_HOME` to JDK 25 |
| `reference(s) to the game that do not exist` | a name that is not in 1.8.9 or a typo; the message names the class and member |
| `no Stein installation …` on `runClient` | no Stein installation was found; install Stein, start it once, or pass `-Pstein.installDir=<folder>` |
| `Could not resolve dev.xavier.stein.mod` | no network, or `raw.githubusercontent.com/Stein-Project/sdk/maven` is blocked |
| the game opens with Vulkan instead of OpenGL | the `-Dsteinbridge.gfx.api=opengl` argument is missing from the launch, or the saved video options chose Vulkan |
| the mod is greyed out in the mod list | the reason is next to it: Loader older than `0.2.0`, missing dependency, or a broken manifest |

## Continuous integration

`.github/workflows/build.yml` runs on GitHub-hosted `ubuntu-latest` with JDK 25:

* **build** — `./gradlew build`, then `NebulaClient.steinmod` is staged and
  uploaded with its SHA-256;
* **test** — `./gradlew nebulaVerify checkBrandVersion`, then every headless
  check in one Gradle invocation.

`security.yml` is gitleaks over the whole history, `validate-workflows.yml`
is actionlint, and `release-preflight.yml` proves that a release can be built,
signed and read back before a tag exists, with a throwaway key.

CI is the only place this project is compiled on its own. Treat a red run as a
real failure, not a flaky one — and treat a green run as proof of compilation
and of the headless checks only, not of a working in-game UI.

## Release preflight

`.github/workflows/release-preflight.yml` runs everything `release.yml` does
except the publication: the version agreement across `gradle.properties`,
`steinmod.json` and `Brand.java`, the Stein build, `nebulaVerify`, the unpacked
`.steinmod` checks, and a signed `client-manifest.json` read back with its own
public key. The signature comes from a key generated for that run only, so the
production key (`CLIENT_SIGNING_KEY`) is never read, nothing is uploaded, and
the run has read-only permissions. It also proves that a manifest signed with
another key, and a client release that names an entrypoint, are both refused.
Its last step prints what it skipped.

## Releasing

```bash
# 1. bump, in the three places the build checks agree
#    gradle.properties: nebula_version=1.1.1
#    src/main/resources/steinmod.json: "version": "1.1.1"
#    core/Brand.java:   VERSION = "1.1.1"

# 2. build and check the mod
./gradlew build nebulaVerify

# 3. tag it; the release workflow signs client-manifest.json and publishes
#    NebulaClient.steinmod + client-manifest.json under client-stable
git tag client-v1.1.1 && git push origin client-v1.1.1
```

The signing tool and the repository secrets (`CLIENT_SIGNING_KEY`,
`CLIENT_PUBKEY`, `NEBULA_SOURCE_TOKEN`) are documented in
`Nebula-Installer/docs/RELEASE.md`. Nothing about publishing needs this
repository to build a launcher or an installer.
