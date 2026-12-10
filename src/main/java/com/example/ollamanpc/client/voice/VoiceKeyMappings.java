package com.example.ollamanpc.client.voice;

import com.example.ollamanpc.OllamaNpcMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = OllamaNpcMod.MODID, value = Dist.CLIENT)
public final class VoiceKeyMappings {

    public static final KeyMapping PUSH_TO_TALK = new KeyMapping(
            "key.ollamanpc.push_to_talk",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.ollamanpc");

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(PUSH_TO_TALK);
    }

    private VoiceKeyMappings() {
    }
}
