package com.example.nexusmind.ai;

import com.example.nexusmind.persona.Persona;

import java.util.ArrayList;
import java.util.List;

/** Mood-matched short lines used when every model call fails. */
public final class CannedLines {

    public static final String PLACEHOLDER = "……";

    private static final List<Persona.CannedLine> AEVIRA = List.of(
            line("calm", "嗯。"),
            line("calm", "说吧。"),
            line("calm", "信号断了。你再说一遍。"),
            line("cold", "……别凑过来。"),
            line("cold", "现在不想听这个。"),
            line("cold", "烦。"),
            line("attached", "在的。别走远。"),
            line("uneasy", "你去哪了。"),
            line("uneasy", "太久了。"),
            line("combat-alert", "先别说话。"),
            line("combat-alert", "低头。"),
            line("", "……"));

    private static final List<Persona.CannedLine> YUKINO = List.of(
            line("calm", "你来啦。"),
            line("calm", "嗯，我在听呢。"),
            line("calm", "刚才那句我没听清呢。"),
            line("attached", "只看着我就好。"),
            line("attached", "回来就好。"),
            line("cold", "……你在想别人吗。"),
            line("cold", "不说也没关系，我都记着。"),
            line("uneasy", "你去了好久，我好怕。"),
            line("combat-alert", "别受伤，我会心疼的。"),
            line("", "嗯。"));

    private static final List<Persona.CannedLine> GENERIC = List.of(
            line("calm", "嗯。"),
            line("calm", "我在。"),
            line("cold", "现在不想说。"),
            line("attached", "我听着。"),
            line("uneasy", "你去了很久。"),
            line("combat-alert", "先顾着眼前。"),
            line("", "……"),
            line("", "再说一遍。"));

    public static String pick(List<Persona.CannedLine> custom, String personaId, String moodId, int salt) {
        List<Persona.CannedLine> lines = custom == null || custom.isEmpty() ? builtin(personaId) : custom;
        List<String> matched = matching(lines, moodId);
        if (matched.isEmpty()) {
            matched = matching(lines, "");
        }
        if (matched.isEmpty()) {
            matched = any(lines);
        }
        if (matched.isEmpty()) {
            return PLACEHOLDER;
        }
        return matched.get(Math.floorMod(salt, matched.size()));
    }

    private static List<Persona.CannedLine> builtin(String personaId) {
        if ("yukino".equals(personaId)) {
            return YUKINO;
        }
        if ("aevira".equals(personaId) || "frasnow".equals(personaId)
                || personaId == null || personaId.isBlank()) {
            return AEVIRA;
        }
        return GENERIC;
    }

    private static List<String> matching(List<Persona.CannedLine> lines, String moodId) {
        List<String> found = new ArrayList<>();
        for (Persona.CannedLine line : lines) {
            if (line.line().isBlank()) {
                continue;
            }
            String mood = line.mood();
            boolean generic = mood.isBlank() || "any".equals(mood);
            if (moodId == null || moodId.isBlank()) {
                if (generic) {
                    found.add(line.line());
                }
            } else if (moodId.equals(mood)) {
                found.add(line.line());
            }
        }
        return found;
    }

    private static List<String> any(List<Persona.CannedLine> lines) {
        List<String> found = new ArrayList<>();
        for (Persona.CannedLine line : lines) {
            if (!line.line().isBlank()) {
                found.add(line.line());
            }
        }
        return found;
    }

    private static Persona.CannedLine line(String mood, String text) {
        return new Persona.CannedLine(mood, text);
    }

    private CannedLines() {
    }
}
