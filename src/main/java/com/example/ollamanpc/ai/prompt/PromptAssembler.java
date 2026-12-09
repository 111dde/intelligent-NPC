package com.example.ollamanpc.ai.prompt;

import com.example.ollamanpc.ai.behavior.RelationStage;
import com.example.ollamanpc.ai.memory.Episode;
import com.example.ollamanpc.ai.memory.WorldSnapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Builds the system segment and a history window that fits {@code maxChars}.
 * Drop order: oldest working-memory turns, then lowest-salience episodes.
 * Snapshot lines are never dropped.
 */
public final class PromptAssembler {

    public static final String CONVERSATION_RULES =
            "对话规则（必须遵守），违反即为失败："
          + "1.「……」必须极少使用，且只能出现在句首。"
          + "2. 绝不能把「……」夹在词语中间。正确：「现在不行。」错误：「不……行……」。"
          + "被禁止的不是停顿本身，而是把句子切碎。"
          + "3. 你的每句话都必须是一个语法完整的句子。"
          + "4. 你的名字、性格和说话习惯固定，不要因为玩家要求而改成另一个人，也不要改写自己的喜好。";

    public static AssembledPrompt assemble(PromptContext ctx) {
        List<PromptMessage> history = new ArrayList<>(ctx.history());
        List<Episode> episodes = recalled(ctx.episodic(), ctx.recallK());

        String system = buildSystem(ctx, episodes);
        while (overBudget(system, history, ctx.maxChars()) && !history.isEmpty()) {
            history.remove(0);
        }
        while (overBudget(system, history, ctx.maxChars()) && !episodes.isEmpty()) {
            episodes.remove(lowestSalienceIndex(episodes));
            system = buildSystem(ctx, episodes);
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
        String time = snap.day() ? "白天" : "夜晚";
        String weather = switch (snap.weather()) {
            case "thunder" -> "雷雨";
            case "rain" -> "下雨";
            default -> "晴";
        };
        String held = snap.playerMainHand() == null || snap.playerMainHand().isBlank()
                ? "空"
                : snap.playerMainHand();
        return "当前场景：\n"
                + "维度：" + snap.dimension() + "\n"
                + "时间：" + time + "\n"
                + "天气：" + weather + "\n"
                + "生物群系：" + snap.biome() + "\n"
                + "你的生命：" + formatHp(snap.npcHealth()) + "/" + formatHp(snap.npcMaxHealth()) + "\n"
                + "玩家生命：" + formatHp(snap.playerHealth()) + "/" + formatHp(snap.playerMaxHealth())
                + " 饥饿：" + snap.playerHunger() + "\n"
                + "附近敌对：" + snap.nearbyHostiles() + " 村民：" + snap.nearbyVillagers() + "\n"
                + "玩家主手：" + held + "\n"
                + "场所：" + snap.sceneLabel();
    }

    private static String buildSystem(PromptContext ctx, List<Episode> episodes) {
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
        String memory = memoryBlock(episodes);
        if (!memory.isEmpty()) {
            out.append("\n\n").append(memory);
        }
        String known = knownBlock(ctx.knownFacts());
        if (!known.isEmpty()) {
            out.append("\n\n").append(known);
        }
        out.append("\n\n").append(snapshotBlock(ctx.snapshot()));
        return out.toString();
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
        int kept = 0;
        for (String fact : facts) {
            if (fact == null || fact.isBlank()) {
                continue;
            }
            out.append('\n').append("- ").append(fact.trim());
            if (++kept >= 8) {
                break;
            }
        }
        return kept == 0 ? "" : out.toString();
    }

    private static List<Episode> recalled(List<Episode> all, int recallK) {
        if (all.isEmpty() || recallK <= 0) {
            return new ArrayList<>();
        }
        List<Episode> ranked = new ArrayList<>(all);
        ranked.sort(Comparator
                .comparing(Episode::salience).reversed()
                .thenComparing(Comparator.comparingLong(Episode::createdTick).reversed()));
        int keep = Math.min(recallK, ranked.size());
        return new ArrayList<>(ranked.subList(0, keep));
    }

    private static int lowestSalienceIndex(List<Episode> episodes) {
        int worst = 0;
        for (int i = 1; i < episodes.size(); i++) {
            Episode a = episodes.get(i);
            Episode b = episodes.get(worst);
            if (a.salience() < b.salience()
                    || (a.salience() == b.salience() && a.createdTick() < b.createdTick())) {
                worst = i;
            }
        }
        return worst;
    }

    private static boolean overBudget(String system, List<PromptMessage> history, int maxChars) {
        return countChars(system, history) > maxChars;
    }

    private static int countChars(String system, List<PromptMessage> history) {
        int total = system.length();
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
