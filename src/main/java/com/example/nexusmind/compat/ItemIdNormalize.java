package com.example.nexusmind.compat;

import java.util.Locale;

/** Shared item-id parsing with no Minecraft class dependency (unit-test friendly). */
public final class ItemIdNormalize {

    private ItemIdNormalize() {
    }

    /**
     * Accepts {@code minecraft:stick}, {@code stick}, or {@code Stick}.
     * Returns null when blank or malformed.
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (!s.contains(":")) {
            s = "minecraft:" + s;
        }
        int colon = s.indexOf(':');
        if (colon <= 0 || colon >= s.length() - 1) {
            return null;
        }
        String ns = s.substring(0, colon);
        String path = s.substring(colon + 1);
        if (!ns.matches("[a-z0-9_.-]+") || !path.matches("[a-z0-9_./-]+")) {
            return null;
        }
        return s;
    }
}
