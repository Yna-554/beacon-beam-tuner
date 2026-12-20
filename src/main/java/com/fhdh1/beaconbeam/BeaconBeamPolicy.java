package com.fhdh1.beaconbeam;

import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/**
 * Pure decision logic: given the current tier and the camera/beacon position,
 * decide whether this beacon is skipped, rendered as a single billboard quad, or kept vanilla.
 *
 * Distances are horizontal (XZ) so flying high above a beacon does not cull it.
 */
public final class BeaconBeamPolicy {
    /** Tier 2: beyond this distance the beacon beam is not rendered at all. */
    public static final double LIGHT_MAX_DISTANCE = 64.0;
    /** Tier 2: billboard beam height in blocks above the beacon base (vanilla renders 2048). */
    public static final int LIGHT_MAX_HEIGHT = 256;
    /** Tier 3: beyond this distance the beacon beam is not rendered at all. */
    public static final double REDUCED_MAX_DISTANCE = 64.0;
    /** Tier 3: billboard beam height in blocks above the beacon base. */
    public static final int REDUCED_MAX_HEIGHT = 128;

    private BeaconBeamPolicy() {
    }

    /**
     * @param skipAll   cancel BeaconRenderer.submit entirely
     * @param billboard replace vanilla geometry with one camera-facing quad
     * @param animated  when billboarding, keep the vanilla texture scroll (false = frozen static texture)
     * @param maxHeight billboard beam height in blocks
     */
    public record Decision(boolean skipAll, boolean billboard, boolean animated, int maxHeight) {
        public static final Decision SKIP_ALL = new Decision(true, false, false, 0);
        public static final Decision RENDER_VANILLA = new Decision(false, false, false, Integer.MAX_VALUE);
    }

    public static Decision decide(BeaconBeamMode mode, BeaconRenderState state, CameraRenderState camera) {
        if (mode == null) {
            mode = BeaconBeamMode.VANILLA;
        }
        switch (mode) {
            case OFF -> {
                return Decision.SKIP_ALL;
            }
            case VANILLA -> {
                return Decision.RENDER_VANILLA;
            }
            case LIGHT -> {
                return decideBillboard(state, camera, LIGHT_MAX_DISTANCE, LIGHT_MAX_HEIGHT, true);
            }
            case REDUCED -> {
                return decideBillboard(state, camera, REDUCED_MAX_DISTANCE, REDUCED_MAX_HEIGHT, false);
            }
            default -> {
                return Decision.RENDER_VANILLA;
            }
        }
    }

    private static Decision decideBillboard(BeaconRenderState state, CameraRenderState camera,
                                            double maxDistance, int maxHeight, boolean animated) {
        double d2 = horizontalDistanceSq(state, camera);
        if (Double.isNaN(d2)) {
            // State/camera incomplete: fall back to vanilla rendering instead of guessing a direction.
            return Decision.RENDER_VANILLA;
        }
        if (d2 > maxDistance * maxDistance) {
            return Decision.SKIP_ALL;
        }
        return new Decision(false, true, animated, maxHeight);
    }

    /**
     * @return squared horizontal distance between camera and beacon, or NaN when it cannot be determined
     */
    private static double horizontalDistanceSq(BeaconRenderState state, CameraRenderState camera) {
        if (state == null || camera == null || state.blockPos == null || camera.pos == null) {
            return Double.NaN;
        }
        double dx = (state.blockPos.getX() + 0.5) - camera.pos.x;
        double dz = (state.blockPos.getZ() + 0.5) - camera.pos.z;
        return dx * dx + dz * dz;
    }
}