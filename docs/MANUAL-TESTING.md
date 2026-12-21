# Nebula Client: what to test by hand, in order

The build proves that the mod compiles against Minecraft 1.8.9's own mappings
through the Stein SDK, that a legacy 64×32 skin is widened to 64×64 pixel by
pixel, that one batch carries at most 64 UUIDs, and that the packed `.steinmod`
is well formed (`build` and `test` in CI). What no CI can show is what the game
draws: that needs a client with Stein Bridge, an OpenGL 4.1 context and a
display. This file is that list, in the order it is worth doing, and it needs no
knowledge of the mod's insides.

You need: Minecraft 1.8.9 running through Stein Bridge on Java 25 with Stein
Loader, one account linked in the launcher (with a skin and a cape), and — from
test 4 on — a second account or a second client, and a server you may join.

## Before you start

### The build

| What | Where |
| --- | --- |
| The mod | `NebulaClient/build/libs/NebulaClient.steinmod` (`./gradlew build`) |
| The file the launcher installs | the same package bytes, **inside the runtime**: `<gamedir>/versions/1.8.9-SteinLoader/nebula/NebulaClient.jar` |
| The launcher's extracted boot | `<gamedir>/versions/1.8.9-SteinLoader/nebula/boot/` (ahead of `steinloader.jar`) |
| The mod from a release | the `NebulaClient.steinmod` asset of the `client-stable` GitHub release |
| A development client | `./gradlew runClient` (passes `-Dsteinbridge.gfx.api=opengl`) |

The toolchain is Stein's: **JDK 25**, Gradle 9.8 (the wrapper) and the Stein
Gradle plugin 0.3.0. The game runs on Stein Bridge, which supplies Java 25,
LWJGL 3 and Stein GFX; installing through the launcher prepares the Stein
configuration, and the launch passes `-Dsteinbridge.gfx.api=opengl`, so the
interface is drawn by Stein GFX over OpenGL.

### The file the launcher writes

`<gamedir>/.nebula/nebula.json`, after a sign-in and a profile are chosen. It is
one of two documents, and the two identities are never each other:

```json
{
  "schema": 2,
  "nebulaUuid": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
  "minecraftNick": "Notch",
  "apiBase": "https://nebula.xyz.ci/api/skins"
}
```

```json
{
  "schema": 2,
  "accountType": "microsoft",
  "minecraftUuid": "069a79f4-44e9-4726-a5be-fca90e38aaf5",
  "minecraftNick": "Notch",
  "officialSkin": "https://textures.minecraft.net/texture/…",
  "officialCape": "https://textures.minecraft.net/texture/…"
}
```

* **`nebulaUuid`** — the Nebula Account's identity, a lowercase UUID with
  dashes, and the identity of a Nebula document: without it (or with a value that
  is not a UUID) the mod turns the catalogue off and the game draws its own
  skins. A Microsoft document carries none.
* **`accountType`** — `nebula` for a Nebula Account, `microsoft` for a Microsoft
  one, and a document without it is a Nebula Account, which is what every build
  before this one wrote.
* **`minecraftUuid`** — the Minecraft profile UUID the launcher proved, and the
  identity of a Microsoft document: without it that document turns the catalogue
  off. It is never the profile's name, which two players can hold.
* **`officialSkin`**, **`officialCape`** — the two official addresses the
  launcher recorded for a Microsoft profile, used where the profile route's answer
  carries none. A Nebula document carries neither.
* **`minecraftNick`** — the Minecraft profile the player chose. It is the name
  the mod asks `GET /api/client/cosmetics?nick=…` for every round, and it is
  **not** the Nebula Account's name. A file without it still works: the mod then
  asks for the profile the game is running under, which is the same one, and a
  name that is not a Minecraft name is ignored with a line in the log.
* **`apiBase`** — required in practice. An absolute **https** address with no
  query, fragment or user. A missing value falls back to the build's own default
  (`https://nebula.xyz.ci/api/skins`); a value that is not https is refused with
  a line in the log, not a request.
* **`schema`** — written by the launcher, and not read for anything but the
  document's shape.

There is **no token, no password and no secret** in this file, and the mod holds
none: a skin and a cape are public, and the mod only ever asks for public data.
The mod re-reads the file when its timestamp changes, so removing it turns the
catalogue off and restoring it turns it on, without a restart.

**What the mod asks, and where:** the product's main domain
(`https://nebula.xyz.ci`), never the distribution host. `GET /api/client/cosmetics?nick=…`
is the profile the launcher named, with the document's `accountType` as its
`type`, and it is asked again every round, so a skin or a cape changed in the
Dashboard is drawn within a minute. The answer is never written to the mod's
disk: the local cache exists only for this run. The batch of
`POST /api/skins/v1/cosmetics` keeps answering for the other players.

**How the account type is decided:** by the document, and never by a name. A
Microsoft document is not a Nebula Account and no Nebula Account is made for it:
the two official addresses belong to the session the game itself proved. The
batch answers `accountType` for each player a client merely sees, and the mod
draws the catalog's cosmetics for a `"nebula"` answer and Mojang's own for a
`"microsoft"` one, from the two official addresses that answer carries.

### The log

The mod writes into the game's log, `<gamedir>/logs/latest.log`, and every line
starts with `[nebula] cosmetics:`. The launcher's own log is in
`%APPDATA%\Nebula\Client\logs`.

The first lines of a session that works:

```
[nebula] cosmetics: locationSkin is the skin, locationCape is the cape, skinType is the model
[nebula] cosmetics: the game's tab-list entry is read through getPlayerInfo
[nebula] cosmetics: the local player is 069a79f4-44e9-4726-a5be-fca90e38aaf5
```

The names in the first two lines are the game's own: in a development client
(`gradle runClient`) they read as above, and in an installed jar they are the
game's internal names (`field_…`, `func_…`). What matters is that the line is
there and names three fields and a getter, not their spelling.

The first line is the mod naming the game's three fields **it found**. A session
without it, or with `… was not found`, drew the game's own skins and nothing
else: that is the intended fallback, not a crash. Include these lines in any
report.

## 1. The client starts

**Do:** start the game, look at the main menu, press `RSHIFT` to open and close
the compact Nebula menu, open **Mods** to see the ClickGUI and close it with
Esc, then quit.

**Expected:** the Nebula main menu, the compact menu opens and closes with
`RSHIFT`, the ClickGUI opens from Mods and closes with Esc, and the game does
not crash.

**In the log:** `[nebula] Nebula Client 1.0.0 for Minecraft 1.8.9`,
`[nebula] ready: … modules, … profiles`, and one `integrity` line.

**If it fails:** the mod did not load (the log has no `[nebula]` line at all) or
the launcher installed the wrong jar — send the whole log.

## 2. Single player: your own skin (the local player)

**Do:** create a world (or open one), then press **F5** twice, so the camera
shows your own player from behind and from the front.

**Expected:** your own player wears the Nebula skin and the Nebula cape; the
first person view is unchanged; the HUD is unaffected.

**In the log:** the three lines above, then
`[nebula] cosmetics: the tab-list entry is made with …`,
`[nebula] cosmetics: the game had no tab-list entry for <uuid>, so one was made`,
`[nebula] cosmetics: drawing a skin and a cape for <uuid> (model: classic|slim)`.

**If it fails:** in third person you see the default Steve/Alex — the mod found
no entry for you; send the log. A `was not found` line means it could not read
the game's fields.

## 3. A server: your own skin and the tab list

**Do:** join a server, press **F5**, and look at your own row in the tab list.

**Expected:** the same skin and cape in the world **and** in the tab list, and
the same model in both; no flicker between the two.

**In the log:** `[nebula] cosmetics: the local player is <uuid>` and one
`drawing` line; **no** `so one was made` line, because on a server the game
has an entry of its own.

**If it fails:** send a screenshot of both views and the log — a different skin
in the tab list than in the world is the entry the mod writes not being the one
the tab list reads.

## 4. Other players

**Do:** with a second client (or a second account on another machine), join the
same server. Have a third player who has **no** Nebula profile stand nearby.

**Expected:** the Nebula player is drawn with their own skin and cape in the
world and in the tab list; the player without a Nebula profile keeps Mojang's
own skin and cape, always.

**In the log:** one `drawing … for <that player's uuid>` line, and none for the
player who has no Nebula profile.

**If it fails:** a Microsoft account showing a Nebula skin is a bug — send both
UUIDs and their `accountType` from `POST /v1/cosmetics`.

## 5. Classic and Slim

**Do:** upload a **Slim** skin in the launcher, join, and look at the arms of
that player; then upload a **Classic** one and look again.

**Expected:** Slim arms are the narrower ones (3 pixels wide), Classic arms are
4, and the body does not shift between them.

**In the log:** a new `drawing` line after each change, with
`(model: slim)` and `(model: classic)`.

**If it fails:** send both PNG files and the log — the model comes from the
answer, and the arms come from the game's own model field.

## 6. A legacy 64×32 skin

**Do:** upload a 64×32 skin (the older shape) as a Nebula user, then look at that
player from the front, from behind and from the side.

**Expected:** it is drawn like a 64×64 skin: the arms and the legs are where the
modern layout keeps them, not blank and not wrapped.

**In the log:** the usual `drawing` line; no `could not be loaded`.

**If it fails:** a blank or stretched limb is the widening's own region — send
the file, and the line if the log has `could not be loaded`.

## 7. Capes, and clearing one

**Do:** choose a catalog cape in the launcher, join, look at the player's back.
Then clear the cape and look again. If the account owns a Mojang cape of its
own, look once more.

**Expected:** the catalog cape is drawn; after clearing it, the player's own cape
comes back — never a stale catalog cape, and never a blank back.

**In the log:** `drawing … (model: …)` with `a skin and a cape`, then one with
`a skin` after the clear; on a rejoin with nothing chosen, a restore line.

**If it fails:** a cleared cape that stays is a bug — send the log and say
whether the account has a Mojang cape.

## 8. A change while the game runs

**Do:** while the game is running and that player is visible, change the skin on
the site. Wait in the game without leaving the server.

**Expected:** the new skin appears within about eleven minutes (the answer in
memory is ten minutes old at most, and one round a minute refreshes it);
rejoining is faster; the game does not stutter while it changes.

**In the log:** one new `drawing` line when the new answer arrives.

**If it fails:** the old skin after fifteen minutes is a bug — send the account's
UUID and `version` from `POST /v1/cosmetics` before and after the change.

## 9. The service is unreachable

**Do:** stop the Skins service, or point the game at a host that does not
answer, then start the game and join a server. Watch the join, then the world
for a minute, and the log.

**Expected:** the join is not delayed and nothing stutters; every player keeps
the game's own skin; the log has **one line per attempt** (about a minute
apart), not one per tick; no crash and no stack trace per frame.

**In the log:** `[nebula] cosmetics: … could not be reached … (the next attempt
is in … s)`, once a minute.

**If it fails:** a delayed join is the one thing this mod must never do — send
the log and the time from the button to the world.

## 10. Leaving and rejoining

**Do:** join, look at the players, leave the server, and rejoin. Rejoin a second
time within ten minutes.

**Expected:** the skins are drawn again; the second rejoin asks the service for
nothing new, because the answer is still in memory.

**In the log:** the restore line when you leave, then `drawing` lines on the
way back; no new `could not be reached` line.

**If it fails:** a player who left and rejoined with an old skin, or a line per
tick after leaving, is a bug — send the log.

## 11. A restart with the service down

**Do:** join once with the service up, then quit the game. Stop the service,
then start the game and join.

**Expected:** the skins are drawn from the images cached on disk (kept for a day
per Minecraft UUID), then the game's own skins once that cache expires; the same
one-line-per-attempt log as test 9.

**In the log:** `drawing` lines without a network line, then the
`could not be reached` line once the cache is gone.

**If it fails:** nothing drawn and no attempt in the log is a different bug from
nothing drawn with attempts — say which one you saw.

## What this list does not cover

The launcher's own Skins page, the linking flow and the service's API are the
launcher's and the contract's business: `Nebula-Launcher/docs/MANUAL-TESTING.md`
is that list. Nothing in this file was run as part of the change that wrote it.

## UI overhaul: ClickGUI, HUD, editor, keys and motion

The following checks need a running Minecraft 1.8.9 Forge client. CI can compile
and test the pure timing, font, settings, click-counter and coordinate helpers;
it cannot verify OpenGL output, mouse capture or the final layout at a real GUI
scale.

### ClickGUI

1. Open the GUI with Right Shift at 1920×1080, 1366×768 and 854×480.
2. Confirm the panel stays inside the display, shows three columns and four
   rows when there is room, and falls back to two columns on narrow layouts.
3. Search for a module, clear the search, switch categories, and move between
   pages. Confirm the card count and page indicator stay in sync.
4. Left-click a card switch and confirm only that module toggles. Right-click
   the card body and click its gear; both must open settings without toggling
   the module.
5. Change a boolean, number, option, text and key setting. Close and reopen
   the GUI, then restart the client and confirm values persist.

### HUD and HUD editor

1. Confirm the default HUD is text-first and has no individual black plates.
2. Toggle the global HUD Background setting and confirm all enabled HUD
   elements receive the same graphite surface; disable it and confirm they
   return to text-only rendering.
3. Open the HUD editor from the compact Nebula menu. Select an element from the
   rail, drag it, resize it from the corner, and nudge it with the arrow keys.
4. Change X, Y and scale from the position panel. Resize the game window and
   confirm the editor keeps the element reachable and clamps it to the screen.
5. Toggle an element from the rail. Use RESET for the selected element and
   DEFAULTS to restore all HUD elements and their settings.
6. Save, close the editor, restart the client, and confirm positions, scales,
   enabled states and module settings persist. Confirm editor frames, handles
   and labels are absent during normal gameplay.

### Keystrokes and CPS

1. Change Minecraft movement bindings to Q/W/S/D in Controls. Confirm the
   HUD labels show Q, W, S and D in their movement positions.
2. Change one movement binding while the game is running. Confirm the label
   updates to the new binding without restarting the client.
3. Press and release each movement key in-game. Confirm only the matching key
   highlights, and no movement key remains highlighted while a GUI owns input.
4. Click left and right mouse buttons at different rates. Confirm Keystrokes
   shows separate LMB and RMB CPS values, and the CPS HUD module's Left, Right
   and Both modes agree with those values.
5. Hold a mouse button, open a GUI, release it, and return to the game. Confirm
   opening a GUI does not create a phantom click.

### Animation, fonts and performance

1. Open and close ClickGUI repeatedly, switch categories, open settings and
   hover cards. Confirm transitions progress smoothly at both high and low
   frame rates and do not freeze after a brief stall.
2. Open the HUD editor and press movement keys. Confirm Keystrokes press
   transitions use the same frame cadence as other UI animations.
3. Switch between Nebula Font and Minecraft Font. Check uppercase and
   lowercase Latin, Russian including Ё/ё, digits and common punctuation in
   ClickGUI, settings, HUD and the compact menu.
4. Repeat at the smallest and largest supported GUI scales. Look for clipped
   labels, text overlap, cards outside the panel and HUD elements that cannot
   be reached in the editor.
5. Leave the client running for several minutes with the HUD visible. Watch
   frame time and memory use while opening and closing the GUI and editor.

Record the game version, GUI scale, display resolution and latest.log for
any failure. A screenshot is useful for layout problems; a log alone cannot
show a clipped label or a misaligned card.
