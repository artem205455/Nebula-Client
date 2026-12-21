# Architecture

One Stein Loader mod, ten packages, and a dependency arrow that only ever points
in one direction. Nothing is constructed in two places, and no subsystem knows
how the others are built.

```
              ┌────────────────────────────────────────────┐
              │ Stein Loader: SteinMod, GameStarting …      │  Nebula.java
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
        │ cosmetics                                     │
        └───────────────────────────────────────────────┘
```

## Why it is split this way

**`Nebula.java` is the only class Stein Loader knows about.** It implements
`SteinMod` and does one thing per lifecycle event: assemble the client before
the game starts, register the Controls keys after the game has read options.txt,
then start a checksum pass on another thread. Stein types appear in one other
file — `SteinBridge`, which listens to the Loader's typed events.

**`SteinBridge` is the only listener.** Loader events stop there and come out as
four client events: a tick, a frame, a chat line, a screen opening. This is not a
competing event system; it is the translation layer, so a module that wants the
clock never imports `dev.xavier.stein.loader.api.event`.

**`Module` is state and hooks, not a screen and not a file.** A module owns its
settings and its on/off state. It does not own a config entry, a ClickGUI row, or
a Loader listener: `ModuleState` writes it, `CategoryPanel` draws it, `ModuleManager`
ticks it. Adding a module is one file plus one line in the manager.

**`rendering` draws through Stein GFX only.** `Render2D` is the one class that
calls `Render`; `Fonts`, `Glyphs` and `BrandMark` build on it. Stein GFX runs on
OpenGL — the project forces the OpenGL backend — and nothing here calls OpenGL,
`GlStateManager` or `Tessellator`. See [GRAPHICS.md](GRAPHICS.md).

**`optimization` is consulted, not obeyed.** The switches live in one object so
"is the HUD cache on?" has exactly one answer. A module turns a switch on and
off in `onEnable`/`onDisable`; nothing else writes to it.

**`config` never draws and `ui` never writes files.** `ConfigManager` writes
`settings.json`, `ProfileManager` writes profiles, and screens call
`config().flush()` when something must survive a crash. Screens never touch a
`File`.

**`rendering` has no opinion about the game.** Flat rectangles, gradients,
hairlines, text, a clip rectangle and the mark — all described to Stein GFX
(`Render`, `Mesh`), which draws them on OpenGL. Every screen is written in those
terms, which is why the ClickGUI, the HUD and the main menu cannot drift apart.

## The event flow, end to end

```
Stein Loader ClientTick.End
        │  SteinBridge
        ▼
   GameTickEvent ──► Client.onTick
                        ├─ ModuleManager.tick()      every enabled module, throttled
                        ├─ ModuleManager.pollKeys()  press and release edges
                        ├─ Keybinds.poll()           the Nebula menu / HUD editor
                        ├─ ConfigManager.tick()      debounced autosave
                        └─ CosmeticsManager.tick()   what the players show

Stein Loader HudDraw.Top
        │  SteinBridge
        ▼
   Render2DEvent ──► FrameClock (FPS)
                └─► HudManager.drawAll()
```

`SteinBridge` also listens to `ChatReceived` (a chat line, replaceable) and
`ScreenOpen` (the vanilla main menu is replaced by `NebulaMainMenu`).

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
size, its own default position, its own scale, and how to draw itself at a given
corner. There is no module that switches the others on and off: the HUD is a system
of elements, not one module, and every element is toggled, positioned and scaled on
its own.

Position is stored in **HUD units** — the coordinate space before the interface
scale — so raising the scale from 1.0 to 1.5 moves everything proportionally
instead of scattering it. Scale is the element's own (`0.5`–`2.0`), so one element
can be larger than another; the interface scale multiplies it rather than replacing
it, and `HudManager` draws each element inside its own matrix.

Four consumers read that one state: `HudManager` draws it every frame, the editor
moves and resizes it, `ModuleState` saves `x`, `y` and `scale`, and the defaults
are kept on the element, so `RESET` restores them without a second table to drift
from this one.

## The ClickGUI model

One panel, not one window per category. It holds a rail of categories, a search
field, a grid of module cards and, in place of the grid, the settings of the card
that was opened. The cards and the settings rows are laid out into lists that both
`draw` and `click` read, so a click can never land somewhere the eye did not see.

The filtered list is rebuilt when the grid is laid out and dropped when the rail,
the search or the settings view changes — once per frame, not six times, which is
what drawing, paging and the wheel used to cost. A card's description is wrapped
into two lines once per width and kept there, because wrapping costs a width for
every prefix it tries.

A card's switch is the only place a left click toggles a module; the card, its
gear and a right click open the module's settings, and a right click never
toggles. The settings are the module's own typed settings plus the key row, so the
panel is never an empty one.

The compact menu (`NebulaMenuScreen`) is the way in: `Mods` opens this panel, the
pencil opens the HUD editor, and Right Shift opens the menu. The panel steps back
to the menu on its own key and closes on Esc.

## The text model

Two faces draw every string, and Client settings switches between them: Stein's
interface face (`Typeface.TEXT` through `Render.text`) and the game's own font
(`Render.text` with its shadow flag). Both are drawn by Stein GFX on OpenGL; the
old Nebula bitmap face and its OpenGL atlas are gone. `Fonts` keeps the same
widths, truncated labels and 18-pixel line-height contract the layouts were
designed for, and scales Stein's face so one line is 18 pixels high whatever
height the face answers at scale 1.

Widths and truncated labels are cached, because a HUD line measures itself every
frame and the same string is measured again and again.

## The config model

`settings.json` holds three things: the module set, the interface preferences,
and the name of the active profile. A profile is the same module set under a
name, written by the same code. Values are read and written by hand rather than
by reflection, and a value that does not fit its setting leaves the default in
place instead of throwing — a damaged config costs a setting, not a launch.

Writes are atomic (temporary file, then a move), the same guarantee the installer
gives its installation record.

## The cosmetics model

`cosmetics` has two halves. The first is data: `NebulaSettings` reads the file
the launcher wrote, `CosmeticsApi` asks the two public batches, `CosmeticsCache`
keeps the answers (ten minutes in memory, a day on disk), and
`CosmeticsTextures` turns one image into one texture keyed by its digest. All of
that runs on one daemon worker, so the game thread never waits for a socket; the
one call that must happen on the game thread is the texture's own creation, and
the tick does that and nothing else there.

The file the launcher wrote is one of two documents, and the two identities are
never each other. A Nebula Account is named by its Nebula UUID, and its skin and
cape are the catalog's. A Microsoft account is named by the Minecraft profile
UUID the launcher proved — a name is data and is never a key — and its skin and
cape are Mojang's own, either as the two official addresses the service answers
or as the two the launcher recorded when its owner signed in. No Nebula Account
is made for a Microsoft player, and the game draws that profile itself; the
catalogue of the other players is drawn either way.

The second half is the game: `SkinApplier` finds the fields the game reads a
skin from — by what the game's own getters answer, not by name, because a
release jar's names are not these — remembers what they held, and writes ours.
`CosmeticsManager` decides who is a Nebula user and what to draw, and puts the
game's values back when the answer says there is nothing of ours — including a
cape or a skin the service stopped carrying.

The local player in a single player world is the one player the game does not
track: it has no tab-list entry, so there is no field for the game to read a
skin from. `SkinApplier` makes that entry for it, and taking it away again is
what a restore is — the game is then exactly where it was. Every other player
is left alone unless this service has something to draw for them.

Nothing grows without a bound: a digest that is already registered is never
registered again, and a texture the game stopped drawing is released — but only
once it has been out of use for ten minutes and the cache is over 192, so a
digest a player still holds is never taken away from under the renderer.

What the applier remembers belongs to one player object and one tab-list entry,
and the game makes both again when a world is joined or a server is changed. A
record whose object or entry is not the one in front of it is dropped rather
than applied, so a new world never inherits the previous world's restore.

A batch is a minute's budget on the server (§5 of the contract), so a round is
paced at one a minute and the game draws the cached answer in between. That is
why a changed skin appears within about ten minutes rather than at once: what is
drawn is the answer in memory, and that answer is a minute old or less.

## Known limits

* There is no in-game test suite: `gradle nebulaVerify` checks the source layout
  and the packed `.steinmod`, the headless main classes check the pure logic, and
  `runClient` is still the only way to see the interface. The README's Tests
  section says what CI proves and what stays manual.
* The HUD is drawn after the game's own overlay and before any screen, so a
  ClickGUI draws over it. That is the normal order and it is deliberate.
* `Zoom` writes `gameSettings.fovSetting` while the key is held and restores it
  on release. If the game exits during a hold, options.txt keeps the zoomed
  value until the next launch, which re-applies it from the config.
* Interface preferences are global, not per profile. That is a decision, not an
  oversight: a profile changes what the client does, not how it looks.
* The mod finds the game's skin fields at runtime, from the values the game's
  own getters answer. CI proves that the code compiles; it cannot prove that the
  three fields are found, because that needs the game. The line
  `cosmetics: … is the skin, … is the cape, … is the model` in the log is that
  proof for one session, and a session without it drew the game's own skins.
