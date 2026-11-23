package com.example.ollamanpc.ai.model;

import com.example.ollamanpc.OllamaNpcMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** One health probe after the server starts. Failure is told to each player once. */
@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class ModelHealth {

    private static final Set<UUID> TOLD = ConcurrentHashMap.newKeySet();
    private static final Set<String> DOWN = ConcurrentHashMap.newKeySet();
    private static volatile boolean failed;
    private static volatile String providerId = ProviderSettings.OLLAMA;
    private static volatile ErrorKind errorKind = ErrorKind.UNKNOWN;

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ProviderSettings settings = ModelSettings.current();
        ModelRouter.health(settings, ModelRouter.ENV).whenComplete((response, error) -> {
            if (!server.isRunning()) {
                return;
            }
            server.execute(() -> {
                ChatResponse result = response;
                if (error != null || result == null) {
                    result = ChatResponse.failure(settings.dialogueProvider(), "", ErrorKind.UNKNOWN, "health failed");
                }
                if (result.ok()) {
                    failed = false;
                    markUp(result.providerId());
                    OllamaNpcMod.LOGGER.info("[OllamaNPC] health ok provider={} model={}",
                            result.providerId(), result.model());
                    return;
                }
                failed = true;
                providerId = result.providerId();
                errorKind = result.errorKind() == null ? ErrorKind.UNKNOWN : result.errorKind();
                markDown(providerId);
                OllamaNpcMod.LOGGER.warn("[OllamaNPC] health failed provider={} kind={}",
                        providerId, errorKind);
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    tell(player);
                }
            });
        });
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tell(player);
        }
    }

    private static void tell(ServerPlayer player) {
        if (!failed || !TOLD.add(player.getUUID())) {
            return;
        }
        player.sendSystemMessage(Component.translatable(messageKey(providerId, errorKind))
                .withStyle(ChatFormatting.RED));
    }

    public static boolean isDown(String id) {
        return id != null && DOWN.contains(id);
    }

    public static void markDown(String id) {
        if (id != null && !id.isBlank()) {
            DOWN.add(id);
        }
    }

    public static void markUp(String id) {
        if (id != null) {
            DOWN.remove(id);
        }
    }

    public static String messageKey(String providerId, ErrorKind kind) {
        if (kind == ErrorKind.UNREACHABLE && ProviderSettings.OLLAMA.equals(providerId)) {
            return "message.ollamanpc.model.unreachable_local";
        }
        if (kind == ErrorKind.UNREACHABLE) {
            return "message.ollamanpc.model.unreachable_cloud";
        }
        return switch (kind) {
            case AUTH -> "message.ollamanpc.model.auth";
            case MISSING_KEY -> "message.ollamanpc.model.missing_key";
            case CLOUD_DISABLED -> "message.ollamanpc.model.cloud_disabled";
            case BAD_RESPONSE -> "message.ollamanpc.model.bad_response";
            case HTTP -> "message.ollamanpc.model.http";
            default -> "message.ollamanpc.model.unknown";
        };
    }

    private ModelHealth() {
    }
}
