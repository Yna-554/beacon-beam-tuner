package com.fhdh1.beaconbeam;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persistent configuration stored in config/beacon_beam_tuner.json.
 * The value is cached in a volatile field so the render thread never touches disk.
 */
public final class BeaconBeamConfig {
    public static final String MOD_ID = "beacon_beam_tuner";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final String FILE_NAME = MOD_ID + ".json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Called by Sodium after it flushed option changes. */
    public static final StorageEventHandler STORAGE_HANDLER = BeaconBeamConfig::save;

    private static volatile BeaconBeamMode mode = BeaconBeamMode.VANILLA;
    private static volatile boolean loaded = false;

    private BeaconBeamConfig() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = file();
        if (!Files.exists(file)) {
            mode = BeaconBeamMode.VANILLA;
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root != null && root.isJsonObject()) {
                JsonElement value = root.getAsJsonObject().get("mode");
                if (value != null && value.isJsonPrimitive()) {
                    mode = BeaconBeamMode.fromId(value.getAsString());
                }
            }
        } catch (Exception e) {
            LOGGER.warn("[Beacon Beam Tuner] Failed to read {}, falling back to VANILLA: {}", file, e.toString());
            mode = BeaconBeamMode.VANILLA;
        }
    }

    public static BeaconBeamMode getMode() {
        ensureLoaded();
        return mode;
    }

    public static synchronized void setMode(BeaconBeamMode newMode) {
        ensureLoaded();
        mode = newMode == null ? BeaconBeamMode.VANILLA : newMode;
        save();
    }

    public static synchronized void save() {
        ensureLoaded();
        Path file = file();
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            JsonObject root = new JsonObject();
            root.addProperty("mode", mode.id());
            try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException e) {
            LOGGER.warn("[Beacon Beam Tuner] Failed to write {}: {}", file, e.toString());
        }
    }
}