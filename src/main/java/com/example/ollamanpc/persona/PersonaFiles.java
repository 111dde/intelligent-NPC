package com.example.ollamanpc.persona;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.config.PlayerModelFiles;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;

@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class PersonaFiles {

    private static final Pattern SAFE_ID = Pattern.compile("^[a-z][a-z0-9_]{1,31}$");

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve("ollamanpc").resolve("personas");
    }

    public static void reload() {
        Path dir = directory();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] could not create {}", dir, e);
        }
        PersonaRegistry.reload(dir);
    }

    public static boolean isSafeId(String id) {
        return id != null && SAFE_ID.matcher(id).matches();
    }

    public static String sanitizeId(String raw) {
        if (raw == null) {
            return "";
        }
        String id = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        while (id.startsWith("_")) {
            id = id.substring(1);
        }
        if (id.length() > 32) {
            id = id.substring(0, 32);
        }
        return id;
    }

    /**
     * Writes {@code {id}.json} under the personas directory and updates the live registry.
     * Built-in ids are rejected so players save a copy instead of overwriting shipped personas.
     */
    public static SaveResult save(Persona persona) {
        if (persona == null || persona.id().isBlank()) {
            return SaveResult.INVALID_ID;
        }
        String id = sanitizeId(persona.id());
        if (!isSafeId(id)) {
            return SaveResult.INVALID_ID;
        }
        if (PersonaRegistry.isBuiltin(id)) {
            return SaveResult.BUILTIN_READONLY;
        }
        Persona normalized = new Persona(
                id,
                persona.displayName().isBlank() ? id : persona.displayName(),
                persona.prompt(),
                persona.maxChars(),
                persona.voiceId(),
                persona.canned(),
                persona.likedItems(),
                persona.dislikedItems());
        Path dir = directory();
        try {
            Files.createDirectories(dir);
            Path file = dir.resolve(id + ".json");
            Files.writeString(file, PersonaParser.toJson(normalized), StandardCharsets.UTF_8);
            PersonaRegistry.put(normalized);
            OllamaNpcMod.LOGGER.info("[OllamaNPC] saved persona {} to {}", id, file.getFileName());
            return SaveResult.OK;
        } catch (IOException e) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] could not save persona {}", id, e);
            return SaveResult.IO_ERROR;
        }
    }

    public enum SaveResult {
        OK,
        INVALID_ID,
        BUILTIN_READONLY,
        IO_ERROR
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        reload();
        PlayerModelFiles.reload();
    }

    private PersonaFiles() {
    }
}
