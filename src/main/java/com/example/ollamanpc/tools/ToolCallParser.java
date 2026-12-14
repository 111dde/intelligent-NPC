package com.example.ollamanpc.tools;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads at most one {@code [[tool:id]]} or {@code [[tool:id key=value]]} marker.
 * Unknown text is left as speech. Markers are stripped so TTS never reads them.
 */
public final class ToolCallParser {

    private static final Pattern MARKER = Pattern.compile(
            "\\[\\[tool:([a-z0-9_.-]{1,64})((?:\\s+[a-z0-9_.-]{1,32}=[^\\]\\s]{0,64})*)\\]\\]",
            Pattern.CASE_INSENSITIVE);

    public static ToolProposal parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ToolProposal("", Map.of(), "");
        }
        Matcher matcher = MARKER.matcher(raw);
        if (!matcher.find()) {
            return new ToolProposal("", Map.of(), raw.trim());
        }
        String id = matcher.group(1).toLowerCase();
        Map<String, String> args = parseArgs(matcher.group(2));
        String speech = (raw.substring(0, matcher.start()) + raw.substring(matcher.end())).trim();
        speech = MARKER.matcher(speech).replaceAll("").trim();
        return new ToolProposal(id, args, speech);
    }

    static Map<String, String> parseArgs(String blob) {
        Map<String, String> args = new LinkedHashMap<>();
        if (blob == null || blob.isBlank()) {
            return args;
        }
        for (String part : blob.trim().split("\\s+")) {
            int eq = part.indexOf('=');
            if (eq <= 0 || eq == part.length() - 1) {
                args.put(part, "");
                continue;
            }
            args.put(part.substring(0, eq).toLowerCase(), part.substring(eq + 1));
        }
        return args;
    }

    private ToolCallParser() {
    }
}
