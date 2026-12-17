package com.example.nexusmind.client;

import com.example.nexusmind.ai.model.ProviderSettings;
import com.example.nexusmind.client.voice.VoiceClient;
import com.example.nexusmind.client.voice.VoiceInputHandler;
import com.example.nexusmind.config.ModelConfig;
import com.example.nexusmind.config.PlayerModelFiles;
import com.example.nexusmind.config.PlayerModelPrefs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Simple model settings: LLM on the left, voice endpoints on the right.
 * Saves to {@code config/nexusmind/player-model.json}, not the world save.
 */
public class ModelConfigScreen extends Screen {

    private static final int PANEL_BG = 0xF0101018;
    private static final int TEXT = 0xFFE6E6E6;
    private static final int LABEL = 0xFFD0D0D0;
    private static final int ACCENT = 0xFF55FFFF;
    private static final int WARN = 0xFFE0A040;
    private static final int COL_WIDTH = 168;
    private static final int GAP = 16;

    private final Screen parent;

    private EditBox llmUrl;
    private EditBox llmModel;
    private EditBox llmKey;
    private EditBox ttsUrl;
    private EditBox ttsKey;
    private EditBox asrUrl;
    private EditBox asrKey;
    private Checkbox shareKey;
    private Checkbox ttsEnabled;
    private Checkbox asrEnabled;
    private Checkbox systemTts;
    private String status = "";

    public ModelConfigScreen(Screen parent) {
        super(Component.translatable("screen.nexusmind.model_config"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int total = COL_WIDTH * 2 + GAP;
        int left = this.width / 2 - total / 2;
        int right = left + COL_WIDTH + GAP;
        PlayerModelPrefs prefs = seedPrefs();

        int y = 36;
        this.ttsEnabled = Checkbox.builder(Component.translatable("screen.nexusmind.model_tts_enabled"), this.font)
                .pos(left, y)
                .selected(prefs.ttsEnabled())
                .build();
        this.addRenderableWidget(this.ttsEnabled);
        this.asrEnabled = Checkbox.builder(Component.translatable("screen.nexusmind.model_asr_enabled"), this.font)
                .pos(right, y)
                .selected(prefs.asrEnabled())
                .build();
        this.addRenderableWidget(this.asrEnabled);
        y += 22;

        this.systemTts = Checkbox.builder(Component.translatable("screen.nexusmind.model_system_tts"), this.font)
                .pos(left, y)
                .selected(prefs.systemTtsFallback())
                .build();
        this.addRenderableWidget(this.systemTts);
        this.shareKey = Checkbox.builder(Component.translatable("screen.nexusmind.model_share_key"), this.font)
                .pos(right, y)
                .selected(prefs.voiceShareLlmKey())
                .onValueChange((box, selected) -> refreshVoiceKeyEditable())
                .build();
        this.addRenderableWidget(this.shareKey);
        y += 24;

        this.llmUrl = field(left, y, COL_WIDTH, "url", "llm_url");
        this.llmUrl.setMaxLength(256);
        this.llmUrl.setValue(prefs.llmBaseUrl());
        this.ttsUrl = field(right, y, COL_WIDTH, "tts_url", "tts_url");
        this.ttsUrl.setMaxLength(256);
        this.ttsUrl.setValue(prefs.ttsBaseUrl());
        y += 30;

        this.llmModel = field(left, y, COL_WIDTH, "model", "llm_model");
        this.llmModel.setMaxLength(128);
        this.llmModel.setValue(prefs.llmModel());
        this.ttsKey = field(right, y, COL_WIDTH, "tts_key", "tts_key");
        this.ttsKey.setMaxLength(256);
        this.ttsKey.setValue(prefs.ttsApiKey());
        y += 30;

        this.llmKey = field(left, y, COL_WIDTH, "key", "llm_key");
        this.llmKey.setMaxLength(256);
        this.llmKey.setValue(prefs.llmApiKey());
        this.asrUrl = field(right, y, COL_WIDTH, "asr_url", "asr_url");
        this.asrUrl.setMaxLength(256);
        this.asrUrl.setValue(prefs.asrBaseUrl());
        y += 30;

        this.asrKey = field(right, y, COL_WIDTH, "asr_key", "asr_key");
        this.asrKey.setMaxLength(256);
        this.asrKey.setValue(prefs.asrApiKey());

        int buttonY = Math.min(y + 34, this.height - 28);
        this.addRenderableWidget(Button.builder(Component.translatable("screen.nexusmind.model_save"), b -> save())
                .bounds(left, buttonY, total / 2 - 4, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(left + total / 2 + 4, buttonY, total / 2 - 4, 20).build());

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
                stored.voiceShareLlmKey(),
                stored.ttsEnabled(),
                stored.asrEnabled(),
                stored.systemTtsFallback(),
                stored.ttsModel(),
                stored.asrModel(),
                stored.asrMaxSeconds());
    }

    private EditBox field(int x, int y, int width, String labelKey, String hintKey) {
        EditBox box = new EditBox(this.font, x, y + 12, width, 18,
                Component.translatable("screen.nexusmind.model_field_" + labelKey));
        box.setHint(Component.translatable("screen.nexusmind.model_hint_" + hintKey));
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
                share,
                this.ttsEnabled.selected(),
                this.asrEnabled.selected(),
                this.systemTts.selected(),
                "tts-1",
                "whisper-1",
                PlayerModelFiles.current().asrMaxSeconds());
        if (PlayerModelFiles.save(prefs)) {
            this.status = Component.translatable("message.nexusmind.model.saved").getString();
            VoiceClient.clearMute();
            VoiceInputHandler.resetTips();
        } else {
            this.status = Component.translatable("message.nexusmind.model.save_failed").getString();
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xC0000000);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int total = COL_WIDTH * 2 + GAP;
        int left = this.width / 2 - total / 2;
        int right = left + COL_WIDTH + GAP;
        graphics.fill(left - 8, 10, left + total + 8, this.height - 8, PANEL_BG);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, ACCENT);

        int y = 82;
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_section_llm"), left, y - 12, ACCENT, false);
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_section_voice"), right, y - 12, ACCENT, false);
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_url"), left, y, LABEL, false);
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_tts_url"), right, y, LABEL, false);
        y += 30;
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_model"), left, y, LABEL, false);
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_tts_key"), right, y, LABEL, false);
        y += 30;
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_key"), left, y, LABEL, false);
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_asr_url"), right, y, LABEL, false);
        y += 30;
        graphics.drawString(this.font, Component.translatable("screen.nexusmind.model_field_asr_key"), right, y, LABEL, false);

        graphics.drawCenteredString(this.font,
                Component.translatable("screen.nexusmind.model_hint_local"),
                this.width / 2, this.height - 48, LABEL);
        if (this.minecraft != null && !this.minecraft.hasSingleplayerServer()
                && this.minecraft.getCurrentServer() != null) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.nexusmind.model_hint_dedicated"),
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
