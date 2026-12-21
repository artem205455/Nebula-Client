# UI and rendering reconstruction

## Baseline and invariants

This work starts at PR #32 HEAD 572fcca3a64b33f61b484cd475117f4eff07c2d8.
The existing ClickGUI composition is retained: one panel, the existing main tabs,
category rail, module cards, search, per-module settings entry, page controls and
the existing module state/configuration path. The production screen is not being
replaced by a webview.

The existing HUD contract is retained as well. HUD modules still own their
settings, enabled state, positions and element scale. HudManager remains the
single in-game draw owner; HudEditor continues to edit the same HudModule
objects and config persistence remains in ModuleState/ConfigManager. Keystrokes,
QWSD key binding reads and the shared CPS counter are not replaced by prototype
state.

## Rendering audit

### Font sampling

The in-game sans face was rasterized at 14 px into a 1024x512 atlas and then
drawn at an 18 GUI-pixel line height. It used fractional AWT font metrics and
linear texture filtering. That means the source glyph raster had little spare
detail when the UI matrix scaled it, especially at non-integer UI scales. The
atlas is now rasterized at 2x logical resolution (28 px glyph raster, 2048x1024
atlas), with non-fractional metrics for stable advances. Glyphs are still
antialiased and linearly filtered, but their UV region now carries twice the
source detail while the logical font dimensions and layout advances remain
unchanged. This is a targeted sampling fix, not a new font design.

The larger atlas uses 8 MiB of CPU-side ARGB pixel storage before the game
uploads its texture. It is created once and uploaded lazily, not per frame.
The increase is deliberate and bounded; the font remains one texture and one
batch per contiguous supported glyph run.

### Matrix lifetime

Fonts and the HUD use matrix scopes. Previously the push/pop pairs in the game
font path, scaled text path and HudManager were straight-line calls. An exception
inside a draw callback could skip the matching pop and poison later rendering.
Those scopes now close in finally blocks. Each HUD element also gets its own
protected matrix scope, so a failing element cannot leave the next element
translated or scaled.

### Other state and scaling

PR #32 already addressed the high-impact ClickGUI issues found in its audit:
uniform reference-space scaling, GUI-scale/Unicode ScaledResolution cache
invalidation, framebuffer-to-GUI scissor conversion, nested scissor restoration,
font texture binding restoration and drawing/hitbox geometry sharing. Those
changes are preserved.

The renderer draws through Stein GFX — the Loader's `Render`, `Mesh` and
`WorldRender` — which Stein Bridge runs on OpenGL. No shader pipeline of this
mod's own, per-frame texture allocation, browser process or new game dependency
is introduced. The old fixed-function `GL11`, `GlStateManager` and `Gui` drawing
calls are gone: under Stein GFX they would draw nothing.

## Independent HTML/CSS/TypeScript reference

ui-prototype is a standalone Vite + TypeScript app. It imports the existing
brand/logo.svg, uses the existing palette, and provides the current navigation,
categories, module list, search, paging, module enable state, local settings,
profiles and an interactive HUD placement/scale preview. It does not import
Minecraft, Stein, LWJGL or game events. Its localStorage is intentionally
separate from the live game's settings file.

HTML/CSS is a good reference layer for typography, layout, responsive behaviour
and interaction-state iteration. Embedding Chromium/JCEF in Minecraft 1.8.9 would
add a native browser runtime, packaging and platform compatibility concerns,
input/focus routing, a second graphics/context lifecycle and a substantial
memory/CPU baseline. This repository has no measured JCEF prototype or runtime
benchmark, so integrating it into the game would be an unvalidated cost. The
chosen production renderer remains Stein GFX over OpenGL; the independent web
app is the design and interaction reference.

## What CI can and cannot prove

The Java CI build and existing structural checks can prove source compatibility,
package contents and pure logic checks. The new UI workflow type-checks and builds
the standalone web reference. Neither workflow proves the visual output of a
Minecraft 1.8.9 graphics session. Manual validation is still required for:
- ClickGUI text sharpness at GUI Scale Auto, 1, 2, 3 and 4.
- Odd framebuffer dimensions and window resize while the GUI is open.
- Nested scissor use, hover/active/disabled states and mouse hitboxes.
- HUD overlap, element drag/resize, saved positions, Keystrokes, QWSD and CPS.
- Long-session texture stability and frame-time/memory comparison.

No FPS, memory or visual-quality result is claimed until measured in a live game.
