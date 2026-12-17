package com.example.nexusmind.config;

import com.example.nexusmind.NexusMindMod;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Installation config root: {@code config/nexusmind/}.
 * One-time move from the pre-rename {@code config/ollamanpc/} folder when present.
 */
public final class ConfigPaths {

    private static final String LEGACY_DIR = "ollamanpc";
    private static volatile boolean migrated;

    public static Path root() {
        migrateOnce();
        return FMLPaths.CONFIGDIR.get().resolve(NexusMindMod.MODID);
    }

    /** Call before NeoForge registers {@code nexusmind-*.toml} so old files are renamed first. */
    public static void ensureMigrated() {
        migrateOnce();
    }

    private static synchronized void migrateOnce() {
        if (migrated) {
            return;
        }
        migrated = true;
        Path configDir = FMLPaths.CONFIGDIR.get();
        migrateToml(configDir, "ollamanpc-common.toml", "nexusmind-common.toml");
        migrateToml(configDir, "ollamanpc-server.toml", "nexusmind-server.toml");
        Path neu = configDir.resolve(NexusMindMod.MODID);
        Path old = configDir.resolve(LEGACY_DIR);
        if (!Files.isDirectory(old)) {
            return;
        }
        try {
            if (!Files.exists(neu)) {
                Files.move(old, neu);
                NexusMindMod.LOGGER.info("[NexusMind] moved config {} -> {}", old, neu);
                return;
            }
            // New folder already exists: copy missing files only, leave old as backup.
            copyMissing(old, neu);
            NexusMindMod.LOGGER.info("[NexusMind] merged legacy config from {}", old);
        } catch (IOException e) {
            NexusMindMod.LOGGER.warn("[NexusMind] could not migrate config from {}", old, e);
        }
    }

    private static void migrateToml(Path configDir, String fromName, String toName) {
        Path from = configDir.resolve(fromName);
        Path to = configDir.resolve(toName);
        if (!Files.isRegularFile(from) || Files.exists(to)) {
            return;
        }
        try {
            Files.move(from, to);
            NexusMindMod.LOGGER.info("[NexusMind] moved {} -> {}", fromName, toName);
        } catch (IOException e) {
            NexusMindMod.LOGGER.warn("[NexusMind] could not move {}", fromName, e);
        }
    }

    private static void copyMissing(Path from, Path to) throws IOException {
        Files.createDirectories(to);
        try (var stream = Files.walk(from)) {
            stream.forEach(src -> {
                try {
                    Path rel = from.relativize(src);
                    Path dst = to.resolve(rel);
                    if (Files.isDirectory(src)) {
                        Files.createDirectories(dst);
                    } else if (!Files.exists(dst)) {
                        Files.createDirectories(dst.getParent());
                        Files.copy(src, dst, StandardCopyOption.COPY_ATTRIBUTES);
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });
        } catch (RuntimeException e) {
            if (e.getCause() instanceof IOException io) {
                throw io;
            }
            throw e;
        }
    }

    private ConfigPaths() {
    }
}
