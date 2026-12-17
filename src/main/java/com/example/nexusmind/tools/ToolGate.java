package com.example.nexusmind.tools;

import java.util.Map;
import java.util.Set;

/** Server-side checks. The model never decides whether a tool may run. */
public final class ToolGate {

    public static ToolResult check(ToolContext ctx, CompanionTool tool, ToolProposal proposal) {
        if (ctx == null || !ctx.toolsEnabled()) {
            return ToolResult.deny("message.nexusmind.tool.disabled");
        }
        if (tool == null || proposal == null || !proposal.present()) {
            return ToolResult.deny("message.nexusmind.tool.unknown");
        }
        if (!tool.available()) {
            return ToolResult.deny("message.nexusmind.tool.unavailable");
        }
        if (!ctx.boundPlayer()) {
            return ToolResult.deny("message.nexusmind.tool.not_bound");
        }
        if (ctx.spectator()) {
            return ToolResult.deny("message.nexusmind.tool.spectator");
        }
        if (ctx.distance() > ctx.maxDistance()) {
            return ToolResult.deny("message.nexusmind.tool.too_far");
        }
        if (ctx.cooldownTicks() > 0 && ctx.lastUsedTick() > 0
                && ctx.nowTick() - ctx.lastUsedTick() < ctx.cooldownTicks()) {
            return ToolResult.deny("message.nexusmind.tool.cooldown");
        }
        return checkArgs(tool, proposal.args());
    }

    static ToolResult checkArgs(CompanionTool tool, Map<String, String> args) {
        Set<String> allowed = tool.allowedArgs();
        Map<String, String> safe = args == null ? Map.of() : args;
        if (allowed.isEmpty() && !safe.isEmpty()) {
            return ToolResult.deny("message.nexusmind.tool.bad_args");
        }
        for (String key : safe.keySet()) {
            if (!allowed.contains(key)) {
                return ToolResult.deny("message.nexusmind.tool.bad_args");
            }
        }
        return ToolResult.success("");
    }

    private ToolGate() {
    }
}
