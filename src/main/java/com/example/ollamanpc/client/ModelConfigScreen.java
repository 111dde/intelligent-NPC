package com.example.ollamanpc.client;

import com.example.ollamanpc.ai.model.ProviderSettings;
import com.example.ollamanpc.config.ModelConfig;
import com.example.ollamanpc.config.PlayerModelFiles;
import com.example.ollamanpc.config.PlayerModelPrefs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Simple model settings: LLM on top, voice endpoints below.
 * Saves to {@code config/ollamanpc/player-model.json}, not the world save.
 */
public class ModelConfigScreen extends Screen {

    private static final int PANEL_BG = 0xC0101018;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int LABEL = 0xFF9A9A9A;
    private static final int ACCENT = 0xFF55FFFF;
    private static final int WARN = 0xFFE0A040;

    private final Screen parent;

    private EditBox llmUrl;
    private EditBox llmModel;
    private EditBox llmKey;
    private EditBox ttsUrl;
    private EditBox ttsKey;
    private EditBox asrUrl;
    private EditBox asrKey;
    private Checkbox shareKey;
    private String status = "";

    public ModelConfigScreen(Screen parent) {
        super(Component.translatable("screen.ollamanpc.model_config"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 160;
        int width = 320;
        PlayerModelPrefs prefs = seedPrefs();

        int y = 48;
        this.llmUrl = field(left, y, width, "llm_url");
        this.llmUrl.setMaxLength(256);
        this.llmUrl.setValue(prefs.llmBaseUrl());
        y += 34;

        this.llmModel = field(left, y, width, "llm_model");
        this.llmModel.setMaxLength(128);
        this.llmModel.setValue(prefs.llmModel());
        y += 34;

        this.llmKey = field(left, y, width, "llm_key");
        this.llmKey.setMaxLength(256);
        this.llmKey.setValue(prefs.llmApiKey());
        y += 42;

        this.shareKey = Checkbox.builder(Component.translatable("screen.ollamanpc.model_share_key"), this.font)
                .pos(left, y)
                .selected(prefs.voiceShareLlmKey())
                .onValueChange((box, selected) -> refreshVoiceKeyEditable())
                .build();
        this.addRenderableWidget(this.shareKey);
        y += 24;

        this.ttsUrl = field(left, y, width, "tts_url");
        this.ttsUrl.setMaxLength(256);
        this.ttsUrl.setValue(prefs.ttsBaseUrl());
        y += 34;

        this.ttsKey = field(left, y, width, "tts_key");
        this.ttsKey.setMaxLength(256);
        this.ttsKey.setValue(prefs.ttsApiKey());
        y += 34;

        this.asrUrl = field(left, y, width, "asr_url");
        this.asrUrl.setMaxLength(256);
        this.asrUrl.setValue(prefs.asrBaseUrl());
        y += 34;

        this.asrKey = field(left, y, width, "asr_key");
        this.asrKey.setMaxLength(256);
        this.asrKey.setValue(prefs.asrApiKey());
        y += 40;

        this.addRenderableWidget(Button.builder(Component.translatable("screen.ollamanpc.model_save"), b -> save())
                .bounds(left, y, 154, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + 166, y, 154, 20).build());

        refreshVoiceKeyEditable();
    }

    private PlayerModelPrefs seedPrefs() {
        PlayerModelPrefs stored = PlayerModelFiles.current();
        if (stored.hasLlmOverride()) {
            return stored;
        }
        ModelConfig.Snapshot snap = ModelConfig.snapshot();
        String url = snap.cloudBaseUrl().isBlank()
                ? "http://127.0.0.1:11434/v1"
                : snap.cloudBaseUrl();
        String model = snap.cloudModel().isBlank()
                ? ProviderSettings.DEFAULT_OLLAMA_MODEL
                : snap.cloudModel();
        if (ProviderSettings.OLLAMA.equals(snap.dialogue()) && !stored.hasLlmOverride()) {
            // Show native ollama host as /v1 for the simple UI defaults when untouched.
            url = snap.ollamaBaseUrl().endsWith("/v1")
                    ? snap.ollamaBaseUrl()
                    : snap.ollamaBaseUrl() + "/v1";
            model = snap.ollamaModel();
        }
        return new PlayerModelPrefs(
                url,
                model,
                stored.llmApiKey(),
                stored.ttsBaseUrl(),
                stored.ttsApiKey(),
                stored.asrBaseUrl(),
                stored.asrApiKey(),
                stored.voiceShareLlmKey());
    }

    private EditBox field(int x, int y, int width, String name) {
        EditBox box = new EditBox(this.font, x, y + 12, width, 18, Component.literal(name));
        this.addRenderableWidget(box);
        return box;
    }

    private void refreshVoiceKeyEditable() {
        boolean share = this.shareKey != null && this.shareKey.selected();
        if (this.ttsKey != null) {
            this.ttsKey.setEditable(!share);
            if (share) {
                this.ttsKey.setValue(this.llmKey.getValue());
            }
        }
        if (this.asrKey != null) {
            this.asrKey.setEditable(!share);
            if (share) {
                this.asrKey.setValue(this.llmKey.getValue());
            }
        }
    }

    private void save() {
        boolean share = this.shareKey.selected();
        PlayerModelPrefs prefs = new PlayerModelPrefs(
                this.llmUrl.getValue().trim(),
                this.llmModel.getValue().trim(),
                this.llmKey.getValue().trim(),
                this.ttsUrl.getValue().trim(),
                share ? "" : this.ttsKey.getValue().trim(),
                this.asrUrl.getValue().trim(),
                share ? "" : this.asrKey.getValue().trim(),
                share);
        if (PlayerModelFiles.save(prefs)) {
            this.status = Component.translatable("message.ollamanpc.model.saved").getString();
        } else {
            this.status = Component.translatable("message.ollamanpc.model.save_failed").getString();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 168;
        graphics.fill(left, 16, left + 336, this.height - 12, PANEL_BG);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 22, ACCENT);

        int x = this.width / 2 - 160;
        int y = 48;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_section_llm"), x, y, ACCENT, false);
        y += 12;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_url"), x, y, LABEL, false);
        y += 34;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_model"), x, y, LABEL, false);
        y += 34;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_key"), x, y, LABEL, false);
        y += 42;
        // checkbox drawn as widget
        y += 24;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_section_voice"), x, y - 12, ACCENT, false);
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_tts_url"), x, y, LABEL, false);
        y += 34;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_tts_key"), x, y, LABEL, false);
        y += 34;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_asr_url"), x, y, LABEL, false);
        y += 34;
        graphics.drawString(this.font, Component.translatable("screen.ollamanpc.model_field_asr_key"), x, y, LABEL, false);

        graphics.drawCenteredString(this.font,
                Component.translatable("screen.ollamanpc.model_hint_local"),
                this.width / 2, this.height - 48, LABEL);
        if (this.minecraft != null && this.minecraft.hasSingleplayerServer() == false
                && this.minecraft.getCurrentServer() != null) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.ollamanpc.model_hint_dedicated"),
                    this.width / 2, this.height - 36, WARN);
        }
        if (!this.status.isBlank()) {
            graphics.drawCenteredString(this.font, this.status, this.width / 2, this.height - 24, TEXT);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.shareKey != null && this.shareKey.selected() && this.llmKey != null) {
            String key = this.llmKey.getValue();
            if (this.ttsKey != null && !this.ttsKey.getValue().equals(key)) {
                this.ttsKey.setValue(key);
            }
            if (this.asrKey != null && !this.asrKey.getValue().equals(key)) {
                this.asrKey.setValue(key);
            }
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return this.parent == null || this.parent.isPauseScreen();
    }
}
