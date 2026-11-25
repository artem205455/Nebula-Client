# Nebula Client: what only a real Minecraft client can show

The build proves three things about the cosmetics and nothing more:

* every file compiles against Minecraft 1.8.9's own mappings and Gson 2.2.4
  (`build` in CI);
* `gradle nebulaVerify` finds every source in the package it declares, and a
  release jar that carries the mod and not the game (`test`);
* `gradle nebulaCosmeticsCheck` widens a legacy 64×32 skin to the 64×64 shape
  pixel by pixel, keeps one batch at the contract's 64 UUIDs, and checks the
  game's own classes against what the applier finds in them: two image fields,
  a model field, a profile field, their getters, the player's tab-list field and
  getter, and at least one of the two ways to make an entry (`test`).

What no CI can show is what the game draws: that needs a client. The table
below is that half, and each row says what a failure looks like. Do them in a
development client (`gradle runClient`) or with an installed copy, with a
launcher-linked account that has a skin and a cape.

The game's names are not the names this source uses, so the mod finds the
fields it writes by what the game's own getters answer. **The first line the
mod posts is that answer:**

```
[nebula] cosmetics: locationSkin is the skin, locationCape is the cape, skinType is the model
```

A session without that line, or with `… was not found`, drew the game's own
skins and nothing else — which is the intended fallback, not a crash. Send the
log line with any report.

## 1. The local player in a single player world

**Why:** the game has no tab-list entry for the local player in a single
player world, so the mod makes one for it (`SkinApplier.install`). Without it
there is no field the game reads a skin from, and the player keeps the default
one.

1. Link the account in the launcher, then start the game and create a world.
2. Press **F5** twice, so the camera shows your own player from behind and
   from the front.

**Expected:** your own player wears the Nebula skin and the Nebula cape;
first person is unchanged; the interface is unaffected.

**If it fails:** say which view, and send the log. A `was not found` line means
the game's fields were not identified; the default skin in third person means
the entry was made but not read.

## 2. The local player on a server

**Why:** on a server the local player has a real tab-list entry, which is the
ordinary path — the one that must keep working.

1. Join any server, then press **F5**.
2. Look at your own row in the tab list.

**Expected:** the same skin in the world and in the tab list, and the same
model; no flicker between the two.

**If it flickers or differs:** send a screenshot of both and the log.

## 3. Other players

**Where:** two clients on one server — this mod on one, the other as a second
Nebula account, and a third player with no Nebula profile.

**Expected:** the Nebula players are drawn with their own skin and cape in the
world **and** in the tab list; the player without a Nebula profile keeps
Mojang's own skin and cape, always.

**If a Microsoft account shows a Nebula skin:** that is a bug. Send both
UUIDs and `accountType` from `POST /v1/cosmetics`.

## 4. Classic and Slim

1. Upload a **Slim** skin in the launcher, join, look at another player's arms.
2. Upload a **Classic** skin, join again.

**Expected:** Slim arms are the narrower model (3 pixels wide); Classic arms
are 4, and the body does not shift.

**If the arms do not change:** send both files and the log.

## 5. A legacy 64×32 skin

1. Upload a 64×32 skin (the older shape) as a Nebula user.
2. Look at that player from the front, from behind and from the side.

**Expected:** it is drawn like a 64×64 skin: the arms and the legs are where
the modern layout keeps them, not blank and not wrapped.

**If a limb is blank or stretched:** send the file — that is
`LegacySkin.widen`'s own region.

## 6. Capes

1. Choose a catalog cape in the launcher, join, look at the player's back.
2. Clear the cape, and look again.
3. If the account owns a Mojang cape, look once more.

**Expected:** the catalog cape is drawn; after clearing it, the player's own
cape comes back — never a stale catalog cape, and never a blank back.

**If the cleared cape stays:** send the log and whether the account has a
Mojang cape of its own.

## 7. A change during a session

1. While the game is running and a player is visible, change that player's
   skin on the site.
2. Wait in the game, without leaving the server.

**Expected:** the new skin appears within about eleven minutes — the answer in
memory is ten minutes old at most, and one round a minute refreshes it — and
rejoining is faster. The game does not stutter while it changes.

**If the old skin stays after fifteen minutes:** send the account's UUID and
`version` from `POST /v1/cosmetics` before and after the change.

## 8. The API is unreachable

1. Stop the Skins service (or point the game at a host that does not answer),
   then start the game and join a server.
2. Watch the join, the world for a minute, and the log.

**Expected:** the join is not delayed and nothing stutters; every player keeps
the game's own skin; the log has one line per attempt (a minute apart), not one
per tick; no crash and no stack trace per frame.

**If the join is delayed:** that is the one thing this mod must never do. Send
the log and the time from the button to the world.

## 9. Leaving and rejoining

1. Join, look at the players, leave the server, and rejoin.
2. Rejoin a second time within ten minutes.

**Expected:** the skins are drawn again; the second rejoin asks the service for
nothing new, because the answer is still in memory.

**If a player keeps a skin after leaving the server:** that is a bug — the
entry is dropped with the player. Send the log.

## 10. A restart with the API down

1. Join once with the service up, then quit the game.
2. Stop the service, then start the game and join.

**Expected:** the skins drawn from the cached images on disk (kept for a day
per Minecraft UUID), then the game's own skins once that cache expires; the
same one-line-per-attempt log as row 8.

## What is deliberately not here

The ClickGUI, the HUD and the modules are checked by
[BUILD.md](BUILD.md#smoke-test); this file is only the cosmetics. Nothing in
this file was run as part of the change that wrote it: it is the list a person
runs.
