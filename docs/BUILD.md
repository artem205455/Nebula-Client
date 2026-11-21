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

## The payload tasks

```bash
./gradlew nebulaPayload        # build/payload/mods/NebulaClient-1.0.0.jar
./gradlew nebulaFileManifest   # + build/payload/nebula-files.json
./gradlew nebulaVerify         # the structural checks (this is CI's `test`)
./gradlew nebulaRelease        # both, and prints where the payload is
```

`nebulaPayload` copies the release jar (never `-dev`, `-sources` or `-javadoc`)
into `build/payload/mods/`. Everything else the installer's payload needs — the
launcher, the Forge version json — comes from the launcher build; see
[INSTALL-LAYOUT.md](INSTALL-LAYOUT.md) for the full tree and the order of the
three builds.

`nebulaFileManifest` computes SHA-256 over every file in `build/payload` and
writes the result beside them. In this repository that is only the jar; the
manifest that actually ships is written by the installer's
`nebula-release filemanifest` **after** the launcher's files are in place, so it
describes the whole installed tree. Running it here is still useful: it is what
`nebulaVerify` compares the jar against.

`nebulaVerify` is the test suite this toolchain allows. It checks that every
source file is in the package it declares, that the release jar carries the mod
entry point and `mcmod.info`, that the jar bundles no `net/minecraft` classes, and
that the checksum manifest records the jar's real digest and size.

`checkBrandVersion` runs as part of `build` and fails when `Brand.VERSION` and
`nebula_version` disagree, so a jar can never claim a version its file name does
not.


## Smoke test

`runClient` is the only test this project has, and it is manual. A build that
compiles can still be broken in ways only the game shows, so look at exactly
these:

1. The log ends with `[nebula] ready: 12 modules, 0 profiles, settings in …`.
2. The main menu is the Nebula one: mark, wordmark, version, right-aligned
   buttons, profile name bottom left.
3. `RSHIFT` opens the ClickGUI; four columns; toggling FPS turns the element on.
4. `RCONTROL` opens the HUD editor; dragging the watermark moves it; Esc saves.
5. `config/nebula/settings.json` exists after a few seconds, and holds the module
   you toggled.
6. Quit, relaunch: the toggles, the positions and the accent are as you left
   them.
7. Enter a world: the HUD draws over the game, coordinates and ping update.
8. Options → Controls → Nebula shows the two key binds and lets you rebind them.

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

* **build** — `gradle build` followed by `gradle nebulaRelease` on Temurin 8 with
  a provisioned Gradle 2.14.1, then a check that `build/libs/NebulaClient-<version>.jar`,
  `build/payload/mods/NebulaClient-<version>.jar` and
  `build/payload/nebula-files.json` all exist. It uploads `build/payload` for the
  installer's release.
* **test** — `gradle nebulaVerify` and `gradle checkBrandVersion`: the source
  layout, the jar's contents, and the payload's checksum manifest.

Neither job needs the wrapper jar, which is why CI works from a clean clone while
`./gradlew` does not until you generate it.

A compiler error is re-emitted as a GitHub annotation, so it shows up on the pull
request instead of being buried at the bottom of a Gradle stack trace.

CI is also the only place this project is compiled on its own. Treat a red run as
a real failure, not a flaky one — and treat a green run as proof of compilation
only, not of a working in-game UI.


## Releasing

```bash
# 1. bump, in two places that the build checks agree
#    gradle.properties: nebula_version=1.1.0
#    core/Brand.java:   VERSION = "1.1.0"

# 2. payload
./gradlew nebulaRelease

# 3. hand build/payload to the installer repository
go run ./cmd/nebula-release build -src payload -out dist -version 1.1.0 \
  -channel stable -base-url https://…/v1.1.0 -key-env NEBULA_SIGNING_KEY
```

The installer's `docs/RELEASE.md` covers the signing key and the GitHub Actions
side; nothing about it changes because this repository added a file to the
payload.
