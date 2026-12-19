# Minecraft v28 --- Rendering & Map Systems Research + Claude Implementation Prompt

**Research / prompt author: ChatGPT**\
**Prepared: 19 December 2026**\
**Target project:** Existing Minecraft modpack/project, currently at
v28\
**Target Minecraft versions requested:** 1.20.1 and 1.21.1\
**Target loaders requested:** Fabric and Forge\
**Important:** This is a research and implementation brief, not a claim
that the project has already been modified or compiled.

------------------------------------------------------------------------

# PART 1 --- Research findings (ChatGPT)

## 1. Main technical objective

The priority is to make the existing large custom maps load reliably and
render at very long distances without requiring every distant chunk to
remain full resolution.

The requested result is **not simply a larger vanilla render-distance
slider** and is **not Distant Horizons**. The desired system is a
custom, multi-level terrain LOD renderer:

-   LOD 0: normal full-detail chunks close to the player.
-   LOD 1: simplified terrain meshes at medium distance.
-   LOD 2: lower-detail terrain meshes farther away.
-   LOD 3: very low-detail terrain representations.
-   LOD 4: distant terrain silhouette / coarse terrain representation.
-   Smooth transitions, distance hysteresis and mesh caching to avoid
    visible popping.
-   Keep tall structures, bridges, towers, cliffs and skyline
    silhouettes represented correctly.
-   Use top-surface simplification only where safe; do not flatten
    buildings or remove important vertical geometry.
-   Generate/update LOD meshes asynchronously with bounded worker
    threads and memory budgets.
-   Do not force full-resolution chunk loading merely to show the
    distant map.

A custom LOD renderer is a substantial renderer-engine project. Treat it
as a separate module with a documented design, profiling and staged
implementation. Do not claim that a normal culling mod supplies
multi-level terrain LOD.

## 2. Mod research shortlist

The links below are official project pages. They are **candidate
dependencies / reference implementations**, not a guaranteed compatible
prebuilt stack. Claude must inspect the exact files for the exact
Minecraft version and loader before adding anything.

  ---------------------------------------------------------------------------------------------------------------------------
  Project           Official link                                            What it may help with  Important caveat
  ----------------- -------------------------------------------------------- ---------------------- -------------------------
  Entity Culling    https://modrinth.com/mod/entityculling                   Asynchronous           Client-side rendering
                                                                             visibility checks for  optimization; verify
                                                                             entities and block     exact build and mod
                                                                             entities hidden behind compatibility.
                                                                             walls/ceilings.        

  More Culling      https://modrinth.com/mod/moreculling                     Culling selected block Official Modrinth listing
                                                                             faces and other        currently shows Fabric,
                                                                             block-rendering cases. NeoForge and Quilt; do
                                                                                                    not assume Forge support.
                                                                                                    Requires Cloth Config.

  ImmediatelyFast   https://modrinth.com/mod/immediatelyfast                 Optimizes              Client-side; still test
                                                                             immediate-mode         with the current renderer
                                                                             rendering and batches  and UI mods.
                                                                             draw operations.       

  ModernFix         https://modrinth.com/mod/modernfix                       General performance,   Has
                                                                             memory-use             loader/version-specific
                                                                             improvements and bug   files. Do not mix files
                                                                             fixes.                 across loaders.

  FerriteCore       https://modrinth.com/mod/ferrite-core                    Reduces memory use.    Check the exact
                                                                                                    version/loader build and
                                                                                                    test large-map memory
                                                                                                    behaviour.

  Lithium           https://modrinth.com/mod/lithium                         Game-logic             Official project lists
                                                                             optimizations,         Fabric/NeoForge/Quilt; do
                                                                             including ticking and  not assume Forge support.
                                                                             other engine systems.  

  C2ME (Fabric)     https://modrinth.com/mod/c2me-fabric                     Parallel chunk         Fabric project;
                                                                             generation, I/O and    concurrency can expose
                                                                             loading.               mod incompatibilities.
                                                                                                    Test carefully and keep
                                                                                                    backups.

  Embeddium         https://www.curseforge.com/minecraft/mc-mods/embeddium   Sodium-derived         The project's supported
                                                                             renderer/performance   loader differs by
                                                                             foundation for         Minecraft release. Verify
                                                                             supported loaders.     exact 1.20.1 Forge and
                                                                                                    1.21.1 loader
                                                                                                    availability; do not
                                                                                                    assume a single jar works
                                                                                                    everywhere.

  Voxy              https://modrinth.com/mod/voxy                            A real terrain LOD     **Do not use as the
                                                                             renderer; useful as a  project's solution by
                                                                             technical reference.   default.** Its current
                                                                                                    official compatibility
                                                                                                    list does not list 1.20.1
                                                                                                    or 1.21.1; its
                                                                                                    description also
                                                                                                    specifies OpenGL 4.6 for
                                                                                                    extreme-distance
                                                                                                    rendering.

  Bobby             https://modrinth.com/mod/bobby                           Caches previously      Not a true multi-level
                                                                             received chunks to     LOD renderer; not a
                                                                             display beyond server  substitute for the
                                                                             view distance.         requested system.
  ---------------------------------------------------------------------------------------------------------------------------

### Suggested evaluation order

1.  Inspect the current v28 mod list and renderer before adding
    anything.
2.  Evaluate Entity Culling, ImmediatelyFast, ModernFix and FerriteCore
    as candidates.
3.  Evaluate More Culling only on a loader/version where its exact build
    is officially available.
4.  Evaluate Lithium and C2ME only on their supported loader builds; do
    not force them into Forge.
5.  Evaluate Embeddium only against the exact supported loader/version
    combination.
6.  Treat Voxy and Bobby as references / alternatives, not as the
    requested final LOD system.
7.  Add one candidate at a time to a test profile, launch, load the
    largest map, inspect logs, and benchmark before keeping it.

## 3. Mobile compatibility reality

The mobile requirement must be treated as a separate engineering target,
not a checkbox.

Minecraft Java on Android commonly depends on a launcher and graphics
translation layer. A renderer/mod that works on desktop OpenGL may fail,
render incorrectly, or perform poorly on a particular Android device.

Requirements for the mobile profile:

-   Do not assume desktop OpenGL features are available.
-   Detect available graphics capabilities at runtime.
-   Provide a conservative fallback renderer.
-   Use lower-complexity LOD meshes, fewer worker threads and a strict
    memory budget.
-   Allow users to lower LOD distance and mesh quality independently.
-   Avoid requiring OpenGL 4.6.
-   Test on an actual Android device and record launcher, renderer
    backend, GPU, RAM, game version and mod versions.
-   Do not advertise mobile support until the actual target device
    passes startup, map loading, movement, camera turning and
    sustained-play tests.

The LOD engine should be designed so the terrain data/mesh generation
layer is separate from the desktop and mobile rendering backends
wherever practical.

## 4. Culling requirements

Implement or integrate these as distinct systems:

-   **Frustum culling:** reject chunks/objects outside the camera
    frustum.
-   **Occlusion culling:** avoid drawing geometry proven hidden behind
    opaque geometry.
-   **Back-face / hidden-face culling:** avoid faces that cannot be
    seen.
-   **Entity and block-entity culling:** use a compatible implementation
    such as Entity Culling where appropriate.
-   **Distance/LOD selection:** select a suitable representation based
    on distance and quality settings.

Do not equate these systems. Do not use unsafe shortcuts that make
roofs, bridges, interiors, windows, foliage, transparent objects or tall
structures disappear. Add debug visualizations and per-system toggles so
failures can be diagnosed.

"Very aggressive" should mean efficient and configurable, not visually
incorrect. Include a safe mode and a way to disable each culling layer
independently.

## 5. Custom Warzone-style zone (visual/gameplay boundary only)

The requested zone must not look like Minecraft's square world border.

Design a custom circular or irregularly shaped battlefield boundary
with:

-   Smooth curved visual boundary.
-   Configurable starting and ending radius.
-   Configurable waiting phases and shrink durations.
-   Multiple phases and mode-specific presets.
-   A clear HUD/minimap indicator.
-   Server-authoritative zone state and synchronized client display.
-   Clear handling of players or objects outside the permitted play
    area.
-   No dependence on the vanilla square world-border visual.

The shape should be configurable. A circular zone is a good default;
support irregular/polygonal zones only if the existing architecture can
handle them robustly.

## 6. Map reset and match isolation

A completed match must not leave the next match with a damaged or
modified map.

Preferred architecture:

-   Keep a read-only, untouched master copy of each map.
-   Create a separate match instance/world copy for each match, or use a
    proven snapshot/restore mechanism.
-   Reset all mutable state: blocks, block entities, containers, loot
    state, doors, switches, temporary structures, entities, scheduled
    ticks and match-specific data.
-   Clear player-specific and match-specific state.
-   Ensure the reset completes before the next lobby can launch.
-   Make reset operations recoverable after a crash.
-   Do not rely only on manually reversing a list of changed blocks.
-   Test reset after normal completion, disconnects, server
    crash/restart and simultaneous match cleanup.
-   Never overwrite the only master map copy.

------------------------------------------------------------------------

# PART 2 --- Claude master implementation prompt

Copy everything in this section into Claude after supplying the current
v28 project files/repository and the original maps/skin archives if they
are not already present in its workspace.

## PROMPT START

You are continuing an existing Minecraft project/modpack that is
currently at **v28**. This is an incremental update, not a fresh
project.

**Research and technical brief prepared by ChatGPT (prompt author:
ChatGPT).** Use the research and official links in this document as
starting points. Verify current versions, loader support, dependencies,
licenses and compatibility yourself before adding any mod.

### Non-negotiable project rules

1.  Preserve the existing v28 project and all working features.
2.  The movement system is already completed. Do not redesign, replace
    or rewrite it. Only make the smallest integration changes if a new
    system genuinely requires them.
3.  Do not remove or replace tested maps.
4.  Do not blindly install every mod listed in the research. Check the
    actual project first.
5.  Do not mix Fabric, Forge or NeoForge jars, and do not assume a mod
    supports every target version.
6.  Do not invent successful tests. Report what was actually built,
    launched and tested.
7.  Keep backups before world conversion, migration, reset or
    destructive operations.
8.  Work toward these targets: Minecraft 1.20.1 and 1.21.1, Fabric and
    Forge where the required dependencies genuinely exist. If an exact
    combination is unsupported, document it rather than shipping a
    broken build.
9.  Do not stop after producing a plan. Implement the feasible work, run
    checks, fix errors and provide the completed deliverables.
10. Keep a changelog and a compatibility matrix.

### A. First inspect v28

Before changing anything:

-   Inspect the complete repository/project structure.
-   Identify the current Minecraft versions, loaders, mappings, Java
    versions and build tools.
-   Inventory all mods, libraries, datapacks, resource packs, configs,
    scripts and custom code.
-   Identify the existing map-loading, match lifecycle, UI, minimap,
    zone and skin-selection systems.
-   Identify which earlier requested features already exist and which
    are incomplete.
-   Inspect the current movement implementation and mark its
    files/interfaces as protected.
-   Locate the supplied skin PNGs and map archives. Do not assume they
    are present if they are not.
-   Create a baseline build and record existing warnings/errors.
-   Make a backup or branch before implementation.

Produce a short audit table: feature, current status, relevant files,
missing work, compatibility risk.

### B. Advanced custom multi-level LOD renderer

Build the requested LOD system as a dedicated, maintainable subsystem.
Do not use Distant Horizons as the solution. Do not substitute a
single-level distant terrain cache and call it multi-level LOD.

Required levels:

-   LOD 0: full detail nearby.
-   LOD 1: simplified medium-distance mesh.
-   LOD 2: lower-resolution distant mesh.
-   LOD 3: very low-resolution far terrain.
-   LOD 4: coarse far-field silhouette.

Requirements:

-   Smooth transitions and hysteresis between levels.
-   No obvious holes, flickering or popping during movement or camera
    rotation.
-   Background mesh generation with bounded worker threads.
-   Chunk/region cache and incremental invalidation when terrain
    changes.
-   Separate terrain data generation from rendering backends.
-   Memory and GPU budgets, configurable per device.
-   Preserve vertical structures, skyline, cliffs, bridges and important
    map silhouettes.
-   Use top-surface-only simplification only where safe; never flatten
    all distant geometry indiscriminately.
-   Correct handling of transparent blocks and materials.
-   A debug view that displays LOD levels, chunk bounds, mesh counts and
    generation state.
-   Settings for LOD distance, quality, update budget, cache size and
    mobile profile.
-   Graceful fallback if required graphics capabilities are unavailable.

Do not claim that all five levels are complete until they are actually
rendered and tested. If implementation must be staged, deliver a working
first stage and clearly identify remaining work.

### C. Aggressive but correct visibility optimization

Implement or integrate:

-   Camera-frustum culling.
-   Occlusion culling for geometry proven hidden behind opaque surfaces.
-   Hidden block-face/back-face culling where correct.
-   Entity and block-entity visibility culling.
-   Distance-based LOD selection.
-   Chunk rebuild/update prioritization.

Requirements:

-   Separate toggles for each culling system.
-   Debug overlays for visible/culled chunks and entities.
-   Safe handling of glass, leaves, water, particles, signs, block
    entities, interiors, bridges and tall structures.
-   No disappearing map sections when the camera moves.
-   No culling based only on the player's forward direction if an object
    may still be visible at the edge of the field of view.
-   Benchmark before/after with identical camera positions and settings.

Evaluate the official candidates in the research section, but only use
exact supported builds. Entity Culling, More Culling, ImmediatelyFast,
ModernFix, FerriteCore, Lithium, C2ME and Embeddium are candidates, not
a mandatory combined stack.

### D. Android/mobile rendering profile

Create a separate mobile-safe profile:

-   Avoid mandatory OpenGL 4.6 features.
-   Detect graphics capabilities and select a compatible path.
-   Lower LOD mesh complexity and cache/memory budgets on mobile.
-   Limit worker threads to avoid overheating and memory pressure.
-   Provide a safe fallback if a renderer feature is unsupported.
-   Keep desktop and mobile settings separate.
-   Test on an actual Android device if hardware access is available.
    Otherwise mark mobile validation as NOT TESTED.
-   Record launcher, renderer backend, GPU, RAM, Java runtime and exact
    mod versions in the test report.

Do not promise an enormous render distance on every phone. Make the
system adaptive and stable first.

### E. Map loading and map package

Preserve the already-tested maps and repair the loading pipeline:

-   Verify map dimensions, world format, region files, dimensions,
    datapacks and required assets.
-   Validate spawn coordinates and playable bounds.
-   Prevent missing chunks, void gaps, partial loading and incorrect
    spawn placement.
-   Prewarm/load critical spawn and play areas without forcing the
    entire map into memory.
-   Add progress and error reporting.
-   Keep the requested map organization:
    -   `maps/Call of Duty Maps/Multiplayer/`
    -   `maps/Call of Duty Maps/BR/`
-   Multiplayer selection should contain only the requested maps: Raid,
    Rust, Shipment, Summit, Nuketown, Vacant, Terminal and Killhouse.
-   Keep BR maps separate and use the suitable larger supplied map for
    the larger mode where appropriate.
-   Do not silently discard maps or convert originals in place. Preserve
    originals and produce converted copies.
-   Verify the exact 1.20.1 and 1.21.1 compatibility separately.

### F. Custom zone system

Replace the square Minecraft-style boundary presentation with a custom
curved battlefield zone.

-   Circular default shape with optional irregular boundary support if
    feasible.
-   Smooth visual edge and configurable radius.
-   Multiple shrink phases, waiting periods and durations.
-   Separate presets for the supported match modes.
-   Server-authoritative state; clients only render synchronized state.
-   Minimap and HUD indicator.
-   Clear, configurable outside-zone handling.
-   Boundary must align with actual map coordinates and must not allow
    leaving the playable area through map-edge gaps.
-   Test on maps of different sizes and aspect ratios.

### G. Match cleanup and map reset

At the end of every match, restore the map for the next match.

Preferred design: immutable master map plus isolated match
copies/instances.

Reset all mutable world and match state, including changed blocks, block
entities, containers, doors, switches, temporary structures, loot state,
entities, scheduled ticks and match-specific data.

Requirements:

-   No changes leak from one match to another.
-   Cleanup is safe after disconnects, crashes and server restarts.
-   Do not allow a new match to start until reset is complete.
-   Protect the master map from accidental modification.
-   Test normal end, forced end, crash recovery and repeated consecutive
    matches.

### H. Skin selector and loadout cosmetics

-   Import the supplied skin PNG files.
-   Inventory every file and identify duplicates, malformed images and
    unusual filenames.
-   Rename unclear military/soldier skin filenames with neutral,
    descriptive display names; preserve original filenames in a mapping
    file.
-   Add a skin selector to the existing Loadout UI.
-   Show a preview, selected state and persistent selection.
-   Ensure skins render correctly in the intended player model format.
-   Do not overwrite or delete source PNGs.

### I. Existing gameplay/UI integration checklist

Audit and preserve or complete the safe existing project systems:

-   Map selection and map-specific configuration.
-   Multiplayer LAN integration already present in the project.
-   Spawn configuration and spawn validation.
-   Match timer and match lifecycle.
-   Kill feed / event feed and score display if already part of the
    project.
-   Minimap integration and zone display.
-   Respawn/rejoin state where already implemented.
-   UI consistency across game modes.
-   Match-end transition and map-reset sequence.
-   Loadout cosmetics and saved preferences.

Do not break the completed movement system while connecting these
features.

### J. Build matrix, tests and final deliverables

Build and test each supported combination separately:

-   Minecraft 1.20.1 Fabric.
-   Minecraft 1.20.1 Forge.
-   Minecraft 1.21.1 Fabric.
-   Minecraft 1.21.1 Forge.

If a combination is unsupported by a required dependency, do not fake
compatibility. Document the blocker and offer a supported alternative
only if it preserves the project's requirements.

For every build:

-   Dependency and duplicate-mod validation.
-   Clean compile/build.
-   Startup test.
-   Map load test on at least one small and one large map.
-   Long-distance terrain/LOD test.
-   Camera-turn and fast-movement test.
-   Occlusion/frustum culling correctness test.
-   Zone synchronization test.
-   Match cleanup/reset test across consecutive matches.
-   Skin selection and persistence test.
-   LAN/multiplayer smoke test where the environment permits.
-   Crash-log review.

Final deliverables:

1.  Updated source project.
2.  Separate build outputs for each genuinely supported version/loader
    combination.
3.  Final mod/dependency list with exact versions and official source
    links.
4.  Map package and conversion report.
5.  Skin inventory and display-name mapping.
6.  Configuration files and sensible default settings.
7.  Changelog.
8.  Compatibility matrix.
9.  Test report separating PASS, FAIL, BLOCKED and NOT TESTED.
10. Known issues and next steps.

Do not send a premature "done" message. Finish all work that can be
completed in the available environment, run the tests, fix failures, and
then provide the actual deliverables and honest test status.

## PROMPT END

------------------------------------------------------------------------

# PART 3 --- Important implementation cautions

1.  **Do not combine every optimization mod.** Two mods can target the
    same renderer path and conflict. Test incrementally.
2.  **Do not promise universal mobile support.** Graphics backends,
    drivers, launchers and device memory vary.
3.  **Do not use a single LOD mesh for every distance.** The requested
    design explicitly needs multiple progressively simplified
    representations.
4.  **Do not make culling visually destructive.** A performance gain is
    not acceptable if buildings, roofs, bridges or map features vanish.
5.  **Do not reset maps by editing the only copy.** Keep an immutable
    master and isolate match state.
6.  **Do not convert original Bedrock/Java map archives in place.**
    Preserve the source files.
7.  **Do not ship unsupported loader combinations.** The exact artifact
    for the exact Minecraft version and loader must be verified.

# PART 4 --- Source links

All links are official project pages or official project/version pages:

-   Voxy: https://modrinth.com/mod/voxy
-   Entity Culling: https://modrinth.com/mod/entityculling
-   More Culling: https://modrinth.com/mod/moreculling
-   ImmediatelyFast: https://modrinth.com/mod/immediatelyfast
-   ModernFix: https://modrinth.com/mod/modernfix
-   FerriteCore: https://modrinth.com/mod/ferrite-core
-   Lithium: https://modrinth.com/mod/lithium
-   C2ME (Fabric): https://modrinth.com/mod/c2me-fabric
-   Embeddium: https://www.curseforge.com/minecraft/mc-mods/embeddium
-   Bobby: https://modrinth.com/mod/bobby

**Download safety:** This document intentionally links to official
project pages rather than attaching random JARs. Select the exact
Minecraft version and loader on the official page. Claude must verify
the file metadata, dependencies and compatibility before including any
JAR in a build.
