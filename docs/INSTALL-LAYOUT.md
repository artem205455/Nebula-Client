# Install layout, integrity and updates

The two repositories are separate and stay separate. This document is the
contract between them: what the installer commits to producing, what the client
assumes, and where the line between installed files and user data is.

Everything on the installer's side is quoted from
`Nebula-Installer/internal/{config,paths,installer}` and `docs/ARCHITECTURE.md`.
Nothing here asks the installer to change.

## Who owns what

| Path | Owner | Replaced by an update |
| --- | --- | --- |
| `<install dir>/` | Nebula Installer | yes — this is its transaction |
| `<install dir>/.nebula/install.json` | Nebula Installer | rewritten on every install |
| `<install dir>/mods/NebulaClient-<version>.jar` | this repository's build | yes |
| `<install dir>/nebula-files.json` | this repository's build | yes |
| `<gamedir>/config/nebula/settings.json` | Nebula Client, at runtime | **never** |
| `<gamedir>/config/nebula/profiles/*.json` | Nebula Client, at runtime | **never** |

The client writes nothing into the install folder. That single rule is what makes
an update safe: the installer may replace anything it installed, and it will
never land on a setting.

## The install folder

The installer's defaults, unchanged here:

```
%LOCALAPPDATA%\Nebula\Client                                   install folder
%LOCALAPPDATA%\Nebula\logs\installer.log                       installer log
<install dir>\.nebula\install.json                             installation record
<install dir>\.nebula-staging                                  reset for every run
```

`.nebula-staging` lives on the same volume as the target so the commit is a
series of renames rather than a copy, and it is removed even when the run fails.
The record is written only after a successful commit; without it the next run
would treat the folder as foreign.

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
├── nebula-files.json                this repository: `gradle nebulaFileManifest`
├── libraries/…                      the 1.8.9 Forge runtime
├── assets/…                         vanilla assets
└── versions/1.8.9-forge/…           the Forge version json and its inheritance
```

`gradle nebulaPayload` produces `build/payload/mods/` and nothing else, because
everything else in that tree belongs to the launcher build — this repository
cannot and should not produce `Nebula.exe`. The assembly is therefore:

```bash
# launcher repository
  -> build the launcher, drop it and the runtime files into payload/

# this repository
  gradle nebulaRelease               # jar into payload/mods, checksums beside it

# installer repository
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

`nebula-files.json`, written by `nebulaFileManifest` next to the files it
describes:

```json
{
  "schema": 1,
  "client": "1.0.0",
  "channel": "stable",
  "generatedAt": "2026-11-21T12:00:00Z",
  "files": [
    { "path": "mods/NebulaClient-1.0.0.jar", "size": 184320, "sha256": "…64 hex…" }
  ]
}
```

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

The manifest is produced by this repository's build, so the installer's release
pipeline needs no change: `nebula-release pack` carries any file in `payload/`.
Because it currently only lists this repository's own output, a payload assembled
from the launcher's files alone will report only the jar. Extending the listing to
the launcher's files is a change to whichever build owns them, and the reader
already tolerates extra entries.

## Updating without reinstalling

Three properties, and none of them needs the installer to change:

1. **The commit overwrites, it does not delete.** The installer moves staged
   entries into the target one by one. A newer payload replaces exactly the files
   it contains, so an update is a partial replace by construction.
2. **Settings are outside the install folder.** Nothing the player configured is
   inside the transaction, so an update cannot lose it — not even a failed one.
3. **A stale jar is visible.** If the running jar's version and the record's
   version disagree (a half-copied update, a hand-placed jar), the client says so
   on the settings screen in the danger colour instead of pretending.

The installer's own known limit still applies and is worth repeating: the commit
is not atomic across the whole folder. A crash mid-commit leaves a mixed
installation; running the installer again repairs it, and the record is only
written after a successful commit — which is exactly why the version-skew check
above exists.

## Launcher compatibility

The launcher this project will eventually get needs three facts and no
cooperation from the client:

| It needs | Where it comes from |
| --- | --- |
| which build is installed | `install.json.version`, `channel` |
| whether the files are intact | `nebula-files.json` (the same check the client runs) |
| what to execute | `install.json.entrypoint`, or the manifest's `entrypoint` before install |

The client adds nothing to that: no handshake file, no lock, no serial. It reads
the record, never writes it, and works from any game directory — the launcher
chooses the directory, and a user who moves it keeps their settings only if the
new directory holds `config/nebula`.

## What the client never does

* It never writes, deletes or renames anything in the install folder.
* It never downloads anything. There is no update channel here; updating is the
  installer's job, and this repository produces the payload it installs.
* It never reads `%LOCALAPPDATA%\Nebula\logs`, and it never asks the installer to
  run.
