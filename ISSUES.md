# Issue log
Add an entry for every new problem: date (UTC), version it happened in, symptom, cause, fix, status.
Status: OPEN, FIXED-UNTESTED (built, not confirmed by player), CONFIRMED.

| # | Date | Found in | Issue | Cause / possible fix | Status |
|---|---|---|---|---|---|
| 1 | 12-16 | v18 | TaCZ guns never showed Epic Fight animations; jitter | epictaczcompat forced vanilla mode. Listener unregistered (v19) | FIXED-UNTESTED |
| 2 | 12-16 | v18 | TPS aim went FPS and never returned | AimCamera erased saved view same tick (v19) | FIXED-UNTESTED |
| 3 | 12-16 | v18 | Slide / prone jitter | forced pose, no crawl-enter in slide (v19) | CONFIRMED |
| 4 | 12-16 | v18 | Third person arms in FPS (revolver) | non-TaCZ guns stayed in battle mode (v19) | FIXED-UNTESTED |
| 5 | 12-17 | v20 | TPS sprint loops a tiny piece of the run clip | addLivingAnimation called every tick | OPEN |
| 6 | 12-17 | v20 | Camera shaking / falling | not confirmed, see PLAN.md 2.3 | OPEN |
| 7 | 12-17 | v20 | Gun FPS 10-15 | not profiled, see PLAN.md 2.5 | OPEN |
| 8 | 12-17 | v20 | Effects differ between gun packs | TaCZ add-ons do not touch Superb Warfare | OPEN |
| 9 | 12-17 | touchhud 1.0.0 | Touch HUD blocks the mouse | cancels all mouse input while socket connected | OPEN |
| 10 | 12-17 | v19 | Another chat replaced `main` | keep lines on separate branches | OPEN (player decides) |
