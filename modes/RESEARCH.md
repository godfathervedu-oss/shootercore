# Research log (Dec 2026). Verified = seen in jars/code. Reported = from web pages, not tested.

## 1. Correction of earlier assumptions
- Vehicles are NOT removed (ashvehicle, doggiesnewvehicle).
- Search-and-destroy style already exists: taczcsbot `Demolition` mode (C4, bomb sites, rounds). Gun-game-like progression: taczcsbot `Evolution`. Bots with difficulty: taczcsbot. Gunsmith/attachment editor: mwloadout. Battle royale base: CodModes WARZONE.
- So this branch mostly UNIFIES, HUBS and EXTENDS (matchmaking, bot fill, Hardpoint, Resurgence, gulag, zones), it does not start from zero. Two match systems (CodModes, taczcsbot) both want to own the server state: taczcsbot refuses to start Demolition while its TDM runs. Integration is the main technical risk. See DESIGN.md section 1.

## 2. Maps (free; Reported). Maps cannot be fetched by the AI sandbox (network allow-list); the player downloads them, or a GitHub Actions job fetches those hosted on Modrinth/GitHub.
| Map | Source | Notes |
|---|---|---|
| Nuketown | planetminecraft.com/project/call-of-duty-nuketown-fully-functional-playable-in-vanilla-minecraft ; minecraftmaps.com/48346-call-of-duty-nuketown | by Mewok + David_Mason; modes are command blocks (we only need the world); 9minecraft lists 1.20.1 |
| Modern Nuketown | curseforge.com/minecraft/worlds/modern-nuketown | 2021 world |
| Shipment | planetminecraft.com/project/shipment-cod4-complete-pvp-map/ | 1:1 rebuild, built for 1.16 -> needs upgrade to 1.20.1 |
| Raid | modbay.org/maps/4635-raid-call-of-duty.html | BEDROCK only (Acuvic). Convert to Java with Chunker (free), untested |
| Rust | mcpedl.com/dust-map/ ("Dust", Rust inspired) | Bedrock only. No Java Rust found |
| Dust II (CS) | curseforge.com/minecraft/worlds/dusttwo | Java 1.20.1. Author says: NO unauthorized redistribution |
| Mirage (CS2) | curseforge.com/minecraft/worlds/the-mirage | experimental |
| COD map list | modrinth.com/project/1wYMxTUH ("Call of Duty in Minecraft" pack) | links Hijacked, Summit, Overflow, Nuketown |
| Big island | none good found. WWIII Conquest Map (curseforge.com/minecraft/worlds/wwiii-conquest-map, early alpha, TACZ 1.1.8), Evacuation Island (9minecraft) | player supplies BR maps later; mode must be map-agnostic |
Licence: do NOT put third-party maps in this repo or in a public release unless the author allows it. Personal testing is fine.

## 3. Friends and joining (Forge 1.20.1 options found; Reported, none tested on Zalith/Android)
| Mod | What | Notes |
|---|---|---|
| World Host (Gaming32, MIT) 0.4.12 Forge 1.20.1 | host singleplayer world, friends join, no port forwarding | open source, can restrict to friends |
| LAN+ (curseforge.com/minecraft/mc-mods/lan) | friends list on main menu, invites, join code, built-in relay, host access control | uses backend `backend.lanplus.dev` (third party, URL configurable) |
| e4all | tunnel for Open-to-LAN, page says it also supports Android | address copy/paste |
| CinderLink | friends list, no addresses | version support not checked |
| Friends List Backport | Mojang's official friends list backported | early development |
| Tailscale / ZeroTier | virtual LAN, 100 / 25 free devices | direct P2P when NAT allows, relay otherwise (mobile CGNAT is often relay) |
| playit.gg | free tunnel, Minecraft Java free | relay adds roughly 10-50 ms |
**Decision (see PLAN P2):** ONE in-game Friends/Join screen in `shooterhub` that talks to a `ConnectProvider` interface. Provider 1 = World Host, provider 2 = LAN+, provider 3 = manual address (playit/Tailscale/e4all). The player tests providers in that order on Zalith and we keep the first that works. Everyone in a match needs the identical pack.
A real dedicated server (PC or free cloud VM near India) gives best latency and is needed for true matchmaking; not verified which free VM tiers exist now.

## 4. Downed / revive
CodArmor already has knockout, revive, self-revive. Public alternatives exist (Down But Not Out, MIT, server-side, 1.20.1; Last Stand DBNO with TACZ whitelist) but we should NOT add them: they would conflict.

## 5. Battle royale references
- CodModes WARZONE (in the pack) = base. Its zone config: first zone delay 60 s, shrink 60 s, shrink 45 %, gas damage 2.0, final zone size 15 blocks.
- Public references: Openworld BattleRoyale (CBR, Forge 1.20.1, loot entries), Combat Zone (arena mgmt, TDM, GunGame), modpack Block Ops - All Out Warfare (1.20.1 Forge, 790 MB, for ideas only).

## 6. Memory and performance facts
Screenshots from v15: 9.3-9.5 of 10.85 GB used, 20-28 FPS. `LAG_SUSPECTS.md` on `v21` lists suspect mods; another chat handles that. Keep this branch light: no heavy models/textures in `shooterhub`.

## 7. Open questions (answer by reading jars or asking the player)
1. Does CodModes allow bots to be inserted into its teams (TeamManager)? 2. Can taczcsbot's BotEntity be spawned and assigned to a CodModes team? 3. Can bots be driven through CodArmor movement actions (slide, dive, prone)? 4. Which connect provider works on Zalith? 5. Do CodModes or CodArmor read the match from a world file that a map must contain?
