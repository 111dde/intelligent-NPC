package com.example.nexusmind.tools;

import java.util.Map;

/** Builtin demo: describe the current scene. No other mods required. */
public final class LookAroundTool implements CompanionTool {

    public static final String ID = "nexus.look";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "环顾四周，说出场所、昼夜、天气和群系。无参数。";
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, String> args) {
        String scene = ctx.sceneLabel().isBlank() ? "这里" : ctx.sceneLabel();
        String time = ctx.day() ? "白天" : "夜里";
        String weather = ctx.weather().isBlank() ? "晴" : ctx.weather();
        String biome = ctx.biome().isBlank() ? "未知群系" : ctx.biome();
        return ToolResult.success("这边是" + scene + "，" + time + "，天气" + weather + "，" + biome + "。");
    }
}
