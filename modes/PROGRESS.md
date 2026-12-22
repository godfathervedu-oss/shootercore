# Progress log (newest first). Update after every push.
## 2026-12-22 (chat 3)
- Spawns/respawns/borders regenerated from the author's CodModes NBT (authoritative), preview panel clip in the studio, pack rebuilt with chat 4's studio fixes. TODO for next chat is at the top of HANDOFF.md.
## 2026-12-21 (chat 3, 0.14.0)
- Loadout studio (no map), class sync into mwloadout, radar placement with Xaero. Spawns/borders/bots/quick-setup done earlier today. All untested in game.
## 2026-12-21 night (chat 3) - TODO written
- User tested 0.11.0: UI ok but no bots, wrong spawns, loadout button opens a map. Full TODO in HANDOFF.md (CHAT 3 TODO, P0-A..P2-F). Mods: First-person Model + ef-fpm removed, Xaero's Minimap added.
## 2026-12-21 (chat 3, 0.11.0)
- Bots as team members, loadout pick + class fix, HUD (health bar, minimap, dots), fallback team spawns. Compiles. Untested.
## 2026-12-21 (chat 3 back)
- 0.10.1: new home menu (6 cards), mode picker for quick match, BR entry, child-skin fix. Untested in game. Open: loadouts (#2,#3), bots as players (#5), HUD/minimap (#6).
## 2026-12-21 (chat 4, registered)
- 06:00 wrote CHAT 4 PROMPT #3 + findings F1-F6 in HANDOFF.md (bot root cause found: taczcsbot only spawns inside its practice session), copied the 3 reference images to modes/research/ref/, links to modes/research/COD_MAP_LINKS.md. My duplicate WIP (bots/HUD) NOT pushed to modes: saved on branch chat4-wip.
- Started the big UI/loadout/bots/minimap round (see HANDOFF.md CHAT 4 TODO). Child-skin bug cause found (young flag).
- v0.8.0: 5-slot match hotbar, fixed noon light + no weather in matches, no revive/parachute for CodModes non-WARZONE matches too. Full beta pack rebuilt (release `pack-beta`). Untested in game.
## 2026-12-20 night (chat 3)
- Registered as chat 3. v0.7.0: lobby/match engine (modes/LOBBY.md), MATCH pause button, beta download releases, mods_beta.txt. BUILD OK (1m42s). Untested in game. Downloads: releases beta-last-good, beta-source, mods-beta.
## 2026-12-19 night
- v0.5.0: MatchWatcher + MapReset (zone auto-start in WARZONE, map reset after every match). Built OK, untested in game.
## 2026-12-19 later (chat 1)
- v0.3.0: skin selector + circular zone (`/hub zone ...`). Maps converted (SHOOTER_MAPS.zip). See HANDOFF.md for who does what.
## 2026-12-19
- Branch `modes` created from `v21`; docs written (README, CONTEXT, RESEARCH, PLAN, DESIGN).
- P1: mod `shooterhub` 0.1.0 compiles on CI (release `build-modes`, jar `shooterhub-0.1.0.jar`): title button SHOOTER PACK, hub screen (panorama, skin card, flat buttons), multiplayer hub (Quick Play / Private / Friends are greyed placeholders), training range launcher (opens a save with `training` or `range` in its name). NOT yet tested in game: first thing the player must check is that the title button shows and the hub opens by touch.
- Compile lessons for 1.20.1: `PanoramaRenderer` is in `net.minecraft.client.renderer`; open a world with `createWorldOpenFlows().loadLevel(Screen, String)`.
## Next
1. Make P1 compile and be tested by the player (button on title screen, hub opens, buttons respond on touch).
2. Read CodModes `MatchManager` + `TeamManager` and taczcsbot `ModePopulation` / `BotRoster` to answer open questions 1-3.
3. Build the `ConnectProvider` + Friends screen (P2).
