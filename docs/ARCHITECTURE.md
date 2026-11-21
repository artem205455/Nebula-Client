# Architecture

One Forge mod, nine packages, and a dependency arrow that only ever points in one
direction. Nothing is constructed in two places, and no subsystem knows how the
others are built.

```
              ┌────────────────────────────────────────────┐
              │ Forge: @Mod, FMLInitializationEvent        │  Nebula.java
              └───────────────────┬────────────────────────┘
                                  │ bootstrap()
              ┌───────────────────▼────────────────────────┐
              │ core: Client                               │  the only place
              │ construction order, the bus, the tick loop  │  that assembles
              └───┬───────┬────────┬────────┬────────┬──────┘
                  │       │        │        │        │
        ┌─────────▼──┐ ┌──▼─────┐ ┌▼──────┐ ┌▼──────┐ ┌▼──────────┐
        │ optimization│ │modules │ │ config│ │  hud  │ │  keybinds │
        └─────────┬──┘ └──┬─────┘ └───┬───┘ └──┬────┘ └───────────┘
                  │       │           │        │
        ┌─────────▼───────▼───────────▼────────▼────────┐
        │ core · events · rendering · integrity         │   leaves: no back edges
        └───────────────────────────────────────────────┘
```

## Why it is split this way

**`Nebula.java` is the only class Forge knows about.** It does one thing per
lifecycle event: assemble the client, then start a checksum pass on another
thread. Forge types appear in two other files — `ForgeBridge`, which listens, and
`Module`'s subclasses, which do not.

**`ForgeBridge` is the only listener.** Forge events stop there and come out as
five client events: a tick, a frame, a chat line, a GUI opening. This is not a
competing event system; it is the translation layer, so a module that wants the
clock never imports `net.minecraftforge.fml.common.gameevent`.

**`Module` is state and hooks, not a screen and not a file.** A module owns its
settings and its on/off state. It does not own a config entry, a ClickGUI row, or
a Forge handler: `ModuleState` writes it, `CategoryPanel` draws it, `ModuleManager`
ticks it. Adding a module is one file plus one line in the manager.

**`optimization` is consulted, not obeyed.** The switches live in one object so
"is the HUD cache on?" has exactly one answer. A module turns a switch on and
off in `onEnable`/`onDisable`; nothing else writes to it.

**`config` never draws and `ui` never writes files.** `ConfigManager` writes
`settings.json`, `ProfileManager` writes profiles, and screens call
`config().flush()` when something must survive a crash. Screens never touch a
`File`.

**`rendering` has no opinion about the game.** Flat rectangles, gradients,
hairlines, text, a scissor, and the mark. Every screen is written in those terms,
which is why the ClickGUI, the HUD and the main menu cannot drift apart.

## The event flow, end to end

```
Forge TickEvent.ClientTickEvent (END)
        │  ForgeBridge
        ▼
   GameTickEvent ──► Client.onTick
                        ├─ ModuleManager.tick()      every enabled module, throttled
                        ├─ ModuleManager.pollKeys()  press and release edges
                        ├─ Keybinds.poll()           ClickGUI / HUD editor
                        └─ ConfigManager.tick()      debounced autosave

Forge RenderGameOverlayEvent.Post (ALL)
        │  ForgeBridge
        ▼
   Render2DEvent ──► FrameClock (FPS)
                └─► HudManager.drawAll()
```

## The tick model

`ModuleManager.tick()` divides the tick rate by whatever `TickThrottle` asks for
(1, 2 or 4) and calls `onTick()` only on the ticks that survive. Every HUD element
formats its text in `onTick()` and draws a cached string, so the throttle has
something real to throttle: at 5 Hz the clock is formatted four times a second
instead of twenty.

That is also why `HudOptimizer` can cache string widths without lying: the HUD
measures its own text every frame, and a width lookup is cheaper than a glyph
pass.

## The HUD model

A HUD element is a `HudModule`: a module in category HUD that also knows its own
size and how to draw itself at a given corner. Position is stored in **HUD
units** — the coordinate space before the interface scale — so raising the scale
from 1.0 to 1.5 moves everything proportionally instead of scattering it.

Three consumers read that one position: `HudManager` draws it every frame, the
editor drags it, and `ModuleState` saves it. There is no second copy.

## The ClickGUI model

A category panel lays its rows out into a list of `Row` objects — module row, key
row, one row per setting — and both `draw` and `click` read that same list. A
click can therefore never land somewhere the eye did not see, and clipping,
scrolling and dragging need no widget tree. The layout is rebuilt when the panel
moves, scrolls, or a module opens, not once per frame.

## The config model

`settings.json` holds three things: the module set, the interface preferences,
and the name of the active profile. A profile is the same module set under a
name, written by the same code. Values are read and written by hand rather than
by reflection, and a value that does not fit its setting leaves the default in
place instead of throwing — a damaged config costs a setting, not a launch.

Writes are atomic (temporary file, then a move), the same guarantee the installer
gives its installation record.

## Known limits

* There is no in-game test suite: `gradle nebulaVerify` checks the source layout,
  the jar's contents and the client package's checksum manifest, and `runClient`
  is still the only way to see the interface. The README's Tests section says what
  CI proves and what stays manual.
* The HUD is drawn after the game's own overlay and before any screen, so a
  ClickGUI draws over it. That is the normal order and it is deliberate.
* `Zoom` writes `gameSettings.fovSetting` while the key is held and restores it
  on release. If the game exits during a hold, options.txt keeps the zoomed
  value until the next launch, which re-applies it from the config.
* Interface preferences are global, not per profile. That is a decision, not an
  oversight: a profile changes what the client does, not how it looks.
