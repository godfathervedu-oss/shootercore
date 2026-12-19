# Designs (decisions marked DECISION; everything numeric is a config default, tune in game)

## 1. Integration of existing mods
- CodModes owns human multiplayer (lobby, teams, map vote, loadouts, BR). taczcsbot owns bots and Demolition. They cannot run a match at the same time.
- DECISION: `shooterhub` is the only place the player starts a match. It decides the engine per mode: TDM/FFA/Domination/BR via CodModes; Demolition/Practice via taczcsbot; Hardpoint, Resurgence, gulag by our code on top of CodModes. Bots for CodModes matches: reuse taczcsbot `BotEntity` if it can join a CodModes team (open question 2), otherwise own bot entity.
- Talk to mods by reflection and soft-dependency; wrap every call in try/catch like Shooter Core; if a mod is missing, hide its buttons.

## 2. Matchmaking, teams, bots
- Capacity per mode (config): TDM 6v6, Domination 6v6, Hardpoint 5v5, S&D 5v5, FFA 8, BR squads configurable.
- Real players assigned by alternating teams after a shuffle: 2 players = one per team; 3 players = random 2-1; the team with fewer real players gets the extra slots as bots.
- Bots fill every empty slot up to capacity. Handicap: a team that has fewer real players than the other gets its first 1-2 bots one tier above the match difficulty.
- Difficulty tiers: Recruit, Regular, Hardened, Veteran (map to taczcsbot Easy/Normal/Hard/Expert where reused).
- A player joining mid-match replaces a bot of the same team (bot removed). A leaving player is replaced by a bot.
- Private match: host sets mode, map, score/time limit, team sizes; bots OFF; at least 1 real player per team to start; host can move players between teams. Layout inspired by COD Mobile private rooms.
- Quick play without a backend = "host-based lobby" (the host's world). True public matchmaking needs a backend: later phase.

## 3. Smart bots
Perception: vision cone + line of sight with reaction delay, hearing (gunshots, footsteps, sprint), memory of last seen position (decays).
Decision: utility scoring each 5 ticks among: hold angle, peek, push, flank, rotate to objective, retreat to heal, reload behind cover, throw grenade, revive/guard, plant/defuse/capture.
Movement skills (bots must use the same rules as players): sprint, slide into cover, slide-cancel (slide then jump), dolphin dive when pressured at close range, prone to hold long lanes, jump-shot, strafe-peek. Implementation depends on CodArmor server `MovementManager`/`MovementActionPacket` (investigate, open question 3).
Shooting: via TACZ `IGunOperator` (aim, shoot, reload); aim model with reaction time, tracking error, recoil compensation per tier; burst control by weapon class.
Navigation: vanilla pathfinding plus waypoint graph from spawn markers, capture points, bomb sites; taczcsbot "learned traversal" if we reuse its bots.
Voice: text callouts first ("Contact", "Reloading", "Frag out", "Enemy down"), then short sound events; keep file sizes tiny.
Tiers: reaction 600/450/300/200 ms, aim error 6/4/2.5/1.2 degrees (config).

## 4. Warzone style zones
Stages in config: list of {radiusFraction, waitSeconds, shrinkSeconds, damagePerSecond}. Defaults (6 stages): 1.00 -> 0.62 -> 0.38 -> 0.22 -> 0.11 -> 0.04.
Next centre: random point inside the previous circle with distance from the old centre between 0 and 0.7*(Rprev-Rnext), so circles move and are not always central, never outside the previous circle.
Shrink curve: smoothstep with a short pause, faster in late stages; starts after the wait timer; the next circle is shown on the map during the wait.
Start radius editable in the mode config and by command (`/hub br radius <blocks>`); island centre = map marker block or the command position.
Gas damage grows per stage. Reuse CodModes `WarzoneZoneRenderer`/gas packets where possible instead of redoing visuals.

## 5. Resurgence and gulag (rules to tune)
Gulag (BR): the first time a player is killed before the late stage they go to a gulag arena, 1v1 against another fallen player (queue; odd player gets a bot or a free redeploy). Winner redeploys by parachute with the loadout; loser can be bought back at a buy station by a teammate until a stage.
Resurgence: smaller map or smaller circles; a dead player respawns after a timer at a deploy point (parachute or ground) while the late stage has not begun; once the late stage begins, no respawns.
Both reuse: CodArmor knockout (down state), contracts, shop and cash, plates, supply crates.

## 6. Loadouts and gunsmith
Use mwloadout (loadout screen, attachment editor, killstreak select) and CodModes loadout screens. The hub only links to them; the pending work is making them reachable outside a match (open in the range world) and saving presets per player.

## 7. Look
Light post effects only (no shaders needed): colour grading, vignette, grain; lower saturation, slightly cool shadows, warm highlights. Crosshair visible when not aiming and spread-based; hide the dot when aiming down sights. No bodycam bob. Stay between CoD arcade and milsim.
