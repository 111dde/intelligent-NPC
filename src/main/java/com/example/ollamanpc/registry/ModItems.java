package com.example.ollamanpc.registry;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.item.CompanionSpawnEggItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = OllamaNpcMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(OllamaNpcMod.MODID);

    public static final DeferredItem<Item> AI_NPC_SPAWN_EGG = ITEMS.registerItem(
            "ai_npc_spawn_egg",
            props -> new CompanionSpawnEggItem(ModEntities.AI_NPC.get(), 0x3B77C9, 0xEDEDED, props),
            new Item.Properties());

    @SubscribeEvent
    public static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(AI_NPC_SPAWN_EGG.get());
        }
    }

    private ModItems() {
    }
}
