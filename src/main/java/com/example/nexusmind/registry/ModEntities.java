package com.example.nexusmind.registry;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.entity.AiNpcEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = NexusMindMod.MODID)
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, NexusMindMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<AiNpcEntity>> AI_NPC =
            ENTITY_TYPES.register("ai_npc", () -> EntityType.Builder
                    .of(AiNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.9F)
                    .clientTrackingRange(10)
                    .build("ai_npc"));

    @SubscribeEvent
    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(AI_NPC.get(), AiNpcEntity.createAttributes().build());
    }

    private ModEntities() {
    }
}
