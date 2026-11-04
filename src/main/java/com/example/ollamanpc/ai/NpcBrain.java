package com.example.ollamanpc.ai;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.NpcReplyPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Duration;

/** Server-side orchestration: fire the request, then hop back to write the result. */
public final class NpcBrain {

    private static final String GRAY = "§7";
    private static final String WHITE = "§f";
    private static final String RED = "§c";
    private static final String PINK = "§d";

    /** Applies to every persona: stops the model from looping on repeated input. */
    private static final String CONVERSATION_RULES =
            "对话规则（必须遵守），违反即为失败："
          + "1.「……」必须极少使用，且只能出现在句首。"
          + "2. 绝不能把「……」夹在词语中间。正确：「现在不行。」错误：「不……行……」。"
          + "被禁止的不是停顿本身，而是把句子切碎。"
          + "3. 你的每句话都必须是一个语法完整的句子。";

    public static void onPlayerMessage(ServerPlayer player, AiNpcEntity npc, String message) {
        npc.addAffinity(ModConfig.snapshot().affinityPerMessage());
        player.sendSystemMessage(Component.literal(
                GRAY + "[你 -> " + npc.getName().getString() + "] " + WHITE + message));
        respond(player, npc, message, "\"" + message + "\"");
    }

    /**
     * A physical interaction (gift, head pat...). It is fed to the model as an event
     * in the user turn, so the NPC is the one deciding how to react.
     */
    public static void onInteraction(ServerPlayer player, AiNpcEntity npc, String event,
                                     double affinityDelta, String label) {
        player.sendSystemMessage(Component.literal(
                GRAY + "[" + label + "] " + PINK + "好感度 " + formatDelta(affinityDelta)
                        + "  (§7" + Math.round(npc.affinity()) + "/100§d)"));
        respond(player, npc, event, label + " " + formatDelta(affinityDelta));
    }

    private static void respond(ServerPlayer player, AiNpcEntity npc, String userTurn, String logText) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        String name = npc.getName().getString();
        if (npc.isThinking()) {
            player.sendSystemMessage(Component.literal(GRAY + "[" + name + "] 还在想上一句话..."));
            return;
        }

        ModConfig.Snapshot config = ModConfig.snapshot();
        npc.setThinking(true);
        npc.conversation().addUser(userTurn);
        npc.showSpeech("...", 20 * 30);
        OllamaNpcMod.LOGGER.info("[OllamaNPC] -> {} ({}) | {}", name, npc.personaId(), logText);

        String systemPrompt = systemPromptFor(npc, config);
        long startedAt = System.nanoTime();

        OllamaClient.INSTANCE
                .chat(config.baseUrl(), config.model(),
                        npc.conversation().window(systemPrompt, config.maxHistoryTurns()),
                        Duration.ofSeconds(config.timeoutSeconds()))
                .whenComplete((reply, error) -> {
                    if (!server.isRunning()) {
                        return;
                    }
                    // Hop from the HTTP thread back onto the server thread before
                    // touching the entity or the level.
                    server.execute(() -> {
                        if (npc.isRemoved()) {
                            return;
                        }
                        npc.setThinking(false);

                        if (error != null) {
                            OllamaNpcMod.LOGGER.warn("[OllamaNPC] request failed", error);
                            npc.showSpeech("(说不出话来)", 60);
                            player.sendSystemMessage(Component.literal(
                                    RED + "[" + name + "] 请求失败：" + error.getMessage()));
                            return;
                        }

                        long millis = (System.nanoTime() - startedAt) / 1_000_000L;
                        OllamaNpcMod.LOGGER.info("[OllamaNPC] <- {} | {} ms | \"{}\"", name, millis, reply);

                        npc.conversation().addAssistant(reply);
                        npc.showSpeech(reply, config.speechTtlTicks());
                        PacketDistributor.sendToPlayer(player, new NpcReplyPayload(npc.getId(), reply));
                    });
                });
    }

    private static String systemPromptFor(AiNpcEntity npc, ModConfig.Snapshot config) {
        String personaPrompt = npc.persona().prompt();
        String base = (personaPrompt == null || personaPrompt.isBlank())
                ? config.systemPrompt()
                : personaPrompt;
        return base + "\n\n" + CONVERSATION_RULES + "\n" + affinityHint(npc.affinity());
    }

    /**
     * Affinity goes into the prompt rather than being merely displayed, so the number
     * changes how the NPC behaves instead of being decoration.
     */
    private static String affinityHint(float affinity) {
        String mood;
        if (affinity < 25.0F) {
            mood = "你几乎不想理他，回答要极短、敷衍、带明显的距离感。";
        } else if (affinity < 50.0F) {
            mood = "你对他还有些防备，语气偏冷，不会主动多说。";
        } else if (affinity < 75.0F) {
            mood = "你已经有些在意他，但嘴上不肯承认。";
        } else {
            mood = "你已经离不开他了，会不自觉地流露依恋，然后立刻用冷淡掩饰过去。";
        }
        return "当前对玩家的好感度：" + Math.round(affinity) + "/100。" + mood;
    }

    /** Whole numbers print clean; halves keep one decimal. */
    private static String formatDelta(double delta) {
        String sign = delta >= 0 ? "+" : "";
        if (delta == Math.floor(delta)) {
            return sign + (int) delta;
        }
        return sign + String.format("%.1f", delta);
    }

    private NpcBrain() {
    }
}
