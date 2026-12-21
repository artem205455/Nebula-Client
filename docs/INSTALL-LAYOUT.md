# Where the client's files go, and who puts them there

Three repositories, three jobs, one direction:

```
Nebula Installer  ──installs──►  Nebula Launcher  ──installs──►  Nebula Client
                                 (Stein, Java 25,                (inside the Stein runtime)
                                  Minecraft 1.8.9, the runtime)
```

The installer installs the **launcher** and nothing else. The launcher installs
and updates the **client inside the Stein runtime**, prepares the Stein
configuration (Stein Bridge, Stein Loader, Java 25 and the patched game) and
starts the game with OpenGL as its graphics API. This document is the client's
side of that contract: what is written, by whom, and what an update may touch.

## Who owns what

| Path | Written by | Replaced by a client update |
| --- | --- | --- |
| `<install dir>/Nebula.exe` | Nebula Installer (from the launcher's release) | no — that is the launcher's own update |
| `<install dir>/.nebula/install.json` | Nebula Installer | no |
| `<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod` | **Nebula Launcher**, from the signed client release | **yes** |
| `<gamedir>/versions/1.8.9-SteinLoader/nebula/boot/` | **Nebula Launcher**, extracted from the client package | **yes** |
| `<gamedir>/.nebula/client.json` | **Nebula Launcher** | yes (rewritten with the client) |
| `<gamedir>/mods/` | the player | **never** |
| `<gamedir>/versions/1.8.9-SteinLoader/` | **Nebula Launcher**, with Stein Bridge/Loader and this client | never (not in a client release) |
| `<gamedir>/libraries/`, `assets/` | **Nebula Launcher / Stein installer** | never |
| `<gamedir>/config/nebula/**` | **Nebula Client**, at runtime | **never** |
| `<gamedir>/saves/`, `screenshots/`, `options.txt` | the game | **never** |

`<install dir>` is where the installer put the launcher,
`%LOCALAPPDATA%\Nebula\Client` by default. `<gamedir>` is the launcher's game
directory, `%APPDATA%\.nebula` by default and changeable in the launcher's
settings.

The client writes exactly two things, and only these:
`config/nebula/settings.json` and `config/nebula/profiles/*.json`.

## The client release

A GitHub release publishes two assets, and one of them is signed:

```
client-manifest.json                  the signed manifest (component client)
NebulaClient.steinmod                  the mod itself, the file the manifest names
```

The manifest names the package (`package.format: "jar"`, published as it is;
`package.url` is the asset above). The launcher installs it **inside the Stein
runtime** as
`<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod` and never
unpacks it or puts it in `mods/`. It extracts the client's Stein Loader boot
(`${client package}/dev/xavier/stein/loader/Boot.class` and `Boot$Result.class`)
into `<gamedir>/versions/1.8.9-SteinLoader/nebula/boot`, ahead of
`steinloader.jar` on the game's class path. That `Boot` implements Stein Loader's
`ModSource`, adds the embedded client to the Loader as a built-in mod, and the
Loader then adapts it to the Bridge and loads it as usual. Stein Loader starts
`.steinmod` files from `mods/`; the embedded client reaches it through the
Loader's own built-in path instead.

`NebulaClient.steinmod` is the Nebula Client for Minecraft 1.8.9 on Stein
Loader: a jar with `com/nebula/client/Nebula.class`,
`dev/xavier/stein/loader/Boot.class`, `steinmod.json`,
`assets/nebula/lang/en_US.lang`, its assets and **no** `net/minecraft/` classes.
It is Java 25 and runs on Stein Bridge, not on Forge and not on Java 8.

A release is one push of the `publish/client` branch (the version from
`gradle.properties`), one `client-v<version>` tag, or one run of the `Release
client` workflow; each publishes the two assets and removes any package of the
old Forge layout (`1.8.9.jar`, `nebula-client-*.zip`) left under the rolling
`client-stable` tag.

The launcher verifies the release's SHA-256 (and its size, when the manifest
states one) against the signed manifest, checks the file is a Stein mod
(`steinmod.json` with id `nebula`, the entry class, and the embedded Stein
Loader boot classes) before a byte is copied, and then installs
`versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod`. Nothing else in the
game directory is touched, except that the launcher's old `mods/NebulaClient.steinmod`
is removed when the client moves into the runtime. An installation that already
holds the published client at the runtime path is not downloaded again: its
SHA-256 and size are compared with the manifest first.

## The launcher's record

`<gamedir>/.nebula/client.json`, written by the launcher and read by this client:

| Field | Type | Used by the client for |
| --- | --- | --- |
| `product` | string | informational |
| `version` | string | comparing the running mod with the installation |
| `channel` | string | shown on the client settings screen |
| `format` | string | `jar`, informational |
| `sha256` | string | the release's digest, informational |
| `mod` (or `jar`) | string | the client path, relative to the game directory — `versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod` |
| `jarSize`, `jarSha256` | int64, string | verifying the running mod |
| `installedAt` | RFC 3339 | informational |
| `launcherVersion` | string | which launcher installed it |

An older record — a copy installed by an earlier launcher, which put the Forge
jar at `.nebula/client/1.8.9.jar` and left no `mod` field — is still understood:
the client falls back to the checksum manifest and to the record's `sha256`. Both
are read in `integrity/InstallRecord.java`, and `integrity/IntegrityChecker.java`
accepts `.nebula/client-files.json`, then `nebula-files.json`, then the recorded
digest. A development run (`build/stein/classes`) has no record, so the client
reports "not installed".

## The Stein configuration

The launcher prepares a Stein installation the game starts from without the
Stein Client:

```
<gamedir>/versions/1.8.9-SteinLoader/1.8.9-SteinLoader.json   Stein profile
<gamedir>/versions/1.8.9-SteinLoader/1.8.9-SteinLoader.jar    patched game jar
<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod   embedded client
<gamedir>/versions/1.8.9-SteinLoader/nebula/boot/               its Stein Loader Boot
<gamedir>/libraries/dev/xavier/stein/steinbridge/…              Stein Bridge
<gamedir>/libraries/dev/xavier/stein/steinloader/…              Stein Loader (core and API)
<gamedir>/libraries/…                                          LWJGL 3 and the game's libraries
<gamedir>/assets/                                              the game's assets
```

The game starts on Java 25 with main class
`dev.xavier.stein.bridge.launch.Main`, the libraries, the embedded client's
boot directory first and the patched game jar on the class path, the natives
folder and the asset index. The boot directory carries
`dev/xavier/stein/loader/Boot.class` before `steinloader.jar`, so the Loader's
`Launch` loads the runtime's `ModSource`; it adds the embedded client as a
built-in mod and the Loader adapts and loads it from `nebula/NebulaClient.steinmod`.
The launcher adds `-Dsteinbridge.gfx.api=opengl`, so Stein GFX draws on OpenGL
4.1+ core instead of Vulkan. The launcher leaves the player's own
`versions/1.8.9/` and `libraries/` game files as they are: the patched jar is
derived from the player's own game jar on the player's machine and is never
redistributed.
