package com.example.ollamanpc.ai;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.behavior.AffinityGain;
import com.example.ollamanpc.ai.memory.FactExtractor;
import com.example.ollamanpc.ai.memory.RelationFact;
import com.example.ollamanpc.ai.memory.RelationLedger;
import com.example.ollamanpc.ai.memory.Sessions;
import com.example.ollamanpc.ai.memory.WorldSnapshot;
import com.example.ollamanpc.ai.memory.WorldSnapshots;
import com.example.ollamanpc.ai.prompt.AssembledPrompt;
import com.example.ollamanpc.ai.prompt.Mood;
import com.example.ollamanpc.ai.prompt.MoodRules;
import com.example.ollamanpc.ai.prompt.PromptAssembler;
import com.example.ollamanpc.ai.prompt.PromptContext;
import com.example.ollamanpc.ai.prompt.PromptMessage;
import com.example.ollamanpc.ai.prompt.ReplySanitizer;
import com.example.ollamanpc.ai.model.ChatRequest;
import com.example.ollamanpc.ai.model.ChatResponse;
import com.example.ollamanpc.ai.model.ColdStart;
import com.example.ollamanpc.ai.model.DialogueChain;
import com.example.ollamanpc.ai.model.ErrorKind;
import com.example.ollamanpc.ai.model.ModelHealth;
import com.example.ollamanpc.ai.model.ModelRouter;
import com.example.ollamanpc.ai.model.ModelSettings;
import com.example.ollamanpc.ai.model.ProviderSettings;
import com.example.ollamanpc.ai.model.Purpose;
import com.example.ollamanpc.ai.model.Route;
import com.example.ollamanpc.ai.prompt.ReplyCheck;
import com.example.ollamanpc.config.ModConfig;
import com.example.ollamanpc.config.PlayerModelFiles;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.network.NpcReplyPayload;
import com.example.ollamanpc.network.NpcSpeechPayload;
import com.example.ollamanpc.tools.ToolCallParser;
import com.example.ollamanpc.tools.ToolExecutor;
import com.example.ollamanpc.tools.ToolProposal;
import com.example.ollamanpc.tools.ToolRegistry;
import com.example.ollamanpc.tools.ToolResult;
import com.example.ollamanpc.world.CompanionData;
import com.example.ollamanpc.world.CompanionTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Server-side orchestration: fire the request, then hop back to write the result. */
public final class NpcBrain {

    private static final String GRAY = "§7";
    private static final String WHITE = "§f";
    private static final String PINK = "§d";

    public static void onPlayerMessage(ServerPlayer player, AiNpcEntity npc, String message) {
        AffinityGain.Outcome gain = AffinityGain.apply(
                npc.roleState(), "chat", npc.level().getGameTime(),
                ModConfig.snapshot().affinityPerMessage());
        npc.addAffinity(gain.applied());
        player.sendSystemMessage(Component.literal(
                GRAY + "[你 -> " + npc.getName().getString() + "] " + WHITE + message));
        if (npc.isThinking() && npc.isEventRequest()) {
            abandon(npc);
        }
        respond(player, npc, message, false, "\"" + message + "\"");
    }

    /**
     * A physical interaction (gift, head pat...). It is fed to the model as an event
     * in the user turn, so the NPC is the one deciding how to react.
     */
    public static void onInteraction(ServerPlayer player, AiNpcEntity npc, String event,
                                     double affinityDelta, String label) {
        player.sendSystemMessage(Component.literal(
                GRAY + "[" + label + "] " + PINK + "好感度 " + formatDelta(affinityDelta)
                        + "  (§7" + Math.round(npc.affinity()) + "/100§d)"));
        if (npc.isThinking() && npc.isEventRequest()) {
            abandon(npc);
        }
        respond(player, npc, event, true, label + " " + formatDelta(affinityDelta));
    }

    /**
     * A world event. Dropped when she is already answering the player, or when the
     * request budget is full. The line is shorter than a normal reply.
     */
    public static void onWorldEvent(ServerPlayer player, AiNpcEntity npc, String eventText) {
        MinecraftServer server = player.getServer();
        if (server == null || npc.isRemoved()) {
            return;
        }
        if (npc.isThinking()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] event dropped, dialogue busy | {}", eventText);
            return;
        }
        if (!RequestBudget.hasRoom(System.currentTimeMillis())) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] event dropped, budget | {}", eventText);
            return;
        }
        dispatch(server, player, npc, eventText, true, eventText, false, 15, true);
    }

    private static void respond(ServerPlayer player, AiNpcEntity npc, String userTurn,
                                boolean event, String logText) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        if (npc.isThinking()) {
            npc.queueLatest(new QueuedTalk(player.getUUID(), userTurn, event, logText));
            player.sendSystemMessage(Component.translatable("message.ollamanpc.model.queued"));
            return;
        }
        dispatch(server, player, npc, userTurn, event, logText, true, 0, false);
    }

    /** Drops an in-flight call and the unpaired user turn. Safe to call more than once. */
    public static void abandon(AiNpcEntity npc) {
        boolean wasOpen;
        synchronized (npc.requestLock()) {
            wasOpen = npc.requests().cancel();
            npc.cancelRequest();
        }
        npc.clearQueued();
        npc.releaseBudgets();
        npc.setEventRequest(false);
        if (wasOpen) {
            npc.conversation().rollbackUnansweredUser();
        }
        npc.setThinking(false);
    }

    private static void dispatch(MinecraftServer server, ServerPlayer player, AiNpcEntity npc,
                                 String userTurn, boolean event, String logText,
                                 boolean openSession, int lineCap, boolean chatAnnounce) {
        String name = npc.getName().getString();
        ModConfig.Snapshot config = ModConfig.snapshot();
        ProviderSettings models = ModelSettings.current();
        npc.setThinking(true);
        npc.setEventRequest(event && !openSession);
        int token = npc.requests().open(npc.level().getGameTime(), dialogueSeconds(models, models.dialogueProvider()));
        if (openSession) {
            Sessions.begin(npc);
        } else if (npc.session().active()) {
            npc.session().noteActivity(npc.conversation(), npc.level().getGameTime());
        }
        if (event) {
            npc.conversation().addEvent(userTurn);
        } else {
            npc.conversation().addUser(userTurn);
            ingestChatFact(npc, player, userTurn);
        }
        npc.showSpeech("...", 20 * 30);
        OllamaNpcMod.LOGGER.info("[OllamaNPC] -> {} ({}) | {}", name, npc.personaId(), logText);

        AssembledPrompt assembled = assemble(npc, player, config, userTurn);
        List<ChatTurn> turns = toTurns(assembled);
        String canned = CannedLines.pick(npc.persona().canned(), npc.personaId(),
                npc.roleState().mood().id(), userTurn.hashCode());
        OllamaNpcMod.LOGGER.info("[OllamaNPC] prompt mood={} chars={} history={} episodes={}",
                npc.roleState().mood().id(), assembled.totalChars(), assembled.history().size(),
                npc.roleState().episodes().size());

        var plan = DialogueChain.plan(models, ModelRouter.ENV, ModelHealth::isDown,
                PlayerModelFiles.current());
        var future = DialogueChain.execute(plan,
                route -> call(npc, models, route, turns),
                ReplyCheck::speech,
                () -> npc.requests().isCurrent(token),
                canned);
        // The chain future is not a dependent of the HTTP call. call() keeps that one.
        future.whenComplete((outcome, error) -> {
            if (!server.isRunning()) {
                return;
            }
            server.execute(() -> finish(server, player, npc, token, name, config, outcome, error,
                    lineCap, chatAnnounce, event));
        });
    }

    /** Event-triggered fact write; RoleState dedupes identical text. */
    private static void ingestChatFact(AiNpcEntity npc, ServerPlayer player, String userTurn) {
        FactExtractor.fromUserChat(userTurn, npc.level().getGameTime(), player.getUUID().toString())
                .ifPresent(episode -> {
                    ModConfig.Snapshot config = ModConfig.snapshot();
                    npc.roleState().addEpisode(episode, config.memoryMaxEpisodes());
                    npc.roleState().addRelationFact(RelationFact.confirmed(
                            episode.createdTick(),
                            RelationFact.SOURCE_RULE,
                            episode.text(),
                            player.getUUID().toString()));
                });
    }

    private static void finish(MinecraftServer server, ServerPlayer player, AiNpcEntity npc, int token,
                               String name, ModConfig.Snapshot config,
                               DialogueChain.Outcome outcome, Throwable error,
                               int lineCap, boolean chatAnnounce, boolean event) {
        if (!npc.requests().isCurrent(token)) {
            npc.releaseBudgets();
            return;
        }
        if (npc.isRemoved() || outcome == null || outcome.aborted() || error != null) {
            if (error != null) {
                OllamaNpcMod.LOGGER.warn("[OllamaNPC] request failed", error);
            }
            abandon(npc);
            return;
        }

        ToolProposal proposal = event || outcome.canned()
                ? new ToolProposal("", java.util.Map.of(), outcome.text())
                : ToolCallParser.parse(outcome.text());
        String speechSource = proposal.speechWithoutMarker();
        if (!event && !outcome.canned() && proposal.present() && !player.hasDisconnected()) {
            ToolResult tool = ToolExecutor.run(player, npc, proposal);
            if (tool.ok()) {
                if (speechSource.isBlank()) {
                    speechSource = tool.speech();
                }
                player.sendSystemMessage(Component.translatable("message.ollamanpc.tool.ok", tool.speech())
                        .withStyle(ChatFormatting.GRAY));
            } else {
                player.sendSystemMessage(ToolExecutor.reason(tool).copy().withStyle(ChatFormatting.RED));
            }
        }

        int personaCap = npc.persona().maxChars() > 0 ? npc.persona().maxChars() : 80;
        ReplySanitizer.Kind kind = outcome.canned()
                ? ReplySanitizer.Kind.CANNED
                : (event ? ReplySanitizer.Kind.EVENT : ReplySanitizer.Kind.DIALOGUE);
        int typeCap = ReplySanitizer.effectiveCap(personaCap, kind);
        int cap = lineCap > 0 ? Math.min(lineCap, typeCap) : typeCap;
        String line = outcome.canned()
                ? ReplySanitizer.sanitize(speechSource, cap, ReplySanitizer.Kind.CANNED)
                : ReplySanitizer.sanitize(speechSource, cap, kind);
        if (line.isBlank()) {
            line = CannedLines.PLACEHOLDER;
        }
        OllamaNpcMod.LOGGER.info("[OllamaNPC] <- {} fallbackUsed={} canned={} | \"{}\"",
                name, outcome.fallbackUsed(), outcome.canned(), line);
        npc.conversation().addAssistant(line);
        npc.showSpeech(line, outcome.canned() ? 80 : config.speechTtlTicks());
        if (!player.hasDisconnected()) {
            if (chatAnnounce) {
                player.sendSystemMessage(Component.literal(GRAY + "[" + name + "] " + WHITE + line));
            } else {
                PacketDistributor.sendToPlayer(player, new NpcReplyPayload(npc.getId(), line));
            }
            // Client synthesizes audio; server never ships bytes. Text remains authoritative.
            PacketDistributor.sendToPlayer(player,
                    new NpcSpeechPayload(npc.getId(), line, npc.persona().voiceId()));
            if (outcome.canned()) {
                player.sendSystemMessage(failureMessage(name, outcome.failure()));
            }
        }
        npc.requests().close();
        npc.setEventRequest(false);
        npc.setThinking(false);
        npc.releaseBudgets();
        dispatchQueued(server, npc);
    }

    private static void dispatchQueued(MinecraftServer server, AiNpcEntity npc) {
        QueuedTalk queued = npc.pollQueued();
        if (queued == null || npc.isRemoved()) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(queued.playerId());
        if (player == null || player.hasDisconnected()) {
            return;
        }
        dispatch(server, player, npc, queued.text(), queued.event(), queued.label(), true, 0, false);
    }

    private static java.util.concurrent.CompletableFuture<ChatResponse> call(
            AiNpcEntity npc, ProviderSettings models, Route route, List<ChatTurn> turns) {
        RequestBudget.Hold hold = RequestBudget.tryAcquire(System.currentTimeMillis());
        if (hold == null) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] fallback budget provider={} model={}",
                    route.providerId(), route.model());
            return java.util.concurrent.CompletableFuture.completedFuture(
                    ChatResponse.failure(route.providerId(), route.model(), ErrorKind.UNKNOWN, "budget"));
        }
        npc.trackBudget(hold::release);
        int seconds = dialogueSeconds(models, route.providerId());
        npc.requests().extend(seconds);
        boolean spare = !models.dialogueProvider().equals(route.providerId());
        ChatRequest request = new ChatRequest(Purpose.DIALOGUE, turns, Duration.ofSeconds(seconds), 0, false);
        var future = ModelRouter.invoke(route, request, spare);
        if (!npc.trackIfOpen(future)) {
            future.cancel(true);
            hold.release();
            return java.util.concurrent.CompletableFuture.completedFuture(
                    ChatResponse.failure(route.providerId(), route.model(), ErrorKind.UNKNOWN, "cancelled"));
        }
        return future.whenComplete((response, error) -> {
            hold.release();
            if (response != null && response.ok()) {
                ModelHealth.markUp(route.providerId());
            } else if (response != null && response.errorKind() == ErrorKind.UNREACHABLE) {
                ModelHealth.markDown(route.providerId());
            }
        });
    }

    private static int dialogueSeconds(ProviderSettings models, String providerId) {
        int seconds = Math.max(1, models.timeoutSeconds());
        if (ProviderSettings.OLLAMA.equals(providerId) && ColdStart.allowLong()) {
            seconds = Math.max(seconds, models.coldStartSeconds());
        }
        return seconds;
    }

    private static Component failureMessage(String name, ChatResponse response) {
        if (response != null && "budget".equals(response.safeMessage())) {
            return Component.translatable("message.ollamanpc.model.budget")
                    .withStyle(ChatFormatting.RED)
                    .append(Component.literal(" [" + name + "]"));
        }
        String provider = response == null ? ProviderSettings.OLLAMA : response.providerId();
        ErrorKind kind = response == null || response.errorKind() == null
                ? ErrorKind.UNKNOWN
                : response.errorKind();
        return Component.translatable(ModelHealth.messageKey(provider, kind))
                .withStyle(ChatFormatting.RED)
                .append(Component.literal(" [" + name + "]"));
    }

    private static AssembledPrompt assemble(AiNpcEntity npc, ServerPlayer player,
                                            ModConfig.Snapshot config, String query) {
        WorldSnapshot snapshot = WorldSnapshots.capture(npc, player);
        npc.roleState().setWorldSnapshot(snapshot);
        boolean leftTooLong = CompanionTracker.leftTooLong(npc, config.uneasyAfterSeconds());
        Mood mood = MoodRules.resolve(
                npc.affinity(),
                snapshot.inCombat(),
                leftTooLong,
                npc.roleState().coldActive(npc.level().getGameTime()));
        npc.roleState().setResolvedMood(mood);
        CompanionTracker.consumeReturn(npc);

        String personaPrompt = npc.persona().prompt();
        if (personaPrompt == null || personaPrompt.isBlank()) {
            personaPrompt = config.systemPrompt();
        }

        List<PromptMessage> history = new ArrayList<>();
        for (ChatTurn turn : npc.conversation().recentRounds(config.maxHistoryTurns())) {
            history.add(new PromptMessage(turn.role(), turn.content()));
        }

        List<String> known = new ArrayList<>();
        for (RelationFact fact : npc.roleState().relationFacts()) {
            if (RelationLedger.accept(fact)) {
                known.add(fact.text());
            }
        }
        if (npc.level() instanceof ServerLevel level) {
            known.addAll(CompanionData.get(level.getServer()).placeLabels());
        }
        return PromptAssembler.assemble(new PromptContext(
                personaPrompt,
                npc.affinity(),
                mood,
                npc.roleState().relation(),
                npc.roleState().episodes(),
                config.memoryRecallK(),
                snapshot,
                history,
                config.promptMaxChars(),
                known,
                query == null ? "" : query,
                npc.level().getGameTime(),
                ToolRegistry.promptHint(config.toolsEnabled())));
    }

    private static List<ChatTurn> toTurns(AssembledPrompt assembled) {
        List<ChatTurn> turns = new ArrayList<>(assembled.history().size() + 1);
        turns.add(new ChatTurn("system", assembled.system()));
        for (PromptMessage message : assembled.history()) {
            turns.add(new ChatTurn(message.role(), message.content()));
        }
        return turns;
    }

    /** Whole numbers print clean; halves keep one decimal. */
    private static String formatDelta(double delta) {
        String sign = delta >= 0 ? "+" : "";
        if (delta == Math.floor(delta)) {
            return sign + (int) delta;
        }
        return sign + String.format("%.1f", delta);
    }

    private NpcBrain() {
    }
}
