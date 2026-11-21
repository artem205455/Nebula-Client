# brand/

`logo.svg` is a byte-for-byte copy of
`Nebula-Installer/frontend/dist/logo.svg`, taken from that repository on the
branch this client was built alongside. It is the repository's own mark and it is
the placeholder the installer uses until an exported `logo.png` exists — the
installer's README says so, and its `frontend/dist/app.js` falls back to this SVG
when the PNG is missing.

It is kept here for two reasons:

1. `com.nebula.client.rendering.BrandMark` is a port of this file's geometry and
   colours, so the two can be compared side by side.
2. When the exported PNG arrives, dropping it in place of this file and shipping
   it to `src/main/resources/assets/nebula/textures/logo.png` is the whole change:
   the vector port in `BrandMark` then only serves development runs.

Nothing in this folder is a new mark. If the installer's mark changes, this file
changes with it, and `BrandMark` is updated to match — not the other way round.
