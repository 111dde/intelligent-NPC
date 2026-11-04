package com.example.ollamanpc.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-entity dialogue history. The hard cap keeps a long-running world from
 * inflating the save file indefinitely.
 */
public final class Conversation {

    private static final int HARD_CAP = 64;
    private static final Gson GSON = new Gson();

    private final List<ChatTurn> turns = new ArrayList<>();

    public void addUser(String text) {
        push(new ChatTurn("user", text));
    }

    public void addAssistant(String text) {
        push(new ChatTurn("assistant", text));
    }

    private void push(ChatTurn turn) {
        turns.add(turn);
        while (turns.size() > HARD_CAP) {
            turns.remove(0);
        }
    }

    /** Most recent maxTurns rounds, with the system prompt prepended. */
    public List<ChatTurn> window(String systemPrompt, int maxTurns) {
        int keep = Math.max(0, maxTurns) * 2;
        List<ChatTurn> tail = turns.size() <= keep
                ? turns
                : turns.subList(turns.size() - keep, turns.size());
        List<ChatTurn> out = new ArrayList<>(tail.size() + 1);
        out.add(new ChatTurn("system", systemPrompt));
        for (ChatTurn turn : tail) {
            out.add("assistant".equals(turn.role())
                    ? new ChatTurn(turn.role(), sanitize(turn.content()))
                    : turn);
        }
        return out;
    }

    /** Last max turns as JSON, for the dialogue panel on the client. */
    public String toJson(int max) {
        JsonArray array = new JsonArray();
        int from = Math.max(0, turns.size() - max);
        for (int i = from; i < turns.size(); i++) {
            ChatTurn turn = turns.get(i);
            JsonObject obj = new JsonObject();
            obj.addProperty("role", turn.role());
            obj.addProperty("content", turn.content());
            array.add(obj);
        }
        return GSON.toJson(array);
    }

    /** Rehydrates the panel after a JSON round trip. Never throws on bad input. */
    public static List<ChatTurn> fromJson(String json) {
        List<ChatTurn> out = new ArrayList<>();
        try {
            JsonArray array = JsonParser.parseString(json).getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                JsonObject obj = array.get(i).getAsJsonObject();
                out.add(new ChatTurn(obj.get("role").getAsString(), obj.get("content").getAsString()));
            }
        } catch (Exception ignored) {
            // A malformed history just means an empty panel, never a crash.
        }
        return out;
    }

    /**
     * The model imitates its own past replies. Earlier persona prompts produced
     * stuttering output full of mid-word ellipses, and those turns are still in
     * the saved history - left alone they keep teaching the model the bad pattern
     * no matter what the current prompt says. Display keeps the original text;
     * only what is sent to the model is cleaned.
     */
    private static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("……", "").replace("…", "").trim();
    }

    public ListTag save() {
        ListTag list = new ListTag();
        for (ChatTurn turn : turns) {
            CompoundTag tag = new CompoundTag();
            tag.putString("role", turn.role());
            tag.putString("content", turn.content());
            list.add(tag);
        }
        return list;
    }

    public void load(ListTag list) {
        turns.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            turns.add(new ChatTurn(tag.getString("role"), tag.getString("content")));
        }
    }
}