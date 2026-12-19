# Issue log
Add an entry for every new problem: date (UTC), version it happened in, symptom, cause, fix, status.
Status: OPEN, FIXED-UNTESTED (built, not confirmed by player), CONFIRMED.

| # | Date | Found in | Issue | Cause / possible fix | Status |
|---|---|---|---|---|---|
| 1 | 12-16 | v18 | TaCZ guns never showed Epic Fight animations; jitter | epictaczcompat forced vanilla mode. Listener unregistered (v19) | FIXED-UNTESTED |
| 2 | 12-16 | v18 | TPS aim went FPS and never returned | AimCamera erased saved view same tick (v19) | FIXED-UNTESTED |
| 3 | 12-16 | v18 | Slide / prone jitter | forced pose, no crawl-enter in slide (v19) | CONFIRMED |
| 4 | 12-16 | v18 | Third person arms in FPS (revolver) | non-TaCZ guns stayed in battle mode (v19) | FIXED-UNTESTED |
| 5 | 12-17 | v20 | TPS sprint loops a tiny piece of the run clip | addLivingAnimation called every tick. v21 removes that code; R run now chosen by patched EPM (tools/patch) | FIXED-UNTESTED |
| 6 | 12-17 | v20 | Camera shaking / falling | not confirmed (PLAN.md 2.3). v21: loop fixed, shake cooldown; use /scdebug to record | OPEN |
| 7 | 12-17 | v20 | Gun FPS 10-15 | not profiled (PLAN.md 2.5). v21 overlay shows FPS + held item. Next: spark profiler or bisect. No mod removed | OPEN |
| 8 | 12-17 | v20 | Effects differ between gun packs | TaCZ add-ons do not touch Superb Warfare. v21 has a settings panel only; no shared effect layer yet | OPEN |
| 9 | 12-17 | touchhud 1.0.0 | Touch HUD blocks the mouse | fixed in touchhud 1.0.1: ignored only while the screen is touched | FIXED-UNTESTED |
| 10 | 12-17 | v19 | Another chat replaced `main` | keep lines on separate branches | OPEN (player decides) |
| 11 | 12-17 | v21 | Shift-hold sprint still lives in Shooter Core `SprintController`, not patched into CodArmor | works today, left alone. Move only if it misbehaves | OPEN |
| 12 | 12-17 | v21 | Effects panel only reaches mods with Forge configs; some values need a restart | patch mods that have no option | OPEN |
| 13 | 12-17 | v21 | Patched EPM / ParCool jars never run in game | on a mod-loading crash restore the original jars and read latest.log | OPEN |
| 14 | 12-18 | v21 | Player model jitters / "falls" a bit in TPS, camera roll | CodArmor `MovementAnimation` (onRenderPlayerPre/Post, onCameraAngles, onComputeFov) tilts, sinks and rolls the model/camera in third person too; vanilla view bobbing also runs in TPS. v22: `CodGuard` patch (first person + parachute only), `CameraSplit` | FIXED-UNTESTED |
| 15 | 12-18 | v21 | TPS parachute arms go inward | `hang_down` clip has elbows 0.14 inside the shoulders (FK check). v22: `tools/patch/widen_arms.py` leans the upper arms 28 deg outward. Also changes ledge hanging a bit | FIXED-UNTESTED |
| 16 | 12-18 | v21 | Double tapping W still sprinted | v22: sprint without Shift is cancelled; config `sprintToggleMode` (default tap on / tap off, false = hold) | FIXED-UNTESTED |
| 17 | 12-18 | v21 | Slide short; run lost after slide | v22: faster start (0.52-0.88), decay 0.94, 36 ticks; running before a slide = running after | FIXED-UNTESTED |
| 18 | 12-18 | v22 | CodArmor visuals in third person are now cut, CodArmor TPS FOV modifier too | if the parachute loses its tilt look at `CodGuard` (state 7/8 are exempt) | OPEN (watch) |
| 19 | 12-18 | v22 | 2nd Shift click / double click: FOV very high, no run animation | two sprint kinds: CodArmor only starts tactical sprint once per sprint (`tacNeedsReset`) and needs 25 energy, otherwise vanilla sprint (high FOV, no R run). v23: CodArmor's auto-start patched out; `SprintController` starts/stops its engine; (v24 corrected: double W stays a NORMAL sprint with the normal run; only Shift is the tactical sprint) | FIXED-UNTESTED |
| 20 | 12-18 | v23 | v22/v23 treated every sprint as tactical and killed double W; player wants two sprints | v24: two separate sprints (see CONTEXT.md) | FIXED-UNTESTED |
| 21 | 12-18 | v24 | No FPS tactical sprint hand animation, no bar, no FOV change (player removed Double Time) | v25 `TacSprint`: bar, +30% FOV both views, high-ready pose from Double Time constants | FIXED-UNTESTED |
| 22 | 12-18 | v24 | Slide / prone / dive jitter, also in FPS and for other players | unknown. Hypotheses: forced pose vs server pose (others see standing), ParCool crawl + EPM clips, camera mixins (see LAG_SUSPECTS.md). Need /scdebug recording | OPEN |
| 23 | 12-18 | v25 | (superseded by 24) Pose may differ from Double Time's (its spring rig is not ported, only a light sway) | tune `highReady*` in config | OPEN |
| 24 | 12-18 | v25 | FPS tac sprint pose throws the gun/arms across the screen (all guns) | rotated around camera with Double Time values. v26 pivot at the gun, small angles | FIXED-UNTESTED |
| 25 | 12-19 | v26 | FPS hand pose not the original (rotated by hand) | v27: Double Time rig ported 1:1 | FIXED-UNTESTED |
| 26 | 12-19 | v26 | After slide/dive/jump-cancel run state lost | v27 plain run restored | FIXED-UNTESTED |
| 27 | 12-19 | v26 | Attachments applied by themselves | TaCZ Rooms auto reapply gated, `/recommended` + Z button | FIXED-UNTESTED |
| 28 | 12-19 | v26 | Inventory opening randomly with touch | system buttons now fire on finger-up only; cause not reproduced (could also be the launcher's own E button) | OPEN (watch) |
| 29 | 12-19 | v27 | FPS culprit mods unknown | `/scperf auto` collects evidence; send `logs/scperf.txt` | OPEN |
| 30 | 12-19 | v27 | Hands not free, gun clipped / far forward, looked like a sped up run | TaCZ run anim and TaCZ left hand were not handled (see v28). Patched | FIXED-UNTESTED |
| 31 | 12-19 | v27 | Touch: inventory still opens by itself; UI not good | not fixed in v28 (player asked to finish movement first) | OPEN |
| 32 | 12-19 | v28 | TaCZ failed to load (MixinTransformerError) | v28 TaCZ patch conflicted with tacz-tweaks / taczadditions mixins. Reverted to original TaCZ jar. Hands/left-hand fix needs a non-conflicting method | OPEN |
| 33 | 12-19 | v28 | Slide/prone camera "drops" repeatedly, first and third person | pose flapping (ParCool vs forced pose). v29 pose owner each frame | FIXED-UNTESTED |
| 34 | 12-19 | v28 | Slide too slow and brakes at once | v29 faster, holds speed 55% then brakes, tunable | FIXED-UNTESTED |
| 35 | 12-19 | v28 | Tac sprint hands unchanged (TaCZ run pose + left hand) | v29 optional Mixins in Shooter Core | FIXED-UNTESTED |
