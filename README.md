# Nebula Client

Nebula Client is a Minecraft Java Edition **1.8.9** client that runs as a **Stein
Loader** mod: its own main menu, a ClickGUI, a configurable HUD, profiles and a
small set of client-side modules. It is Java 25, it draws through **Stein GFX**
over **OpenGL**, and it needs no Forge and no Vulkan.

The client is published as `NebulaClient.steinmod` and installed by Nebula
Launcher **inside the Stein runtime**, not in the game's `mods` folder:
`versions/1.8.9-SteinLoader/nebula/NebulaClient.jar`. Its Stein Loader
boot (`dev.xavier.stein.loader.Boot`) is extracted beside it into
`versions/1.8.9-SteinLoader/nebula/boot`, ahead of `steinloader.jar`, and adds
the client to Stein Loader's built-in mods. The game starts on Stein Bridge.
A development run may still copy the file into `mods/` with `installMod`.

```
+-----------------------------  main menu  ------------------------------+
|  (mark) NEBULA                                                          |
|         1.1.0  ·  MINECRAFT 1.8.9  /  STEIN                  [ SINGLEPLAYER ]|
|                                                          [ MULTIPLAYER  ]|
|                                                          [ PROFILES     ]|
|                                                          [ CLIENT       ]|
|                                                          [ OPTIONS      ]|
|                                                          [ MODS         ]|
|  PROFILE  default                                       [ QUIT GAME    ]|
|  MENU RSHIFT  ·  HUD EDITOR RCONTROL                                    |
+-------------------------------------------------------------------------+
```

## What works today

| Requirement | Where |
| --- | --- |
| Runs on Stein Loader for Minecraft 1.8.9, embedded in the runtime | `steinmod.json`, `Nebula`, `dev.xavier.stein.loader.Boot` |
| Own main menu, replacing the vanilla one | `ui/NebulaMainMenu`, `events/SteinBridge` |
| Compact menu on Right Shift: the mark, Mods and the HUD editor | `ui/NebulaMenuScreen` |
| ClickGUI: one panel, tabs, search, category rail, card grid, pages | `clickgui/ClickGuiScreen` |
| Module system with typed settings | `modules/`, `modules/setting` |
| Configurable HUD, eleven elements, each with its own position and scale | `modules/hud/`, `hud/HudManager` |
| Rounded HUD panels with optional icons and adjustable opacity | `config/InterfaceSettings`, `hud/HudManager` |
| HUD editor: move, resize, X/Y and scale rows, switch on or off, reset, saved | `hud/HudEditorScreen` |
| Keystrokes with WASD, LMB/RMB, the shared click rate, size and spacing | `modules/hud/KeystrokesModule` |
| One clicks-per-second counter, shared by the CPS element and keystrokes | `core/MouseClicks` |
| Two faces: Stein's interface face and the game's own font | `rendering/Fonts` |
| Favorites: bookmark a module and find it in the Favorites category | `clickgui/ClickGuiScreen`, `config/ModuleState` |
| Direction and session time: own heading and elapsed time on the HUD | `modules/hud/DirectionModule`, `modules/hud/SessionTimeModule` |
| Profiles: save, load, delete the whole module set | `config/ProfileManager`, `ui/ProfilesScreen` |
| Settings that survive a restart | `config/ConfigManager` |
| Interface settings: HUD scale, background, shadow, six accents, font, corners, game menu style, motion | `config/InterfaceSettings`, `ui/SettingsScreen` |
| Safe performance switches | `modules/performance/`, `optimization/` |
| Stein Loader integration and built-in boot | `Nebula`, `events/SteinBridge`, `dev/xavier/stein/loader/Boot` |
| Install layout, integrity check, launcher handshake | `integrity/`, `docs/INSTALL-LAYOUT.md` |
| Skins and capes of Nebula users, the game's own for everyone else | `cosmetics/` |
| One outbound route: direct, Tor or auto, with the mode the launcher wrote | `net/`, `docs/NETWORK.md` |
| Drawing through Stein GFX over OpenGL | `rendering/Render2D`, `BrandMark`, `Glyphs`, `Fonts` |

Everything in that table is implemented. There is no placeholder module, no menu
entry that opens nothing, and no "coming soon" panel.

## Graphics: Stein GFX over OpenGL

The interface, the HUD, the ClickGUI, the HUD editor and the main menu are drawn
with **Stein GFX** — the Loader's drawing API: `Render`, `Mesh`,
`WorldRender` where a world overlay is needed. No mod code calls OpenGL,
`GlStateManager` or `Tessellator`: under Stein GFX a fixed-function call draws
nothing.

Stein GFX itself runs on **OpenGL** (4.1+ core, 4.6 when available). OpenGL is
the primary graphics API of Nebula: the project forces the OpenGL backend with
`-Dsteinbridge.gfx.api=opengl` (in `stein { runJvmArgs }` and in the launcher's
launch arguments), and it contains no Vulkan-specific code. The game renderer is
not rewritten; Stein Bridge does that work, and this mod only draws its own
surfaces.

No **Vulcan API** integration exists: no Vulcan dependency, module or code path
is present, and `nebulaVerify` fails the build if a `vulcan` reference or a
`dev.xavier.stein.gfx.vk` import comes back. See
[docs/GRAPHICS.md](docs/GRAPHICS.md).

## Key binds

| Action | Default | Where to change it |
| --- | --- | --- |
| Open the Nebula menu | `RSHIFT` | Options → Controls → Nebula |
| Mods: open the ClickGUI | — | Nebula menu → Mods |
| Edit the HUD | `RCONTROL`, or the menu's pencil | Options → Controls → Nebula |
| Toggle a module | unbound | ClickGUI → a card's switch |
| Open a module's settings | — | ClickGUI → the card, its gear, or a right click |

The two global binds are Stein key binds (`Keys.bind`): they appear on the game's
Controls screen under Nebula, their names come from
`assets/nebula/lang/en_US.lang`, and the player's choice is saved in options.txt
by the Loader. Module keys are stored per module, in the client's own config, so
a profile can carry a different set. A module's key row appears in its settings
only for a module that acts on a key, or for one a key has actually been bound
to — a key is not a setting every module was born with. A module with no
settings at all says so once instead of showing an empty panel.

## What it deliberately does not have

* No Forge dependency. The mod is a `.steinmod`; the Forge entry point, the
  Forge event bus, ForgeGradle and the Forge mod list are gone.
* No Vulkan backend of its own and no Vulcan API. Drawing is Stein GFX, and the
  backend is OpenGL.
* No combat modules, no reach, no aim assistance, no anti-cheat interaction. The
  modules that exist change what you see and how the client behaves, not what the
  server is told.
* No custom shaders, blur, stencil or display lists. Minecraft 1.8.9 has no frame
  buffer pipeline worth pretending about, and under Stein GFX a mod may not
  create its own; the interface is flat surfaces, hairlines and one accent
  gradient.
* No launcher. Launching is the launcher's job; this mod is what it installs.
* No invented logo. `brand/logo.svg` is the product's mark, identical to
  `Nebula-Launcher/cpp/design/logo.svg`, and `rendering/BrandMark` draws the
  same cubic geometry and purple gradient as one mesh, so there is one mark
  and not two. See [docs/VISUAL-LANGUAGE.md](docs/VISUAL-LANGUAGE.md).
* The icon atlas in `assets/nebula/textures/icons.png` holds 30 original line icons.

## Layout

```
.
├── build.gradle                 Stein Gradle plugin, structural and headless checks
├── gradle.properties            1.1.0; the version check compares it with Brand
├── settings.gradle              the Stein SDK plugin repository
├── brand/                       the product's SVG mark, and why it is here
├── docs/
│   ├── ARCHITECTURE.md          subsystems, dependency direction, event flow
│   ├── BUILD.md                 the Stein toolchain, and how to build it
│   ├── GRAPHICS.md              Stein GFX over OpenGL, no Vulcan, no Vulkan
│   ├── INSTALL-LAYOUT.md        where the mod and its settings live
│   └── VISUAL-LANGUAGE.md       the palette and rules taken from the installer
└── src/main/
    ├── java/
    │   ├── com/nebula/client/
    │   │   ├── Nebula.java          SteinMod entry point, nothing else
    │   │   ├── core/                Client, Brand, key binds, the dirty flag, logging
    │   │   ├── events/              the client's bus, and the one Stein bridge
    │   │   ├── modules/             Module, HudModule, settings, ModuleManager, all modules
    │   │   ├── hud/                 HUD renderer and the HUD editor
    │   │   ├── clickgui/            the one-panel ClickGUI: rail, search, card grid
    │   │   ├── ui/                  screens, the compact menu, buttons, widgets, text field
    │   │   ├── config/              settings.json, profiles, interface settings
    │   │   ├── optimization/        frame clock, the switches themselves
    │   │   ├── integrity/           install record and checksum verification
    │   │   ├── cosmetics/           Nebula skins and capes, asked for and drawn
    │   │   └── rendering/           palette, two faces, 2D drawing, icons, the mark
    │   └── dev/xavier/stein/loader/
    │       └── Boot.java            Stein Loader's ModSource for the embedded client
    └── resources/
        ├── steinmod.json            the mod manifest Stein Loader reads
        └── assets/nebula/lang/  the Controls screen names
```

## Build

The toolchain is Stein's: **JDK 25**, **Gradle 9.8** and the **Stein Gradle
plugin 0.3.0**. The plugin downloads `stein-sdk.jar`, the MCP mappings and —
when no Minecraft 1.8.9 installation is present — the game jar and its
libraries from Mojang's own metadata, all checked. A newer JDK is not required;
an older one cannot compile it.

```bash
./gradlew build                  # -> build/libs/NebulaClient.steinmod
./gradlew installMod             # build, then copy into .minecraft/mods (development)
./gradlew runClient              # a development client with Stein and the mod loaded
./gradlew nebulaVerify           # the structural checks CI runs as part of `test`
./gradlew nebulaAnimationsCheck   # and the other headless checks, below
```

`runClient` needs a Stein installation on the machine — one the Stein Client or
the Stein installer made — and starts the game with Stein Bridge, Stein Loader
and this mod, with `-Dsteinbridge.gfx.api=opengl`. The game's own files are not
changed.

A release publishes two assets: `NebulaClient.steinmod` and the signed
`client-manifest.json`. The manifest names the package (`package.format: "jar"`,
published as it is), so Nebula Launcher installs it **inside the Stein runtime**
as `<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.jar`. It
extracts the client's Stein Loader boot into the runtime's `boot` folder, ahead
of `steinloader.jar`, and Stein Loader starts the client as a built-in mod from
there. Nothing is installed in `mods/`.

Details, including the failures you will see on the wrong toolchain, are in
[docs/BUILD.md](docs/BUILD.md).

## Where the client's files go

```
<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.jar
                                         owned by Nebula Launcher   replaced by an update
<gamedir>/versions/1.8.9-SteinLoader/nebula/boot/
                                         extracted by the launcher  built-in Stein Loader boot
<gamedir>/.nebula/client.json           owned by the launcher        read by this client
<gamedir>/mods/                          owned by the player         never touched by an update
<gamedir>/config/nebula/                owned by this client        settings, profiles
```

A client update replaces the embedded `.steinmod` and the launcher's record and
nothing else, so no setting, profile, world or screenshot is ever a target — and
no mod of the player's in `mods/` is either. An older copy at
`mods/NebulaClient.steinmod` is the launcher's old file and is removed when the
client moves into the runtime.

## Versions and updates

The launcher installs what the latest client release publishes, so a change to
this repository reaches a player only as a new release: a build that keeps
`1.1.0` is never downloaded again.

A release is two things that must move together, and `nebula_version` in
`gradle.properties`, `"version"` in `src/main/resources/steinmod.json` and
`Brand.VERSION` in `core/Brand.kt` are what name it (the build fails when any
two disagree). Bumping all three, tagging `client-v<version>` and letting
`.github/workflows/release.yml` publish `NebulaClient.steinmod` and the signed
`client-manifest.json` is the whole of the update path.

## Tests

CI builds the mod on a GitHub-hosted runner with JDK 25 and runs every check
that needs no Minecraft client; nothing here claims a passing in-game run. The
checks are main classes, not JUnit tests, because this project has no JUnit
harness:

* `nebulaVerify` — every `.java` file sits in the package it declares; no
  `net.minecraftforge`, `org.lwjgl.opengl`, `vulcan` or `stein.gfx.vk` remains;
  the packed `.steinmod` carries the entry point, `steinmod.json` with the
  version, the Controls translations and its assets, and no `net/minecraft`
  classes;
* `checkBrandVersion` — `gradle.properties`, `steinmod.json` and `Brand`
  agree;
* `nebulaAnimationsCheck`, `nebulaFontCheck`, `nebulaFrameClockCheck`,
  `nebulaHudPlacementCheck`, `nebulaHudStateCheck`, `nebulaClicksCheck`,
  `nebulaKeyNamesCheck`, `nebulaSettingsCheck`, `nebulaCosmeticsCheck`,
  `nebulaNetworkCheck` — the pure logic: the monotonic clock, text truncation,
  FPS sampling, HUD placement and clamping, HUD state round-trips, the click
  window, key labels, every setting type, legacy skin widening and the batch
  limit, and the three network modes with a real SOCKS5 handshake.

The in-game smoke test is manual and written down step by step in
[docs/BUILD.md](docs/BUILD.md#smoke-test): the main menu, `RSHIFT` for the
ClickGUI, `RCONTROL` for the HUD editor, and a relaunch to prove settings
survive. Nothing here claims a passing run of it.

The cosmetics have their own table, because they are the one thing that needs a
second account and a server: [docs/MANUAL-TESTING.md](docs/MANUAL-TESTING.md).

## License

Proprietary, source-available — the code may be viewed and reviewed only; it
may not be copied, forked, modified or used in any project. See
[LICENSE](LICENSE).
