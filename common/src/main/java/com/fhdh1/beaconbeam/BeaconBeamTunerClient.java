package com.fhdh1.beaconbeam;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BeaconBeamTunerClient implements ClientModInitializer {
    private static final Gson GSON = new Gson();

    @Override
    public void onInitializeClient() {
        BeaconBeamMode mode = BeaconBeamConfig.getMode();
        BeaconBeamConfig.LOGGER.info("[Beacon Beam Tuner] Loaded; beacon beam tier = {}", mode.id());
        warnIfSodiumExtraSuppressesBeams(mode);
    }

    /**
     * Sodium Extra's own "beacon_beam" switch can cancel beacon beams at HEAD before our tier logic runs
     * (Sodium Extra on 26.2 / 1.21.11). If it is off while our tier is 1-3, tell the user clearly
     * instead of silently rendering nothing. Older Sodium Extra configs use a different layout and are ignored safely.
     */
    private static void warnIfSodiumExtraSuppressesBeams(BeaconBeamMode mode) {
        if (mode == BeaconBeamMode.OFF) {
            return;
        }
        try {
            Path file = FabricLoader.getInstance().getConfigDir().resolve("sodium-extra-options.json");
            if (!Files.exists(file)) {
                return;
            }
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonObject root = GSON.fromJson(reader, JsonObject.class);
                if (root == null) {
                    return;
                }
                JsonElement renderSettings = root.get("render_settings");
                if (renderSettings == null || !renderSettings.isJsonObject()) {
                    return;
                }
                JsonElement beaconBeam = renderSettings.getAsJsonObject().get("beacon_beam");
                if (beaconBeam != null && beaconBeam.isJsonPrimitive() && !beaconBeam.getAsBoolean()) {
                    BeaconBeamConfig.LOGGER.warn(
                            "[Beacon Beam Tuner] Sodium Extra's render_settings.beacon_beam is false; it cancels beacon beams before they reach this mod, so tiers 1-3 will show nothing. Set beacon_beam to true in config/sodium-extra-options.json.");
                }
            }
        } catch (Exception ignored) {
            // Never let a foreign config format break client startup.
        }
    }
}