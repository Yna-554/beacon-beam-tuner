# Changelog

All notable changes to Beacon Beam Tuner are documented in this file.
Version numbers follow `gradle.properties` (`mod_version`) / `fabric.mod.json`.

## [2.0.0] - 2026-12-20

### Added
- **Multi-version support**: one repository now builds five Minecraft versions from shared code:
  - `26.2` (`beacon-beam-tuner-2.0.0+mc26.2.jar`) — Loom `net.fabricmc.fabric-loom` 1.19.3, Java 25, Sodium config page.
  - `1.21.11` (`...+mc1.21.11.jar`) — Loom `fabric-loom-remap` + official Mojang mappings, Java 21, Sodium config page.
  - `1.20.1` (`...+mc1.20.1.jar`) — official Mojang mappings, Java 17, Mod Menu config screen.
  - `1.18.2` (`...+mc1.18.2.jar`) — official Mojang mappings, Java 17, Mod Menu config screen.
  - `1.16.5` (`...+mc1.16.5.jar`) — official Mojang mappings, Java 8 bytecode, Mod Menu config screen.
- `common/` module with version-independent `BeaconBeamMode`, `BeaconBeamPolicy`, `BeaconBeamConfig`, `BeaconBeamTunerClient`, language files and icon.
- `versions/v1_16_5`, `versions/v1_18_2`, `versions/v1_20_1`: `BeaconRendererMixin` hooks `BeaconRenderer.render(BeaconBlockEntity, float, PoseStack, MultiBufferSource, int, int)` at HEAD; `BeaconBeamBillboard` draws the 4-vertex camera-facing beam using each version's vanilla matrix/math API (`com.mojang.math` on 1.16.5/1.18.2, JOML + `Axis` on 1.20.1).
- Mod Menu integration (`ModMenuIntegration` + `BeaconBeamConfigScreen`) for old versions where Sodium has no configuration API: one cycle button for the 4 tiers, persisted to the same `config/beacon_beam_tuner.json`. Mod Menu is optional.
- Gradle multi-project build (`settings.gradle`, root `build.gradle` with `buildAll`, Gradle 9.8.2 wrapper).

### Changed
- `BeaconBeamPolicy.decide(...)` now takes plain coordinates (beacon X/Z centre and camera X/Z) instead of 26.2 render-state classes, so it is shared by every version. Decision is a Java 8 compatible nested class instead of a `record`.
- `BeaconBeamConfig` no longer references Sodium's `StorageEventHandler`; Sodium/Mod Menu bindings call `BeaconBeamConfig::save` itself.
- Logging uses Log4j2 (`LogManager.getLogger`) instead of SLF4J; JSON config parsing uses `Gson#fromJson(Reader, JsonObject.class)` — both work across 1.16.5 → 26.2.
- `fabric.mod.json` no longer declares a `fabric-api` dependency (the mod never used Fabric API classes).
- Removed the old offline `build.ps1`, `version.txt` and `test/GeometryTest.java`; version is now defined in `gradle.properties` and builds go through Loom.

### Verified
- `./gradlew --no-daemon --continue build` succeeds for all five subprojects.
- Bytecode check of the remapped 1.16.5 / 1.20.1 jars: `@Mixin` target is intermediary `net/minecraft/class_822` (BeaconRenderer) and the `@Inject` target method is intermediary `method_3541(Lnet/minecraft/class_2580;FLnet/minecraft/class_4587;Lnet/minecraft/class_4597;II)V` (BeaconRenderer.render), with all Minecraft references remapped to intermediary names (no refmap file required).
- `fabric.mod.json` in each jar carries the expanded version (e.g. `2.0.0+mc26.2`).

## [1.2.0] - 2026-12-20

### Changed
- Rewrote the tier 2/3 rendering path: instead of tweaking vanilla's per-section geometry, `BeaconRenderer.submit` is now
  replaced at HEAD with a single camera-facing billboard quad (`BeaconBeamBillboard`):
  - one `submitCustomGeometry` call per beacon (solid phase only), 4 vertices, 1 quad, no glow layer, no translucent pass;
  - vanilla geometry costs 32 vertices per section (4 quads x 2 layers) plus the glow pass and per-section pose stack work;
  - uses the vanilla beam texture (`BeaconRenderer.BEAM_LOCATION`), `RenderTypes.beaconBeam(loc, false)`, first section colour,
    vanilla radius scale (`0.2 * beamRadiusScale`), vanilla UV scroll formula (`Mth.frac(t * 0.2 - floor(t * 0.1))`, `v1 = v0 + h * 0.5 / radius`),
    and a Y-axis yaw so the quad always faces the camera horizontally.
- Tier 2 `light`: billboard with the animated scroll, height capped at 256 blocks, cut off beyond 64 blocks (horizontal XZ distance).
- Tier 3 `reduced`: billboard with frozen animation (`animationTime` treated as 0 -> static texture), height capped at 128 blocks, cut off beyond 64 blocks.
- Tier 1 `vanilla` and tier 4 `off` unchanged. `BeaconRendererMixin` is reduced to a single cancellable `@Inject` at `submit` HEAD;
  `ThreadLocal` plan, `@WrapOperation`, `@ModifyVariable` hooks and `BeaconBeamRenderPlan` were removed, and MixinExtras is no longer needed.
- Updated `zh_cn` / `en_us` tier names & tooltips.

### Verified
- Added an offline geometry/decision test (33 assertions against real 26.2 classes): tier decisions, 1 submission, 4 vertices,
  corner layout, colour/overlay/lightmap, UV formulas, animated vs frozen offset, pose origin and billboard yaw.

## [1.1.0] - 2026-12-20

### Changed
- Rebalanced tiers to make tier 2 and tier 3 stronger:
  - Tier 2 `light`: only beacons within 64 blocks, solid core only (glow layer skipped), height clamped to 256 blocks; beyond 64 blocks culled.
  - Tier 3 `reduced`: plain static beam (same 64-block range / height cap / solid core only), `animationTime` forced to `0.0f`.
  - Tier 1 `vanilla` and tier 4 `off` unchanged.
- Updated `zh_cn` / `en_us` tier names & tooltips.

## [1.0.0] - 2026-12-20

### Added
- Initial release for Minecraft 26.2 (Fabric, client-side, unobfuscated version line).
- Sodium UI integration via entrypoint `sodium:config_api_user`: a "Beacon Beams" page with the enum option
  `Beacon Beam Quality` (4 tiers), stored in `config/beacon_beam_tuner.json`.
- `BeaconRendererMixin` (`priority = 500`) implementing the four tiers.
- Startup warning when Sodium Extra's `render_settings.beacon_beam` is `false` while our tier is 1-3.
- `en_us.json` and `zh_cn.json` translations, custom 64x64 icon, offline `build.ps1` (removed in 2.0.0) and README.