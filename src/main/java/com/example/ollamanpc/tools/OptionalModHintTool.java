package com.example.ollamanpc.tools;

import net.neoforged.fml.ModList;

import java.util.Map;

/**
 * Example adapter: only appears when another mod is loaded. Missing JEI is
 * silent — the jar is not a dependency.
 */
public final class OptionalModHintTool implements CompanionTool {

    public static final String ID = "nexus.modhint";
    public static final String OPTIONAL_MOD = "jei";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "若已安装 JEI，确认模组在。无参数。";
    }

    @Override
    public boolean available() {
        try {
            return ModList.get().isLoaded(OPTIONAL_MOD);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, String> args) {
        return ToolResult.success("物品栏那边有 JEI，可以查配方。");
    }
}
