package com.example.ollamanpc.tools;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Process-wide named tools. Other mods register during {@link RegisterCompanionToolsEvent}.
 * Unavailable tools stay registered but are hidden from the prompt whitelist.
 */
public final class ToolRegistry {

    private static final Map<String, CompanionTool> TOOLS = new LinkedHashMap<>();

    public static synchronized void register(CompanionTool tool) {
        if (tool == null || tool.id() == null || tool.id().isBlank()) {
            return;
        }
        String id = tool.id().trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_.-]{1,64}")) {
            return;
        }
        if (!tool.available()) {
            return;
        }
        TOOLS.put(id, tool);
    }

    public static synchronized Optional<CompanionTool> get(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        CompanionTool tool = TOOLS.get(id.trim().toLowerCase(Locale.ROOT));
        if (tool == null || !tool.available()) {
            return Optional.empty();
        }
        return Optional.of(tool);
    }

    public static synchronized List<CompanionTool> available() {
        List<CompanionTool> out = new ArrayList<>();
        for (CompanionTool tool : TOOLS.values()) {
            if (tool.available()) {
                out.add(tool);
            }
        }
        return List.copyOf(out);
    }

    public static synchronized Collection<String> ids() {
        return available().stream().map(CompanionTool::id).toList();
    }

    public static synchronized String promptHint(boolean enabled) {
        if (!enabled) {
            return "";
        }
        List<CompanionTool> tools = available();
        if (tools.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        out.append("可选工具（不要主动乱用）。若必须使用，在台词里单独写一行 [[tool:id]]，")
                .append("不要编造未列出的名字。可用：");
        for (int i = 0; i < tools.size(); i++) {
            if (i > 0) {
                out.append("；");
            }
            CompanionTool tool = tools.get(i);
            out.append(tool.id()).append(" — ").append(tool.description());
        }
        out.append("。服务端会校验，失败时你仍只说人话。");
        return out.toString();
    }

    public static synchronized void clear() {
        TOOLS.clear();
    }

    private ToolRegistry() {
    }
}
