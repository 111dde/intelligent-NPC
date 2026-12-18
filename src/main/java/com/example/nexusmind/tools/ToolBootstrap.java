package com.example.nexusmind.tools;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.compat.farmersdelight.FarmersDelightRecipeTool;
import com.example.nexusmind.compat.jei.JeiRecipeLookupTool;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = NexusMindMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ToolBootstrap {

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ToolRegistry.register(new LookAroundTool());
            ToolRegistry.register(new JeiRecipeLookupTool());
            ToolRegistry.register(new FarmersDelightRecipeTool());
            for (CompanionTool tool : OptionalModPresenceTool.builtins()) {
                ToolRegistry.register(tool);
            }
            NeoForge.EVENT_BUS.post(new RegisterCompanionToolsEvent());
            NexusMindMod.LOGGER.info("[NexusMind] tool bus ready ids={}", ToolRegistry.ids());
        });
    }

    private ToolBootstrap() {
    }
}
