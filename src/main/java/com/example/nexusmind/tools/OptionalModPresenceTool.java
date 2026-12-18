package com.example.nexusmind.tools;

import net.neoforged.fml.ModList;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Soft adapter: registers only when at least one listed mod id is loaded.
 * Missing jars are silent — none of them are hard dependencies.
 */
public final class OptionalModPresenceTool implements CompanionTool {

    private final String id;
    private final String description;
    private final String successSpeech;
    private final List<String> modIds;

    public OptionalModPresenceTool(String id, String description, String successSpeech, String... modIds) {
        this.id = Objects.requireNonNull(id, "id").trim().toLowerCase(Locale.ROOT);
        this.description = Objects.requireNonNull(description, "description");
        this.successSpeech = Objects.requireNonNull(successSpeech, "successSpeech");
        if (modIds == null || modIds.length == 0) {
            throw new IllegalArgumentException("modIds");
        }
        this.modIds = Arrays.stream(modIds)
                .filter(Objects::nonNull)
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
        if (this.modIds.isEmpty()) {
            throw new IllegalArgumentException("modIds empty");
        }
    }

    /** Built-in soft adapters for popular gameplay mods. */
    public static List<CompanionTool> builtins() {
        return List.of(
                new OptionalModPresenceTool(
                        "nexus.jade",
                        "若已安装 Jade（玉），确认模组在。无参数。",
                        "看方块或生物时，Jade 会在屏幕上给出提示。",
                        "jade"),
                new OptionalModPresenceTool(
                        "nexus.farmersdelight",
                        "若已安装农夫乐事，确认模组在。无参数。",
                        "附近能做农夫乐事那一套灶台料理。",
                        "farmersdelight"),
                new OptionalModPresenceTool(
                        "nexus.xaeroworldmap",
                        "若已安装 Xaero's World Map，确认模组在。无参数。",
                        "世界地图可以用 Xaero 的大地图打开。",
                        "xaeroworldmap"),
                new OptionalModPresenceTool(
                        "nexus.xaerominimap",
                        "若已安装 Xaero's MiniMap（含公平版），确认模组在。无参数。",
                        "小地图那边有 Xaero，找路更方便。",
                        "xaerominimap", "xaerominimapfair"),
                new OptionalModPresenceTool(
                        "nexus.create",
                        "若已安装机械动力 Create，确认模组在。无参数。",
                        "机械动力的传动与物流可以一起用。",
                        "create"));
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public boolean available() {
        try {
            ModList mods = ModList.get();
            for (String modId : modIds) {
                if (mods.isLoaded(modId)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, String> args) {
        return ToolResult.success(successSpeech);
    }

    List<String> modIdsForTest() {
        return modIds;
    }
}
