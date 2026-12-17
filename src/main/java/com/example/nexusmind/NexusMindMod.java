package com.example.nexusmind;

import com.example.nexusmind.config.ConfigPaths;
import com.example.nexusmind.config.ModelConfig;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.registry.ModEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(NexusMindMod.MODID)
public class NexusMindMod {

    public static final String MODID = "nexusmind";
    public static final Logger LOGGER = LoggerFactory.getLogger("NexusMind");

    public NexusMindMod(IEventBus modEventBus, ModContainer modContainer) {
        // Rename pre-0.8.6 config files before NeoForge binds nexusmind-*.toml.
        ConfigPaths.ensureMigrated();

        ModEntities.ENTITY_TYPES.register(modEventBus);

        // Gameplay stays with the world. Model endpoints stay with this installation,
        // so a shared save does not carry a cloud URL or a key variable name.
        modContainer.registerConfig(Type.SERVER, ModConfig.SPEC);
        modContainer.registerConfig(Type.COMMON, ModelConfig.SPEC);

        LOGGER.info("[NexusMind] mod constructed, registries attached");
    }
}
