# Visual language

The client and the installer have to look like one product, so the values below
are not chosen here: they are read out of
`Nebula-Installer/frontend/dist/styles.css` and its `logo.svg`, and copied. When
in doubt, that repository wins.

## Palette

| Token | Value | In the installer | Here |
| --- | --- | --- | --- |
| Graphite | `#0A0E16` | `--bg` | screen background |
| Text | `#EDF2F8` | `--text` | primary text |
| Dim | `#9AA7B8` | `--dim` | labels, secondary text, off state |
| Accent | `#168CFF` | `--accent` | the one action, the toggle, the underline |
| Accent strong | `#1264CE` | `--accent-strong` | gradient end, primary button |
| Accent soft | `#35B8FF` | `--accent-soft` | hover highlight, "active" marker |
| Danger | `#FF8D8D` | `--danger` | a mismatch, the close button |
| Line | `rgba(173,198,228,0.14)` | `--line` | hairlines and borders |
| Surface | `#101722` | `--surface` | the ClickGUI column (`Colors.PANEL`) |
| Surface hover | `#16202E` | `--surface-hover` | a row, a pill, a button (`Colors.SURFACE`) |
| Surface raised | `#1B2736` | derived from the two above | the hovered state (`Colors.SURFACE_HOVER`) |
| Accent glow | `rgba(22,140,255,0.33)` | the mark's `drop-shadow` and the primary button's `box-shadow` | the hover glow under a primary button |

The three accents are the only ones that exist. The interface setting offers
exactly those three — `Nebula blue`, `Deep blue`, `Soft blue` — and the other two
tokens are derived from the chosen one. A fourth colour would be a new brand, so
there isn't one.

### The one apparent contradiction

`brand/logo.png` is the product's mark; `brand/logo.svg` is a vector of the same
geometry, and both are blue. An earlier version of this document described a
violet disc with two dots, which was neither of those files: it was the previous
mark, and it is not drawn any more. `rendering/BrandMark` draws the vector, so the
menu, the main menu, the ClickGUI header and the installer show one mark.

## Typography

Two faces exist, and Client settings switches between them: `Nebula font`, Stein's
interface face (`Typeface.TEXT` through `Render.text`), and `Minecraft font`, the
game's own font (`Render.text` with its shadow flag). Stein's face is the
default; both are drawn by Stein GFX on OpenGL, and the old bitmap atlas is
gone. `Fonts` scales Stein's face to the 18-pixel line height the layouts were
designed for and keeps the same width, truncation and label rules.

Both faces keep the installer's *rules*; its Segoe UI cannot come along, because
1.8.9 has no font renderer that loads a TrueType file.

| Installer | Here |
| --- | --- |
| 11 px uppercase, letter-spaced, `--dim` — `.label`, `.brand-name` | `Fonts.label()`: same case, same role, same colour |
| 13–15 px UI text, `--text` | `Fonts.text()` at the 18 px interface line height |
| One accent underline under the wordmark | the same 1 px accent rule under `NEBULA` and the watermark |
| No italics, no weights below 600 | uppercase and colour carry the hierarchy instead |

Nothing is bold, because neither face has a weight; nothing is centred except a
button's own label and a dialog's own question.

## Motion

| Installer | Here |
| --- | --- |
| `fade 180ms ease` on a screen | `Animations.FADE = 0.18s`, cubic ease-out |
| `140ms ease` on background and colour | hover transitions, `approach` at 8–10 units/s |
| `220ms cubic-bezier(.22,.61,.36,1)` on the progress bar | the setting sliders and toggle knobs |
| `sweep 1.8s linear` on the progress fill | not reproduced — nothing here has a determinate progress |

All of it is switched off together by the `Animations` interface setting, which
snaps every transition instead of slowing it down.

## Layout rules

* Margins are 8, 14, 16, 24 or 26 pixels; panels are 6–8 apart. The installer's
  padding (`24px` screens, `18px` actions, `6px` gaps) is the source of those
  numbers.
* One accent button per screen. Everything else is a surface with a hairline.
* A panel is the installer's surface — `#101722` at 98% — never a new grey.
  Elevation is a hairline, not a second colour.
* The ClickGUI is one window-like panel over the game, and it is the one place
  with rounded corners and a card grid: it repeats the installer's 430 × 520
  window layout, dimmed over a match, and its cards are that window's rows. The
  main menu, the settings and the profiles keep the pixel grid and refuse a card
  grid, because they are full screens rather than an overlay.
* A card is the installer's row: an icon, a name, a two-line description and a
  switch. Two columns where the panel is narrow, three where a card is still wide
  enough to hold a name — a card that has to cut "Coordinates" to "Coordi…" is a
  card in the wrong column count.
* The HUD is plain text at the interface's own margins, one row per element and
  no plate behind it. `HUD background` is one switch that puts a surface behind
  every element at once, and it is off by default: a plate per element turned
  the HUD into a stack of boxes, which is not what the installer's typography
  looks like.
* Everywhere else, a screen's content is a single column or a single row of
  columns.

## The mark

`rendering/BrandMark` draws the `logo.svg` geometry directly: a lit right face,
a shaded left face and the crossbar across them — the product's mark, in the
1024 × 1024 view box the SVG states, so the two can be compared point by point.
Nothing is redrawn by eye: `brand/logo.png` is the authoritative mark, the SVG is
a vector of it, and the drawing is the SVG's own coordinates.

The mark is drawn as one static `Mesh` of three coloured quads through Stein GFX
(`Render.mesh`), not as fixed-function OpenGL and not as a texture, because
Minecraft 1.8.9 bundles no SVG rasteriser: the shape scales to the 18 px of the
menu and the 42 px of the main menu without a second asset to keep in step.

There is one mark. The round mark of the previous client is not drawn anywhere,
and a screen that showed it beside this one would be two products.
