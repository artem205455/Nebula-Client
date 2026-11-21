# Where the client's files go, and who puts them there

Three repositories, three jobs, one direction:

```
Nebula Installer  ──installs──►  Nebula Launcher  ──installs──►  Nebula Client
                                 (Java 8, Minecraft,
                                  Forge, the mod)
```

The installer installs the **launcher** and nothing else. The launcher installs
and updates the **client**, prepares Minecraft 1.8.9 Forge, and starts the game.
This document is the client's side of that contract: what is written, by whom, and
what an update may touch.

## Who owns what

| Path | Written by | Replaced by a client update |
| --- | --- | --- |
| `<install dir>/Nebula.exe` | Nebula Installer (from the launcher's package) | no — that is the launcher's own update |
| `<install dir>/.nebula/install.json` | Nebula Installer | no |
| `<gamedir>/mods/NebulaClient-<version>.jar` | **Nebula Launcher**, from the signed client package | **yes** |
| `<gamedir>/.nebula/client.json` | **Nebula Launcher** | yes (rewritten with the jar) |
| `<gamedir>/.nebula/client-files.json` | **Nebula Launcher**, copied from the package | yes |
| `<gamedir>/libraries/`, `assets/`, `versions/` | **Nebula Launcher**, from Mojang and Forge | never (not in a package) |
| `<gamedir>/config/nebula/**` | **Nebula Client**, at runtime | **never** |
| `<gamedir>/saves/`, `screenshots/`, `options.txt` | the game | **never** |

`<install dir>` is where the installer put the launcher,
`%LOCALAPPDATA%\Nebula\Client` by default. `<gamedir>` is the launcher's game
directory, `%APPDATA%\.nebula` by default and changeable in the launcher's
settings.

The client writes exactly two things, and only these:
`config/nebula/settings.json` and `config/nebula/profiles/*.json`.

## The client package

A client release is one signed archive whose root **is** the installed layout:

```
nebula-files.json                 the checksum manifest, written after the jar
mods/NebulaClient-1.0.0.jar       the mod
```

The launcher unpacks it into `<gamedir>`, verifies every entry against
`nebula-files.json`, replaces `mods/NebulaClient-*.jar`, and keeps a copy of the
checksum manifest in `.nebula/client-files.json`. Nothing else in the game
directory is touched — not the player's jars, worlds, screenshots or settings.

## The launcher's record

`<gamedir>/.nebula/client.json`, written by the launcher and read by this client:

| Field | Type | Used by the client for |
| --- | --- | --- |
| `product` | string | informational |
| `version` | string | comparing the running jar with the installation |
| `channel` | string | shown on the client settings screen |
| `sha256` | string | the package digest, informational |
| `jar` | string | the jar path, relative to the game directory |
| `jarSize`, `jarSha256` | int64, string | verifying the running jar |
| `installedAt` | RFC 3339 | informational |
| `launcherVersion` | string | which launcher installed it |

An older layout — a copy installed by an earlier installer, which wrote
`.nebula/install.json` and expected the jar to be verified from
`nebula-files.json` at the game directory root — is still understood. Both are
read in `integrity/InstallRecord.java`, and `integrity/IntegrityChecker.java`
accepts `.nebula/client-files.json`, then `nebula-files.json`, then the recorded
jar digest.

Discovery is a search rather than a guess, because a mod does not know where the
launcher put the game directory: the game directory and up to three of its
parents, then the directory holding this jar and up to four of its parents. A
development run (`build/classes`) has no record, so the client reports "not an
installed copy" instead of inventing a version.

## Why an update cannot lose a setting

1. The package contains one jar and one checksum manifest. There is no file in it
   that the player owns.
2. The launcher replaces files by renaming over them; it never deletes a folder.
   `config/`, `saves/`, `screenshots/` and `options.txt` are not in a package, so
   they are not candidates.
3. A failed update leaves the previous jar in place, and the record is written
   only after the new jar is verified.
4. The client's own check reports a jar that does not match its record instead of
   starting silently on a half-copied build.

## Launcher compatibility

This client needs three facts and no cooperation:

| It needs | Where it comes from |
| --- | --- |
| which build is running | `.nebula/client.json` → `version` |
| whether its files are intact | `.nebula/client-files.json`, or the recorded jar digest |
| that it was launched by Forge 1.8.9 | the jar's own `mcmod.info` and `@Mod` metadata |

There is no handshake file, no lock and no serial. The client reads the record and
never writes it.
