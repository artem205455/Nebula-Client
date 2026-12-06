# Build

## The toolchain, and why it cannot be newer

| Piece | Version | Why this one |
| --- | --- | --- |
| JDK | 8 | 1.8.9's mappings are compiled against Java 8 bytecode, and ForgeGradle 2.1 cannot run on a newer JDK |
| Gradle | 2.14.1 | the last generation ForgeGradle 2.1 works with; Gradle 3+ breaks its task wiring |
| ForgeGradle | 2.1-SNAPSHOT | the only plugin that can deobfuscate 1.8.9 |
| Forge | 11.15.1.2318 | the last 1.8.9 build; 1.8.9-11.15.1.2318-1.8.9 |
| MCP mappings | `stable_20` | `stable_18`, `stable_20` and `stable_22` all work; changing it changes every name in the source |

`gradle.properties` holds all of them. Changing one is a change to every file in
`src/`, so don't.

## First build

```bash
# once per clone: generate the wrapper jar (a binary, not committed)
gradle wrapper --gradle-version 2.14.1

./gradlew build          # compile, obfuscate, box -> build/libs/NebulaClient-1.0.0.jar
./gradlew runClient      # a development client with the mod loaded
```

The first run downloads Minecraft 1.8.9, its libraries and the MCP mappings, and
then deobfuscates the game. That takes minutes and a few hundred megabytes in
`~/.gradle/caches/minecraft`. It is network-bound once and cached afterwards.

## The package tasks

```bash
./gradlew nebulaClientJar             # build/dist/1.8.9.jar, the file the launcher installs
./gradlew nebulaVerifyClientJar        # checks that it is the release jar
./gradlew nebulaClientPackage          # build/client, the tree inside the ZIP
./gradlew nebulaVerifyClientPackage    # checks that package's manifest against its jar
./gradlew nebulaClientZip              # build/dist/nebula-client-<v>.zip, the release ZIP
./gradlew nebulaVerifyClientZip        # checks the ZIP carries that same jar, at its path
./gradlew nebulaVerify                # the structural checks (this is CI's `test`)
```

A release publishes three assets: `client-manifest.json`, `nebula-client-<v>.zip`
and `1.8.9.jar`. The manifest names the jar, so the launcher installs that file;
the ZIP carries the same jar at `.nebula/client/1.8.9.jar` beside
`nebula-files.json`, and `nebulaVerifyClientZip` proves it is the same file — no
`mods/NebulaClient-<version>.jar` entry survives in either artefact.

`nebulaClientJar` copies the release jar (never `-dev`, `-sources` or `-javadoc`)
to `build/dist/1.8.9.jar`: the mod under the name of the game it mods, which the
launcher installs as `<gamedir>/.nebula/client/1.8.9.jar` and attaches to the
class path. It is not a vanilla Minecraft jar, and it is never copied into
`mods/`. `nebulaVerifyClientJar` checks the copy: the mod entry point,
`mcmod.info` with the version the build claims, and no `net/minecraft` classes.

`nebulaClientPackage` copies that same file to `build/client/.nebula/client/` and
writes `build/client/nebula-files.json` **after** the copy, from the real file's
digest and size. `nebulaClientZip` archives that tree as
`build/dist/nebula-client-<version>.zip`, so the ZIP carries the jar at the path
the launcher installs it to and nothing of the older `mods/` layout. See
[INSTALL-LAYOUT.md](INSTALL-LAYOUT.md) for the whole chain.

`nebulaVerifyClientPackage` is what makes the package trustworthy: it requires
exactly one jar, a manifest with schema 1, the built client version, and a digest
and size that match the file on disk. `nebulaVerifyClientZip` reads the ZIP: the
two entries, no `mods/` path, and a jar inside it whose size and SHA-256 are
`build/dist/1.8.9.jar`'s.

`nebulaVerify` is the test suite this toolchain allows. It checks that every
source file is in the package it declares, that the release jar carries the mod
entry point and `mcmod.info`, that the jar bundles no `net/minecraft` classes, and
then runs the package, the ZIP and the jar checks above.

`checkBrandVersion` runs as part of `build` and fails when `Brand.VERSION` and
`nebula_version` disagree, so a jar can never claim a version its file name does
not.


## Smoke test

`runClient` is the only test this project has, and it is manual. A build that
compiles can still be broken in ways only the game shows, so look at exactly
these:

1. The log ends with `[nebula] ready: 13 modules, 0 profiles, settings in …`.
2. The main menu is the Nebula one: mark, wordmark, version, right-aligned
   buttons, profile name bottom left.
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
9. Client settings → `Font` switches between the Nebula face and the game's, and
   Cyrillic text (a profile named `Новый`) draws in both, falling back for a
   glyph the Nebula face lacks.
10. `config/nebula/settings.json` exists after a few seconds, and holds the module
    you toggled, the element's `scale`, the watermark's `extra` and the
    interface's `font`.
11. Quit, relaunch: the toggles, the positions, the scales, the font and the
    accent are as you left them.
12. Enter a world: the HUD draws over the game, coordinates and ping update.
13. Options → Controls → Nebula shows the two key binds and lets you rebind them.

If the main menu is vanilla, `ForgeBridge` did not load — check step 1 first.

## Failures you will actually see

| Symptom | Cause |
| --- | --- |
| `Could not determine Java version from '17'` | a newer JDK; set `JAVA_HOME` to a JDK 8 |
| `No such property: … for class: …` inside ForgeGradle | Gradle 3+; use the 2.14.1 wrapper |
| `Could not resolve net.minecraftforge:forge:1.8.9-…` | no network, or a proxy blocking `maven.minecraftforge.net` |
| `The following project options are deprecated` spam | Gradle 2.14.1 on ForgeGradle 2.1; expected |
| Every method name is `func_123456_a` | the mappings did not apply; `mcp_mappings` in `gradle.properties` |
| `Invalid signature for the main class` on `runClient` | a stale `run/` after changing the mod id; delete `run/` |

## Continuous integration

`.github/workflows/build.yml` has two required checks:

* **build** — `gradle build` followed by `gradle nebulaClientPackage
  nebulaVerifyClientPackage` on Temurin 8 with a provisioned Gradle 2.14.1, then a
  check that the jar and the manifest exist before zipping `build/client` into
  `dist/nebula-client-<version>.zip` and uploading it as the client package.
* **test** — `gradle nebulaVerify` and `gradle checkBrandVersion`: the source
  layout, the jar's contents, and the client package's checksum manifest.

Neither job needs the wrapper jar, which is why CI works from a clean clone while
`./gradlew` does not until you generate it.

A compiler error is re-emitted as a GitHub annotation, so it shows up on the pull
request instead of being buried at the bottom of a Gradle stack trace.

CI is also the only place this project is compiled on its own. Treat a red run as
a real failure, not a flaky one — and treat a green run as proof of compilation
only, not of a working in-game UI.


## Release preflight

`.github/workflows/release-preflight.yml` runs everything `release.yml` does
except the publication: the version agreement between `gradle.properties` and
`core/Brand.java`, the mod jar, `nebulaClientPackage` with
`nebulaVerifyClientPackage`, the ZIP the launcher installs, and a signed
`client-manifest.json` read back with its own public key. The signature comes
from a key generated for that run only, so the production key
(`CLIENT_SIGNING_KEY`) is never read, nothing is uploaded, and the run has
read-only permissions. It also proves that a manifest signed with another key, and
a client release that names an entrypoint, are both refused. Its last step prints
what it skipped.

## Releasing

```bash
# 1. bump, in two places that the build checks agree
#    gradle.properties: nebula_version=1.1.0
#    core/Brand.java:   VERSION = "1.1.0"

# 2. build and verify the package
./gradlew nebulaClientPackage nebulaVerifyClientPackage

# 3. tag it; the release workflow signs client-manifest.json and publishes
#    nebula-client-1.1.0.zip + client-manifest.json under client-stable
git tag client-v1.1.0 && git push origin client-v1.1.0
```

The signing tool and the repository secrets (`CLIENT_SIGNING_KEY`,
`CLIENT_PUBKEY`, `RELEASES_REPO`, `RELEASES_TOKEN`, `NEBULA_SOURCE_TOKEN`) are
documented in `Nebula-Installer/docs/RELEASE.md`. Nothing about publishing needs
this repository to build a launcher or an installer.
