# Context for any AI or person continuing this branch

## The player and the pack
- Player makes a Call of Duty style shooter inside Minecraft Forge 1.20.1 (Forge 47.x), played on Android (Zalith Launcher, Snapdragon 8 Elite, about 10.85 GB game memory; screenshots show 9.3-9.5 GB used and 20-28 FPS, so every added mod costs risk). Also PC.
- The player cannot read code: reply in simple words. Usage limits are tight: work in small steps and push after each one.
- Pack = zip of about 64 jars (`SHOOTER_v26.zip`, 491 MB). `SHOOTER_UNIFIED.jar` (163 MB) holds merged mods (Epic Fight add-ons, Epic ParCool, Epic Arsenal, TaCZ add-ons). Shooter Core (`src/`, branch `v21`) glues them and owns movement/animation/camera.

## Two work streams (do not mix)
| Stream | Branch | Owner topic |
|---|---|---|
| A | `v21` | core shooter mechanics, movement, animation, camera, touch HUD. Player says "everything else is perfect": DO NOT change these systems. |
| B | `modes` (this) | multiplayer, game modes, hub/menu UI, friends and connectivity, bots, battle royale, training range, look and feel |
Final goal: ONE modpack. When stream A is finished the player merges the two (the `shooterhub` jar is simply added to the pack). `main` belongs to another chat: never force-push `main`, `v21`, `touchhud`.

## What the pack ALREADY contains (verified in v26 jars)
- **CodModes 1.1-fix** (package `com.dlt`, mod id `codmodes`, looks like the public CodModes mod with fixes): game modes TDM, Capture Points (A/B/C = Domination), Free For All, WARZONE (battle royale: gas zone, "dragon" carrier instead of a plane, cutscene, zone renderer, minimap, tactical map). Map select, map voting, loadout screens, match HUD, scoreboard, countdowns, result screen, minimap layout editor, spawn markers, capture point blocks, FFA spawn blocks. Server side: `MatchManager` (enum GameMode TDM, CAPTURE_POINTS, FREE_FOR_ALL, WARZONE), `TeamManager`, `MapVoteManager`, configs `TDMConfig`, `FFAConfig`, `CaptureConfig`, `WarzoneConfig` (dragon speed, first zone delay 60 s, shrink 60 s, shrink 45 %, gas damage 2.0). `CodArmorBridge` links it to CodArmor.
- **CodArmor 1.1-fix**: downed / knockout state with revive and self-revive, armor plates, shop + cash + money drops, supply crates (`CrateLootRules`, `WarzoneCrates`), killstreaks (UAV, airstrike), bounty contracts, ziplines, pings, parachute, kill feed, damage indicators, compass, perks.
- **Vehicles**: `ashvehicle` and `doggiesnewvehicle` (add-ons of Superb Warfare). The player thought they were removed; they are still in the pack.
- **taczcsbot 1.2.26** (package `com.taczcsbot`, big): CS-style modes **Team Deathmatch, Demolition (C4 bomb sites, plant/defuse, rounds = search-and-destroy style), Free For All, Practice, Evolution/Hunter (zombie-style modes)**, difficulty levels Easy/Normal/Hard/Expert, bot roster/population per mode, map editor (spawn points, bounds, bomb sites), preparation phase, loadout flow with kits and shop, kill streaks, death recap, airdrops, HUD editor, arena select, map vote. Its bots (`BotEntity`) have cover peek, blind fire, bomb approach, learned traversal graph, ladder use, crouch movement. It also contains an author-auth handshake (`AuthorAuth`) used for admin tools. The player says the bots only wander; this is UNVERIFIED and must be tested in game.
- **simpleenemymod 0.1.6**: TACZ NPC faction units with tactical AI goals (`PeekFromCoverGoal`, `LongPatrolGoal`, `RangedGunAttackGoal`, `MoveToAttackRangeGoal`), difficulty and shooting configs, commander orders, suppression. These are the roaming overworld patrols the player likes.
- **mwloadout 1.1.0**: loadout screen, attachment editor (a gunsmith), customization, killstreak select/radial, killstreak HUD.
- Guns: TACZ 1.1.8 + many gun packs, Superb Warfare 0.8.9.2, MineOps, Fibers, DeltaForce. Blood: hematic, goreandmore_redux, betterbloodoverlay. Voice: voicechat, gd656frontvoice. HUD bits: killfeed, tacz_hitmarker, tacz_presence, mwloadout, codpattern.
- No shader packs and no maps are shipped.

## Why this branch exists
The player wants the pack to feel like Call of Duty / COD Mobile from the first screen: a "Shooter Pack" button on the Minecraft title screen opening a custom FPS-style hub, friends and easy joining (Bedrock-like, no IP typing), matchmaking with bots filling empty slots, private matches, smart bots, all favourite modes, Warzone-style battle royale and Resurgence with gulag, loadouts and gunsmith, a training range, good free maps, a gritty-but-not-bodycam look.

## Rules for this branch
1. New mod `shooterhub` in `modes/`; talk to CodModes / CodArmor / TACZ by reflection or soft links (like Shooter Core does). Patching third-party jars is allowed only through a script under `modes/tools/` (like `tools/patch` on `v21`), never by hand-edited binaries.
2. Keep it light: no heavy mods; check memory impact; default everything configurable.
3. Mobile first: big touch targets, no hover-only features, works with Zalith touch/mouse emulation.
4. Free, redistributable content only. Do not bundle maps whose authors forbid redistribution; link them instead (see RESEARCH.md).
5. Keep `PROGRESS.md` and `PLAN.md` current; commit small and often.
6. Never put tokens in files.
