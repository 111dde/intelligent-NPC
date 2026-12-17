package com.example.nexusmind.ai;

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
    /** Turns removed from the front after the hard cap. Not saved; a load starts clean. */
    private int discarded;

    public int size() {
        return this.turns.size();
    }

    public int discarded() {
        return this.discarded;
    }

    public List<ChatTurn> turns() {
        return List.copyOf(this.turns);
    }

    public void addUser(String text) {
        push(new ChatTurn("user", text, ChatTurn.KIND_CHAT));
    }

    public void addEvent(String text) {
        push(new ChatTurn("user", text, ChatTurn.KIND_EVENT));
    }

    public void addAssistant(String text) {
        push(new ChatTurn("assistant", text, ChatTurn.KIND_CHAT));
    }

    /** Drops a trailing user turn that never got a reply. */
    public boolean rollbackUnansweredUser() {
        if (this.turns.isEmpty()) {
            return false;
        }
        ChatTurn last = this.turns.get(this.turns.size() - 1);
        if (!"user".equals(last.role())) {
            return false;
        }
        this.turns.remove(this.turns.size() - 1);
        return true;
    }

    private void push(ChatTurn turn) {
        turns.add(turn);
        while (turns.size() > HARD_CAP) {
            turns.remove(0);
            this.discarded++;
        }
    }

    /** Most recent maxTurns rounds, with the system prompt prepended. */
    public List<ChatTurn> window(String systemPrompt, int maxTurns) {
        List<ChatTurn> out = new ArrayList<>();
        out.add(new ChatTurn("system", systemPrompt));
        out.addAll(recentRounds(maxTurns));
        return out;
    }

    /** Most recent maxTurns rounds, assistants sanitized for the model. */
    public List<ChatTurn> recentRounds(int maxTurns) {
        int keep = Math.max(0, maxTurns) * 2;
        List<ChatTurn> tail = turns.size() <= keep
                ? turns
                : turns.subList(turns.size() - keep, turns.size());
        List<ChatTurn> out = new ArrayList<>(tail.size());
        for (ChatTurn turn : tail) {
            String content = "assistant".equals(turn.role())
                    ? sanitize(turn.content())
                    : turn.content();
            if (turn.event() && "user".equals(turn.role())) {
                content = "[事件] " + content;
            }
            out.add(new ChatTurn(turn.role(), content, turn.kind()));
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
            if (turn.event()) {
                obj.addProperty("kind", turn.kind());
            }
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
                String kind = obj.has("kind") ? obj.get("kind").getAsString() : ChatTurn.KIND_CHAT;
                out.add(new ChatTurn(obj.get("role").getAsString(), obj.get("content").getAsString(), kind));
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
            tag.putString("kind", turn.kind());
            list.add(tag);
        }
        return list;
    }

    public void load(ListTag list) {
        turns.clear();
        this.discarded = 0;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            String kind = tag.contains("kind") ? tag.getString("kind") : ChatTurn.KIND_CHAT;
            turns.add(new ChatTurn(tag.getString("role"), tag.getString("content"), kind));
        }
    }
}