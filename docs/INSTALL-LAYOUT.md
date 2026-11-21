# Install layout, integrity and updates

The three repositories are separate and stay separate. This document is the
contract between them: what the installer commits to producing, what the client
assumes, what the launcher prepares — and where the line between installed files
and user data is.

Everything on the installer's side is quoted from
`Nebula-Installer/internal/{config,paths,installer,filemanifest}` and
`docs/ARCHITECTURE.md`; the launcher's half is quoted from
`Nebula-Launcher/docs/CONTRACT.md` and `internal/{install,mc}`. Nothing here asks
either of them to change.

## Who owns what

| Path | Owner | Replaced by an update |
| --- | --- | --- |
| `<install dir>/` | Nebula Installer | yes — this is its transaction |
| `<install dir>/.nebula/install.json` | Nebula Installer | rewritten on every install |
| `<install dir>/mods/NebulaClient-<version>.jar` | this repository's build | yes |
| `<install dir>/nebula-files.json` | the payload build's last step | yes |
| `<install dir>/Nebula.exe` | Nebula Launcher's build | yes |
| `<install dir>/versions/1.8.9-forge/1.8.9-forge.json` | Nebula Launcher's build | yes |
| `<gamedir>/config/nebula/settings.json` | Nebula Client, at runtime | **never** |
| `<gamedir>/config/nebula/profiles/*.json` | Nebula Client, at runtime | **never** |
| `<gamedir>/{libraries,assets,versions/1.8.9}` | Nebula Launcher, at first start | never (not in a package) |

`<gamedir>` is the launcher's game directory. It **defaults to the install
folder**, which is why the client's settings normally live inside the install
folder — and why the update rule below is about what a package contains, not about
where the files are.

## The install folder

The installer's defaults, unchanged here:

```
%LOCALAPPDATA%\Nebula\Client                                   install folder
%LOCALAPPDATA%\Nebula\logs\installer.log                       installer log
%LOCALAPPDATA%\Nebula\logs\launcher.log                        launcher log
%LOCALAPPDATA%\Nebula\runtime\…                                the Java 8 runtime
%LOCALAPPDATA%\Nebula\launcher.json                            the launcher's own settings
<install dir>\.nebula\install.json                             installation record
<install dir>\.nebula-staging                                  reset for every run
<install dir>\.nebula-update                                   the launcher's staging folder
```

`.nebula-staging` and `.nebula-update` live on the same volume as the target so a
commit is a series of renames rather than a copy, and both are removed even when
the run fails. The record is written only after a successful commit; without it
the next run would treat the folder as foreign.

## The game directory, and what the client writes

The launcher starts Minecraft with `--gameDir <gamedir>`. With the default
`<gamedir> == <install dir>`, the client writes exactly two things, and only these:

```
config/nebula/settings.json        the module set, interface preferences, active profile
config/nebula/profiles/*.json      one file per named profile
```

Nothing else. It never writes, deletes or renames anything else in the game
directory, and it never reads `libraries/` or `assets/`.

**An earlier version of this document claimed the client writes nothing into the
install folder.** That was wrong once the launcher's default game directory became
the install folder, and the code is what is true. What actually keeps an update
safe is the rule below: an update replaces the files its package contains and
deletes nothing, so `config/` is never a target. The installer's commit does the
same, one file at a time.

When the player picks a **different** game directory, the launcher copies the
client jar into `<gamedir>/mods/` and the Forge profile into
`<gamedir>/versions/1.8.9-forge/` before launching, because that is where Forge
looks for both. `libraries/` and `assets/` stay in the install folder and are
passed to the game as absolute paths. Settings then live in
`<gamedir>/config/nebula`, so a player who moves the game directory keeps them by
moving that folder with it.

## The payload, and where the client's jar goes

`nebula-release pack` takes whatever is in `payload/` and makes it the root of
the archive, which the installer unpacks straight into the install folder. So the
payload is the installed layout:

```
payload/
├── Nebula.exe                       the launcher — from the launcher build,
│                                    must match the manifest's `entrypoint`
├── mods/
│   └── NebulaClient-1.0.0.jar       this repository: `gradle nebulaPayload`
├── versions/1.8.9-forge/
│   └── 1.8.9-forge.json             the launcher build: Forge's own profile
├── nebula-files.json                written last, by `nebula-release filemanifest`
├── libraries/…                      filled by the launcher on first start
└── assets/…                         filled by the launcher on first start
```

`gradle nebulaPayload` produces `build/payload/mods/` and nothing else, because
everything else in that tree belongs to the launcher build — this repository
cannot and should not produce `Nebula.exe`. The assembly is therefore:

```bash
# launcher repository
  wails build && go run ./cmd/nebula-payload    # Nebula.exe + the Forge profile

# this repository
  gradle nebulaRelease               # jar into payload/mods

# installer repository
  go run ./cmd/nebula-release filemanifest -src payload -client 1.0.0 \
    -require "Nebula.exe,mods/NebulaClient-1.0.0.jar"
  go run ./cmd/nebula-release build -src payload -out dist -version 1.0.0 …
```

Two rules the installer enforces and this layout respects:

* **The entrypoint must be a plain `.exe` at the archive root.** `mods/…jar` is
  not an entrypoint; the launcher is.
* **Do not wrap the payload in a top-level folder** unless you want that folder
  inside the install directory. `nebula-release build -prefix` exists for the
  case where you do.

## The installation record

`<install dir>/.nebula/install.json`, written atomically by
`installer.WriteMarker`. The client reads it and does not modify it:

| Field | Type | Used by the client for |
| --- | --- | --- |
| `product` | string | nothing (informational) |
| `version` | string | comparing the running jar against the installation |
| `channel` | string | shown on the client settings screen |
| `sha256` | string | nothing directly — the package digest, kept for the launcher |
| `entrypoint` | string | resolving the install folder's launcher |
| `installedAt` | RFC 3339 | shown as "installed" (not currently displayed) |
| `installerVersion` | string | the "needs a newer installer" decision, installer side |
| `manifestUrl` | string | nothing (informational) |
| `files`, `bytes` | int, int64 | nothing (informational) |

Discovery is a search rather than a guess, because a mod does not know where the
launcher put the game directory:

1. the game directory and up to three of its parents;
2. the directory holding this jar and up to four of its parents;
3. the first folder that contains `.nebula/install.json` wins.

A development run (`build/classes`) has no record, so the client reports "not an
installed copy" instead of inventing a version. That is the intended behaviour,
not a missing feature.


## The integrity manifest

`nebula-files.json`, written next to the files it describes:

```json
{
  "schema": 1,
  "client": "1.0.0",
  "channel": "stable",
  "generatedAt": "2026-11-21T12:00:00Z",
  "files": [
    { "path": "Nebula.exe", "size": 12000000, "sha256": "…64 hex…" },
    { "path": "mods/NebulaClient-1.0.0.jar", "size": 184320, "sha256": "…64 hex…" },
    { "path": "versions/1.8.9-forge/1.8.9-forge.json", "size": 4120, "sha256": "…64 hex…" }
  ]
}
```

**Who writes it.** This repository's `nebulaFileManifest` can only describe its own
output, so it is not the document that ships. The installer's release pipeline
runs `nebula-release filemanifest` after the launcher's and this repository's
files are both in `payload/`, which makes the manifest describe the whole
installed tree. The `-require` flag makes a payload that is missing the launcher,
the jar or the Forge profile fail before anything is signed. See
`Nebula-Installer/docs/MANIFEST.md`.

`IntegrityChecker` verifies it off the game thread at startup and again when the
player presses RE-CHECK on the client settings screen:

* every path is resolved inside the install folder and refused otherwise
  (`getCanonicalPath` containment, the same idea as the installer's secure join);
* a missing file, a wrong size and a wrong digest are each a mismatch;
* only the files listed are checked, and at most 8192 of them.

This is **not** a second trust chain. The installer has already verified the
signature over the manifest and the SHA-256 of the package before writing
anything; `IntegrityChecker` answers a different question — "are the files on
this disk still the files that were installed?" — which is what quarantine,
partial copies and hand-edited installs make worth answering.

The launcher runs the same check before every start, from the same document, so
the two agree about a damaged installation without talking to each other.

## Updating without reinstalling

Four properties, and none of them needs the client to change:

1. **The commit replaces, it does not delete.** The installer (and the launcher's
   own update path) moves staged entries into the target one by one. A newer
   payload replaces exactly the files it contains, so an update is a partial
   replace by construction.
2. **Nothing the player configured is in a package.** `config/`, `saves/`,
   `options.txt`, `screenshots/`, `libraries/` and `assets/` are not in a Nebula
   release, so a package cannot overwrite them — even though `config/` normally
   sits inside the install folder. The rule is about the package's contents, not
   about the folder, and it is what makes the default game directory safe.
3. **A failed update leaves the old file.** Nothing is deleted before its
   replacement is in place, and a file that is locked (the running launcher) is
   renamed aside rather than forced.
4. **A stale jar is visible.** If the running jar's version and the record's
   version disagree (a half-copied update, a hand-placed jar), the client says so
   on the settings screen in the danger colour instead of pretending.

The installer's own known limit still applies and is worth repeating: the commit
is not atomic across the whole folder. A crash mid-commit leaves a mixed
installation; running the installer again repairs it, and the record is only
written after a successful commit — which is exactly why the version-skew check
above exists.

## The launcher

The launcher exists and lives in its own repository; this is what it does with the
files described here, and what it needs from this one:

| It needs | Where it comes from |
| --- | --- |
| which build is installed | `install.json.version`, `channel` |
| whether the files are intact | `nebula-files.json` (the same check the client runs) |
| which jar to load | `<install dir>/mods/NebulaClient-<version>.jar`, exactly one |
| what to execute | `install.json.entrypoint`, i.e. `Nebula.exe` |

It launches with `--version 1.8.9-forge`, and FML reads
`versions/1.8.9-forge/1.8.9-forge.json` — the same name, which is why the profile
is stored under that folder rather than Forge's own long id.

The client adds nothing to that: no handshake file, no lock, no serial. It reads
the record, never writes it, and works from any game directory — the launcher
chooses the directory, and a player who moves it keeps their settings because the
launcher copies the jar and the profile into the new one.

## What the client never does

* It never writes, deletes or renames anything except `config/nebula/settings.json`
  and `config/nebula/profiles/*.json`.
* It never downloads anything. There is no update channel here; updating is the
  installer's or the launcher's job, and this repository produces the payload.
* It never reads `%LOCALAPPDATA%\Nebula\logs`, and it never asks the installer to
  run.
