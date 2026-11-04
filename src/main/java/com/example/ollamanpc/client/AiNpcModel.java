package com.example.ollamanpc.client;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.entity.AiNpcEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class AiNpcModel extends GeoModel<AiNpcEntity> {

    @Override
    public ResourceLocation getModelResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "geo/ai_npc.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "textures/entity/ai_npc.png");
    }

    @Override
    public ResourceLocation getAnimationResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(OllamaNpcMod.MODID, "animations/ai_npc.animation.json");
    }
}
