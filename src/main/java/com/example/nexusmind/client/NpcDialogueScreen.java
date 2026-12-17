package com.example.nexusmind.client;

import com.example.nexusmind.ai.ChatTurn;
import com.example.nexusmind.ai.NpcInteractions;
import com.example.nexusmind.ai.behavior.RelationStage;
import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.client.voice.VoiceKeyMappings;
import com.example.nexusmind.network.NpcActionPayload;
import com.example.nexusmind.network.PersonaCatalogRequestPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Dialogue panel: conversation on the left, NPC status and interaction buttons on
 * the right, input at the bottom. The middle stays clear - opening this screen also
 * turns the player to face the NPC, so the NPC sits between the two panels.
 *
 * The world keeps ticking (isPauseScreen = false). Pausing would stop the
 * integrated server in single-player, and the LLM reply only lands on the server
 * thread, so a paused world would freeze the conversation.
 */
public class NpcDialogueScreen extends Screen {

    /** Kept translucent so the world stays readable behind the panels. */
    private static final int PANEL_BG = 0x33101018;
    private static final int OVERLAY = 0x30000000;
    private static final int TEXT_COLOR = 0xFFE6E6E6;
    private static final int NPC_COLOR = 0xFF55FFFF;
    private static final int LABEL_COLOR = 0xFF9A9A9A;
    private static final int ACCENT = 0xFF55FFFF;
    private static final int MARGIN = 8;
    private static final int LINE_HEIGHT = 11;
    private static final int BUTTON_HEIGHT = 20;
    private static final int INPUT_AREA_HEIGHT = 56;

    /** Where the button column starts, after the name, persona, bars and relation line. */
    private static final int BUTTON_TOP_OFFSET = 102;

    private final AiNpcEntity npc;
    private final List<ChatTurn> history;

    private enum Menu {
        ROOT,
        TOUCH,
        MOVE,
        MORE
    }

    private EditBox input;
    private int scroll;
    private boolean showingMemory;
    private List<String> memoryLines = List.of();
    private float savedYaw;
    private float savedPitch;
    private Menu menu = Menu.ROOT;

    public NpcDialogueScreen(AiNpcEntity npc, List<ChatTurn> history) {
        super(Component.literal(npc.getName().getString()));
        this.npc = npc;
        this.history = history;
    }

    public int npcId() {
        return this.npc.getId();
    }

    /** Both panels stop here so the input row never covers their content. */
    private int panelBottom() {
        return this.height - INPUT_AREA_HEIGHT;
    }

    private int infoPanelLeft() {
        return (int) (this.width * 0.56F);
    }

    @Override
    protected void init() {
        int inputWidth = Math.min(320, this.width - 2 * MARGIN - 40);
        this.input = new EditBox(this.font, (this.width - inputWidth) / 2, this.height - 34,
                inputWidth, 20, Component.literal("说点什么"));
        this.input.setMaxLength(200);
        this.input.setFocused(true);
        this.addRenderableWidget(this.input);

        buildButtons();
        faceTheNpc();
        DialogueCloseup.begin(this.npc);
    }

    private void rebuildButtons() {
        this.clearWidgets();
        if (this.input != null) {
            this.addRenderableWidget(this.input);
        }
        buildButtons();
    }

    private void openMenu(Menu next) {
        this.menu = next;
        rebuildButtons();
    }

    private void buildButtons() {
        int left = infoPanelLeft() + 8;
        int innerWidth = this.width - MARGIN - left - 8;
        int y = BUTTON_TOP_OFFSET;
        int gap = 4;
        int half = (innerWidth - gap) / 2;
        int third = (innerWidth - gap * 2) / 3;

        switch (this.menu) {
            case TOUCH -> {
                y = touchRow(left, y, third, gap);
                y = addBack(left, y, innerWidth);
            }
            case MOVE -> {
                int control = (innerWidth - gap * 3) / 4;
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.follow"),
                        b -> sendAction(NpcInteractions.FOLLOW)).bounds(left, y, control, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.stay"),
                        b -> sendAction(NpcInteractions.STAY)).bounds(left + control + gap, y, control, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.sit"),
                        b -> sendAction(NpcInteractions.SIT)).bounds(left + (control + gap) * 2, y, control, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.recall"),
                        b -> sendAction(NpcInteractions.RECALL)).bounds(left + (control + gap) * 3, y, control, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.set_home"),
                        b -> sendAction(NpcInteractions.SET_HOME)).bounds(left, y, control, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.go_home"),
                        b -> sendAction(NpcInteractions.GO_HOME)).bounds(left + control + gap, y, control, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.resume"),
                        b -> sendAction(NpcInteractions.RESUME)).bounds(left + (control + gap) * 2, y, control, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                y = addBack(left, y, innerWidth);
            }
            case MORE -> {
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.persona"),
                        b -> openPersonaPanel()).bounds(left, y, half, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.model"),
                        b -> showModelHint()).bounds(left + half + gap, y, half, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.return_gifts"),
                        b -> sendAction(NpcInteractions.RETURN_GIFTS)).bounds(left, y, innerWidth, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                y = addBack(left, y, innerWidth);
            }
            case ROOT -> {
                this.addRenderableWidget(Button.builder(Component.literal("赠送手上的物品"),
                        b -> sendAction(NpcInteractions.GIFT)).bounds(left, y, innerWidth, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.menu_touch"),
                        b -> openMenu(Menu.TOUCH)).bounds(left, y, half, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.menu_move"),
                        b -> openMenu(Menu.MOVE)).bounds(left + half + gap, y, half, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 4;
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.memory"),
                        b -> toggleMemory()).bounds(left, y, half, BUTTON_HEIGHT).build());
                this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.menu_more"),
                        b -> openMenu(Menu.MORE)).bounds(left + half + gap, y, half, BUTTON_HEIGHT).build());
                y += BUTTON_HEIGHT + 8;
                this.addRenderableWidget(Button.builder(Component.literal("退出对话"),
                        b -> this.onClose()).bounds(left, y, innerWidth, BUTTON_HEIGHT).build());
            }
        }
    }

    private int touchRow(int left, int y, int width, int gap) {
        this.addRenderableWidget(Button.builder(Component.literal("摸头"),
                btn -> sendAction(NpcInteractions.PAT_HEAD)).bounds(left, y, width, BUTTON_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.literal("拉手"),
                btn -> sendAction(NpcInteractions.HOLD_HAND)).bounds(left + width + gap, y, width, BUTTON_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.literal("摸脸"),
                btn -> sendAction(NpcInteractions.TOUCH_FACE))
                .bounds(left + (width + gap) * 2, y, width, BUTTON_HEIGHT).build());
        return y + BUTTON_HEIGHT + 4;
    }

    private int addBack(int left, int y, int innerWidth) {
        this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.menu_back"),
                b -> openMenu(Menu.ROOT)).bounds(left, y, innerWidth, BUTTON_HEIGHT).build());
        return y + BUTTON_HEIGHT + 4;
    }

    private void toggleMemory() {
        if (this.showingMemory) {
            this.showingMemory = false;
            this.scroll = 0;
            return;
        }
        sendAction(NpcInteractions.MEMORY);
    }

    void showMemory(String text) {
        this.showingMemory = true;
        this.scroll = 0;
        if (text == null || text.isBlank()) {
            this.memoryLines = List.of();
            return;
        }
        this.memoryLines = new ArrayList<>(List.of(text.split("\n", -1)));
    }

    private void sendAction(String action) {
        if (NpcInteractions.PAT_HEAD.equals(action)
                || NpcInteractions.HOLD_HAND.equals(action)
                || NpcInteractions.TOUCH_FACE.equals(action)) {
            FirstPersonTouch.play(action, this.npc);
        }
        PacketDistributor.sendToServer(new NpcActionPayload(this.npc.getId(), action));
    }

    private void openPersonaPanel() {
        PacketDistributor.sendToServer(new PersonaCatalogRequestPayload(this.npc.getId()));
    }

    private void showModelHint() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.setScreen(new ModelConfigScreen(this));
        }
    }

    /** Turns the player toward the NPC so it fills the gap between the panels. */
    private void faceTheNpc() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        this.savedYaw = minecraft.player.getYRot();
        this.savedPitch = minecraft.player.getXRot();

        double dx = this.npc.getX() - minecraft.player.getX();
        double dz = this.npc.getZ() - minecraft.player.getZ();
        double dy = (this.npc.getY() + this.npc.getEyeHeight() * 0.8D)
                - (minecraft.player.getY() + minecraft.player.getEyeHeight());
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * (180.0D / Math.PI)));

        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
    }

    private void restoreView() {
        DialogueCloseup.end();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        minecraft.player.setYRot(this.savedYaw);
        minecraft.player.setXRot(this.savedPitch);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, OVERLAY);
        renderDialoguePanel(graphics);
        renderInfoPanel(graphics);
        for (Renderable renderable : this.renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
        graphics.drawCenteredString(this.font, "Enter 发送    Esc 退出   滚轮翻看历史",
                this.width / 2, this.height - 46, LABEL_COLOR);
    }

    private void renderDialoguePanel(GuiGraphics graphics) {
        int right = (int) (this.width * 0.42F);
        int bottom = panelBottom();
        graphics.fill(MARGIN, MARGIN, right, bottom, PANEL_BG);
        graphics.drawString(this.font, this.showingMemory
                        ? Component.translatable("screen.nexusmind.memory_title")
                        : Component.literal("对话"),
                MARGIN + 6, MARGIN + 6, ACCENT, false);
        if (this.showingMemory) {
            renderMemoryLines(graphics, right, bottom);
            return;
        }

        int contentWidth = right - MARGIN - 12;
        int top = MARGIN + 16;
        int y = bottom - 6;

        for (int i = this.history.size() - 1; i >= 0; i--) {
            ChatTurn turn = this.history.get(i);
            boolean isNpc = "assistant".equals(turn.role());
            String prefix = isNpc ? this.npc.getName().getString() + ": " : "你: ";
            List<FormattedCharSequence> wrapped =
                    this.font.split(Component.literal(prefix + turn.content()), contentWidth);

            y -= wrapped.size() * LINE_HEIGHT + 4;
            int lineY = y + this.scroll;

            if (lineY + wrapped.size() * LINE_HEIGHT < top) {
                break;
            }
            int color = isNpc ? NPC_COLOR : TEXT_COLOR;
            for (FormattedCharSequence line : wrapped) {
                if (lineY >= top && lineY <= bottom - LINE_HEIGHT) {
                    graphics.drawString(this.font, line, MARGIN + 6, lineY, color, false);
                }
                lineY += LINE_HEIGHT;
            }
        }
    }

    private void renderMemoryLines(GuiGraphics graphics, int right, int bottom) {
        int x = MARGIN + 6;
        int y = MARGIN + 22;
        int width = right - MARGIN - 12;
        List<String> lines = this.memoryLines.isEmpty()
                ? List.of(Component.translatable("message.nexusmind.memory.empty").getString())
                : this.memoryLines;
        for (String line : lines) {
            for (FormattedCharSequence wrapped : this.font.split(Component.literal(line), width)) {
                int lineY = y + this.scroll;
                if (lineY >= MARGIN + 18 && lineY <= bottom - LINE_HEIGHT) {
                    graphics.drawString(this.font, wrapped, x, lineY, TEXT_COLOR, false);
                }
                y += LINE_HEIGHT;
            }
            y += 4;
        }
    }

    private void renderInfoPanel(GuiGraphics graphics) {
        int left = infoPanelLeft();
        int right = this.width - MARGIN;
        int bottom = panelBottom();
        graphics.fill(left, MARGIN, right, bottom, PANEL_BG);

        int x = left + 8;
        int y = MARGIN + 6;
        int innerWidth = right - left - 16;

        graphics.drawString(this.font, this.npc.getName().getString(), x, y, NPC_COLOR, false);
        y += 12;
        graphics.drawString(this.font,
                Component.translatable("screen.nexusmind.persona_label", this.npc.persona().displayName()),
                x, y, LABEL_COLOR, false);
        y += 16;

        y = bar(graphics, x, y, innerWidth, "生命",
                this.npc.getHealth(), this.npc.getMaxHealth(), 0xFFE04040);
        y = bar(graphics, x, y, innerWidth, "好感",
                this.npc.affinity(), 100.0F, 0xFFFF66CC);
        graphics.drawString(this.font,
                Component.translatable("screen.nexusmind.relation_stage",
                        RelationStage.label(RelationStage.of(this.npc.affinity()))),
                x, y, LABEL_COLOR, false);
    }

    /** Whole numbers print clean; fractional affinity keeps one decimal. */
    private static String formatValue(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }

    /** Draws a labelled progress bar and returns the next free y. */
    private int bar(GuiGraphics graphics, int x, int y, int width, String label,
                    float value, float max, int color) {
        graphics.drawString(this.font, label, x, y, LABEL_COLOR, false);
        int barX = x + 30;
        int barWidth = Math.max(20, width - 76);
        int filled = max <= 0 ? 0 : (int) (barWidth * Mth.clamp(value / max, 0.0F, 1.0F));
        graphics.fill(barX, y + 1, barX + barWidth, y + 9, 0x60000000);
        graphics.fill(barX, y + 1, barX + filled, y + 9, color);
        graphics.drawString(this.font, formatValue(value) + "/" + formatValue(max),
                barX + barWidth + 4, y, TEXT_COLOR, false);
        return y + 15;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isPushToTalkKey(keyCode)) {
            // Let VoiceInputHandler poll GLFW; do not type the letter into the input box.
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            sendCurrentInput();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        InputConstants.Key bound = VoiceKeyMappings.PUSH_TO_TALK.getKey();
        if (bound.getType() == InputConstants.Type.KEYSYM
                && this.minecraft != null
                && InputConstants.isKeyDown(this.minecraft.getWindow().getWindow(), bound.getValue())) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    private static boolean isPushToTalkKey(int keyCode) {
        InputConstants.Key bound = VoiceKeyMappings.PUSH_TO_TALK.getKey();
        return bound.getType() == InputConstants.Type.KEYSYM && bound.getValue() == keyCode;
    }

    private void sendCurrentInput() {
        String message = this.input.getValue().strip();
        if (message.isEmpty()) {
            return;
        }
        this.input.setValue("");
        DialogueClient.sendPlayerText(this.npc.getId(), message);
    }

    void appendUserLine(String text) {
        this.history.add(new ChatTurn("user", text));
        this.scroll = 0;
    }

    void appendNpcLine(String text) {
        this.history.add(new ChatTurn("assistant", text));
        this.scroll = 0;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scroll = (int) (this.scroll + scrollY * LINE_HEIGHT * 2);
        if (this.scroll > 0) {
            this.scroll = 0;
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        // Must not pause: a paused integrated server would never deliver the reply.
        return false;
    }

    @Override
    public void onClose() {
        restoreView();
        DialogueClient.onScreenClosed();
        super.onClose();
    }
}