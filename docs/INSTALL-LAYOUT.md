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
| `<install dir>/Nebula.exe` | Nebula Installer (from the launcher's release) | no — that is the launcher's own update |
| `<install dir>/.nebula/install.json` | Nebula Installer | no |
| `<gamedir>/.nebula/client/1.8.9.jar` | **Nebula Launcher**, from the signed client release | **yes** |
| `<gamedir>/.nebula/client.json` | **Nebula Launcher** | yes (rewritten with the jar) |
| `<gamedir>/.nebula/client-files.json` | **Nebula Launcher**, from the release or from the installed jar | yes |
| `<gamedir>/mods/` | the player | **never** — the launcher puts no client here |
| `<gamedir>/libraries/`, `assets/`, `versions/` | **Nebula Launcher**, from Mojang and Forge | never (not in a release) |
| `<gamedir>/config/nebula/**` | **Nebula Client**, at runtime | **never** |
| `<gamedir>/saves/`, `screenshots/`, `options.txt` | the game | **never** |

`<install dir>` is where the installer put the launcher,
`%LOCALAPPDATA%\Nebula\Client` by default. `<gamedir>` is the launcher's game
directory, `%APPDATA%\.nebula` by default and changeable in the launcher's
settings.

The client writes exactly two things, and only these:
`config/nebula/settings.json` and `config/nebula/profiles/*.json`.

## The client release

A GitHub release publishes three assets, and one of them is signed:

```
client-manifest.json                  the signed manifest (schema 2, component client)
nebula-client-<version>.zip            the ZIP, carrying the jar at the path below
1.8.9.jar                              the jar itself, the file the manifest names
```

The manifest names the jar (`package.format: "jar"`, `package.url` the asset
above), so the launcher installs that file and never unpacks the ZIP. The ZIP is
the other artefact of the same release: it carries exactly
`.nebula/client/1.8.9.jar` and `nebula-files.json`, never
`mods/NebulaClient-<version>.jar`, and the jar inside it is byte-identical to the
published `1.8.9.jar` — which is the file the signed digest describes. The
release workflow checks all three after uploading them, and re-downloads them to
compare the size and SHA-256 with what it built.

A release is one push of the `publish/client` branch (the version from
`gradle.properties`), one `client-v<version>` tag, or one run of the `Release
client` workflow; each publishes the three assets and removes any other
`nebula-client-*.zip` left under the rolling `client-stable` tag.

The signed manifest's `package.format` says which shape a client release has, and
the launcher installs by that statement — never by the file's name or extension:

```
format: jar                            format: zip
1.8.9.jar                              nebula-files.json
  the mod itself                       .nebula/client/1.8.9.jar
```

`1.8.9.jar` is the Nebula Client for Minecraft 1.8.9: a Forge mod with
`com/nebula/client/Nebula.class` and `mcmod.info` that names Nebula, and **no**
`net/minecraft/` classes. It is not a vanilla Minecraft jar — the game's own jar
is `versions/1.8.9/1.8.9.jar`, which the launcher prepares from Mojang's
metadata and which launchwrapper starts from. The mod is never copied into
`mods/`: the launcher attaches it to the class path of the launch command
(`clientJar`), and Forge 1.8.9 discovers `@Mod` classes on every class path
entry.

The launcher verifies the release's SHA-256 (and its size, when the manifest
states one) against the signed manifest, checks a jar's shape and `mcmod.info`
before a byte is copied, unpacks a zip into `<gamedir>/.nebula-client-staging`
and verifies every entry against its checksums, and then installs
`.nebula/client/1.8.9.jar`. It keeps the checksum manifest at
`.nebula/client-files.json`. Nothing else in the game directory is touched.

An installation that already holds the published jar is not downloaded again:
its SHA-256 and size are compared with the manifest first, so a reinstall of the
same release — and a Play on an installed client — transfer no bytes at all. An
update also removes what an earlier layout left behind: `mods/NebulaClient-*.jar`
and any other `.nebula/client/*.jar`, so one installation never holds two
clients that Forge would both load.

## The launcher's record

`<gamedir>/.nebula/client.json`, written by the launcher and read by this client:

| Field | Type | Used by the client for |
| --- | --- | --- |
| `product` | string | informational |
| `version` | string | comparing the running jar with the installation |
| `channel` | string | shown on the client settings screen |
| `format` | string | `jar` or `zip`, informational |
| `sha256` | string | the release's digest (the jar's, for `format: jar`), informational |
| `jar` | string | the jar path, relative to the game directory — `.nebula/client/1.8.9.jar` |
| `jarSize`, `jarSha256` | int64, string | verifying the running jar |
| `installedAt` | RFC 3339 | informational |
| `launcherVersion` | string | which launcher installed it |

An older layout — a copy installed by an earlier launcher, which put the mod at
`mods/NebulaClient-<version>.jar` and left no `jar` field — is still understood:
the client falls back to the checksum manifest and to the record's `sha256`. Both
are read in `integrity/InstallRecord.java`, and `integrity/IntegrityChecker.java`
accepts `.nebula/client-files.json`, then `nebula-files.json`, then the recorded
jar digest.

Discovery is a search rather than a guess, because a mod does not know where the
launcher put the game directory: the game directory and up to three of its
parents, then the directory holding this jar and up to four of its parents. A
development run (`build/classes`) has no record, so the client reports "not an
installed copy" instead of inventing a version.

## Why an update cannot lose a setting

1. A release contains one jar (or one package with one jar and one checksum
   manifest). There is no file in it that the player owns.
2. The launcher replaces files by renaming over them; it never deletes a folder.
   `config/`, `saves/`, `screenshots/` and `options.txt` are not in a release,
   and `mods/` only ever loses a `NebulaClient-*.jar` an older layout put there.
3. A failed update leaves the previous jar in place, and the record is written
   only after the new jar is verified.
4. The client's own check reports a jar that does not match its record instead of
   starting silently on a half-copied build.

## Launcher compatibility

This client needs four facts and no cooperation:

| It needs | Where it comes from |
| --- | --- |
| which build is running | `.nebula/client.json` → `version` |
| whether its files are intact | `.nebula/client-files.json`, or the recorded jar digest |
| where its jar is | `.nebula/client.json` → `jar` |
| that it was launched by Forge 1.8.9 | the jar's own `mcmod.info` and `@Mod` metadata |

There is no handshake file, no lock and no serial. The client reads the record
and never writes it.
