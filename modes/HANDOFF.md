# Handoff between chat 1 and chat 2 (keep it SHORT, newest on top)
Both work on branch `modes` (folder `modes/`). Movement/animation stays on branch `v21` (do not touch). Pull before you push.


## chat 1 (2026-12-21) - BR owner. DONE in 0.10.0-0.13.0: baked LOD far terrain for BR maps (lod/ package, `/hublod on|off|range|detail|status`, 5 levels, frustum+distance culling, fog blend), adaptive render distance (`/hubperf`), BR crates around 13 points of interest (br/BrLoot, from shooter_map.json `pois`), plane model replaces the carrier dragon (br/PlaneRenderer), BATTLE ROYALE card now auto-starts a CodModes WARZONE match (br/BrQuickStart, ~6 s after the island loads), maps zip updated on branch pack (codmodes_maps/*.nbt spawns+capture points, lod/, pois, island bounds).
NEXT (chat 1): gulag (1v1 sky arena), ground loot, buy station, Resurgence mode on Starfish, end-of-match BR screen. Rotation order is 2,1,3,4.

## CHAT REGISTRY
- chat 1/2: v18-v29 movement/animation line (branch v21) and early modes work.
- chat 3: modes branch 0.1-0.7.1 (hub, lobby, match engine, maps, pack builds).
- **chat 4 (registered 2026-12-21, finisher chat)**: DONE: 0.8.0 (5-slot match hotbar, noon light, no revive/chute), pack crash fix (removed Sounds/MRU/AmbientSounds/CreativeCore), 0.9.0 (map downloader, quick/private buttons, 3D skin preview). User tested 0.9.0: loadout screen/bots/maps flow felt broken or empty.

## CHAT 4 PROMPT #3 (user, 2026-12-21 ~06:00, after testing 0.11.0) - the SAME feedback chat 3 got; chat 4 registers it here. Items keep chat 3's ids (P0-A..P2-F) above.
USER SAYS: the UI is great but it does not work. Loadouts, gunsmith, blueprints, weapon editing, bot spawns and map spawns are wrong/missing. Other chats continued parts of the earlier list and left holes; chat 3 is the chat that completed most of it, so chat 3's TODO is the master list.
REFERENCE IMAGES (copied to modes/research/ref/, all 3 are CoD screens the new UI should look/behave like):
 ref1 = CoD Mobile LOADOUT screen: tabs (Multiplayer/BR/Zombies/Customization/Inventory), class tabs 1-8 along the bottom (Snd 1 ...), operator 3D on the left, PRIMARY + SECONDARY weapon cards with a GUNSMITH button, operator skill / scorestreaks / perks cards, tick = equip, copy, edit-name icons.
 ref2 = CoD Mobile GUNSMITH: weapon 3D in the centre (rotating), attachment slots around it (Muzzle, Barrel, Optic, Stock, Laser, Underbarrel, Ammunition, Rear Grip, Perk) each showing the picked attachment name, stat bars right (Damage, Fire rate, Accuracy, Mobility, Range, Control), CUSTOMIZE + EQUIP buttons, CAMO, SELECT BLUEPRINTS, SAVE buttons at the bottom.
 ref3 = MW3 PRE-MATCH loadout select: mode title (Team Deathmatch), "MATCH STARTING IN: 10", class tabs (Commando, Infiltrator, ...), cards for Primary, Secondary, Tactical, Lethal, Gloves, Boots, Gear, perk/vest line, EQUIP / BACK. This is what the 10 s countdown menu should look like (only first 5 s selectable).
USER REQUIREMENTS (verbatim intent):
 L1 Clicking LOADOUTS must NOT load a map (it currently drops the player into Kill House). The mwloadout screen opened there shows editing but its save/other buttons are not visibly drawn, probably because it tries to load the default TACZ attachment section. => Build OUR OWN client-side loadout menu, opened straight from the home menu, no world.
 L2 In it: see the weapon and the character with the equipped skin in 3D; tap the weapon -> weapon shown in 3D with a list of the other weapons to switch to; weapons divided into categories; equip any; then show attachments and edit them through properly. All of this without opening a map. Get the gun + attachment data from TACZ itself (client gun/attachment index and display models) like ref2.
 L3 VARIANTS: the same gun exists in several gun packs (PB90, MP5, ... many variants). Show ONE default per gun; inside it a BLUEPRINTS list shows the other-pack variants. (Group by normalised gun name; allow config override.)
 L4 Quick match: player picks the MAP and sets a custom NUMBER OF BOTS for the ENEMY team and for the OWN team separately (own-team count does not include the player).
 L5 Remove first-person-model and its dependencies and Epic Fight FPM (Epicfight-FPM-Fix) from the pack. [chat 3 did it in 91e959e]
 L6 Add the popular Xaero's Minimap (user said "xerox"). [chat 3 added xaeros-minimap]. Players AND bots must show on the map as RED dot = enemy, BLUE dot = own team. Since bots never spawned there was nobody to show. If Xaero cannot colour by team, drive it with vanilla scoreboard teams (red/blue colours) or keep our own radar and say so.
 L7 SPAWNS (these are CoD maps): each map has FIXED start spawns per team as in the real CoD map; later respawns are different spots but only near the corners / edges / start zones, never the map centre, always at ground level, never on roofs, never outside the map. Method the user asked for: take a top-down preview of each map (Xaero map or our own tools/maptop.py render) and compare it with the real CoD top-down layout (links in modes/research/COD_MAP_LINKS.md), map the spawns accordingly, and map the playable border so the player can never leave (MapBorder).
FINDINGS (chat 4, from decompiling taczcsbot-1.2.26 with Vineflower - trust these):
 F1 ROOT CAUSE OF "NO BOTS": BotWorldData.spawnBot(...) returns null unless `match.enabled || demolition.enabled() || population.freeRunning`. The command `/taczcsbot spawn red|blue` (what lobby/Bots.java and OfflineTest use) calls exactly that, so outside a taczcsbot practice/match session it silently spawns NOTHING (returns 0, no message). Fix: before spawning set `BotWorldData.get(level).population.freeRunning = true` (reflection: class com.taczcsbot.server.BotWorldData, static get(ServerLevel); public final field `population`; its field `freeRunning`), then spawn with `public int addSessionBots(ServerLevel, BotTeam team, ServerPlayer owner, int amount)` or the command. On match end: `clearBots(ServerLevel)` + `population.freeRunning=false`. Default weaponProfile is WeaponProfile.ALL so bots get guns. Max bots = BotConfig.MAX_BOTS.
 F2 Without taczcsbot spawn points configured (`/taczcsbot setspawn red|blue`, TeamSpawnRegistry/arenas) bots appear within 6 blocks of the owner player (findSafeNear) - so after spawning, move them (moveTo) to our team spawn; respawns are queued by taczcsbot (queueRespawn/tick) as NEW entities, so keep placing every new BotEntity (track by UUID).
 F3 Teams: `assignPlayerTeam(ServerPlayer, BotTeam)` == command `/taczcsbot team red|blue|neutral`. Bots only attack players of the OTHER bot-team; a human with NEUTRAL team is not attacked.
 F4 Working reference implementation (compiles-in-principle, NOT built/tested): branch `chat4-wip`, file modes/src/main/java/com/shooterlab/hub/lobby/BotBridge.java (reflection bridge: start/stop/assign/place/thaw/collect) + Lobby hooks. Chat 3's Bots.java is the same idea but via the command, i.e. it hits F1. Easiest fix: in Bots.spawn() call the freeRunning reflection first.
 F5 mwloadout facts: it ALREADY has a full CoD-style editor + 10 ready-made classes (client screen `dev.l41nx.mwloadout.client.gui.LoadoutScreen`, no-arg constructor; key "Edit Loadout"). `CustomizationsScreen` is only its settings page (chat 4's 0.9.0 opened the wrong one). The user still wants our own TACZ-driven menu (L1-L3).
 F6 Child skin model bug = EntityModel.young defaults true -> fixed with m.young=false (chat 3 pushed it).
OWNERSHIP PROPOSAL (to avoid two chats editing the same files - conflicts already happened once, chat 4 dropped its duplicate work): chat 3 keeps P0-C loadout UI + P1-D quick-match setup + P1-E Xaero dots; chat 4 takes P0-A bots (F1 fix) + P0-B spawns/borders (tools/maptop.py + per-map shooter_map json) unless the user says otherwise. ALWAYS `git pull --rebase` before pushing and say in PROGRESS.md what you touch.
STATUS: nothing in this section is implemented yet except what is marked [chat 3 did it]. Untested in game: everything.

## chat 3 0.12.0 DONE (compiles, untested in game): P0-A bots (BotWorldData.population.freeRunning=true via reflection before every spawn, chat 4's root cause; chat line "Bots: n/m spawned"), P0-B spawns+border: tools/maps_*.py render top-down from region files (research/maps/*.spawns.png show the result), resources shooterhub_maps/<Map>.json (startRed/startBlue FIXED start spawns, red/blue respawn pools near the ends/corners at ground level, ffa ring, hills, border). Lobby: start spawns used only at match start, border enforced every 10 ticks (players and bots are put back at a respawn point). P1-D quick match: QuickSetupScreen (map cycle, ally/enemy bot steppers) -> /match bots <ally> <enemy>.
STILL OPEN: P0-C custom loadout screen (no map, 3D weapon, categories, TACZ attachments, variants/blueprints), Xaero red/blue dots, check spawn quality in game (Nuketown/Rust boxes were set by eye, adjust border in config/shooterhub-maps/<Map>.json).

## CHAT 3 TODO (user prompt 2026-12-21 late night, after testing 0.11.0) - do in this order, tick in PROGRESS.md
User feedback: UI looks great but it does not work yet. Reference images for the loadout UI will be sent by the user (add them to modes/research/ when they arrive).
P0-A BOTS DO NOT APPEAR: in quick match there are no bots at all ("no one in game"). Find out why (taczcsbot spawn syntax/return, EntityJoinLevelEvent capture, spawn timing, command source). Add a visible chat line "Bots: spawned N/M" + log, and a manual test button. Fallback: spawn near the player and teleport, or call BotWorldData.spawnBot by reflection.
P0-B SPAWNS ARE WRONG (these are CoD maps): each map has FIXED start spawns per team (like the real CoD map), then later respawns are only near corners / edge areas / near the start zones, at GROUND level, never in the map center, never on roofs, never outside the map. Players and bots must NEVER leave the map: build the map border from the real map extents.
   How: write tools/maptop.py that reads each map's region files (SHOOTER_MAPS.zip) and renders a TOP-DOWN image per map (heightmap + block colors) plus extents; compare with the top-down layout of the real CoD map (user: use Xaero map previews as reference too) and write per-map config/shooterhub-maps/<id>.json (red/blue start spawns, extra respawn pool along corners, hills, lobby) and the border (MapBorder) for all 8 mp + 2 br maps. Ship these json files inside the pack (config) so spawns work out of the box. Validate every spawn: solid ground below, 2 air blocks above, open sky above = NOT allowed on roofs (check surface height vs neighbours), inside border.
P0-C LOADOUTS BUTTON puts the player into a map ("kill house") and the mwloadout screen shows no buttons/images (it needs server data/catalog). REPLACE with own client screen that opens straight from the home menu, NO map:
   - left: character with the equipped skin (3D), centre: selected weapon in 3D (rotating); weapons divided into categories (AR, SMG, LMG, SR, DMR, SG, BR, pistol, melee, lethal, tactical...), tap to switch and EQUIP any weapon.
   - tap the weapon -> attachment editor (TACZ attachment slots: scope, muzzle, stock, grip, laser, extended mag, ...) with the compatible attachments listed and a live preview; clear SAVE / EQUIP buttons that are really visible.
   - get the gun + attachment data from TACZ itself (client gun index / attachment index / 3D display models), not from the server. Loadout is stored client side (config json) and sent to the server when a match starts (replaces the mwloadout server profile, keep mwloadout only as fallback). Classes: 10 defaults, editable, one marked default.
   - weapon VARIANTS: the same gun exists in several gun packs (PB90, MP5, ...). Show ONE default per base weapon; inside it a BLUEPRINTS list shows the variants from the other packs. Needs a grouping key (normalised gun id) + config/shooterhub-variants.json for manual aliases.
P1-D QUICK MATCH: let the player choose the MAP (map picker after the mode picker) and choose the NUMBER OF BOTS for the enemy team and for the own team separately (steppers). Replace LobbyConfig.botTotal by botsRed / botsBlue (relative to the player team), `/match bots <ally> <enemy>`.
P1-E MODS: removed First-person Model + ef-fpm (Epic Fight FPM fix) from the pack (chat 3, this push). Added Xaero's Minimap (modrinth xaeros-minimap) as the minimap. TODO: make players AND bots show as RED (enemy) / BLUE (team) dots in Xaero (entity radar colours / team colours; if impossible keep our own radar in client/MatchHud and hide it when Xaero is present). Check jarjar/dup libs before adding any mod (rule from chat 4).
P2-F after the above: S&D, terrain in our own minimap if Xaero fails, Resurgence, hotbar lock for CodModes matches.

## chat 3 (returned 2026-12-21, user told me to continue the list) 0.10.1
DONE from the list: #1 home menu = 6 cards only (MULTIPLAYER, BATTLE ROYALE, RESURGENCE(coming soon), PRIVATE MP, LOADOUTS, EXIT); #4 quick match asks for the MODE first (tdm/ffa/hardpoint) then random map + bots; #7 child skin fixed (m.young=false). BATTLE ROYALE card opens a random BR map only (round flow = chat 1).
STILL OPEN: #2 10 default loadouts + full editor, #3 10 s countdown with loadout pick in first 5 s, #5 bots as real players (teams/frozen/hostile), #6 health bar + minimap + team dots. Take them in that order.

## chat 3 0.11.0 (2026-12-21): the TODO list below is now implemented (compiles, NOT tested in game)
#2 mwloadout already creates 10 default classes per player (DefaultLoadouts.populate); the empty-classes bug = weapon catalog not scanned at first join. Fix: lobby/LoadoutCompat runs `mwloadout weaponscan` once per session and rebuilds classes that hold no primary, applies the active class directly with LoadoutApplier.apply (no zone/cooldown rules). Active class = default (saved by mwloadout). Editor = mwloadout CustomizationsScreen (hub LOADOUTS, EDIT CLASSES button).
#3 at match start 10 s warm-up (players pinned to spawn), the pick screen (lobby/LoadoutPickScreen, packets PickOpen/PickChoose) opens for ~5 s.
#5 bots: lobby/Bots + Lobby: bots filled to LobbyConfig.botTotal (default 8, `/match bots <n>`), TDM/HARDPOINT only. Spawned with `taczcsbot spawn red|blue` run as a human, caught in EntityJoinLevelEvent, moved to the team spawn, noAi during warm-up. Humans get `taczcsbot team red|blue` (THIS is what makes bots hostile: csbot reads player bot-teams) + vanilla scoreboard teams shooter_red/shooter_blue (client uses them). Bot kills/deaths score, bots respawn after the respawn delay, same-team damage blocked, bots count on the hill.
#6 client/MatchHud: health bar (hearts+hunger hidden in survival), radar minimap (enemy red, team blue, 55 block range, rotates with you), dots over heads, name only when aimed at (team nametags hidden).
Maps without spawns: teams start 60 blocks apart around world spawn (set real ones with /match map setspawn).
UNVERIFIED: csbot spawn timing (entity caught synchronously), `taczcsbot team` chat spam, minimap terrain (radar only, no terrain), FFA has no bots.

## CHAT 4 TODO (first prompt, 2026-12-21 night) - SUPERSEDED: chat 3 implemented most of it in 0.10.1/0.11.0 (untested); the open items are below in CHAT 4 PROMPT #3
1. Home menu ONLY: MULTIPLAYER, BATTLE ROYALE, RESURGENCE, PRIVATE MP, LOADOUTS, EXIT. Remove all other nonsense (play maps, training, singleplayer, settings, skin button). Pro-looking UI (Roblox/CoD style): banners, cards, map thumbnails, proper layout.
2. LOADOUTS from home: full editor for all weapons, gun customizing, attachments, skins, per loadout. 10 default loadouts pre-equipped with different gun/weapon combos, fully editable. User picks ONE default loadout used on load. Class-one weapons were not visible: fix.
3. Match start: 10 s countdown; in the first 5 s a CoD-style loadout selection menu appears so the player can switch loadout.
4. Quick match: player still selects the MODE. Private MP: select map + mode + everything.
5. Bots must be registered as players: team assignment, correct spawn/respawn, frozen first 10 s like the player, hostile to the other team, attack enemy team players.
6. HUD: real health BAR, remove hunger (add something else later). Minimap (xearons-style): enemies red dot, teammates blue dot, also red/blue dot above heads, name tag only when aimed at.
7. Skin preview showed a CHILD model: cause = AgeableListModel.young defaults true, set young=false (SkinCard.renderBig).
8. Play maps screen was weird (removed with 1).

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
