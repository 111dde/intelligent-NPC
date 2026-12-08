package com.example.ollamanpc.ai;

import com.example.ollamanpc.ai.memory.Episode;
import com.example.ollamanpc.ai.memory.ImportantMemory;
import com.example.ollamanpc.ai.memory.RelationFact;
import com.example.ollamanpc.world.CompanionData;
import com.example.ollamanpc.world.CompanionMover;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.MemoryViewPayload;
import com.example.ollamanpc.network.NpcReactionPayload;
import com.example.ollamanpc.persona.Persona;
import com.example.ollamanpc.persona.PersonaReactions;
import com.example.ollamanpc.persona.PersonaSwitch;
import com.example.ollamanpc.persona.PersonaTaste;
import net.minecraft.core.BlockPos;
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

import java.util.List;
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
    public static final String FOLLOW = "follow";
    public static final String STAY = "stay";
    public static final String RECALL = "recall";
    public static final String MEMORY = "memory";
    public static final String PERSONA = "persona";

    public static void perform(ServerPlayer player, AiNpcEntity npc, String action) {
        switch (action) {
            case GIFT -> gift(player, npc);
            case PAT_HEAD -> react(player, npc, PAT_HEAD);
            case HOLD_HAND -> react(player, npc, HOLD_HAND);
            case TOUCH_FACE -> react(player, npc, TOUCH_FACE);
            case FOLLOW -> follow(player, npc);
            case STAY -> stay(player, npc);
            case RECALL -> recall(player, npc);
            case MEMORY -> showMemory(player, npc);
            case PERSONA -> switchPersona(player, npc);
            default -> {
                // Unknown action: ignore rather than guess.
            }
        }
    }

    private static void switchPersona(ServerPlayer player, AiNpcEntity npc) {
        if (!PersonaSwitch.cycle(npc)) {
            player.sendSystemMessage(Component.translatable("message.ollamanpc.persona.unchanged"));
            return;
        }
        player.sendSystemMessage(Component.translatable(
                "command.ollamanpc.persona.set", npc.persona().displayName()));
    }

    private static void follow(ServerPlayer player, AiNpcEntity npc) {
        npc.setOrderedWait(false);
        player.sendSystemMessage(Component.translatable("command.ollamanpc.follow"));
    }

    private static void stay(ServerPlayer player, AiNpcEntity npc) {
        npc.setOrderedWait(true);
        npc.getNavigation().stop();
        player.sendSystemMessage(Component.translatable("command.ollamanpc.wait"));
    }

    private static void recall(ServerPlayer player, AiNpcEntity npc) {
        if (player.getServer() == null) {
            return;
        }
        BlockPos before = npc.blockPosition();
        var dimension = npc.level().dimension();
        AiNpcEntity moved = CompanionMover.bring(player.getServer(), player);
        boolean arrived = moved != null
                && (!moved.blockPosition().equals(before) || !moved.level().dimension().equals(dimension));
        player.sendSystemMessage(Component.translatable(arrived
                ? "message.ollamanpc.recalled"
                : "message.ollamanpc.recall_failed"));
    }

    private static void showMemory(ServerPlayer player, AiNpcEntity npc) {
        List<String> places = player.getServer() == null
                ? List.of()
                : CompanionData.get(player.getServer()).placeLabels();
        String text = ImportantMemory.join(ImportantMemory.lines(
                places, npc.roleState().relationFacts(), npc.roleState().episodes()));
        PacketDistributor.sendToPlayer(player, new MemoryViewPayload(npc.getId(), text));
    }

    private static void gift(ServerPlayer player, AiNpcEntity npc) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            player.sendSystemMessage(Component.literal("§7你手上没有可以送出的东西。"));
            return;
        }

        ModConfig.Snapshot config = ModConfig.snapshot();
        String itemName = held.getHoverName().getString();
        PersonaTaste.Kind taste = tasteOf(held, npc.persona());
        double delta = switch (taste) {
            case LIKED -> config.affinityGiftLiked();
            case DISLIKED -> config.affinityGiftDisliked();
            case NEUTRAL -> config.affinityGiftNeutral();
        };
        boolean disliked = taste == PersonaTaste.Kind.DISLIKED;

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
        npc.roleState().addRelationFact(RelationFact.confirmed(
                npc.level().getGameTime(),
                RelationFact.SOURCE_GIFT,
                disliked ? "给过" + itemName + "，反感" : "给过" + itemName,
                player.getUUID().toString()));
        player.swing(InteractionHand.MAIN_HAND);

        player.level().playSound(null, npc.blockPosition(), SoundEvents.ITEM_PICKUP,
                SoundSource.NEUTRAL, 0.6F, 1.4F);
        playReaction(npc, "gift_react");

        String event = PersonaReactions.giftEvent(npc.personaId(), itemName, disliked);
        NpcBrain.onInteraction(player, npc, event, delta, "礼物 " + itemName);
    }

    /**
     * Touching lands differently depending on where it happens, and each persona
     * takes the same touch with a different scale and stage line.
     */
    private static void react(ServerPlayer player, AiNpcEntity npc, String reactionAnim) {
        SceneContext.Scene scene = SceneContext.detect(npc, player);
        double delta = SceneContext.affinityFor(scene, ModConfig.snapshot())
                * PersonaReactions.touchScale(npc.personaId(), reactionAnim);

        npc.addAffinity(delta);
        rememberTouch(npc, player, scene, reactionAnim);
        player.swing(InteractionHand.MAIN_HAND);
        player.level().playSound(null, npc.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE,
                SoundSource.NEUTRAL, 0.4F, 1.8F);
        playReaction(npc, reactionAnim);

        NpcBrain.onInteraction(player, npc,
                PersonaReactions.touchEvent(npc.personaId(), reactionAnim),
                delta,
                "互动·" + SceneContext.describe(scene));
    }

    /** Broadcast to everyone who can see the NPC, not just the player who acted. */
    private static void playReaction(AiNpcEntity npc, String reaction) {
        PacketDistributor.sendToPlayersTrackingEntity(npc, new NpcReactionPayload(npc.getId(), reaction));
    }

    private static PersonaTaste.Kind tasteOf(ItemStack stack, Persona persona) {
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        boolean flower = stack.is(ItemTags.FLOWERS);
        boolean decay = stack.is(Items.WITHER_ROSE) || stack.is(Items.ROTTEN_FLESH);
        return PersonaTaste.of(persona, itemId, flower, decay);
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
