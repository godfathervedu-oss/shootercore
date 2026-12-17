# Final plan: movement and gunplay (handover guide)

Pack: Forge 1.20.1, played on Android (Zalith Launcher, Snapdragon 8 Elite). Written 17 Dec 2026.
Status: **plan only**. Nothing below is implemented yet. Nobody but the player can run the game.

## 0. State of the code
- Repo: `godfathervedu-oss/shootercore`. Ask the player for access. Never write a token into a file.
- Branch `v20`: newest of this line (v18, v19, v20). Release `build-v20`.
- Branch `main`: another chat's v18 / v18b, which replaced this line's v18 / v19. **Do not force-push either. Ask the player which jar is installed.**
- Branch `touchhud`: standalone touch HUD mod. Release `touchhud`.
- Build: GitHub Actions (Java 17, Gradle 8.1.1).
- Own source: `src/main/java/com/shooterlab/core/client/` (TpsSprint, MotionBridge, StanceController, AimCamera, CameraController, FovHandler, ModeController, ParachuteView, DiveVisual).

## 1. What the player wants
1. TPS tactical sprint: **hold Shift**, shows the ParCool "R run" animation every time, never overwritten.
2. Changes made **inside the tactical sprint / Epic Fight mods**, not layered on top by Shooter Core.
3. CodArmor's widening and speed values. FPS stays as it is now.
4. ParCool fast run never triggers on its own. R is only reload, for every gun, also during inspect.
5. No continuous camera shake or "falling". A small shake on landing only.
6. TPS parachute arms as good as FPS.
7. Effects behave the same on all gun packs. Keep the muzzle flash.
8. An in-game panel to tune / enable / disable each mod's effects (the player wrote "gore editor"; confirm whether they mean gore, or a general effects editor). Disable, don't delete.
9. TaCZ and some other guns: 10-15 FPS. Other items: 30-40. Find the cause and remove it.
10. Later: touch HUD fix (it blocks the mouse), CoD Mobile style UI, optimisation.

Confirmed by the player as fixed: slide and prone jitter. Don't rework those.

## 2. Findings

### 2.1 Run animation loops a tiny segment (CONFIRMED in bytecode, bug in v20)
`TpsSprint.install()` calls `ClientAnimator.addLivingAnimation()` on every motion update. When that motion is already playing (and the entity is not in an action), this method calls `Layer.playLivingAnimation` again. The clip restarts each tick.
Rule: register an animation once; never call it per tick.

### 2.2 Why animations get overwritten (from code)
Several writers compete for the body and arm motion: Epic Fight's default chooser, ParCool/Epic ParCool events, Epic ParCool Momentum (`NaturalSprinterFastRunHandler`, `CrawlAnimationHandler`), gun capabilities (composite arm layer), and Shooter Core's `MotionBridge`. Winning by listener priority is fragile. Each state needs **one owner**.

### 2.3 Camera shake / falling (NOT confirmed)
Mods with camera or game-renderer mixins: Epic Fight, SHOOTER_UNIFIED, ShoulderSurfing, Superb Warfare, visceral (`CameraLeanMixin`, `EfCameraMixin`), doggiesnewvehicle (shake), feimamovemod (peek). TaCZ add-ons with camera hooks: tacz-tweaks, taczadditions, taczpolish. Shooter Core adds forced SWIMMING pose, shake and roll.
Hypotheses, in order: (a) a head-following camera reacting to the restarting clip of 2.1; (b) forced pose left on after an early return in `StanceController`; (c) `ParachuteView` landing shake re-firing while `onGround` flickers; (d) two camera mods stacking.

### 2.4 Effects differ between guns (from mod metadata and mixin lists)
taczpolish, tacz-tweaks, taczadditions, taczaddon and tacz_presence are TaCZ add-ons. Superb Warfare has its own renderer and effects. So a TaCZ effect mod does nothing for SBW guns.

### 2.5 Gun FPS (suspects only, NOT profiled)
Render hooks around guns: TaCZ itself (bedrock gun models), taczaddon (`AnimateGeoItemRendererMixin`), taczadditions (gun model, laser), taczpolish, tacz-tweaks, tacz_presence, visceral (item renderer mixins), modernfix, moonlight, Oculus.
MineOps gunpack ships textures up to 4096x4096.

## 3. The rewrite

### Phase 1: see the truth (do this first)
Add a debug overlay, toggled by a command: body motion, arm motion, playing animation + its time, tac sprint flag, pose, camera type, camera roll/pitch source, FPS, held gun id. Log each change of motion or camera with the caller.
Why: every failed version so far guessed. A screen recording with this overlay answers 2.1-2.3 directly.
Also launch once with `-Dmixin.debug.export=true` to see which camera mixins really apply.

### Phase 2: one tactical sprint, inside the original mods
Decompile with Vineflower to read; patch bytecode with ASM (jars are SRG-mapped, so full recompiling is risky). Keep original jars, and keep every patch as a re-runnable script in the repo.

1. **CodArmor** `client.MovementController` (state owner): start tac sprint while Shift is held and moving forward, stop on release. Expose one boolean `tacSprinting`. Speed values unchanged.
2. **Epic ParCool Momentum** (inside SHOOTER_UNIFIED) `NaturalSprinterFastRunHandler` (animation owner): in third person, when `tacSprinting`, set motion FAST_RUN and make `isParCoolFastRunDoing` return true. This reuses the mod's own weapon-based "R run" choice and its own install logic. Read `chooseFastRunAnimation` fully before patching: find where it installs and clears, and keep install-once behaviour.
3. **ParCool** `FastRun`: `canStart` / `canContinue` return false, so the real action (speed, stamina, R key) never runs. Verify step 2 does not depend on it.
4. **Arms:** during tac sprint and TPS parachute, the composite layer is empty unless reloading or shooting. Put this next to the owner in step 2.
5. **Delete from Shooter Core:** `TpsSprint` animation code, `MotionBridge` FAST_RUN and composite handlers, ParCool FastRun cancel listener, `SprintController` parts that duplicate step 1.
6. **FOV:** keep one place for TPS FOV (`FovHandler`, widen 1.2). FPS untouched.

Test: hold Shift 20 s in TPS with a TaCZ gun, an SBW gun, empty hand. Animation must play smoothly and stop the moment Shift is released. Reload during sprint. Switch guns during sprint. F5 during sprint.

### Phase 3: camera
Pick one owner per value (position: ShoulderSurfing; FOV and roll: Shooter Core). Using the overlay, turn off the others in their configs one by one; patch only what has no config. Clear forced pose on every exit path (death, world change, screen open, vehicle). Landing shake: once per fall, with a cooldown.
Test: stand still 30 s, walk up stairs and slopes, slide, prone, dive, parachute. No movement unless you cause it.

### Phase 4: gun FPS
Measure in one spot, same view, 30 s each: empty hand, default TaCZ gun, MineOps gun, Fibers gun, SBW gun.
1. Shaders off (Oculus). Retest.
2. Install the **spark** profiler on the client and profile while holding the slow gun. This should name the mod.
3. If no spark: move jars out in halves (bisect). Start with taczpolish, taczadditions, tacz_presence, taczaddon, tacz-tweaks, visceral. Move dependants together; back up the world.
4. If TaCZ alone is still slow: it is TaCZ's model rendering. Try downscaling 4096 textures to 1024, lower-detail packs, and test TaCZ:Accel (a performance add-on; it may not help on Android's GL layer, and needs Quantified API).
Remove or disable only the mod that the numbers point to. Never remove whatever draws the muzzle flash; find that first.

### Phase 5: effects panel
One screen listing each effect source (gore, blood overlay, particles, shake, bullet holes, shells, tracers, hit marker, muzzle flash) with a toggle and slider. It writes each mod's **own** config and applies live where possible; where a mod has no option, patch in an early return tied to the panel's setting. For "same effect on every gun", hook both TaCZ's and SBW's fire events into one shared effect layer. List every mod's config file before designing the screen.

### Phase 6: later
Touch HUD: it cancels all mouse input whenever the launcher socket is connected. Cancel only while a finger is actually down, and add an off switch. Then CoD Mobile style UI.

## 4. Rules for whoever continues
- One phase per release. Test before the next.
- Say what is confirmed and what is a guess.
- A successful build is not proof that it works in game.
- Don't remove mods without profiler or bisect evidence.
- Ask for `latest.log` plus a short recording with the overlay on.
