# Performance suspects (18 Dec 2026)
**Static analysis only: mixin lists and class counts of the 98 jars. Nothing was profiled.** Confirm with the spark profiler or by bisecting before removing anything.

## Why TaCZ guns are slow and other guns are not (hypothesis)
TaCZ guns go through the item-in-hand render path that many add-ons hook. Superb Warfare / geckolib guns and the revolver do not. Hooks on that path, most likely first:
1. `tacz-tweaks` GunItemRendererWrapperMixin, BulletHoleParticleMixin, CameraSetupEventMixin (1071 classes)
2. `taczadditions` BedrockGunModel accessor, laser toggle mixin, FirstPersonRenderGunEvent invoker, CameraSetupEvent
3. `taczpolish` FirstPersonRenderGunEvent mixin, BulletHole + AmmoParticleSpawner mixins, CameraSetupEvent
4. `taczaddon` AnimateGeoItemRendererMixin
5. `visceral` ItemInHandRenderer + ItemRendererLayer mixins (also camera lean) (1927 classes)
6. `simplebedrockmodel` (two versions) ItemInHandRenderer + GameRenderer mixins
7. `moonlight` ItemInHandRendererMixin, `modernfix` ItemRendererMixin
8. `tacz_presence`, `immersive_ballistic`, `project_tacz` (render/effect classes, no direct hand mixin)
Also: MineOps gunpack has textures up to 4096x4096.
Bisect order: shaders off, then tacz-tweaks, taczpolish, taczadditions, taczaddon, visceral (restore each after the test).

## Overall low FPS (heavy by design)
- `oculus` shaders (120 render classes, 19 mixins). Check that no shader pack is on.
- `superbwarfare` (2540 classes) + `doggiesnewvehicle` (1217) + `ashvehicle` (230): vehicles, explosions, camera shake.
- `taczcsbot` (841) and `simpleenemymod` (249): AI mobs, tick cost.
- `particle_core` (14 mixins), `explosiveenhancement`, `goreandmore_redux`, `betterbloodoverlay`: particle / overlay cost.
- `flywheel`, `ponder`, `kotlinforforge`: load size, little frame cost.
Optimisers already present (keep): embeddium, BadOptimizations, modernfix, dynamic_fps.

## Camera mixins (jitter suspects)
epicfight, SHOOTER_UNIFIED, ShoulderSurfing, superbwarfare, visceral (CameraLean, EfCamera), doggiesnewvehicle (shake), feimamovemod (peek), tacz, tacz-tweaks, taczadditions, taczpolish.
