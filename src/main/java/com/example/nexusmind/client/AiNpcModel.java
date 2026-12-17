package com.example.nexusmind.client;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class AiNpcModel extends GeoModel<AiNpcEntity> {

    @Override
    public ResourceLocation getModelResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "geo/ai_npc.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "textures/entity/ai_npc.png");
    }

    @Override
    public ResourceLocation getAnimationResource(AiNpcEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(NexusMindMod.MODID, "animations/ai_npc.animation.json");
    }
}
