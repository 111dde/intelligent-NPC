package com.example.ollamanpc.client;

import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.PersonaSavePayload;
import com.example.ollamanpc.persona.Persona;
import com.example.ollamanpc.persona.PersonaFiles;
import com.example.ollamanpc.persona.PersonaParser;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.List;

/**
 * Create or edit a custom persona. Built-in ones open as copy-only:
 * id must change before save.
 */
public class PersonaEditScreen extends Screen {

    private static final int PANEL_BG = 0xC0101018;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int LABEL = 0xFF9A9A9A;
    private static final int ACCENT = 0xFF55FFFF;

    private final AiNpcEntity npc;
    private final Screen parent;
    private final Persona seed;
    private final boolean builtinSource;

    private EditBox idBox;
    private EditBox nameBox;
    private EditBox maxCharsBox;
    private EditBox likedBox;
    private EditBox dislikedBox;
    private EditBox promptBox;
    private EditBox cannedBox;
    private String status = "";

    public PersonaEditScreen(AiNpcEntity npc, Screen parent, Persona seed, boolean builtinSource) {
        super(Component.translatable(builtinSource
                ? "screen.ollamanpc.persona_copy_title"
                : seed == null
                ? "screen.ollamanpc.persona_create_title"
                : "screen.ollamanpc.persona_edit_title"));
        this.npc = npc;
        this.parent = parent;
        this.seed = seed;
        this.builtinSource = builtinSource;
    }

    public int npcId() {
        return this.npc.getId();
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 160;
        int y = 36;
        int width = 320;

        this.idBox = field(left, y, width, "id");
        this.idBox.setValue(suggestId());
        y += 36;

        this.nameBox = field(left, y, width, "name");
        this.nameBox.setValue(this.seed == null ? "" : this.seed.displayName());
        y += 36;

        this.maxCharsBox = field(left, y, 80, "max");
        this.maxCharsBox.setValue(this.seed == null || this.seed.maxChars() <= 0
                ? "40"
                : String.valueOf(this.seed.maxChars()));
        y += 36;

        this.likedBox = field(left, y, width, "liked");
        this.likedBox.setValue(join(this.seed == null ? List.of() : this.seed.likedItems()));
        this.likedBox.setMaxLength(500);
        y += 36;

        this.dislikedBox = field(left, y, width, "disliked");
        this.dislikedBox.setValue(join(this.seed == null ? List.of() : this.seed.dislikedItems()));
        this.dislikedBox.setMaxLength(500);
        y += 36;

        this.promptBox = field(left, y, width, "prompt");
        this.promptBox.setMaxLength(4000);
        this.promptBox.setValue(this.seed == null ? defaultPrompt() : this.seed.prompt());
        y += 36;

        this.cannedBox = field(left, y, width, "canned");
        this.cannedBox.setMaxLength(1000);
        this.cannedBox.setValue(cannedAsText(this.seed));
        y += 40;

        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.ollamanpc.persona_save"),
                        b -> save(false))
                .bounds(left, y, 100, 20).build());
        this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.ollamanpc.persona_save_apply"),
                        b -> save(true))
                .bounds(left + 108, y, 120, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 236, y, 84, 20).build());
    }

    private EditBox field(int x, int y, int width, String name) {
        EditBox box = new EditBox(this.font, x, y + 12, width, 18, Component.literal(name));
        this.addRenderableWidget(box);
        return box;
    }

    private String suggestId() {
        if (this.seed == null) {
            return "custom_" + (System.currentTimeMillis() % 10000);
        }
        if (this.builtinSource) {
            return PersonaFiles.sanitizeId(this.seed.id() + "_copy");
        }
        return this.seed.id();
    }

    private static String defaultPrompt() {
        return "你是 Minecraft 世界里玩家的伙伴。用中文短句回答，不要旁白。";
    }

    private static String join(List<String> values) {
        return String.join(", ", values);
    }

    private static List<String> splitItems(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split("[,，\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String cannedAsText(Persona persona) {
        if (persona == null || persona.canned().isEmpty()) {
            return "calm|嗯。";
        }
        StringBuilder out = new StringBuilder();
        for (Persona.CannedLine line : persona.canned()) {
            if (!out.isEmpty()) {
                out.append(';');
            }
            out.append(line.mood()).append('|').append(line.line());
        }
        return out.toString();
    }

    private static List<Persona.CannedLine> parseCanned(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(part -> {
                    int bar = part.indexOf('|');
                    if (bar < 0) {
                        return new Persona.CannedLine("calm", part);
                    }
                    return new Persona.CannedLine(part.substring(0, bar).trim(),
                            part.substring(bar + 1).trim());
                })
                .toList();
    }

    private void save(boolean apply) {
        String id = PersonaFiles.sanitizeId(this.idBox.getValue());
        if (!PersonaFiles.isSafeId(id)) {
            this.status = Component.translatable("message.ollamanpc.persona.save_invalid").getString();
            return;
        }
        if (this.builtinSource && this.seed != null && id.equals(this.seed.id())) {
            this.status = Component.translatable("message.ollamanpc.persona.builtin_readonly").getString();
            return;
        }
        int maxChars = 40;
        try {
            maxChars = Integer.parseInt(this.maxCharsBox.getValue().trim());
        } catch (NumberFormatException ignored) {
        }
        Persona persona = new Persona(
                id,
                this.nameBox.getValue().isBlank() ? id : this.nameBox.getValue().trim(),
                this.promptBox.getValue(),
                maxChars,
                "",
                parseCanned(this.cannedBox.getValue()),
                splitItems(this.likedBox.getValue()),
                splitItems(this.dislikedBox.getValue()));
        String json = PersonaParser.toJson(persona);
        PacketDistributor.sendToServer(new PersonaSavePayload(this.npc.getId(), json, apply));
        this.status = Component.translatable("message.ollamanpc.persona.saving").getString();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 160;
        graphics.fill(left - 8, 20, left + 328, this.height - 16, PANEL_BG);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 24, ACCENT);

        int y = 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_id"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_name"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_max"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_liked"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_disliked"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_prompt"), left, y, LABEL, false);
        y += 36;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.persona_field_canned"), left, y, LABEL, false);

        if (this.builtinSource) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.ollamanpc.persona_copy_hint"),
                    this.width / 2, this.height - 48, LABEL);
        }
        if (!this.status.isBlank()) {
            graphics.drawCenteredString(this.font, this.status, this.width / 2, this.height - 34, TEXT);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
            if (this.parent instanceof PersonaSelectScreen select) {
                select.refreshFromServer();
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
