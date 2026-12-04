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
|  CLICKGUI RSHIFT  ·  HUD EDITOR RCONTROL                                |
+-------------------------------------------------------------------------+
```

## What works today

| Requirement | Where |
| --- | --- |
| Own main menu, replacing the vanilla one | `ui/NebulaMainMenu`, `events/ForgeBridge` |
| ClickGUI with categories, toggles, settings, key binds | `clickgui/` |
| Module system with typed settings | `modules/`, `modules/setting` |
| Configurable HUD, eight elements | `modules/hud/`, `hud/HudManager` |
| Dragging HUD elements, saved on release | `hud/HudEditorScreen` |
| Profiles: save, load, delete the whole module set | `config/ProfileManager`, `ui/ProfilesScreen` |
| Settings that survive a restart | `config/ConfigManager` |
| Interface settings: HUD scale, surface, shadow, accent, motion | `config/InterfaceSettings`, `ui/SettingsScreen` |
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
| Open the ClickGUI | `RSHIFT` | Options → Controls → Nebula |
| Edit the HUD | `RCONTROL` | Options → Controls → Nebula |
| Toggle or hold any module | unbound | ClickGUI → right-click a module → Key |

Module keys are stored per module, in the client's own config, so a profile can
carry a different set.

## What it deliberately does not have

* No combat modules, no reach, no aim assistance, no anti-cheat interaction. The
  modules that exist change what you see and how the client behaves, not what the
  server is told.
* No custom shaders or blur. Minecraft 1.8.9 has no frame buffer pipeline worth
  pretending about, so the interface is flat surfaces, hairlines and one accent
  gradient — which is what the installer looks like anyway.
* No launcher. Launching is the launcher's job; this mod is what it launches.
* No invented logo. `brand/logo.svg` is the installer's own mark, byte for byte,
  and `rendering/BrandMark` is a port of that file's geometry. See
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
    │   ├── hud/                 HUD renderer and editor
    │   ├── clickgui/            ClickGUI screen and its category columns
    │   ├── ui/                  screens, buttons, setting widgets, text field
    │   ├── config/              settings.json, profiles, interface settings
    │   ├── optimization/        frame clock, the switches themselves
    │   ├── integrity/           install record and checksum verification
    │   ├── cosmetics/           Nebula skins and capes, asked for and drawn
    │   └── rendering/           palette, text, flat 2D drawing, the mark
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
./gradlew nebulaClientPackage            # -> build/client, the package the launcher installs
./gradlew nebulaVerifyClientPackage      # checks that package's manifest and jar
```

`build/libs/NebulaClient-<version>.jar` is the shipping artefact: the reobfuscated
mod jar the game loads, and the file the launcher downloads from the signed client
manifest (`package.format: "jar"`). `nebulaClientPackage` still assembles
`build/client` — `mods/NebulaClient-<version>.jar` plus `nebula-files.json` — for
the launcher's compatibility path with an older package release;
`nebulaVerify` runs both checks, so the `test` job covers the same files the
launcher installs.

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
<install dir>/                   owned by the installer   Nebula.exe
<gamedir>/mods/NebulaClient.jar  owned by the launcher    replaced by an update
<gamedir>/.nebula/client.json    owned by the launcher    read by this client
<gamedir>/config/nebula/         owned by this client     settings, profiles
```

A client update replaces the jar and the launcher's record and nothing else, so
no setting, profile, world or screenshot is ever a target.

## Tests

Running the mod needs a Minecraft client, so there is no JUnit suite here. What
can be checked without the game is checked by `gradle nebulaVerify`, which CI runs
as its `test` check:

* every `.java` file sits in the package it declares;
* the release jar contains the mod entry point and `mcmod.info` with the version
  the build claims, and contains **no** `net/minecraft` classes — a mod that
  bundles the game is one that breaks the moment the launcher picks another jar;
* `build/client` holds exactly one jar and a `nebula-files.json` that records
  that jar's real digest and size and the same client version the build produced.

`gradle nebulaNetworkCheck` and `gradle nebulaCosmeticsCheck` run as part of
`build`, so the `test` job covers them too: the three network modes, the hosts
that never go through the proxy, a real SOCKS5 handshake against a proxy the check
starts, and the skin widening and the batch limit of the cosmetics logic.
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
