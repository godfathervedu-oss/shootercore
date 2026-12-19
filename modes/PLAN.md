# Master plan for branch `modes` (status: [ ] todo, [~] in progress, [x] done)

Principle: reuse what the pack already has (CodModes, CodArmor, taczcsbot, mwloadout, simpleenemymod), add ONE shared front end and the missing logic. Details in DESIGN.md.

## P0 Docs and CI
- [x] branch `modes`, docs, CI workflow `modes.yml` -> release `build-modes`

## P1 Hub UI (client only, light)
- [x] (compiles, untested in game) Title screen button "SHOOTER PACK" -> `HubScreen` (flat FPS-style buttons, darkened panorama, player skin card, no vanilla button look)
- [x] (compiles, untested in game) Training Range launcher: opens a save whose name contains "training" or "range" (player supplies the map), else a clear message
- [ ] Multiplayer hub screen (Quick Play, Private Match, Friends, Server list, Host)
- [ ] Loadout button -> mwloadout / CodModes loadout screens (they only open in a world: open the range or lobby first)
- [ ] Settings button -> Shooter Settings
- [ ] Hub music/ambience, character 3D model (needs a dummy player entity), proper cinematic background (video-like pan, logo)

## P2 Friends and connecting (one place)
- [ ] `ConnectProvider` interface + `FriendsScreen` (friend list stored locally, online status where provider supports it, "Invite", "Join")
- [ ] Provider World Host, provider LAN+, provider manual address
- [ ] Player tests providers on Zalith, keep the working one as default
- [ ] Later: Supabase (free tier) for presence + matchmaking if no provider has a usable friends API

## P3 Lobby, matchmaking and bot fill
- [ ] Study CodModes `MatchManager`/`TeamManager` + taczcsbot `ModePopulation`/`BotRoster` (open questions in RESEARCH.md section 7)
- [ ] `LobbyManager`: capacity per mode, auto team split of real players, odd-count random side, fill with bots, handicap bots for the smaller team (DESIGN.md 2)
- [ ] Private match screen: team sizes, mode, map, rules, NO bots, at least 1 player per team
- [ ] Bot difficulty tiers exposed in the UI

## P4 Smart bots ("ShooterBots")
- [ ] Audit taczcsbot BotEntity and simpleenemymod goals in game: record what they really do (player says they only wander)
- [ ] Decide: extend taczcsbot bots through reflection/mixins, or own entity (DESIGN.md 3)
- [ ] Movement skills: slide, slide-cancel, prone, dolphin dive, jump shots, via CodArmor server `MovementManager`
- [ ] Tactics: cover, peeks, flanks, objective play, callouts (text first, then voice lines)

## P5 Modes
- [x] TDM, FFA, Capture Points (Domination), Warzone BR: exist in CodModes
- [x] Demolition (search-and-destroy style) exists in taczcsbot -> expose it in the hub, test
- [ ] Hardpoint (rotating zone) on top of CodModes capture points
- [ ] Gun Game (or expose taczcsbot Evolution)
- [ ] Unified scoreboard, kill feed, end-of-match screen across modes

## P6 Battle Royale and Resurgence (Warzone rules, map-agnostic first)
- [ ] Config-driven zone system: start radius editable, uneven moving circles, non-linear shrink (DESIGN.md 4)
- [ ] Insertion: plane/dragon or helicopter, free-fall, parachute (CodArmor), deploy anywhere
- [ ] Loot: ground loot spawners + crate tiers (reuse CodArmor `CrateLootRules`/`WarzoneCrates`), cash, armor plates, loadout drop
- [ ] Kill/revive: reuse CodArmor knockout; finishing moves; contracts (CodArmor bounty), buy station
- [ ] Gulag (1v1), redeploy, buy-back
- [ ] Resurgence: respawn rules until a late circle, deploy points
- [ ] Map import step when the player brings maps

## P7 Training range
- [ ] Map: player picks/brings one (RESEARCH.md section 2); we add target dummies (TACZ target entities if present), range config, bot drills, shooting lanes
- [ ] taczcsbot `Practice` mode as the engine for bot drills

## P8 Look, sound and HUD
- [ ] Gritty-but-not-bodycam grade (desaturation, vignette, film grain, light bloom off), hip-fire-only crosshair, armor plates replace regen, slower ADS option
- [ ] Sound pass (reverb, suppressed vs loud, impacts)
- [ ] FPS style minimap (CodModes has one; reskin), clean HUD (remove clutter mods the player dislikes)

## P9 Pack assembly
- [ ] Add `shooterhub` jar to the pack zip together with Shooter Core output; update README of the pack; test list for the player
