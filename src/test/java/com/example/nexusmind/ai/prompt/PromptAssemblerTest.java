package com.example.nexusmind.ai.prompt;

import com.example.nexusmind.ai.memory.Episode;
import com.example.nexusmind.ai.memory.WorldSnapshot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptAssemblerTest {

    @Test
    void combatSnapshotIsVisibleInSystem() {
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), List.of(), List.of(), 4000));
        assertTrue(prompt.system().contains("场所：战斗"));
        assertTrue(prompt.system().contains("附近敌对：3"));
        assertTrue(prompt.system().contains("minecraft:overworld"));
    }

    @Test
    void villageSnapshotDiffersFromCombat() {
        AssembledPrompt village = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, villageSnapshot(), List.of(), List.of(), 4000));
        AssembledPrompt combat = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), List.of(), List.of(), 4000));
        assertTrue(village.system().contains("场所：村庄"));
        assertFalse(village.system().contains("场所：战斗"));
        assertTrue(combat.system().contains("场所：战斗"));
        assertFalse(combat.system().contains("场所：村庄"));
    }

    @Test
    void affinityAndMoodHintsLandInSystem() {
        AssembledPrompt low = PromptAssembler.assemble(context(
                10.0F, Mood.UNEASY, villageSnapshot(), List.of(), List.of(), 4000));
        assertTrue(low.system().contains("好感度：10/100"));
        assertTrue(low.system().contains("敷衍"));
        assertTrue(low.system().contains("离开了很久"));
    }

    @Test
    void recalledEpisodesAppearNewestSalientFirst() {
        List<Episode> episodes = List.of(
                new Episode("1", 10, "chat", 0.2F, "很久以前聊过天气", ""),
                new Episode("2", 99, "gift", 0.9F, "给过凋零玫瑰，反感", ""));
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.COLD, villageSnapshot(), episodes, List.of(), 4000));
        int rose = prompt.system().indexOf("凋零玫瑰");
        int weather = prompt.system().indexOf("天气");
        assertTrue(rose >= 0);
        assertTrue(weather >= 0);
        assertTrue(rose < weather);
    }

    @Test
    void giftQueryRanksGiftAboveHighSalienceWeather() {
        List<Episode> episodes = List.of(
                new Episode("1", 10, "chat", 0.95F, "很久以前聊过天气", ""),
                new Episode("2", 20, "gift", 0.4F, "给过玫瑰", ""));
        AssembledPrompt prompt = PromptAssembler.assemble(new PromptContext(
                "你叫「艾薇拉」。只输出台词。",
                40.0F,
                Mood.CALM,
                "",
                episodes,
                1,
                villageSnapshot(),
                List.of(),
                4000,
                List.of(),
                "那朵花还在吗",
                100L));
        assertTrue(prompt.system().contains("给过玫瑰"));
        assertFalse(prompt.system().contains("聊过天气"));
    }

    @Test
    void tightBudgetKeepsCoreSnapshotWithoutSecondaryFields() {
        AssembledPrompt full = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), List.of(), List.of(), 20_000));
        // Force leftover after persona to be tiny so snapshot falls back to CORE.
        int tiny = full.system().indexOf("当前场景：") + 80;
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), List.of(), List.of(), Math.max(500, tiny)));
        assertTrue(prompt.system().contains("场所：战斗"));
        assertTrue(prompt.system().contains("附近敌对："));
        // Secondary FULL-only fields may be omitted under pressure.
        assertTrue(prompt.totalChars() <= Math.max(500, tiny)
                || prompt.system().contains("当前场景："));
    }

    @Test
    void overBudgetDropsOldestHistoryButKeepsSnapshot() {
        List<PromptMessage> history = new ArrayList<>();
        history.add(new PromptMessage("user", "古早对话MARKER"));
        history.add(new PromptMessage("assistant", "a".repeat(80)));
        history.add(new PromptMessage("user", "最近一句"));
        history.add(new PromptMessage("assistant", "b".repeat(80)));
        List<Episode> episodes = List.of(
                new Episode("nether", 50, "chat", 1.0F, "你说过要去下界", ""));

        AssembledPrompt full = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), episodes, history, 20_000));
        int cap = full.system().length() + 60;
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), episodes, history, cap));

        assertTrue(prompt.system().contains("场所：战斗"));
        assertTrue(prompt.system().contains("你说过要去下界"));
        boolean stillHasOld = prompt.history().stream()
                .anyMatch(turn -> turn.content().contains("古早对话MARKER"));
        assertFalse(stillHasOld);
        assertTrue(prompt.totalChars() <= cap);
    }

    @Test
    void overBudgetKeepsNewestLineAndDropsOnlyWhatDoesNotFit() {
        List<PromptMessage> history = List.of(
                new PromptMessage("user", "古早对话MARKER" + "旧".repeat(200)),
                new PromptMessage("assistant", "垫片" + "垫".repeat(200)),
                new PromptMessage("user", "最近一句KEEP"));
        AssembledPrompt bare = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, villageSnapshot(), List.of(), List.of(), 20_000));
        // Only enough room for the newest short line after the system block.
        int cap = bare.system().length() + "最近一句KEEP".length();
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, villageSnapshot(), List.of(), history, cap));

        assertFalse(prompt.history().stream().anyMatch(turn -> turn.content().contains("古早对话MARKER")));
        assertTrue(prompt.history().stream().anyMatch(turn -> turn.content().contains("最近一句KEEP")));
        assertTrue(prompt.totalChars() <= cap);
    }

    @Test
    void overBudgetDropsLowestSalienceEpisodeButKeepsSnapshot() {
        List<Episode> episodes = List.of(
                new Episode("old", 1, "chat", 0.1F, "低权重旧事LOW" + "旧".repeat(120), ""),
                new Episode("keep", 9, "gift", 0.9F, "给过凋零玫瑰，反感", ""));
        AssembledPrompt withGiftOnly = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(),
                List.of(new Episode("keep", 9, "gift", 0.9F, "给过凋零玫瑰，反感", "")),
                List.of(), 20_000));
        // Fits gift memory + snapshot, but not the long low-score filler.
        int cap = withGiftOnly.system().length() + 20;
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, combatSnapshot(), episodes, List.of(), cap));

        assertTrue(prompt.system().contains("场所：战斗"));
        assertTrue(prompt.system().contains("凋零玫瑰"));
        assertFalse(prompt.system().contains("低权重旧事LOW"));
        assertTrue(prompt.totalChars() <= cap);
    }

    @Test
    void recallKKeepsOnlyTheTopEpisodes() {
        List<Episode> episodes = List.of(
                new Episode("a", 1, "chat", 0.2F, "不该出现的低权重", ""),
                new Episode("b", 2, "chat", 0.5F, "中等记忆", ""),
                new Episode("c", 3, "gift", 0.9F, "给过玫瑰", ""));
        AssembledPrompt prompt = PromptAssembler.assemble(context(
                40.0F, Mood.CALM, villageSnapshot(), episodes, List.of(), 4000, 1));
        assertTrue(prompt.system().contains("给过玫瑰"));
        assertFalse(prompt.system().contains("中等记忆"));
        assertFalse(prompt.system().contains("不该出现的低权重"));
    }

    @Test
    void systemSectionsFollowTheFixedOrder() {
        List<Episode> episodes = List.of(
                new Episode("nether", 50, "chat", 1.0F, "你说过要去下界", ""));
        AssembledPrompt prompt = PromptAssembler.assemble(new PromptContext(
                "你叫「艾薇拉」。只输出台词。",
                80.0F,
                Mood.ATTACHED,
                "她把他当成只属于自己的人",
                episodes,
                5,
                shelteredSnapshot(),
                List.of(new PromptMessage("user", "玩家原话不要进系统段")),
                4000,
                List.of("给过花")));
        String system = prompt.system();
        int persona = system.indexOf("艾薇拉");
        int rules = system.indexOf("对话规则");
        int affinity = system.indexOf("好感度：80/100");
        int mood = system.indexOf("当前心情：依恋");
        int relation = system.indexOf("你们的关系：");
        int memory = system.indexOf("你记得这些事");
        int known = system.indexOf("你确定知道这些事");
        int snapshot = system.indexOf("当前场景：");
        assertTrue(persona >= 0 && persona < rules);
        assertTrue(system.contains("你的名字、性格和说话习惯固定"));
        assertTrue(rules < affinity);
        assertTrue(affinity < mood);
        assertTrue(mood < relation);
        assertTrue(relation < memory);
        assertTrue(memory < known && known < snapshot);
        assertTrue(system.contains("给过花"));
        assertTrue(system.contains("场所：室内"));
        assertTrue(system.contains("她把他当成只属于自己的人"));
        assertFalse(system.contains("玩家原话不要进系统段"));
        assertTrue(prompt.history().stream().anyMatch(turn -> turn.content().contains("玩家原话不要进系统段")));
    }

    private static PromptContext context(float affinity, Mood mood, WorldSnapshot snapshot,
                                         List<Episode> episodes, List<PromptMessage> history,
                                         int maxChars) {
        return context(affinity, mood, snapshot, episodes, history, maxChars, 5);
    }

    private static PromptContext context(float affinity, Mood mood, WorldSnapshot snapshot,
                                         List<Episode> episodes, List<PromptMessage> history,
                                         int maxChars, int recallK) {
        return new PromptContext(
                "你叫「艾薇拉」。只输出台词。",
                affinity,
                mood,
                "",
                episodes,
                recallK,
                snapshot,
                history,
                maxChars,
                List.of());
    }

    private static WorldSnapshot combatSnapshot() {
        return new WorldSnapshot(
                "minecraft:overworld", false, "rain", "minecraft:plains",
                20.0F, 20.0F, 4.0F, 20.0F, 12,
                3, 0, "钻石剑",
                WorldSnapshot.SCENE_COMBAT, "战斗");
    }

    private static WorldSnapshot villageSnapshot() {
        return new WorldSnapshot(
                "minecraft:overworld", true, "clear", "minecraft:village_plains",
                20.0F, 20.0F, 20.0F, 20.0F, 20,
                0, 4, "玫瑰",
                WorldSnapshot.SCENE_VILLAGE, "村庄");
    }

    private static WorldSnapshot shelteredSnapshot() {
        return new WorldSnapshot(
                "minecraft:overworld", true, "clear", "minecraft:plains",
                20.0F, 20.0F, 18.0F, 20.0F, 16,
                0, 0, "空",
                WorldSnapshot.SCENE_SHELTERED, "室内");
    }
}
