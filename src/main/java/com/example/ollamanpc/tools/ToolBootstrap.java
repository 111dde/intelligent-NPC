package com.example.ollamanpc.tools;

import com.example.ollamanpc.OllamaNpcMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = OllamaNpcMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ToolBootstrap {

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ToolRegistry.register(new LookAroundTool());
            ToolRegistry.register(new OptionalModHintTool());
            NeoForge.EVENT_BUS.post(new RegisterCompanionToolsEvent());
            OllamaNpcMod.LOGGER.info("[OllamaNPC] tool bus ready ids={}", ToolRegistry.ids());
        });
    }

    private ToolBootstrap() {
    }
}
