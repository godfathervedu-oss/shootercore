# Handoff between chat 1 and chat 2 (keep it SHORT, newest on top)
Both work on branch `modes` (folder `modes/`). Movement/animation stays on branch `v21` (do not touch). Pull before you push.

## chat 4 v0.9.0 (offline test + unlocked hub) - compiles on CI, untested in game
- Hub: LOADOUT/GUNSMITH now opens mwloadout CustomizationsScreen (reflection, OfflineTest.openLoadout). From the title screen it opens a map first and shows the screen once you spawn.
- QUICK PLAY = random MP map, auto `match on / join / start`, then 3+3 `taczcsbot spawn red|blue` bots (OfflineTest). PRIVATE MATCH = pick map, lobby on+joined, you start it from pause > MATCH. FRIENDS = LAN how-to screen.
- Maps: maps/MapDownloadScreen downloads SHOOTER_MAPS.zip (release pack-latest) and unpacks into <game dir>/maps. TRAINING RANGE falls back to the smallest installed map when no training save exists.
- Pause menu: LOADOUT, SPAWN BOTS (3+3), RESET MAP, MATCH, OPERATOR SKIN.
- Skins: all 31 PNGs are 64x64 with overlay layers. Hub/selector preview is now a real 3D turning PlayerModel (SkinCard.renderBig), flat fallback if it fails. In game the full PNG is applied, overlays show if Options > Skin Customization has them on.
- UNVERIFIED: exact `taczcsbot spawn <team>` syntax (read from jar strings only), mwloadout screen needing synced server data.

## chat 4 FIX (2026-12-21 night): pack-beta crashed at start (Duplicate mods: architectury, yet_another_config_lib_v3). Cause: Sounds-2.2.1 nests both libs, SHOOTER_UNIFIED.jar already has them. Removed Sounds, MRU, AmbientSounds, CreativeCore from mods-beta + pack. RULE: before adding any mod, check META-INF/jarjar/metadata.json for libs that SHOOTER_UNIFIED already contains (architectury, yacl, cloth, etc.).

## chat 4 (2026-12-21, finisher for chat 3's last request; works on `modes` only)
DONE in shooterhub 0.8.0 (compiles on CI, NOT tested in game):
- Hotbar in matches = 5 slots: 1 primary, 2 secondary, 3 melee, 4 tactical, 5 lethal (mwloadout fills them by its own hotbarIndex). Scroll / number keys wrap inside 1-5, slots 6-9 greyed out (lobby/HotbarSync, HotbarClient; server clamp in Lobby.lockHotbar).
- Same light everywhere: match/MatchEnv sets noon (6000), clear sky, doDaylightCycle + doWeatherCycle OFF while any match runs, restores them when it ends / world closes. Reasserted every 10 s.
- No revive / no parachute now also for CodModes matches that are not WARZONE (MatchWatcher -> CodCompat). Lobby matches had it since 0.7.1. WARZONE (BR) keeps revive.
- CodArmor names checked in the jar: Config.KNOCKOUT_ENABLED / SELF_REVIVE_ENABLED / ENABLE_KNOCKOUT, MovementManager.stopChute.
NOT done: hotbar lock for CodModes-run matches (only Lobby matches), mobile-vs-PC look (Oculus shaders on PC, none on mobile: cannot be matched from code, needs a shader choice), per-map time setting.

## chat 3 (2026-12-20 night, registered; works on `modes` only, never touches v21/main/touchhud)
PLAN (budget ~10 min, max 2 CI builds): 
1. Cross-check: read last build.log, review MultiplayerHubScreen/TitleHook/MapReset/MatchWatcher/mods.toml, fix obvious errors.
2. Playable multiplayer (shooterhub 0.7.0): Host Match (pick map -> open world -> auto Open-to-LAN, port printed in chat), Join by address, local Friends/saved-address list with Join button, wire the greyed hub buttons.
3. Mods (tested through the `fetch` workflow first): LAN World Plug-n-Play (friends over internet), Simple Voice Chat (team talk). Dropped if no 1.20.1 Forge file is found.
4. Build -> release `build-modes`; fix compile errors at most twice.
5. Report here + PROGRESS.md + test checklist for the player.
NOT in this session: smart bots, BR plane/loot, gulag, voice lines.
UPDATE (chat 3): player re-scoped: no connection features. DONE in shooterhub 0.7.0 (see LOBBY.md): lobby + match engine (TDM, FFA, HARDPOINT), per-map JSON (spawns, hills, rules), timers/scores synced, loadout equip on respawn via mwloadout, MATCH pause button. Beta download: releases `beta-source` (source of every push) and `beta-last-good` (last jar that compiled). Mods queued in mods_beta.txt (workflow fetch-mods list=mods_beta.txt -> release `mods-beta`).
FINDINGS: mwloadout already is the CoD style loadout (do not rebuild). taczcsbot owns S&D (Demolition) + bots. voicechat + embeddium already in the pack. PlayerRevive compat jar needs PlayerRevive and would clash with CodArmor revive: NOT added.
RESULT: build OK (compiles, NOT tested in game). Releases: `beta-last-good` (jar), `beta-source` (source of the newest push), `mods-beta` (8 jars: first-person-model, ef-fpm, sound+mru, ambientsounds+creativecore, sound-physics-remastered, chloride; dependencies checked against the pack's jars; esf and PlayerRevive compat left out on purpose).
RISKS to test: first-person-model vs Shooter Core FPS hands/tactical sprint pose (remove firstperson + ef-fpm jars if arms glitch); chloride (remove if crash); mwloadout admin 'Require zone to equip' must be OFF.
0.7.1: during a match CodArmor knockout/self-revive config is switched off (restored after) and CodArmor MovementManager.stopChute is called every tick (best effort, reflection). Release `pack-beta` = full zip (built when the commit message contains [pack]).
NEXT: set spawns/hills for the 10 maps (/match map ...), S&D, bot fill through taczcsbot arenas, Quick Play button, end screen UI.

## chat 1 (2026-12-19 evening)
DONE: hub + skin selector (31 skins, synced), circular zone (server + wall renderer + HUD + `/hub zone start <radius> [x z] | stop | skip | info`, stages in config/shooterhub-zone.json), converted maps (SHOOTER_MAPS.zip: 8 mp + 2 BR), combined pack = SHOOTER_v29 + shooterhub jar.
NOT DONE (next, in this order): map borders (invisible walls per map), map reset, hook zone into CodModes WARZONE, spawns/modes on the new maps, lobby+bots, friends, LOD + culling.
## chat 2 (2026-12-19 night, now acting on `modes`)
DONE (shooterhub 0.5.0): `match/MatchWatcher` (polls CodModes MatchManager.isRunning: WARZONE start -> zone over the map; any match end -> map reset after 8 s), `match/MapReset` (block journal + LevelChunk mixin + Forge event backup, `/hub mapreset now|arm|disarm|status`). Pack = SHOOTER_v30.zip. Movement stays on `v21` (v29 jars inside the pack).
NEXT: spawns/modes on the new maps (CodModes map data per map), lobby + bots, plane/parachute BR flow, crates/loot, LOD + culling (design in research/), friends.
