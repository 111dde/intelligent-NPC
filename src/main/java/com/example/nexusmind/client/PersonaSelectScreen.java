package com.example.nexusmind.client;

import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.network.PersonaCatalogRequestPayload;
import com.example.nexusmind.network.PersonaDetailRequestPayload;
import com.example.nexusmind.network.PersonaSelectPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Lists registered personas; select, create, or open edit/copy. */
public class PersonaSelectScreen extends Screen {

    /** Nearly opaque so list rows stay sharp over the world blur. */
    private static final int PANEL_BG = 0xF0101018;
    private static final int TEXT = 0xFFF0F0F0;
    private static final int LABEL = 0xFFC8C8C8;
    private static final int ACCENT = 0xFF55FFFF;
    private static final int ROW = 22;

    private final AiNpcEntity npc;
    private final Screen parent;
    private final List<Entry> entries = new ArrayList<>();
    private String activeId;
    private int selected = 0;
    private int scroll;

    public PersonaSelectScreen(AiNpcEntity npc, Screen parent, String activeId, String catalog) {
        super(Component.translatable("screen.nexusmind.persona_title"));
        this.npc = npc;
        this.parent = parent;
        this.activeId = activeId == null ? "" : activeId;
        applyCatalog(catalog);
    }

    public int npcId() {
        return this.npc.getId();
    }

    Screen parentScreen() {
        return this.parent;
    }

    void applyCatalog(String activeId, String catalog) {
        this.activeId = activeId == null ? "" : activeId;
        applyCatalog(catalog);
        this.clearWidgets();
        init();
    }

    private void applyCatalog(String catalog) {
        this.entries.clear();
        if (catalog == null || catalog.isBlank()) {
            return;
        }
        for (String line : catalog.split("\n")) {
            String[] parts = line.split("\t", 3);
            if (parts.length < 2) {
                continue;
            }
            boolean builtin = parts.length > 2 && "builtin".equals(parts[2]);
            this.entries.add(new Entry(parts[0], parts[1], builtin));
        }
        this.selected = 0;
        for (int i = 0; i < this.entries.size(); i++) {
            if (this.entries.get(i).id.equals(this.activeId)) {
                this.selected = i;
                break;
            }
        }
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 160;
        int bottom = this.height - 40;

        this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.persona_apply"), b -> applySelected())
                .bounds(left, bottom, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.persona_create"), b -> createNew())
                .bounds(left + 104, bottom, 70, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.persona_edit"), b -> editSelected())
                .bounds(left + 178, bottom, 70, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 252, bottom, 68, 20).build());
    }

    private Entry selectedEntry() {
        if (this.entries.isEmpty() || this.selected < 0 || this.selected >= this.entries.size()) {
            return null;
        }
        return this.entries.get(this.selected);
    }

    private void applySelected() {
        Entry entry = selectedEntry();
        if (entry == null) {
            return;
        }
        PacketDistributor.sendToServer(new PersonaSelectPayload(this.npc.getId(), entry.id));
    }

    private void createNew() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new PersonaEditScreen(this.npc, this, null, false));
        }
    }

    private void editSelected() {
        Entry entry = selectedEntry();
        if (entry == null) {
            return;
        }
        PacketDistributor.sendToServer(new PersonaDetailRequestPayload(this.npc.getId(), entry.id));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Skip menu blur stacking — it frosts the list text into unreadability.
        graphics.fill(0, 0, this.width, this.height, 0xC0000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 160;
        int top = 40;
        int right = left + 320;
        int bottom = this.height - 50;
        graphics.fill(left, top, right, bottom, PANEL_BG);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 18, ACCENT);
        graphics.drawString(this.font,
                Component.translatable("screen.nexusmind.persona_label", this.activeId),
                left + 8, top + 8, LABEL, false);

        int listTop = top + 24;
        int visible = Math.max(1, (bottom - listTop - 8) / ROW);
        if (this.selected < this.scroll) {
            this.scroll = this.selected;
        }
        if (this.selected >= this.scroll + visible) {
            this.scroll = this.selected - visible + 1;
        }
        for (int i = 0; i < visible; i++) {
            int index = this.scroll + i;
            if (index >= this.entries.size()) {
                break;
            }
            Entry entry = this.entries.get(index);
            int y = listTop + i * ROW;
            if (index == this.selected) {
                graphics.fill(left + 4, y - 1, right - 4, y + ROW - 3, 0x6655FFFF);
            }
            String mark = entry.id.equals(this.activeId) ? "* " : "  ";
            String tag = entry.builtin
                    ? Component.translatable("screen.nexusmind.persona_builtin").getString()
                    : Component.translatable("screen.nexusmind.persona_custom").getString();
            graphics.drawString(this.font, mark + entry.displayName + "  (" + entry.id + ")  [" + tag + "]",
                    left + 10, y + 4, TEXT, false);
        }
        if (this.entries.isEmpty()) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.nexusmind.persona_empty"),
                    this.width / 2, (top + bottom) / 2, LABEL);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = this.width / 2 - 160;
        int top = 64;
        int right = left + 320;
        int bottom = this.height - 50;
        if (mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom) {
            int row = (int) ((mouseY - top) / ROW) + this.scroll;
            if (row >= 0 && row < this.entries.size()) {
                this.selected = row;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scroll = Math.max(0, this.scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Re-request catalog after returning from edit, if needed. */
    public void refreshFromServer() {
        PacketDistributor.sendToServer(new PersonaCatalogRequestPayload(this.npc.getId()));
    }

    private record Entry(String id, String displayName, boolean builtin) {
    }
}
