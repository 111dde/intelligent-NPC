package com.example.ollamanpc.ai.behavior;

import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.NpcReactionPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Deterministic care: closer approach + a visible mood cue. Speech stays in CompanionEvents. */
public final class CompanionCare {

    public static final int CARE_APPROACH_TICKS = 20 * 8;

    public static void onTierReached(AiNpcEntity npc, ServerPlayer player, int tier) {
        if (npc == null) {
            return;
        }
        npc.beginCareApproach(CARE_APPROACH_TICKS);
        playCue(npc, cueForTier(tier));
    }

    public static void onGreeting(AiNpcEntity npc) {
        if (npc != null) {
            playCue(npc, "mood_care");
        }
    }

    public static void onProactiveCare(AiNpcEntity npc) {
        if (npc == null) {
            return;
        }
        npc.beginCareApproach(CARE_APPROACH_TICKS);
        playCue(npc, "mood_care");
    }

    private static String cueForTier(int tier) {
        if (tier >= 75) {
            return "mood_attached";
        }
        if (tier >= 50) {
            return "mood_care";
        }
        return "mood_care";
    }

    private static void playCue(AiNpcEntity npc, String reaction) {
        PacketDistributor.sendToPlayersTrackingEntity(npc, new NpcReactionPayload(npc.getId(), reaction));
    }

    private CompanionCare() {
    }
}
