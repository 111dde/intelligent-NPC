package com.example.ollamanpc.ai;

import com.example.ollamanpc.ai.memory.Episode;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.NpcReactionPayload;
import com.example.ollamanpc.persona.Persona;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/**
 * Physical interactions the player can trigger from the dialogue panel.
 *
 * Each one plays a reaction animation on the NPC and is fed to the model as an
 * event rather than a line of dialogue, so the NPC reacts in character instead of
 * the client deciding what happens.
 */
public final class NpcInteractions {

    public static final String GIFT = "gift";
    public static final String PAT_HEAD = "pat_head";
    public static final String HOLD_HAND = "hold_hand";
    public static final String TOUCH_FACE = "touch_face";

    public static void perform(ServerPlayer player, AiNpcEntity npc, String action) {
        switch (action) {
            case GIFT -> gift(player, npc);
            case PAT_HEAD -> react(player, npc, "（玩家伸手摸了摸你的头）", PAT_HEAD);
            case HOLD_HAND -> react(player, npc, "（玩家主动牵起了你的手）", HOLD_HAND);
            case TOUCH_FACE -> react(player, npc, "（玩家抬手碰了碰你的脸）", TOUCH_FACE);
            default -> {
                // Unknown action: ignore rather than guess.
            }
        }
    }

    private static void gift(ServerPlayer player, AiNpcEntity npc) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7你手上没有可以送出的东西。"));
            return;
        }

        ModConfig.Snapshot config = ModConfig.snapshot();
        String itemName = held.getHoverName().getString();
        double delta = affinityForGift(held, npc.persona(), config);
        boolean disliked = delta < 0;

        ItemStack gift = held.copyWithCount(1);
        held.shrink(1);

        // The NPC actually holds what it was given, so the model reflects the gift.
        // Anything already in that hand is dropped rather than silently destroyed.
        ItemStack previous = npc.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!previous.isEmpty()) {
            npc.spawnAtLocation(previous);
        }
        npc.setItemInHand(InteractionHand.MAIN_HAND, gift);
        npc.addAffinity(delta);
        if (disliked) {
            npc.roleState().setColdUntil(npc.level().getGameTime() + 20L * 60 * 3);
        }
        rememberGift(npc, player, itemName, disliked);
        player.swing(InteractionHand.MAIN_HAND);

        player.level().playSound(null, npc.blockPosition(), SoundEvents.ITEM_PICKUP,
                SoundSource.NEUTRAL, 0.6F, 1.4F);
        playReaction(npc, "gift_react");

        String event = disliked
                ? "（玩家把" + itemName + "塞给了你。你很反感这样东西）"
                : "（玩家把" + itemName + "送给了你）";
        NpcBrain.onInteraction(player, npc, event, delta, "礼物 " + itemName);
    }

    /**
     * Touching lands differently depending on where it happens: barely registers out
     * in the open, means far more somewhere that reads as shelter, a village, or a
     * fight. The scene decides the value, the config decides the size.
     */
    private static void react(ServerPlayer player, AiNpcEntity npc, String event, String reactionAnim) {
        SceneContext.Scene scene = SceneContext.detect(npc, player);
        double delta = SceneContext.affinityFor(scene, ModConfig.snapshot());

        npc.addAffinity(delta);
        rememberTouch(npc, player, scene, reactionAnim);
        player.swing(InteractionHand.MAIN_HAND);
        player.level().playSound(null, npc.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                SoundSource.NEUTRAL, 0.4F, 1.8F);
        playReaction(npc, reactionAnim);

        NpcBrain.onInteraction(player, npc, event, delta,
                "互动·" + SceneContext.describe(scene));
    }

    /** Broadcast to everyone who can see the NPC, not just the player who acted. */
    private static void playReaction(AiNpcEntity npc, String reaction) {
        PacketDistributor.sendToPlayersTrackingEntity(npc, new NpcReactionPayload(npc.getId(), reaction));
    }

    /**
     * Flowers and food are welcome; things that read as decay or death are not.
     * Anything else counts as a small, neutral gesture.
     */
    private static double affinityForGift(ItemStack stack, Persona persona, ModConfig.Snapshot config) {
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (persona.dislikedItems().contains(itemId)
                || stack.is(Items.WITHER_ROSE) || stack.is(Items.ROTTEN_FLESH)) {
            return config.affinityGiftDisliked();
        }
        if (persona.likedItems().contains(itemId) || stack.is(ItemTags.FLOWERS)) {
            return config.affinityGiftLiked();
        }
        return config.affinityGiftNeutral();
    }

    private static void rememberGift(AiNpcEntity npc, ServerPlayer player, String itemName, boolean disliked) {
        String text = disliked ? "给过" + itemName + "，反感" : "给过" + itemName;
        npc.roleState().addEpisode(new Episode(
                UUID.randomUUID().toString(),
                npc.level().getGameTime(),
                "gift",
                disliked ? 0.9F : 0.7F,
                text,
                player.getUUID().toString()), ModConfig.snapshot().memoryMaxEpisodes());
    }

    private static void rememberTouch(AiNpcEntity npc, ServerPlayer player,
                                      SceneContext.Scene scene, String action) {
        String verb = switch (action) {
            case PAT_HEAD -> "摸头";
            case HOLD_HAND -> "拉手";
            case TOUCH_FACE -> "摸脸";
            default -> "互动";
        };
        String prefix = scene == SceneContext.Scene.COMBAT ? "战斗中" : SceneContext.describe(scene);
        npc.roleState().addEpisode(new Episode(
                UUID.randomUUID().toString(),
                npc.level().getGameTime(),
                "touch",
                scene == SceneContext.Scene.COMBAT ? 0.6F : 0.35F,
                prefix + verb,
                player.getUUID().toString()), ModConfig.snapshot().memoryMaxEpisodes());
    }

    private NpcInteractions() {
    }
}
