# Graphics: Stein GFX over OpenGL

Nebula draws its interface with **Stein GFX**, the drawing API of Stein Loader
(`Render`, `Mesh`, `WorldRender`), and Stein GFX runs on **OpenGL**.

## OpenGL is the primary API

* Stein Bridge starts Stein GFX on an **OpenGL 4.1+ core** context (4.6 when the
  driver offers it). Every Nebula run forces that backend with
  `-Dsteinbridge.gfx.api=opengl` — `stein { runJvmArgs }` in `build.gradle` and
  the launcher's launch arguments.
* Nothing in this repository is Vulkan-specific: there is no
  `dev.xavier.stein.gfx.vk` import, no swapchain, no Vulkan extension list and
  no second renderer.
* The game renderer is **not rewritten**. Stein Bridge adapts the game's drawing
  to Stein GFX; Nebula only describes its own surfaces, text, icons and mark.
* The game is still Minecraft 1.8.9. The client runs on Stein Bridge's Java 25
  and LWJGL 3 compatibility layer, with the same game logic and the same
  worlds.

## What Nebula draws

| Surface | API |
| --- | --- |
| main menu, compact menu, client settings, profiles | `Render` in a `GuiScreen` (`Render2D`) |
| ClickGUI panel, cards, rail, switch, footer | `Render.roundRect`, `Render.rect`, `Render.clip` |
| HUD elements | `Render` in `HudDraw.Top`, with `Render2D.push/translate/scale/pop` per element |
| HUD editor | `Render` in a `GuiScreen`, the same `HudManager.drawAll()` |
| icons | `Render.rect` per lit pixel of the 8 × 8 bitmap (`Glyphs`) |
| brand mark | one `Mesh` of coloured triangles carried as quads, drawn with `Render.mesh` |
| text | `Render.text` / `Render.textWidth` (`Typeface.TEXT` or the game's font) |

`rendering/Render2D` is the only class that names `Render`;
`rendering/Fonts`, `Glyphs` and `BrandMark` are the only other drawing
helpers. Screens are still ordinary `GuiScreen` subclasses — Stein's SDK
translates the MCP names (`initGui`, `drawScreen`, `mouseClicked`) at build
time — but they never import a GL class.

No code calls `GL11`, `GlStateManager`, `Tessellator`, `Gui.drawRect` or
`ScaledResolution`: under Stein GFX the game's fixed-function pipeline is
gone, and a direct OpenGL call from a mod is not supported. The atlas the old
Nebula font built with `DynamicTexture` and `GL11` is gone with it; the two
faces are Stein's interface `Typeface.TEXT` and the game's own font.

## Vulcan API: removed

There is **no Vulcan API integration** in this repository. No dependency,
module, bridge, option or dead class refers to it; `nebulaVerify` fails the
build if a source file mentions `vulcan` or imports `dev.xavier.stein.gfx.vk`.
Vulcan API is not the same library as Vulkan: neither is used as the drawing
backend here. OpenGL is.

## What is not claimed

* No frame-time measurement against the Vulkan backend is made here. The only
  performance switches are the safe, in-mod ones described in
  `optimization/OptimizationManager` and `modules/performance/`.
* No in-game visual run is claimed by CI: a cloud runner has no OpenGL 4.1
  context, so the drawing code is compiled and the pure geometry is checked,
  and the visual smoke test stays manual (`docs/BUILD.md#smoke-test`).
