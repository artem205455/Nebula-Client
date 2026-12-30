# Handoff: Nebula Client is a Stein Loader mod, drawn by Stein GFX over OpenGL

## What the change is

Nebula Client is published as `NebulaClient.steinmod` and installed by Nebula
Launcher **inside the Stein runtime** as `NebulaClient.jar`
(`versions/1.8.9-SteinLoader/nebula/`), loaded by Stein Loader as a built-in mod
on Minecraft 1.8.9. The game runs on Stein
Bridge with Java 25 and LWJGL 3, and draws through Stein GFX on **OpenGL** (4.1+
core). Forge 1.8.9, Java 8, ForgeGradle and the old class-path jar are gone.

## Done, and where

`build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/wrapper/`:

* the Stein Gradle plugin 0.3.0 on Gradle 9.8.0 and JDK 25; `./gradlew build`
  produces `build/libs/NebulaClient.steinmod`;
* `stein { runJvmArgs = ['-Dsteinbridge.gfx.api=opengl'] }` forces the OpenGL
  backend for every development run;
* `checkBrandVersion` keeps `gradle.properties`, `steinmod.json` and
  `core/Brand.kt` in agreement;
* `nebulaVerify` checks the source layout, the absence of Forge, direct OpenGL,
  Vulcan or Vulkan-specific references, and the packed `.steinmod` (entry point,
  manifest and version, Controls translations, no game classes);
* ten headless main classes check the pure logic, on the JVM, without a game.

`src/main/java`:

* `Nebula.java` is the `SteinMod` entry point: `GameStarting` assembles the
  client and starts the integrity pass, `GameStarted` registers the two Controls
  keys (after options.txt has been read), `GameStopping` flushes settings;
* `src/main/java/dev/xavier/stein/loader/Boot.java` is the runtime's Stein Loader
  `ModSource`: it finds `versions/1.8.9-SteinLoader/nebula/NebulaClient.jar`,
  adds it to the Loader's built-in mods, and marks it built in once started (the
  launcher extracts it ahead of `steinloader.jar`);
* `events/SteinBridge` is the only listener of Loader events: `ClientTick.End`
  → `GameTickEvent`, `HudDraw.Top` → `Render2DEvent`, `ChatReceived` →
  `ChatEvent`, `ScreenOpen` replaces the vanilla main menu;
* `core/Keybinds` uses `Keys.bind("key.nebula.menu", RSHIFT, "key.categories.nebula")`
  and `Keys.bind("key.nebula.hud", RCONTROL, ...)`; `core/MouseClicks` and
  `modules/ModuleManager` read `Keys.isMouseDown` / `Keys.isDown`;
* `core/Log` writes through `dev.xavier.stein.loader.api.Log.of("nebula")`;
* `rendering/Render2D` delegates to `Render` (`rect`, `gradient`, `roundRect`,
  `clip`, `unclip`, `push`, `translate`, `scale`, `pop`); `Fonts` uses
  `Render.text`/`textWidth`/`textHeight` with `Typeface.TEXT` or the game's
  font; `Glyphs` draws each lit bitmap pixel with `Render.rect`; `BrandMark`
  draws the logo.svg mark (curved sparkle, gradient, highlight and axis strokes)
  from one `Mesh` through `Render.mesh`;
* `hud/HudManager`, `hud/HudEditorScreen`, `clickgui/ClickGuiScreen` and
  `ui/SettingsList` use `Render2D.push/translate/scale/pop` instead of
  `GlStateManager`, and no `GL11` exists anywhere in the mod;
* `ui/NebulaMainMenu` opens the Stein panel for `Mods` and says
  `MINECRAFT 1.8.9 / STEIN`;
* the old bitmap font (`NebulaFont`, `NebulaSansFont`), `mcmod.info` and
  `ForgeBridge` are removed.

`sources`/`resources`:

* `src/main/resources/steinmod.json` — id `nebula`, name `Nebula Client`,
  version 1.1.0, entry `com.nebula.client.Nebula`, minimum loader `0.2.0`;
* `src/main/resources/assets/nebula/lang/en_US.lang` — the Controls names.

`docs`: `README.md`, `ARCHITECTURE.md`, `BUILD.md`, `GRAPHICS.md`,
`INSTALL-LAYOUT.md`, `PLATFORMS.md`, `VISUAL-LANGUAGE.md`.

## Graphics architecture

* Stein GFX (`Render`, `Mesh`, `WorldRender`) is the drawing subsystem for the
  interface, HUD, ClickGUI and main menu.
* OpenGL is the primary graphics API: Stein GFX runs on the OpenGL 4.1+ core
  backend, forced with `-Dsteinbridge.gfx.api=opengl`. The game renderer is
  Stein Bridge's work and is not rewritten here.
* Vulcan API integration is removed completely: no dependency, module, option or
  dead code exists, and `nebulaVerify` fails if `vulcan` or
  `dev.xavier.stein.gfx.vk` returns.

## Checks

`build.yml` runs on GitHub-hosted `ubuntu-latest` with JDK 25: `build` packs the
`.steinmod` and uploads it with its SHA-256; `test` runs `nebulaVerify`,
`checkBrandVersion` and every headless check. `release-preflight.yml` signs and
verifies a manifest with a throwaway key; `release.yml` signs and publishes
`NebulaClient.steinmod` and `client-manifest.json`.

## What is not verified

No in-game run happens in CI: a cloud runner has no Minecraft 1.8.9 installation
with Stein, no OpenGL 4.1 context and no display. The manual smoke test is in
`docs/BUILD.md#smoke-test`; nothing here claims a passing run of it. The
launcher still has to install the client inside the Stein runtime
(`versions/1.8.9-SteinLoader/nebula/NebulaClient.jar`) together with its
extracted boot directory and launch the Stein profile with the OpenGL argument;
that integration is tracked in its repository.
