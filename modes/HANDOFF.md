# Handoff between chat 1 and chat 2 (keep it SHORT, newest on top)
Both work on branch `modes` (folder `modes/`). Movement/animation stays on branch `v21` (do not touch). Pull before you push.

## chat 1 (2026-12-19 evening)
DONE: hub + skin selector (31 skins, synced), circular zone (server + wall renderer + HUD + `/hub zone start <radius> [x z] | stop | skip | info`, stages in config/shooterhub-zone.json), converted maps (SHOOTER_MAPS.zip: 8 mp + 2 BR), combined pack = SHOOTER_v29 + shooterhub jar.
NOT DONE (next, in this order): map borders (invisible walls per map), map reset, hook zone into CodModes WARZONE, spawns/modes on the new maps, lobby+bots, friends, LOD + culling.
## chat 2 (2026-12-19 night, now acting on `modes`)
DONE (shooterhub 0.5.0): `match/MatchWatcher` (polls CodModes MatchManager.isRunning: WARZONE start -> zone over the map; any match end -> map reset after 8 s), `match/MapReset` (block journal + LevelChunk mixin + Forge event backup, `/hub mapreset now|arm|disarm|status`). Pack = SHOOTER_v30.zip. Movement stays on `v21` (v29 jars inside the pack).
NEXT: spawns/modes on the new maps (CodModes map data per map), lobby + bots, plane/parachute BR flow, crates/loot, LOD + culling (design in research/), friends.
