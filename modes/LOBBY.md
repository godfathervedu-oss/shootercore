# Lobby and match system (shooterhub 0.7.0, chat 3)
Server side engine in `com.shooterlab.hub.lobby` (Lobby, LobbyConfig, MapRules, LobbyCommands, MatchScreen).
Modes: TDM, FFA, HARDPOINT. Search & Destroy and bot modes are NOT in this engine: use taczcsbot's Demolition / TDM / FFA (it owns the bots).

## Flow
OFF -> (/match on) WAITING -> enough players -> COUNTDOWN (20 s) -> LIVE (warm-up 10 s, then timer) -> ENDED (12 s, VICTORY/DEFEAT, scoreboard) -> map reset -> WAITING with the next mode of the rotation.
Server owns timers/scores; players see action bar + titles. Dead players spectate and respawn after the respawn delay at the spawn farthest from enemies. 3 s spawn protection, no friendly fire, no damage in lobby/warm-up.
Loadout: after every (re)spawn `/mwloadout equip <player>` is run (mwloadout has primary, secondary, melee, lethal, tactical, perks, gunsmith). Turn OFF "Require zone to equip" in the mwloadout admin screen or equip will refuse.

## Commands
Everyone: `/match join`, `/match leave`, `/match status`. Pause menu button MATCH does the same by touch.
Op: `/match on|off|start|stop|mode <tdm|ffa|hardpoint>|reload`
Per map (stand where you want it): `/match map setspawn red|blue|ffa`, `clearspawns <team>`, `setlobby`, `addhill <radius>`, `clearhills`, `modes tdm,hardpoint|all`, `rule <mode> <scoreLimit|timeLimit|respawn|maxPlayers|minPlayers|hillSeconds> <n>`, `info`.
No spawns set = world spawn is used (playable at once, but set real ones). No hill set = temporary hill at world spawn.

## Files
`config/shooterhub-lobby.json` global: warmup, lobbyCountdown, endScreen, autoRotate, autoJoin, rotation, per mode maxPlayers/minPlayers/scoreLimit/timeLimit/respawn/hillSeconds.
`config/shooterhub-maps/<map id>.json` per map: name, modes, lobby, red[], blue[], ffa[], hills[], rules{MODE:{...}} (0/missing = use global). Map id = world name without " [MATCH]".

## Not done (next)
Search & Destroy in this engine, bot fill (needs taczcsbot arenas per map: its modes own bot AI/population; ModePopulation counts per mode are 0..40, red+blue<=40), per-map spawns for the 10 converted maps (nobody has set them yet), end-of-match screen UI, voting.
