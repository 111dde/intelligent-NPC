package com.example.nexusmind.tools;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** One parsed model or command proposal. */
public record ToolProposal(String toolId, Map<String, String> args, String speechWithoutMarker) {

    public ToolProposal {
        toolId = toolId == null ? "" : toolId.trim();
        args = args == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(args));
        speechWithoutMarker = speechWithoutMarker == null ? "" : speechWithoutMarker;
    }

    public boolean present() {
        return !toolId.isBlank();
    }
}
