package com.example.ollamanpc.item;

import com.example.ollamanpc.world.CompanionSpawner;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;

/**
 * A spawn egg that refuses to make a second companion.
 * <p>
 * Largely a safety net: {@link CompanionSpawner} already places her on its own
 * and adopts one it finds, so the egg is only useful in a world that has none -
 * or to put her back after she was removed by other means.
 */
public class CompanionSpawnEggItem extends SpawnEggItem {

    public CompanionSpawnEggItem(EntityType<? extends Mob> type, int backgroundColor,
                                 int highlightColor, Properties properties) {
        super(type, backgroundColor, highlightColor, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide
                && level instanceof ServerLevel serverLevel
                && CompanionSpawner.hasCompanion(serverLevel.getServer())) {
            player.displayClientMessage(Component
                    .translatable("message.ollamanpc.already_here")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        return super.use(level, player, hand);
    }
}
