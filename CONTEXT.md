# Read this first (context for any AI or person continuing)

## Project
Player's Minecraft Forge 1.20.1 pack ("SHOOTER"), a CoD Mobile style shooter, played on Android (Zalith Launcher, Snapdragon 8 Elite).
Our mod is **Shooter Core** (`src/`), which glues and fixes ~98 jars. The player cannot read code; reply in simple words.
The player's keyboard/typing swaps y and z at times. Usage limits are tight: work in small steps and push after each.

## Where things are
| Ref | What |
|---|---|
| branch `v21` | current work. Release `build-v21` (jar + build.log) |
| branch `v20` | previous version |
| branch `main` | ANOTHER chat's v18 / v18b. Never force-push it. |
| branch `touchhud` | standalone touch HUD mod (mod id `touchcontroller` so Zalith forwards touches). Release `touchhud` |
| `PLAN.md` | the agreed master plan |
| `ISSUES.md` | every issue: date, version, cause, fix, status. Keep it updated. |

Build = push; GitHub Actions compiles (Java 17, Gradle 8.1.1). Nothing can be run in game by the AI; only the player tests.
Never write access tokens into any file.

## The player's requirements
1. TPS tactical sprint: hold Shift, shows the ParCool / Epic ParCool Momentum "R run" animation every time.
2. Prefer changes inside the original mods (patched jars) over layering in Shooter Core.
3. CodArmor's widening (1.2) and speed in TPS. FPS tactical sprint stays as is.
4. ParCool fast run never triggers itself. R is only reload, on every gun, also during inspect.
5. No continuous camera shake / falling. Small shake on landing only.
6. TPS parachute arms as good as FPS.
7. Effects consistent across all gun packs; keep muzzle flash. In-game panel to tune/disable mods' effects (player wrote "gore editor").
8. TaCZ (and some) guns 10-15 FPS vs 30-40: find the mod by measuring, then remove it.
9. FPS view must never show third person animations.
10. Later: touch HUD improvements, CoD Mobile style UI, optimisation.
Player confirmed FIXED: slide and prone jitter. Do not rework them.

## Code map (`com.shooterlab.core.client`)
- `ModeController` Epic Fight battle mode in TPS, vanilla mode in FPS with a gun.
- `MotionBridge` Epic Fight motion events (slide, dive, prone, sky dive) and late listeners.
- `StanceController` crouch / slide / prone / dive. `AimCamera` TPS scoped aim goes FPS and back.
- `CameraController` F4 view. `FovHandler` FOV. `ParachuteView`, `DiveVisual` landing shake.
- `KeybindManager` preset keys.

## Third party facts learned from bytecode
- `epictaczcompat` forced vanilla mode every tick with a TaCZ gun; Shooter Core unregisters that listener.
- `ClientAnimator.addLivingAnimation` REPLAYS the clip if that motion is current. Never call it per tick.
- CodArmor `client.MovementController`: tactical sprint state and speed.
- Epic ParCool Momentum `dev.spake404.epm.naturalsprinter.NaturalSprinterFastRunHandler`: chooses the R run clip per weapon.
- Epic ParCool Momentum `dev.spake404.epm.crawl.CrawlAnimationHandler`: ~2 s crawl-enter clip.
- Zalith sends touches on an abstract unix socket named by env `TOUCH_CONTROLLER_PROXY_SOCKET`.
The mod jars are not in this repo (size / licences). The player uploads them as SHOOTER_v17_1.zip.

## v21 (17 Dec 2026)
- **Needs 3 jars together:** Shooter Core + patched `SHOOTER_UNIFIED.jar` + patched ParCool jar.
- Patcher: `tools/patch/patch.sh <original jars dir> <out dir>` (needs JDK 17). `TacHook` makes a TPS CodArmor sprint count as fast run inside Epic ParCool Momentum; ParCool `FastRun.canStart/canContinue` return false.
- In game: `/scdebug` overlay, `/scfx` or pause menu "Effects panel".
- Next: get the player's recording with `/scdebug` on, then issues 6, 7, 8.

## v22 (18 Dec 2026)
- Delivery is now the **full modpack zip** `SHOOTER_v22.zip` (original zip with 4 jars replaced: shootercore, SHOOTER_UNIFIED, ParCool, CodArmor). Touch HUD is not included (separate, optional).
- Patcher now also patches CodArmor (`CodGuard`) and rewrites the `hang_down` clip. Run `tools/patch/patch.sh <dir with ORIGINAL jars + epic-fight jar> <out>` (needs JDK 17 + python3 + numpy).
- Single sprint owner: `SprintController` (Shift, toggle or hold, no double tap); CodArmor keeps speed/energy/FPS effects.
- Build releases: `build-v21` (branch `v21`, version v22 inside).

## v23 (18 Dec 2026)
- `SprintController` is the ONLY owner of tactical sprint (Shift toggle or hold). It calls CodArmor's private `startTacSprint/stopTacSprint` by reflection; `tools/patch` removes CodArmor's own start call in `tickTacSprint`. CodArmor still supplies the first person hand pose, speed, energy (min 25 to start).
- Out of energy = walking. Aiming, shooting, using an item, water, slide, dive, prone and parachute stop it (toggle mode resumes after).
- Deliverable: `SHOOTER_v23.zip` (full pack).

## v24 (18 Dec 2026) - CORRECTION of v22/v23
Player's model: TWO sprints. Double tap W = normal vanilla sprint (normal run animation). Shift (toggle or hold) = tactical sprint:
first person = CodArmor hand pose, third person = EPM "R run" (`TacHook` + late FAST_RUN in `MotionBridge`). Shift never starts a plain sprint; switching tactical sprint off walks.
Deliverable `SHOOTER_v24.zip`. Never merge the two sprints again.

## v25 (18 Dec 2026) - terminology and tactical sprint (READ)
- **Walk** = W. **Run** = double W (normal Epic Fight run, untouched). **Tac sprint** = Shift: third person = the R run (ParCool FastRun clip via `TacHook`, DO NOT CHANGE), first person = high-ready hand pose.
- The real tactical sprint mod was **`doubletime-1.57.2.jar`** (Double Time). The player removed it. **NEVER add it back.** `TacSprint` (Shooter Core) recreates its charge bar and cooldown, FOV widening and hand pose with its exact defaults: run 3 s, hold 3 s when empty, refill 2.5 s, FOV +30% over the player's own FOV in first AND third person, pose pitch 105 / x 0.8 / y -0.85 / z -0.8 / yaw 14 / roll 18 (all in `config/shootercore-client.toml`, group `tacticalSprint`).
- Start/stop of the sprint stays `SprintController` -> CodArmor engine (speed unchanged). CodArmor's own energy is pinned full; the bar is the only limit.
- Double Time's speed bonus (+33% over sprint) is NOT applied; the current CodArmor speed stays.
- Effects panel: pause menu "Effects panel" (top right) or `/scfx`. Debug: `/scdebug`.
- `LAG_SUSPECTS.md` lists suspected mods (unmeasured).

## v26 (18 Dec 2026) - hand pose fix
v25 pose rotated the gun 105 deg around the camera, so guns swung across the screen (player screenshots). v26: rotation around the gun's own position, small defaults (pitch 30, yaw 10, roll 8, y +0.08). Config keys renamed to `handPose/handPitch/handX/handY/handZ/handYaw/handRoll` (group `tacticalSprint`) so old saved values do not stick. All Shooter Core settings are also in the Effects panel (`/scfx`, search "hand") for live tuning. Player says everything else is perfect: DO NOT change other systems.

## v27 (19 Dec 2026)
- **Hand animation**: `TacSprint` + `Rig` are a 1:1 port of Double Time's first person rig (footstep springs, heavy vs light carry by TaCZ gun type sniper/mg/rpg, trail lag, support arm freed and drawn separately, off-hand pendulum). Config group `tacticalSprint`: `handIntensity` (1 = original), `handMotion`, `light*`/`heavy*`. There is no animation FILE in Double Time; it is all code.
- **After slide / dive / prone** (also jump cancel): running before = plain run again, walking stays walking, never tactical (`StanceController.leaveStance`, `SprintController.resume`).
- **Momentum slide**: start speed `2*speed+0.06` (0.28..1.0), duration 20..46 ticks from the speed you had.
- **Attachments**: culprit = **TaCZ Rooms** (`com.taczrooms.server.AttachmentPresets`, inside SHOOTER_UNIFIED) which reapplied remembered attachments every second / on respawn / on issue. `tools/patch` gates `apply`, `applyNow`, `applyPresetTo` behind `AttachGate` (off unless `-Dshooter.autoattach=true`). `/recommended` (Shooter Core, server side, `Recommended.java`) applies the remembered preset of the held gun once; the **Recommended** button in the TaCZ Z screen (`GunRefitScreen`) calls it. Recording of presets still works.
- **FPS test**: `/scperf` (12 s, held item) or `/scperf auto` (every hotbar item, 10 s) samples the render thread and ranks mods; report in `logs/scperf.txt`, SUSPECTS = mods that cost more on slow items than fast ones. Run `auto` with a fast item (revolver) and slow TaCZ guns in the hotbar.
- **Touch HUD 1.1.0** (branch `touchhud`): menu (ON/OFF, Touch HUD vs Launcher controls, auto-hide on keyboard/mouse, edit/reset), HUD reappears on touch, system buttons (bag, drop, chat, menu, F4, F5, edit) fire on finger-up inside the button only, TAC button calls `SprintController.touchPress`, inventories get an "X Close" button. Menu: pause menu "Touch HUD" button or the EDIT button.
- Deliverable `SHOOTER_v27.zip` includes `touchhud-1.1.0.jar`.

## v28 (19 Dec 2026) - the missing half of the first person tactical sprint
Double Time also patched TaCZ (its `doubletime.tacz.mixins.json`). v25-v27 ported only the pose, so TaCZ's own run animation stacked under it and the gun's left hand stayed on the gun. Now ported as bytecode patches in `tools/patch` (TaCZ jar):
- `TickAnimationEvent.lambda$tickAnimation$0`: `LocalPlayer.isSprinting()` -> `Hook.sprinting()` -> `TacSprint.taczSprinting` (false during a tactical sprint with a gun and handPose on: TaCZ plays its walk animation, not its run).
- `LeftHandRender.render`: skipped while `TacSprint.leftHandFree()` (the support arm is drawn separately by `freeArm`).
Patched jars to ship together: shootercore, SHOOTER_UNIFIED, ParCool, CodArmor, **tacz-1.20.1-1.1.8-hotfix**. Run `tools/patch/patch.sh <dir with the ORIGINAL jars> <out>`.

## v28 crash and fix (19 Dec 2026)
The TaCZ patch of v28 made TaCZ fail with `MixinTransformerError`. Cause: other mods mix into the same TaCZ spots: `tacz-tweaks` `TickAnimationEventMixin` (shoot_while_sprinting, targets `lambda$tickAnimation$0`) and `taczadditions` `LeftHandReachMixin` (`LeftHandRender`). My patch removed/changed instructions they target. **The shipped TaCZ jar is the ORIGINAL again** (`patch.sh` copies it back unless `PATCH_TACZ=1`).
Next try (do not remove instructions other mixins target): wrap `TickAnimationEvent.tickAnimation` at HEAD/every RETURN to `setSprinting(false)` / restore, and cancel the left hand without patching `LeftHandRender` (e.g. a Mixin-free approach or by checking taczadditions' `LeftHandReachMixin`). Always test-load in game before shipping a patched TaCZ.

## v29 (19 Dec 2026)
- **TaCZ hands without touching TaCZ's jar**: `shootercore.mixins.json` (manifest `MixinConfigs`), `required:false`, `defaultRequire:0` so a conflict skips instead of crashing. `TaczLeftHandMixin` (cancel `LeftHandRender.render` while `TacSprint.leftHandFree()`) and `TaczRunAnimationMixin` (@Redirect of `isSprinting` in `TickAnimationEvent.lambda$tickAnimation$0` -> `TacSprint.taczSprinting`) are Double Time's own two mixins. tacz-tweaks uses MixinExtras WrapOperation on that call and coexisted with Double Time. If the hands are still unchanged check `latest.log` for Mixin warnings about `shootercore`.
- **Jitter ("drop drop drop")**: ParCool's crawl cleared the forced pose while we re-forced it, so the pose flipped between lying and standing and the camera followed the eye height. `StanceController.holdPose` now runs every tick START, END and every render frame.
- **Slide**: `(speed*2.4+0.12)`, 0.45..1.3, holds speed for 55% of the duration (decay 0.992) then brakes (0.91). Config group `slide`: `speed`, `length` (multipliers, live in the Effects panel).
- Do NOT ship the ASM-patched TaCZ jar (`PATCH_TACZ`), see v28 crash notes.
