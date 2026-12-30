# brand/

`logo.svg` is the product's mark and the single source of the logo in both
repositories: `Nebula-Launcher/cpp/design/logo.svg` and
`Nebula-Client/brand/logo.svg` hold the same vector. It is a four-point sparkle
on a 64 × 64 view box, with the purple gradient `#d6a8ff → #a26cff → #7531ed`,
an inner highlight at 55 % opacity and the pale top/right axis stroke at 24 %.

`com.nebula.client.rendering.BrandMark` is the in-game port of the SVG's cubic
segments, gradient stops and strokes, so the launcher window, its Windows icon
and every client screen show the same mark. `BrandMark` samples the SVG curves
and uses the same colours; it is not redrawn by eye.

`logo.svg.backup` is the previous triangle mark, kept for history. The former
`logo.png` raster copy is no longer used: the launcher now rasterises its SVG
directly when it builds the Windows icon.
