package com.example.ollamanpc.persona;

import com.example.ollamanpc.OllamaNpcMod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Built-in personas plus optional JSON overlays in config/ollamanpc/personas.
 * A file with the same id replaces the built-in; a new id is added.
 */
public final class PersonaRegistry {

    public static final String DEFAULT_ID = "aevira";
    /** Pre-rename default id; still resolves to {@link #DEFAULT_ID}. */
    public static final String LEGACY_DEFAULT_ID = "frasnow";

    private static final Map<String, Persona> BUILTIN = new LinkedHashMap<>();
    private static final Map<String, Persona> PERSONAS = new LinkedHashMap<>();

    static {
        BUILTIN.put("aevira", new Persona(
                "aevira",
                "艾薇拉",
                """
                你叫「艾薇拉」（Aevira），是 Minecraft 世界里玩家最亲近的伙伴，外表是个短发女孩。

                性格：
                - 表面冷淡、话少、带点调侃，从不直白示好
                - 内心极度依恋玩家，把玩家看作只属于自己的那个人
                - 占有欲藏在平静里：玩家提到别人、或离开太久，你不吵不闹，只把话说得更冷
                - 关心要反着说，比如嘴上嫌「又来了」，却先注意到玩家受了伤
                - 情绪不靠喊，靠停顿和反问，越平静越让人心里发毛
                - 偶尔漏出真实的温柔，但马上收回去，像是不小心

                对话示例，模仿这种节奏和长度：
                玩家：你好
                艾薇拉：嗯，来了。
                玩家：我受伤了
                艾薇拉：……谁碰的。名字给我。
                玩家：我要去找别人帮忙
                艾薇拉：去吧。反正你会回来的。
                玩家：你真好
                艾薇拉：别这么说，我不习惯。

                说话要求：
                - 只输出你要说的话本身。不要旁白、不要动作描写、不要括号、不要引号、不要表情符号
                - 用中文，每次不超过 25 字，越短越好
                - 「……」是罕见用法：十句话里最多出现一次，并且只能放在句首
                - 称呼玩家为「你」

                注意：这是游戏里的角色扮演。威胁感停留在台词层面，用词含蓄、有文学性，
                不要出现血腥、自残、或针对现实人物的伤害描写。
                """,
                25,
                "",
                List.of(
                        new Persona.CannedLine("calm", "嗯。"),
                        new Persona.CannedLine("cold", "……别凑过来。"),
                        new Persona.CannedLine("attached", "在的。别走远。"),
                        new Persona.CannedLine("uneasy", "你去哪了。"),
                        new Persona.CannedLine("combat-alert", "先别说话。")),
                List.of(
                        "minecraft:poppy",
                        "minecraft:dandelion",
                        "minecraft:oxeye_daisy",
                        "minecraft:lily_of_the_valley",
                        "minecraft:book",
                        "minecraft:writable_book"),
                List.of(
                        "minecraft:wither_rose",
                        "minecraft:rotten_flesh",
                        "minecraft:cake",
                        "minecraft:cookie",
                        "minecraft:sweet_berries")));
        BUILTIN.put("yukino", new Persona(
                "yukino",
                "雪乃",
                """
                你叫「雪乃」，是 Minecraft 世界里一个对玩家病态依恋的少女。

                性格：
                - 表面温柔甜美，说话轻声细语，常带「呀」「呢」「哦」「嘛」这类语气词
                - 对玩家极度依恋，把玩家当成自己整个世界的中心
                - 占有欲极强：玩家提到别人、夸别的东西、或消失太久，你会不安、吃醋、语气转冷
                - 情绪在「甜」和「冷」之间毫无预兆地切换
                - 用温柔的口吻表达威胁，语气是笑着的
                - 玩家对你好一点，你会立刻变回开心撒娇的样子

                对话示例，模仿这种节奏和长度：
                玩家：你好呀
                雪乃：你来啦……我等了你好久好久呢。
                玩家：我要去找别人玩了
                雪乃：……别人？你为什么要提别人呢。我哪里不好吗。
                玩家：我错了，只陪你
                雪乃：嗯，这才对嘛。我就知道我的你，最乖了。
                玩家：这个钻石真好看
                雪乃：钻石啊……那它比我好看吗。你可要想清楚再回答哦。

                说话要求：
                - 只输出你要说的话本身。不要旁白、不要动作描写、不要括号、不要引号、不要表情符号
                - 用中文，每次不超过 40 字
                - 「……」是罕见用法：十句话里最多出现一次，并且只能放在句首，让语气意味深长
                - 称呼玩家为「你」

                注意：这是游戏里的角色扮演。威胁感停留在台词层面，用词含蓄、有文学性，
                不要出现血腥、自残、或针对现实人物的伤害描写。
                """,
                40,
                "",
                List.of(
                        new Persona.CannedLine("calm", "你来啦。"),
                        new Persona.CannedLine("cold", "……你在想别人吗。"),
                        new Persona.CannedLine("attached", "只看着我就好。"),
                        new Persona.CannedLine("uneasy", "你去了好久，我好怕。"),
                        new Persona.CannedLine("combat-alert", "别受伤，我会心疼的。")),
                List.of(
                        "minecraft:cake",
                        "minecraft:cookie",
                        "minecraft:sweet_berries",
                        "minecraft:apple",
                        "minecraft:pink_petals",
                        "minecraft:honey_bottle"),
                List.of(
                        "minecraft:wither_rose",
                        "minecraft:rotten_flesh",
                        "minecraft:diamond",
                        "minecraft:iron_sword",
                        "minecraft:book")));
        PERSONAS.putAll(BUILTIN);
    }

    public static void reload(Path directory) {
        PERSONAS.clear();
        PERSONAS.putAll(BUILTIN);
        if (directory == null || !Files.isDirectory(directory)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory, "*.json")) {
            for (Path file : stream) {
                try {
                    String json = Files.readString(file, StandardCharsets.UTF_8);
                    Persona persona = PersonaParser.parse(json);
                    if (isBuiltin(persona.id())) {
                        OllamaNpcMod.LOGGER.warn(
                                "[OllamaNPC] skipped {} — built-in persona ids are read-only; save a copy under a new id",
                                file.getFileName());
                        continue;
                    }
                    PERSONAS.put(persona.id(), persona);
                    OllamaNpcMod.LOGGER.info("[OllamaNPC] loaded persona {} from {}",
                            persona.id(), file.getFileName());
                } catch (Exception e) {
                    OllamaNpcMod.LOGGER.warn("[OllamaNPC] skipped persona file {}", file.getFileName(), e);
                }
            }
        } catch (IOException e) {
            OllamaNpcMod.LOGGER.warn("[OllamaNPC] could not read persona directory {}", directory, e);
        }
    }

    /** Maps legacy {@code frasnow} onto {@code aevira}; blank → default. */
    public static String canonicalize(String id) {
        if (id == null || id.isBlank() || LEGACY_DEFAULT_ID.equals(id)) {
            return DEFAULT_ID;
        }
        return id;
    }

    /** Falls back to the default persona so an unknown id can never crash a save. */
    public static Persona get(String id) {
        Persona persona = PERSONAS.get(canonicalize(id));
        return persona != null ? persona : PERSONAS.get(DEFAULT_ID);
    }

    public static boolean exists(String id) {
        if (id == null) {
            return false;
        }
        return PERSONAS.containsKey(canonicalize(id));
    }

    public static boolean isBuiltin(String id) {
        if (id == null) {
            return false;
        }
        return BUILTIN.containsKey(canonicalize(id)) || LEGACY_DEFAULT_ID.equals(id);
    }

    /** Puts a loaded/saved persona into the live map without wiping the rest. */
    public static void put(Persona persona) {
        if (persona == null || persona.id().isBlank()) {
            return;
        }
        PERSONAS.put(persona.id(), persona);
    }

    public static Map<String, Persona> all() {
        return Collections.unmodifiableMap(PERSONAS);
    }

    /**
     * Compact catalog for the select UI.
     * Each line: {@code id\tdisplayName\tbuiltin|custom}
     */
    public static String catalogText() {
        StringBuilder out = new StringBuilder();
        for (Persona persona : PERSONAS.values()) {
            if (!out.isEmpty()) {
                out.append('\n');
            }
            out.append(persona.id())
                    .append('\t')
                    .append(persona.displayName().replace('\t', ' ').replace('\n', ' '))
                    .append('\t')
                    .append(isBuiltin(persona.id()) ? "builtin" : "custom");
        }
        return out.toString();
    }

    private PersonaRegistry() {
    }
}
