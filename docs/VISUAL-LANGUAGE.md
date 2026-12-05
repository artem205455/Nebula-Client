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

The mark in `logo.svg` is violet (`#8B5CF6 → #6D28D9 → #3B0764`); the interface is
blue. That is not an error here, and it is not a change: it is exactly what the
installer ships today. Its README calls `logo.svg` a fallback and its CSS says
the accent is "taken from the mark", which is true of the exported mark that the
repository does not contain yet. The client reproduces the installer as it is and
does not guess at the PNG. When the exported mark arrives, both products get it
at the same time — see `brand/README.md`.

## Typography

Minecraft 1.8.9 has one bitmap font and no way to load a second one without
carrying a font renderer, so the installer's Segoe UI cannot come along. What
does come along is its *rules*:

| Installer | Here |
| --- | --- |
| 11 px uppercase, letter-spaced, `--dim` — `.label`, `.brand-name` | `Fonts.label()`: same case, same role, same colour |
| 13–15 px UI text, `--text` | `Fonts.text()` at the game's 9 px line height |
| One accent underline under the wordmark | the same 1 px accent rule under `NEBULA` and the watermark |
| No italics, no weights below 600 | uppercase and colour carry the hierarchy instead |

Nothing is bold, because the font has one weight; nothing is centred except a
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
* Everywhere else, a screen's content is a single column or a single row of
  columns.

## The mark

`rendering/BrandMark` draws the `logo.svg` geometry directly: a disc on the
three-stop gradient, the two light strokes as sampled beziers, the two dots at
(179, 96) and (96, 154) of a 256 × 256 viewBox. Circle segments are 48-step
triangle fans, which is enough at the 44 px the main menu uses.

It is a port, not a redraw: the viewBox coordinates, the colour stops, the stroke
widths and the opacity of each stroke are the SVG's own values.
