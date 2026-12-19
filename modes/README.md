# modes/ — Multiplayer, game modes, hub UI, bots (branch `modes`)

READ THIS FIRST, then `CONTEXT.md`, then `PLAN.md`. `RESEARCH.md` = facts found, `DESIGN.md` = detailed designs, `PROGRESS.md` = what is done / what to do next (update it after every push).

This folder is a SEPARATE Forge mod project (mod id `shooterhub`, jar `shooterhub-*.jar`) so it can never conflict with the movement work of Shooter Core on branch `v21`.
Nothing outside `modes/` and `.github/workflows/modes.yml` is touched on this branch.

Build = push to branch `modes`. GitHub Actions builds `modes/` and publishes release **`build-modes`** (jar + build.log). Nobody can run the game except the player.
Never write access tokens into any file.
