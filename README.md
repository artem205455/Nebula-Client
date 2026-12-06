# Nebula Client

## Supported and tested operating systems

**Supported (as part of Nebula):** Windows 10 x64, Windows 11 x64.

**Tested:** Windows 11 x64 only.

This mod is Java bytecode and has no native library of its own. A 32-bit JVM
with Forge 1.8.9 could load it in principle, but Nebula as a product does not
support Windows 10 x86: the mandatory Installer and Launcher are Wails v2
applications with no 32-bit Windows target, and the launcher supplies an x64
Java 8 runtime. A standalone 32-bit Forge setup is not a supported Nebula
configuration. See [docs/PLATFORMS.md](docs/PLATFORMS.md).

Nebula Client is a Minecraft Java Edition **1.8.9** Forge client: its own main
menu, a ClickGUI, a configurable HUD, profiles, and a small set of client-side
modules — built as a normal Forge mod, installed and updated by
[Nebula Launcher](https://github.com/artem205455/Nebula-Launcher).

It is the last link of one product. The installer puts the launcher on disk, the
launcher installs this mod, prepares Java 8 and Minecraft 1.8.9 Forge, and starts
the game. This repository owns everything that runs inside the game, and it takes
the launcher's visual language, game directory and client record as given rather
than re-inventing them.

```
+-----------------------------  main menu  ------------------------------+
|  (mark) NEBULA                                                          |
|         1.0.0  ·  MINECRAFT 1.8.9                       [ SINGLEPLAYER ]|
|                                                         [ MULTIPLAYER  ]|
|                                                         [ PROFILES     ]|
|                                                         [ CLIENT       ]|
|                                                         [ OPTIONS      ]|
|                                                         [ MODS         ]|
|  PROFILE  default                                       [ QUIT GAME    ]|
|  MENU RSHIFT  ·  HUD EDITOR RCONTROL                                    |
+-------------------------------------------------------------------------+
```

## What works today

| Requirement | Where |
| --- | --- |
| Own main menu, replacing the vanilla one | `ui/NebulaMainMenu`, `events/ForgeBridge` |
| Compact menu on Right Shift: the mark, Mods and the HUD editor | `ui/NebulaMenuScreen` |
| ClickGUI: one panel, tabs, search, category rail, card grid, pages | `clickgui/ClickGuiScreen` |
| Module system with typed settings | `modules/`, `modules/setting` |
| Configurable HUD, nine elements, each with its own position and scale | `modules/hud/`, `hud/HudManager` |
| HUD of plain text by default; one HUD background switch for the whole HUD | `config/InterfaceSettings`, `hud/HudManager` |
| HUD editor: move, resize, X/Y and scale rows, switch on or off, reset, saved | `hud/HudEditorScreen` |
| Keystrokes with WASD, LMB/RMB, the shared click rate, size and spacing | `modules/hud/KeystrokesModule` |
| One clicks-per-second counter, shared by the CPS element and keystrokes | `core/MouseClicks` |
| Two faces: the Nebula font with Cyrillic, and the game's own | `rendering/Fonts`, `rendering/NebulaFont` |
| Profiles: save, load, delete the whole module set | `config/ProfileManager`, `ui/ProfilesScreen` |
| Settings that survive a restart | `config/ConfigManager` |
| Interface settings: HUD scale, HUD background (off), shadow, accent, font, motion | `config/InterfaceSettings`, `ui/SettingsScreen` |
| Safe performance switches | `modules/performance/`, `optimization/` |
| Forge 1.8.9 integration | `Nebula`, `events/ForgeBridge` |
| Install layout, integrity check, launcher handshake | `integrity/`, `docs/INSTALL-LAYOUT.md` |
| Skins and capes of Nebula users, the game's own for everyone else | `cosmetics/` |
| One outbound route: direct, Tor or auto, with the mode the launcher wrote | `net/`, `docs/NETWORK.md` |

Everything in that table is implemented. There is no placeholder module, no menu
entry that opens nothing, and no "coming soon" panel.

## Key binds

| Action | Default | Where to change it |
| --- | --- | --- |
| Open the Nebula menu | `RSHIFT` | Options → Controls → Nebula |
| Mods: open the ClickGUI | — | Nebula menu → Mods |
| Edit the HUD | `RCONTROL`, or the menu's pencil | Options → Controls → Nebula |
| Toggle a module | unbound | ClickGUI → a card's switch |
| Open a module's settings | — | ClickGUI → the card, its gear, or a right click |

Module keys are stored per module, in the client's own config, so a profile can
carry a different set. A module's key row appears in its settings only for a
module that acts on a key, or for one a key has actually been bound to — a key
is not a setting every module was born with. A module with no settings at all
says so once instead of showing an empty panel.

## What it deliberately does not have

* No combat modules, no reach, no aim assistance, no anti-cheat interaction. The
  modules that exist change what you see and how the client behaves, not what the
  server is told.
* No custom shaders or blur. Minecraft 1.8.9 has no frame buffer pipeline worth
  pretending about, so the interface is flat surfaces, hairlines and one accent
  gradient — which is what the installer looks like anyway.
* No launcher. Launching is the launcher's job; this mod is what it launches.
* No invented logo. `brand/logo.png` is the product's mark, byte for byte;
  `brand/logo.svg` is a vector of the same geometry, and `rendering/BrandMark`
  draws that geometry, so there is one mark and not two. See
  [docs/VISUAL-LANGUAGE.md](docs/VISUAL-LANGUAGE.md).

## Layout

```
.
├── build.gradle                 ForgeGradle 2.1, Java 8, client package tasks
├── gradle.properties            1.8.9 / 11.15.1.2318 / stable_20, client version
├── brand/                       the installer's mark, and why it is here
├── docs/
│   ├── ARCHITECTURE.md          subsystems, dependency direction, event flow
│   ├── BUILD.md                 the toolchain, and what breaks on a newer one
│   ├── INSTALL-LAYOUT.md        install folder, record, integrity, updates
│   └── VISUAL-LANGUAGE.md       the palette and rules taken from the installer
└── src/main/
    ├── java/com/nebula/client/
    │   ├── Nebula.java          @Mod entry point, nothing else
    │   ├── core/                Client, Brand, key binds, the dirty flag, logging
    │   ├── events/              the client's bus, and the one Forge bridge
    │   ├── modules/             Module, HudModule, settings, ModuleManager, all modules
    │   ├── hud/                 HUD renderer and the HUD editor
    │   ├── clickgui/            the one-panel ClickGUI: rail, search, card grid
    │   ├── ui/                  screens, the compact menu, buttons, widgets, text field
    │   ├── config/              settings.json, profiles, interface settings
    │   ├── optimization/        frame clock, the switches themselves
    │   ├── integrity/           install record and checksum verification
    │   ├── cosmetics/           Nebula skins and capes, asked for and drawn
    │   └── rendering/           palette, two faces, 2D drawing, icons, the mark
    └── resources/mcmod.info
```

## Build

The toolchain is the one 1.8.9 requires: **JDK 8**, ForgeGradle 2.1 and Gradle
2.14.1. A newer JDK cannot compile against 1.8.9's mappings, and a newer Gradle
cannot run ForgeGradle 2.1.

```bash
gradle wrapper --gradle-version 2.14.1   # once: generates gradle-wrapper.jar
./gradlew build                          # -> build/libs/NebulaClient-1.0.0.jar
./gradlew runClient                      # a development client with the mod loaded
./gradlew nebulaVerify                   # the structural checks CI runs as `test`
./gradlew nebulaClientJar                # -> build/dist/1.8.9.jar, the file the launcher installs
./gradlew nebulaVerifyClientJar          # checks that it is the release jar
./gradlew nebulaClientZip                # -> build/dist/nebula-client-<v>.zip, the release ZIP
./gradlew nebulaVerifyClientZip          # checks the ZIP carries that same jar, at its path
```

A release publishes three assets: `client-manifest.json`, `nebula-client-<v>.zip`
and `1.8.9.jar`. The manifest names the jar (`package.format: "jar"`), so the
launcher installs `1.8.9.jar` as `<gamedir>/.nebula/client/1.8.9.jar` and attaches
it to the class path of the launch command. The ZIP is the other artefact of the
same release: it carries exactly `.nebula/client/1.8.9.jar` and
`nebula-files.json`, never `mods/NebulaClient-<version>.jar`, and the jar inside
it is byte-identical to the published `1.8.9.jar` — the file the signed digest
describes. It is the Nebula Client under the name of the game it mods, and **not**
a vanilla Minecraft jar: the game's own jar is `versions/1.8.9/1.8.9.jar`, which
the launcher prepares from Mojang's metadata. The mod is never copied into
`mods/`.

The repository ships `gradle/wrapper/gradle-wrapper.properties` but not
`gradle-wrapper.jar`, which is a binary: generate it once with the command above
and commit it if you want `./gradlew` to work from a clean clone. CI uses a
provisioned Gradle 2.14.1 instead, so it does not need the wrapper.

Details, including the failures you will see on the wrong toolchain, are in
[docs/BUILD.md](docs/BUILD.md).

## Where the client's files go

Installing, updating and verifying are the launcher's business; the contract
between the three repositories is written down once, in
[docs/INSTALL-LAYOUT.md](docs/INSTALL-LAYOUT.md). The short version:

```
<install dir>/                        owned by the installer   Nebula.exe
<gamedir>/.nebula/client/1.8.9.jar    owned by the launcher    replaced by an update
<gamedir>/.nebula/client.json         owned by the launcher    read by this client
<gamedir>/mods/                        owned by the player      never touched by a client update
<gamedir>/config/nebula/               owned by this client     settings, profiles
```

A client update replaces `.nebula/client/1.8.9.jar` and the launcher's record and
nothing else, so no setting, profile, world or screenshot is ever a target — and
no mod of the player's in `mods/` is either.

## Versions and updates

The launcher installs what the latest client release publishes, so a change to this
repository reaches a player only as a new release: a build that keeps `1.0.0` is
never downloaded again, and a jar the launcher already has stays on disk.

A release is therefore two things that must move together, and `nebula_version` in
`gradle.properties` with `Brand.VERSION` in `core/Brand.java` is what names it
(the build fails when the two disagree). Bumping both, tagging `client-v<version>`
and letting `.github/workflows/release.yml` publish `1.8.9.jar`,
`nebula-client-<version>.zip` and the signed `client-manifest.json` is the whole
of the update path.

Updating the source without the version leaves the installed client exactly as it
was: that is why `1.0.0`, the release the launcher still installs, predates the
one-panel ClickGUI and the compact menu.

## Tests

Running the mod needs a Minecraft client, so there is no JUnit suite here. What
can be checked without the game is checked by `gradle nebulaVerify`, which CI runs
as its `test` check:

* every `.java` file sits in the package it declares;
* the release jar contains the mod entry point and `mcmod.info` with the version
  the build claims, and contains **no** `net/minecraft` classes — a mod that
  bundles the game is one that breaks the moment the launcher picks another jar;
* `build/client` holds exactly one jar, `.nebula/client/1.8.9.jar`, and a
  `nebula-files.json` that records that jar's real digest and size and the same
  client version the build produced;
* `build/dist/1.8.9.jar` is the same file, and it is a jar of the mod — not the
  older package — so a release cannot publish one shape under the other's name.

`gradle nebulaNetworkCheck` and `gradle nebulaCosmeticsCheck` run as part of
`build`, so the `test` job covers them too: the three network modes, the hosts
that never go through the proxy, a real SOCKS5 handshake against a proxy the check
starts, and the skin widening and the batch limit of the cosmetics logic.
`gradle nebulaClicksCheck` drives the clicks-per-second window against a clock
and a mouse the check controls, and `gradle nebulaSettingsCheck` writes every
setting type to JSON and reads it back — including the values it must refuse.
[docs/NETWORK.md](docs/NETWORK.md) says what each one proves and what it cannot.

`checkBrandVersion` (part of `build`, and its own step in CI) keeps
`gradle.properties` and `core/Brand.java` from drifting apart.

The in-game smoke test is manual and written down step by step in
[docs/BUILD.md](docs/BUILD.md#smoke-test): the main menu, `RSHIFT` for the
ClickGUI, `RCONTROL` for the HUD editor, and a relaunch to prove settings survive.
Nothing here claims a passing run of it.

The cosmetics have their own table, because they are the one thing that needs a
second account and a server: [docs/MANUAL-TESTING.md](docs/MANUAL-TESTING.md).


## License

Apache License 2.0 — see [LICENSE](LICENSE).
