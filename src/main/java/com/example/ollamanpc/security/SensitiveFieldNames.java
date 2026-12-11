package com.example.ollamanpc.security;

import java.util.Locale;
import java.util.Set;

/**
 * Field-name denylist for world-save / log audits. Keys live only in install-dir
 * prefs or environment variables — never under these names in CompanionData NBT.
 */
public final class SensitiveFieldNames {

    private static final Set<String> FORBIDDEN = Set.of(
            "apikey",
            "api_key",
            "llmapikey",
            "ttsapikey",
            "asrapikey",
            "authorization",
            "bearer",
            "secret",
            "password",
            "token");

    public static boolean isForbiddenSaveOrLogField(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String n = name.toLowerCase(Locale.ROOT).replace("-", "").replace(".", "");
        return FORBIDDEN.contains(n) || n.contains("apikey") || n.endsWith("secret");
    }

    private SensitiveFieldNames() {
    }
}
