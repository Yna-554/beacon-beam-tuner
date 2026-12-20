package com.fhdh1.beaconbeam;

/**
 * The four beacon beam rendering tiers exposed in Sodium's video settings.
 * Declaration order matters: the UI element names are built with
 * EnumOptionBuilder.nameProviderFrom(...) which maps names by ordinal.
 */
public enum BeaconBeamMode {
    /** Tier 1: untouched vanilla rendering. */
    VANILLA("vanilla"),
    /** Tier 2: nearby beacons (<=64 blocks) drawn as one animated camera-facing billboard quad, 256 blocks tall. */
    LIGHT("light"),
    /** Tier 3: same single billboard quad but frozen (static texture), 128 blocks tall. */
    REDUCED("reduced"),
    /** Tier 4: no beacon beams at all. */
    OFF("off");

    private final String id;

    BeaconBeamMode(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public String nameKey() {
        return "beacon_beam_tuner.option.mode." + this.id;
    }

    public String tooltipKey() {
        return "beacon_beam_tuner.option.mode." + this.id + ".tooltip";
    }

    public static BeaconBeamMode fromId(String value) {
        if (value != null) {
            for (BeaconBeamMode mode : values()) {
                if (mode.id.equalsIgnoreCase(value) || mode.name().equalsIgnoreCase(value)) {
                    return mode;
                }
            }
        }
        return VANILLA;
    }
}