# Nebula UI reference prototype

Standalone HTML/CSS/TypeScript implementation of the current Nebula ClickGUI
concept and HUD editor. It has no Minecraft, Forge, LWJGL or game-event
dependencies. It is a reference application, not a browser runtime embedded in
the 1.8.9 client.

## Run

Requires Node.js 20 or newer.

    cd ui-prototype
    npm install
    npm run dev

Build the static prototype:

    npm run build
    npm run preview

## Included behaviour

- Existing navigation: Modules, Settings, Visuals, Profiles.
- Existing module categories and registration-order module list.
- Search, page navigation, enable switches and per-module settings entry.
- Local prototype controls for HUD scale, background, text shadow, accent,
  font choice and animation preference.
- HUD preview with drag positioning, selection, enable/disable, scaling and reset.
- Local persistence for module toggles, HUD placement and accent selection.
- Reduced-motion preference is respected by CSS.

All state is local to this prototype. It does not read or write Minecraft
configuration, invoke modules, or pretend that a preview is a live game session.

## Design source

The prototype imports the existing brand/logo.svg rather than copying or
replacing the brand asset. Palette tokens are copied from docs/VISUAL-LANGUAGE.md
and rendering/Colors.java. The game-side ClickGUI remains authoritative for
module settings and game behaviour.

## Integration decision

HTML/CSS is useful for layout, typography, responsive geometry and interaction
states. It is not a sensible default production renderer for Forge 1.8.9: a
browser engine adds a second runtime, native dependencies, GPU/context lifecycle
complexity, input/focus routing, packaging and memory cost. The prototype stays
separate. The in-game renderer remains Java/OpenGL until a measured integration
experiment proves a browser bridge is stable and worth its runtime cost.
