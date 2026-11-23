package com.example.ollamanpc;

import com.example.ollamanpc.config.ModelConfig;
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

        // Gameplay stays with the world. Model endpoints stay with this installation,
        // so a shared save does not carry a cloud URL or a key variable name.
        modContainer.registerConfig(Type.SERVER, ModConfig.SPEC);
        modContainer.registerConfig(Type.COMMON, ModelConfig.SPEC);

        LOGGER.info("[OllamaNPC] mod constructed, registries attached");
    }
}
