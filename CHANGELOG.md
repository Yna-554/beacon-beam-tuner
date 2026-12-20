# Changelog

All notable changes to Beacon Beam Tuner are documented in this file.
Version numbers follow `version.txt` / `fabric.mod.json`.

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
- Added `build/test/GeometryTest.java` (offline, real 26.2 classes): 33 assertions covering tier decisions, and the real
  `BeaconBeamBillboard.submit` executed against proxy `SubmitNodeCollector` / `VertexConsumer`: exactly 1 submission, 4 vertices,
  corner layout `x = +-radius`, `y = 0..height`, colour/overlay/lightmap, UV formulas, animated vs frozen offset, pose origin at the
  block centre and local +Z matching the beacon->camera direction.

## [1.1.0] - 2026-12-20

### Changed
- Rebalanced tiers to make tier 2 and tier 3 stronger:
  - Tier 2 `light` now behaves like the previous tier 3: only beacons within 64 blocks are rendered, solid core only
    (glow layer skipped), height clamped to 256 blocks above the base; everything beyond 64 blocks is culled.
  - Tier 3 `reduced` is now a plain static beam: same 64-block range / 256-block height cap / solid core only as tier 2,
    but `animationTime` is forced to `0.0f` via a second `@ModifyVariable(index = 3)` on private `submitBeaconBeam(...)`,
    so the beam neither spins nor scrolls its texture (frozen at the vanilla 0-time pose).
  - Tier 1 `vanilla` and tier 4 `off` are unchanged.
- Updated `zh_cn` / `en_us` tier names & tooltips to describe the new tiers.

## [1.0.0] - 2026-12-20

### Added
- Initial release for Minecraft 26.2 (Fabric, client-side, unobfuscated version line).
- Sodium UI integration via entrypoint `sodium:config_api_user`: a "Beacon Beams" page with the enum option
  `Beacon Beam Quality` (4 tiers), stored in `config/beacon_beam_tuner.json` as `{"mode": "vanilla" | "light" | "reduced" | "off"}`.
- `BeaconRendererMixin` (`priority = 500`) implementing the four tiers:
  - Tier 1 `vanilla`: untouched vanilla rendering.
  - Tier 2 `light`: full vanilla (solid + glow) within 64 blocks; solid core only from 64 to 192 blocks; culled beyond 192 blocks.
  - Tier 3 `reduced`: only beacons within 64 blocks, solid core only (no glow layer), beam height clamped to 256 blocks above its base.
  - Tier 4 `off`: cancels `BeaconRenderer.submit` entirely.
- Per-beacon plan is kept in a `ThreadLocal` for the duration of one `submit` call:
  - `@WrapOperation` on the 2nd `SubmitNodeCollector.submitCustomGeometry` call in public `submitBeaconBeam(...)` to skip the glow layer.
  - `@ModifyVariable(index = 5)` on private `submitBeaconBeam(...)` to clamp the segment height.
- Startup warning in `latest.log` when Sodium Extra's `render_settings.beacon_beam` is `false` while our tier is 1-3
  (Sodium Extra cancels `submit` at HEAD before our logic runs, which would make tiers 1-3 invisible).
- `en_us.json` and `zh_cn.json` translations for the Sodium option page, option name, tier names and per-tier tooltips.
- Custom 64x64 icon (`assets/beacon_beam_tuner/textures/icon.png`).
- `build.ps1`: offline build using the local Minecraft 26.2 client jar + libraries (javac + jar, no Gradle/Loom needed on the unobfuscated 26.x line).
- `README.md` with tier table, install/rollback steps and implementation notes.

### Verified
- Bytecode check of the built mixin class: `@Inject` HEAD (cancellable) / RETURN, `@WrapOperation` ordinal 1 on the glow-layer
  `submitCustomGeometry` call, `@ModifyVariable` index 5 (`height`), `@Mixin` priority 500 all retained as intended.
- `BeaconBeamPolicy` offline unit checks (27 assertions, run against the real 26.2 `BeaconRenderState` / `CameraRenderState` classes):
  tier boundaries (64 / 192 blocks, diagonal, vertical distance ignored), OFF short-circuit, null-safety and enum id round-trip all pass.
- Installed to `mods` and restored Sodium Extra `render_settings.beacon_beam` to `true`; in-game runtime check pending user restart.