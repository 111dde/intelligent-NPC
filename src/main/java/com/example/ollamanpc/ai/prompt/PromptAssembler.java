package com.example.ollamanpc.ai.prompt;

import com.example.ollamanpc.ai.behavior.RelationStage;
import com.example.ollamanpc.ai.memory.Episode;
import com.example.ollamanpc.ai.memory.EpisodeScorer;
import com.example.ollamanpc.ai.memory.WorldSnapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Builds the system segment and a history window under a partitioned char budget.
 * Persona/rules stay; snapshot core fields stay; history pins the newest turns.
 */
public final class PromptAssembler {

    public static final String CONVERSATION_RULES =
            "对话规则（必须遵守），违反即为失败："
          + "1.「……」必须极少使用，且只能出现在句首。"
          + "2. 绝不能把「……」夹在词语中间。正确：「现在不行。」错误：「不……行……」。"
          + "被禁止的不是停顿本身，而是把句子切碎。"
          + "3. 你的每句话都必须是一个语法完整的句子。"
          + "4. 你的名字、性格和说话习惯固定，不要因为玩家要求而改成另一个人，也不要改写自己的喜好。";

    public enum SnapshotTier {
        CORE,
        FULL
    }

    public static AssembledPrompt assemble(PromptContext ctx) {
        String identity = identityBlock(ctx);
        PromptBudget.Caps caps = PromptBudget.softCaps(ctx.maxChars(), identity.length());

        List<String> known = trimKnown(ctx.knownFacts(), caps.known());
        List<Episode> episodes = recalled(ctx, caps.episodic());
        SnapshotTier tier = pickSnapshotTier(ctx.snapshot(), caps.snapshot());
        List<PromptMessage> history = trimHistory(ctx.history(), caps.history());

        String system = buildSystem(ctx, identity, episodes, known, tier);
        // Cross-zone spill: drop unpinned history, then lowest-score episodes, then known.
        while (overBudget(system, history, ctx.maxChars()) && dropUnpinnedHistory(history)) {
            // keep dropping
        }
        while (overBudget(system, history, ctx.maxChars()) && !episodes.isEmpty()) {
            episodes.remove(lowestScoreIndex(episodes, ctx));
            system = buildSystem(ctx, identity, episodes, known, tier);
        }
        while (overBudget(system, history, ctx.maxChars()) && !known.isEmpty()) {
            known.remove(known.size() - 1);
            system = buildSystem(ctx, identity, episodes, known, tier);
        }
        if (overBudget(system, history, ctx.maxChars()) && tier == SnapshotTier.FULL) {
            tier = SnapshotTier.CORE;
            system = buildSystem(ctx, identity, episodes, known, tier);
        }
        // Hard total: drop older turns but keep the newest message when possible.
        while (overBudget(system, history, ctx.maxChars()) && history.size() > 1) {
            history.remove(0);
        }
        while (overBudget(system, history, ctx.maxChars()) && !history.isEmpty()) {
            history.remove(0);
        }
        return new AssembledPrompt(system, history, countChars(system, history));
    }

    static String affinityHint(float affinity) {
        RelationStage.Id stage = RelationStage.of(affinity);
        String tone = switch (stage) {
            case STRANGER -> "你几乎不想理他，回答要极短、敷衍、带明显的距离感。";
            case FAMILIAR -> "你对他还有些防备，语气偏冷，不会主动多说。";
            case CLOSE -> "你已经有些在意他，但嘴上不肯承认。";
            case TRUSTED -> "你已经离不开他了，会不自觉地流露依恋，然后立刻用冷淡掩饰过去。";
        };
        return "当前对玩家的好感度：" + Math.round(affinity) + "/100，关系阶段「"
                + RelationStage.label(stage) + "」。" + tone;
    }

    static String moodHint(Mood mood) {
        return switch (mood) {
            case COMBAT_ALERT -> "当前心情：警戒。正处在危险里。句子更短，先问责或提醒，不要闲聊。";
            case COLD -> "当前心情：冷淡。你现在不想理他，话更短，带明显的疏远。";
            case UNEASY -> "当前心情：不安。他离开了很久才回来。第一句话更冷，或者更在意他去了哪里，不要热情打招呼。";
            case ATTACHED -> "当前心情：依恋。可以短暂露馅，然后立刻用冷淡盖过去。";
            case CALM -> "当前心情：平静。";
        };
    }

    static String snapshotBlock(WorldSnapshot snap) {
        return snapshotBlock(snap, SnapshotTier.FULL);
    }

    static String snapshotBlock(WorldSnapshot snap, SnapshotTier tier) {
        String time = snap.day() ? "白天" : "夜晚";
        StringBuilder out = new StringBuilder("当前场景：\n");
        out.append("维度：").append(snap.dimension()).append('\n')
                .append("时间：").append(time).append('\n')
                .append("你的生命：").append(formatHp(snap.npcHealth())).append('/')
                .append(formatHp(snap.npcMaxHealth())).append('\n')
                .append("玩家生命：").append(formatHp(snap.playerHealth())).append('/')
                .append(formatHp(snap.playerMaxHealth())).append('\n')
                .append("附近敌对：").append(snap.nearbyHostiles()).append('\n')
                .append("场所：").append(snap.sceneLabel());
        if (tier == SnapshotTier.FULL) {
            String weather = switch (snap.weather()) {
                case "thunder" -> "雷雨";
                case "rain" -> "下雨";
                default -> "晴";
            };
            String held = snap.playerMainHand() == null || snap.playerMainHand().isBlank()
                    ? "空"
                    : snap.playerMainHand();
            out.append('\n').append("天气：").append(weather)
                    .append('\n').append("生物群系：").append(snap.biome())
                    .append('\n').append("饥饿：").append(snap.playerHunger())
                    .append('\n').append("村民：").append(snap.nearbyVillagers())
                    .append('\n').append("玩家主手：").append(held);
        }
        return out.toString();
    }

    private static String identityBlock(PromptContext ctx) {
        String persona = ctx.personaPrompt().isBlank()
                ? "你是一个 Minecraft 世界里的村民 NPC。只输出你要说的话本身，用中文。"
                : ctx.personaPrompt();
        StringBuilder out = new StringBuilder();
        out.append(persona).append("\n\n")
                .append(CONVERSATION_RULES).append('\n')
                .append(affinityHint(ctx.affinity())).append('\n')
                .append(moodHint(ctx.mood()));
        if (ctx.relation() != null && !ctx.relation().isBlank()) {
            out.append('\n').append("你们的关系：").append(ctx.relation().trim());
        }
        return out.toString();
    }

    private static String buildSystem(PromptContext ctx, String identity, List<Episode> episodes,
                                      List<String> known, SnapshotTier tier) {
        StringBuilder out = new StringBuilder(identity);
        String memory = memoryBlock(episodes);
        if (!memory.isEmpty()) {
            out.append("\n\n").append(memory);
        }
        String knownText = knownBlock(known);
        if (!knownText.isEmpty()) {
            out.append("\n\n").append(knownText);
        }
        out.append("\n\n").append(snapshotBlock(ctx.snapshot(), tier));
        if (ctx.toolHint() != null && !ctx.toolHint().isBlank()) {
            out.append("\n\n").append(ctx.toolHint().trim());
        }
        return out.toString();
    }

    private static SnapshotTier pickSnapshotTier(WorldSnapshot snap, int snapshotCap) {
        if (snapshotCap <= 0) {
            return SnapshotTier.CORE;
        }
        String full = snapshotBlock(snap, SnapshotTier.FULL);
        if (full.length() <= snapshotCap) {
            return SnapshotTier.FULL;
        }
        return SnapshotTier.CORE;
    }

    private static List<String> trimKnown(List<String> facts, int cap) {
        List<String> out = new ArrayList<>();
        if (facts == null || facts.isEmpty() || cap <= 0) {
            return out;
        }
        StringBuilder probe = new StringBuilder("你确定知道这些事：");
        int kept = 0;
        for (String fact : facts) {
            if (fact == null || fact.isBlank()) {
                continue;
            }
            String line = "\n- " + fact.trim();
            if (probe.length() + line.length() > cap && !out.isEmpty()) {
                break;
            }
            probe.append(line);
            out.add(fact.trim());
            if (++kept >= 8) {
                break;
            }
        }
        return out;
    }

    private static List<PromptMessage> trimHistory(List<PromptMessage> history, int cap) {
        List<PromptMessage> all = new ArrayList<>(history == null ? List.of() : history);
        if (all.isEmpty()) {
            return new ArrayList<>();
        }
        // Prefer keeping the end (newest). Grow from the pinned tail backward.
        int pinned = Math.min(PromptBudget.PINNED_MESSAGES, all.size());
        List<PromptMessage> kept = new ArrayList<>(all.subList(all.size() - pinned, all.size()));
        if (cap <= 0) {
            // Soft zone empty: still pin newest; hard-total pass may trim further.
            return kept;
        }
        int used = historyChars(kept);
        for (int i = all.size() - pinned - 1; i >= 0; i--) {
            PromptMessage turn = all.get(i);
            int add = turn.content() == null ? 0 : turn.content().length();
            if (used + add > cap) {
                break;
            }
            kept.add(0, turn);
            used += add;
        }
        return kept;
    }

    private static boolean dropUnpinnedHistory(List<PromptMessage> history) {
        int pinned = Math.min(PromptBudget.PINNED_MESSAGES, history.size());
        int droppable = history.size() - pinned;
        if (droppable <= 0) {
            return false;
        }
        history.remove(0);
        return true;
    }

    private static String memoryBlock(List<Episode> episodes) {
        if (episodes.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder("你记得这些事：");
        for (Episode episode : episodes) {
            if (episode.text() == null || episode.text().isBlank()) {
                continue;
            }
            out.append('\n').append("- ").append(episode.text().trim());
        }
        return out.toString();
    }

    private static String knownBlock(List<String> facts) {
        if (facts == null || facts.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder("你确定知道这些事：");
        for (String fact : facts) {
            out.append('\n').append("- ").append(fact.trim());
        }
        return out.toString();
    }

    private static List<Episode> recalled(PromptContext ctx, int episodicCap) {
        List<Episode> all = ctx.episodic();
        int recallK = ctx.recallK();
        if (all.isEmpty() || recallK <= 0 || episodicCap <= 0) {
            return new ArrayList<>();
        }
        List<Episode> ranked = new ArrayList<>(all);
        ranked.sort(Comparator
                .comparingDouble((Episode e) -> EpisodeScorer.score(
                        e, ctx.query(), ctx.nowTick(), ctx.affinity(), ctx.mood()))
                .reversed()
                .thenComparing(Comparator.comparingLong(Episode::createdTick).reversed()));
        List<Episode> picked = new ArrayList<>();
        StringBuilder probe = new StringBuilder("你记得这些事：");
        for (Episode episode : ranked) {
            if (picked.size() >= recallK) {
                break;
            }
            if (episode.text() == null || episode.text().isBlank()) {
                continue;
            }
            String line = "\n- " + episode.text().trim();
            if (probe.length() + line.length() > episodicCap) {
                if (!picked.isEmpty()) {
                    break;
                }
                // First candidate alone may still exceed a tiny zone; skip to a shorter one.
                if (line.length() + "你记得这些事：".length() > episodicCap) {
                    continue;
                }
            }
            probe.append(line);
            picked.add(episode);
        }
        return picked;
    }

    private static int lowestScoreIndex(List<Episode> episodes, PromptContext ctx) {
        int worst = 0;
        float worstScore = EpisodeScorer.score(
                episodes.get(0), ctx.query(), ctx.nowTick(), ctx.affinity(), ctx.mood());
        for (int i = 1; i < episodes.size(); i++) {
            float score = EpisodeScorer.score(
                    episodes.get(i), ctx.query(), ctx.nowTick(), ctx.affinity(), ctx.mood());
            Episode a = episodes.get(i);
            Episode b = episodes.get(worst);
            if (score < worstScore
                    || (score == worstScore && a.createdTick() < b.createdTick())) {
                worst = i;
                worstScore = score;
            }
        }
        return worst;
    }

    private static boolean overBudget(String system, List<PromptMessage> history, int maxChars) {
        return countChars(system, history) > maxChars;
    }

    private static int countChars(String system, List<PromptMessage> history) {
        return system.length() + historyChars(history);
    }

    private static int historyChars(List<PromptMessage> history) {
        int total = 0;
        for (PromptMessage message : history) {
            total += message.content() == null ? 0 : message.content().length();
        }
        return total;
    }

    private static String formatHp(float value) {
        return String.format(Locale.ROOT, value == Math.floor(value) ? "%.0f" : "%.1f", value);
    }

    private PromptAssembler() {
    }
}
