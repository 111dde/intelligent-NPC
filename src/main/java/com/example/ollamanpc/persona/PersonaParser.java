package com.example.ollamanpc.persona;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

/** JSON → {@link Persona}. No Minecraft types, so it can be unit-tested. */
public final class PersonaParser {

    public static Persona parse(String json) {
        return parse(JsonParser.parseString(json).getAsJsonObject());
    }

    public static Persona parse(JsonObject obj) {
        String id = text(obj, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("persona json missing id");
        }
        String displayName = text(obj, "displayName");
        if (displayName.isBlank()) {
            displayName = id;
        }
        List<Persona.CannedLine> canned = new ArrayList<>();
        if (obj.has("canned") && obj.get("canned").isJsonArray()) {
            JsonArray array = obj.getAsJsonArray("canned");
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject line = element.getAsJsonObject();
                canned.add(new Persona.CannedLine(text(line, "mood"), text(line, "line")));
            }
        }
        return new Persona(
                id,
                displayName,
                text(obj, "prompt"),
                obj.has("maxChars") ? obj.get("maxChars").getAsInt() : 0,
                text(obj, "voiceId"),
                canned,
                stringList(obj, "likedItems"),
                stringList(obj, "dislikedItems"));
    }

    /** Round-trip companion to {@link #parse(String)}. Used by in-game create/edit. */
    public static String toJson(Persona persona) {
        JsonObject obj = new JsonObject();
        obj.addProperty("id", persona.id());
        obj.addProperty("displayName", persona.displayName());
        obj.addProperty("prompt", persona.prompt());
        obj.addProperty("maxChars", persona.maxChars());
        obj.addProperty("voiceId", persona.voiceId());
        JsonArray canned = new JsonArray();
        for (Persona.CannedLine line : persona.canned()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("mood", line.mood());
            entry.addProperty("line", line.line());
            canned.add(entry);
        }
        obj.add("canned", canned);
        obj.add("likedItems", stringArray(persona.likedItems()));
        obj.add("dislikedItems", stringArray(persona.dislikedItems()));
        return obj.toString();
    }

    private static JsonArray stringArray(List<String> values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    private static String text(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return "";
        }
        return obj.get(key).getAsString();
    }

    private static List<String> stringList(JsonObject obj, String key) {
        List<String> out = new ArrayList<>();
        if (!obj.has(key) || !obj.get(key).isJsonArray()) {
            return out;
        }
        for (JsonElement element : obj.getAsJsonArray(key)) {
            if (element.isJsonPrimitive()) {
                String value = element.getAsString().trim();
                if (!value.isEmpty()) {
                    out.add(value);
                }
            }
        }
        return out;
    }

    private PersonaParser() {
    }
}
