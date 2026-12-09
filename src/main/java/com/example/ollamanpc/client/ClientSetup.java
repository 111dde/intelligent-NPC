package com.example.ollamanpc.client;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class ClientSetup {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.AI_NPC.get(), AiNpcRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ModList.get().getModContainerById(OllamaNpcMod.MODID).ifPresent(container -> {
            IConfigScreenFactory factory = (modContainer, parent) -> new ModelConfigScreen(parent);
            container.registerExtensionPoint(IConfigScreenFactory.class, factory);
        });
    }

    private ClientSetup() {
    }
}
