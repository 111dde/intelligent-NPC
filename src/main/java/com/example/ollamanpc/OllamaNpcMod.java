package com.example.ollamanpc;

import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.registry.ModEntities;
import com.example.ollamanpc.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(OllamaNpcMod.MODID)
public class OllamaNpcMod {

    public static final String MODID = "ollamanpc";
    public static final Logger LOGGER = LoggerFactory.getLogger("OllamaNPC");

    public OllamaNpcMod(IEventBus modEventBus, ModContainer modContainer) {
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);

        // SERVER config lives in <world>/serverconfig/ollamanpc-server.toml,
        // so the API-facing settings stay on the server in multiplayer.
        modContainer.registerConfig(Type.SERVER, ModConfig.SPEC);

        LOGGER.info("[OllamaNPC] mod constructed, registries attached");
    }
}
