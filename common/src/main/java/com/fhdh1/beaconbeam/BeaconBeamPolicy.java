package com.fhdh1.beaconbeam;

/**
 * Pure decision logic: given the current tier and the camera/beacon position,
 * decide whether this beacon is skipped, rendered as a single billboard quad, or kept vanilla.
 *
 * Distances are horizontal (XZ) so flying high above a beacon does not cull it.
 *
 * NOTE: this file is compiled for every supported Minecraft version, including 1.16.5 (Java 8),
 * so it must stay Java 8 compatible (no records, no switch expressions, no var).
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
     * Immutable render decision for one beacon.
     */
    public static final class Decision {
        public static final Decision SKIP_ALL = new Decision(true, false, false, 0);
        public static final Decision RENDER_VANILLA = new Decision(false, false, false, Integer.MAX_VALUE);

        private final boolean skipAll;
        private final boolean billboard;
        private final boolean animated;
        private final int maxHeight;

        private Decision(boolean skipAll, boolean billboard, boolean animated, int maxHeight) {
            this.skipAll = skipAll;
            this.billboard = billboard;
            this.animated = animated;
            this.maxHeight = maxHeight;
        }

        /** Cancel the vanilla beam renderer entirely. */
        public boolean skipAll() {
            return this.skipAll;
        }

        /** Replace vanilla geometry with one camera-facing quad. */
        public boolean billboard() {
            return this.billboard;
        }

        /** When billboarding, keep the vanilla texture scroll (false = frozen static texture). */
        public boolean animated() {
            return this.animated;
        }

        /** Billboard beam height in blocks. */
        public int maxHeight() {
            return this.maxHeight;
        }
    }

    /**
     * @param mode    current tier
     * @param beaconX beacon block centre X (blockPos.getX() + 0.5)
     * @param beaconZ beacon block centre Z (blockPos.getZ() + 0.5)
     * @param cameraX camera X
     * @param cameraZ camera Z
     */
    public static Decision decide(BeaconBeamMode mode, double beaconX, double beaconZ, double cameraX, double cameraZ) {
        if (mode == null) {
            mode = BeaconBeamMode.VANILLA;
        }
        switch (mode) {
            case OFF:
                return Decision.SKIP_ALL;
            case LIGHT:
                return decideBillboard(beaconX, beaconZ, cameraX, cameraZ, LIGHT_MAX_DISTANCE, LIGHT_MAX_HEIGHT, true);
            case REDUCED:
                return decideBillboard(beaconX, beaconZ, cameraX, cameraZ, REDUCED_MAX_DISTANCE, REDUCED_MAX_HEIGHT, false);
            case VANILLA:
            default:
                return Decision.RENDER_VANILLA;
        }
    }

    private static Decision decideBillboard(double beaconX, double beaconZ, double cameraX, double cameraZ,
                                            double maxDistance, int maxHeight, boolean animated) {
        double dx = beaconX - cameraX;
        double dz = beaconZ - cameraZ;
        double d2 = dx * dx + dz * dz;
        if (Double.isNaN(d2) || Double.isInfinite(d2)) {
            // Unknown position: fall back to vanilla rendering instead of guessing a direction.
            return Decision.RENDER_VANILLA;
        }
        if (d2 > maxDistance * maxDistance) {
            return Decision.SKIP_ALL;
        }
        return new Decision(false, true, animated, maxHeight);
    }
}