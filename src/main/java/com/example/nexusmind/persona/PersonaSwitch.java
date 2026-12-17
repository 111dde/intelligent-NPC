package com.example.nexusmind.persona;

import com.example.nexusmind.ai.memory.Episode;
import com.example.nexusmind.ai.prompt.Mood;
import com.example.nexusmind.config.ModConfig;
import com.example.nexusmind.entity.AiNpcEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Changes only the persona id on the entity. Registry JSON is never rewritten.
 * Episodic memory stays; mood resets; affinity follows config.
 */
public final class PersonaSwitch {

    public static boolean apply(AiNpcEntity npc, String rawId) {
        if (npc == null || rawId == null || rawId.isBlank()) {
            return false;
        }
        String id = rawId.toLowerCase(Locale.ROOT);
        if (!PersonaRegistry.exists(id) || id.equals(npc.personaId())) {
            return false;
        }
        npc.setPersona(id);
        npc.roleState().clearCold();
        npc.roleState().setResolvedMood(Mood.CALM);
        ModConfig.Snapshot config = ModConfig.snapshot();
        if (config.resetAffinityOnPersonaSwitch()) {
            npc.setAffinityUnits((int) Math.round(config.affinityInitial()
                    * AiNpcEntity.AFFINITY_UNITS_PER_POINT));
        }
        UUID bound = npc.roleState().boundPlayerUuid();
        npc.roleState().addEpisode(new Episode(
                UUID.randomUUID().toString(),
                npc.level().getGameTime(),
                "persona",
                0.5F,
                "人设变更为" + npc.persona().displayName(),
                bound == null ? "" : bound.toString()), config.memoryMaxEpisodes());
        return true;
    }

    /** Cycles through registered personas in stable order. */
    public static boolean cycle(AiNpcEntity npc) {
        List<String> ids = new ArrayList<>(PersonaRegistry.all().keySet());
        if (ids.size() < 2) {
            return false;
        }
        int index = ids.indexOf(npc.personaId());
        String next = ids.get((index + 1 + ids.size()) % ids.size());
        return apply(npc, next);
    }

    private PersonaSwitch() {
    }
}
