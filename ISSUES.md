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
