package com.example.nexusmind.config;

import com.example.nexusmind.NexusMindMod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads/saves {@link PlayerModelPrefs} under the installation config folder.
 * Path: {@code config/nexusmind/player-model.json} — never a world save.
 */
public final class PlayerModelFiles {

    private static volatile PlayerModelPrefs cached = PlayerModelPrefs.empty();
    private static volatile boolean loaded;

    public static Path file() {
        return ConfigPaths.root().resolve("player-model.json");
    }

    public static PlayerModelPrefs current() {
        if (!loaded) {
            reload();
        }
        return cached;
    }

    public static synchronized void reload() {
        Path path = file();
        if (!Files.isRegularFile(path)) {
            cached = PlayerModelPrefs.empty();
            loaded = true;
            return;
        }
        try {
            cached = PlayerModelPrefs.fromJson(Files.readString(path, StandardCharsets.UTF_8));
            loaded = true;
            NexusMindMod.LOGGER.info("[NexusMind] player model prefs {}", cached.toSafeLogLine());
        } catch (Exception e) {
            NexusMindMod.LOGGER.warn("[NexusMind] could not read {}", path, e);
            cached = PlayerModelPrefs.empty();
            loaded = true;
        }
    }

    public static synchronized boolean save(PlayerModelPrefs prefs) {
        if (prefs == null) {
            prefs = PlayerModelPrefs.empty();
        }
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, prefs.toJson(), StandardCharsets.UTF_8);
            cached = prefs;
            loaded = true;
            NexusMindMod.LOGGER.info("[NexusMind] saved player model prefs {}", prefs.toSafeLogLine());
            return true;
        } catch (IOException e) {
            NexusMindMod.LOGGER.warn("[NexusMind] could not save {}", path, e);
            return false;
        }
    }

    private PlayerModelFiles() {
    }
}
