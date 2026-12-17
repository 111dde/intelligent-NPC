package com.example.nexusmind.client;

import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.network.PersonaSavePayload;
import com.example.nexusmind.persona.Persona;
import com.example.nexusmind.persona.PersonaFiles;
import com.example.nexusmind.persona.PersonaParser;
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
 * Layout compresses and scrolls so Save stays reachable on short GUIs.
 */
public class PersonaEditScreen extends Screen {

    private static final int PANEL_BG = 0xF0101018;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int LABEL = 0xFFE8E8E8;
    private static final int ACCENT = 0xFF55FFFF;
    private static final int FIELD_COUNT = 7;
    private static final int CONTENT_TOP = 36;
    /** Label + box need ~32px; keep enough gap so labels are not covered by the next field. */
    private static final int MIN_ROW = 32;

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
    private Button saveButton;
    private Button applyButton;
    private Button cancelButton;

    private int scroll;
    private int maxScroll;
    private int rowStep = 36;
    private int contentBottom;
    private String status = "";

    public PersonaEditScreen(AiNpcEntity npc, Screen parent, Persona seed, boolean builtinSource) {
        super(Component.translatable(builtinSource
                ? "screen.nexusmind.persona_copy_title"
                : seed == null
                ? "screen.nexusmind.persona_create_title"
                : "screen.nexusmind.persona_edit_title"));
        this.npc = npc;
        this.parent = parent;
        this.seed = seed;
        this.builtinSource = builtinSource;
    }

    public int npcId() {
        return this.npc.getId();
    }

    Screen parentScreen() {
        return this.parent;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 160;
        int width = 320;
        int buttonY = this.height - 28;
        this.contentBottom = buttonY - 8;
        int available = Math.max(120, this.contentBottom - CONTENT_TOP);
        this.rowStep = Math.min(40, Math.max(MIN_ROW, available / FIELD_COUNT));
        int needed = FIELD_COUNT * this.rowStep;
        this.maxScroll = Math.max(0, needed - available);
        this.scroll = Math.min(this.scroll, this.maxScroll);

        this.idBox = field(left, 0, width, "id");
        this.idBox.setValue(suggestId());

        this.nameBox = field(left, 0, width, "name");
        this.nameBox.setValue(this.seed == null ? "" : this.seed.displayName());

        this.maxCharsBox = field(left, 0, 80, "max");
        this.maxCharsBox.setValue(this.seed == null || this.seed.maxChars() <= 0
                ? "40"
                : String.valueOf(this.seed.maxChars()));

        this.likedBox = field(left, 0, width, "liked");
        this.likedBox.setValue(join(this.seed == null ? List.of() : this.seed.likedItems()));
        this.likedBox.setMaxLength(500);

        this.dislikedBox = field(left, 0, width, "disliked");
        this.dislikedBox.setValue(join(this.seed == null ? List.of() : this.seed.dislikedItems()));
        this.dislikedBox.setMaxLength(500);

        this.promptBox = field(left, 0, width, "prompt");
        this.promptBox.setMaxLength(4000);
        this.promptBox.setValue(this.seed == null ? defaultPrompt() : this.seed.prompt());

        this.cannedBox = field(left, 0, width, "canned");
        this.cannedBox.setMaxLength(1000);
        this.cannedBox.setValue(cannedAsText(this.seed));

        this.saveButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.nexusmind.persona_save"),
                        b -> save(false))
                .bounds(left, buttonY, 100, 20).build());
        this.applyButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.nexusmind.persona_save_apply"),
                        b -> save(true))
                .bounds(left + 108, buttonY, 120, 20).build());
        this.cancelButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 236, buttonY, 84, 20).build());

        placeFields();
    }

    private EditBox field(int x, int y, int width, String hintKey) {
        EditBox box = new EditBox(this.font, x, y + 14, width, 18,
                Component.translatable("screen.nexusmind.persona_field_" + hintKey));
        box.setHint(Component.translatable("screen.nexusmind.persona_hint_" + hintKey));
        this.addRenderableWidget(box);
        return box;
    }

    private void placeFields() {
        EditBox[] boxes = {
                this.idBox, this.nameBox, this.maxCharsBox, this.likedBox,
                this.dislikedBox, this.promptBox, this.cannedBox
        };
        for (int i = 0; i < boxes.length; i++) {
            EditBox box = boxes[i];
            if (box == null) {
                continue;
            }
            int labelY = CONTENT_TOP + i * this.rowStep - this.scroll;
            int boxY = labelY + 14;
            box.setY(boxY);
            boolean visible = boxY + 18 > CONTENT_TOP - 4 && boxY < this.contentBottom;
            box.visible = visible;
            box.active = visible;
        }
        if (this.saveButton != null) {
            this.saveButton.visible = true;
            this.applyButton.visible = true;
            this.cancelButton.visible = true;
        }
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
        return Component.translatable("screen.nexusmind.persona_default_prompt").getString();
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
            this.status = Component.translatable("message.nexusmind.persona.save_invalid").getString();
            return;
        }
        if (this.builtinSource && this.seed != null && id.equals(this.seed.id())) {
            this.status = Component.translatable("message.nexusmind.persona.builtin_readonly").getString();
            return;
        }
        int maxChars = 40;
        try {
            maxChars = Integer.parseInt(this.maxCharsBox.getValue().trim());
        } catch (NumberFormatException ignored) {
        }
        // Keep existing voiceId (schema field for TTS); this screen does not edit it yet.
        String voiceId = this.seed == null || this.seed.voiceId() == null ? "" : this.seed.voiceId();
        Persona persona = new Persona(
                id,
                this.nameBox.getValue().isBlank() ? id : this.nameBox.getValue().trim(),
                this.promptBox.getValue(),
                maxChars,
                voiceId,
                parseCanned(this.cannedBox.getValue()),
                splitItems(this.likedBox.getValue()),
                splitItems(this.dislikedBox.getValue()));
        String json = PersonaParser.toJson(persona);
        PacketDistributor.sendToServer(new PersonaSavePayload(this.npc.getId(), json, apply));
        this.status = Component.translatable("message.nexusmind.persona.saving").getString();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xC0000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 160;
        graphics.fill(left - 8, 16, left + 328, this.height - 8, PANEL_BG);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 20, ACCENT);

        String[] labels = {
                "screen.nexusmind.persona_field_id",
                "screen.nexusmind.persona_field_name",
                "screen.nexusmind.persona_field_max",
                "screen.nexusmind.persona_field_liked",
                "screen.nexusmind.persona_field_disliked",
                "screen.nexusmind.persona_field_prompt",
                "screen.nexusmind.persona_field_canned"
        };
        for (int i = 0; i < labels.length; i++) {
            int labelY = CONTENT_TOP + i * this.rowStep - this.scroll;
            if (labelY + 12 > CONTENT_TOP - 4 && labelY < this.contentBottom) {
                graphics.drawString(this.font, Component.translatable(labels[i]), left, labelY, LABEL, false);
            }
        }

        if (this.maxScroll > 0) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.nexusmind.persona_scroll_hint"),
                    this.width / 2, this.contentBottom - 2, LABEL);
        }
        if (this.builtinSource) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.nexusmind.persona_copy_hint"),
                    this.width / 2, this.height - 52, LABEL);
        }
        if (!this.status.isBlank()) {
            graphics.drawCenteredString(this.font, this.status, this.width / 2, this.height - 40, TEXT);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.maxScroll > 0) {
            this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int) Math.signum(scrollY) * this.rowStep));
            placeFields();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
