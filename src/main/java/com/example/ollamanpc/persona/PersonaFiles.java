package com.example.ollamanpc.persona;

import com.example.ollamanpc.OllamaNpcMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class PersonaFiles {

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

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        reload();
    }

    private PersonaFiles() {
    }
}
