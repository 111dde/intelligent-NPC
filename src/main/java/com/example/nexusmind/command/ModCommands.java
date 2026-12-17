package com.example.nexusmind.command;

import com.example.nexusmind.NexusMindMod;
import com.example.nexusmind.ai.memory.Episode;
import com.example.nexusmind.ai.memory.RelationFact;
import com.example.nexusmind.world.CompanionData;
import com.example.nexusmind.ai.prompt.Mood;
import com.example.nexusmind.entity.AiNpcEntity;
import com.example.nexusmind.persona.PersonaRegistry;
import com.example.nexusmind.persona.PersonaSwitch;
import com.example.nexusmind.tools.ToolCallParser;
import com.example.nexusmind.tools.ToolExecutor;
import com.example.nexusmind.tools.ToolProposal;
import com.example.nexusmind.tools.ToolRegistry;
import com.example.nexusmind.tools.ToolResult;
import com.example.nexusmind.world.BoundPlayerGate;
import com.example.nexusmind.world.CompanionMover;
import com.example.nexusmind.world.CompanionTracker;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

@EventBusSubscriber(modid = NexusMindMod.MODID)
public final class ModCommands {

    private static final SuggestionProvider<CommandSourceStack> PERSONA_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(PersonaRegistry.all().keySet(), builder);

    private static final SuggestionProvider<CommandSourceStack> MOOD_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(Mood.values()).map(Mood::id).toList(), builder);

    private static final SuggestionProvider<CommandSourceStack> TOOL_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(ToolRegistry.ids(), builder);

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("nexusmind")
                .then(Commands.literal("where")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::where))
                .then(Commands.literal("bring")
                        .executes(ModCommands::bring))
                .then(Commands.literal("recall")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::recall))
                .then(Commands.literal("memory")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("dump").executes(ModCommands::dump))
                        .then(Commands.literal("clear").executes(ModCommands::clearMemory)))
                .then(Commands.literal("persona")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(PERSONA_IDS)
                                .executes(ModCommands::persona)))
                .then(Commands.literal("affinity")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0.0F, 100.0F))
                                .executes(ModCommands::affinity)))
                .then(Commands.literal("mood")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(MOOD_IDS)
                                .executes(ModCommands::mood)))
                .then(Commands.literal("wait")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::wait))
                .then(Commands.literal("follow")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::follow))
                .then(Commands.literal("tool")
                        .then(Commands.literal("list").executes(ModCommands::listTools))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(TOOL_IDS)
                                .executes(ModCommands::runTool)
                                .then(Commands.argument("args", StringArgumentType.greedyString())
                                        .executes(ModCommands::runTool)))));
    }

    private static int where(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        CompanionData data = CompanionData.get(server);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.where", data.describe()), false);
        NexusMindMod.LOGGER.info("[NexusMind] where {}", data.describe());
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Teleport the world companion next to the calling player.
     * Bound player (or permission 2) only — recovery path after removing the spawn egg.
     */
    private static int bring(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.nexusmind.bring.player_only"));
            return 0;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return 0;
        }
        CompanionData data = CompanionData.get(server);
        boolean op = ctx.getSource().hasPermission(2);
        if (!op) {
            if (!data.bindIfAbsent(player.getUUID())
                    || !BoundPlayerGate.mayWrite(player.getUUID(), data.boundPlayerUuid())) {
                ctx.getSource().sendFailure(Component.translatable("message.nexusmind.not_your_companion")
                        .withStyle(ChatFormatting.GRAY));
                return 0;
            }
        }

        AiNpcEntity npc = CompanionMover.load(server);
        if (npc == null || npc.isRemoved()) {
            ctx.getSource().sendFailure(Component.translatable("command.nexusmind.not_loaded"));
            return 0;
        }

        BlockPos before = npc.blockPosition();
        var dimension = npc.level().dimension();
        npc.resumeOrders();
        AiNpcEntity moved = CompanionMover.bring(server, player);
        boolean arrived = moved != null
                && (!moved.blockPosition().equals(before) || !moved.level().dimension().equals(dimension));
        if (arrived) {
            ctx.getSource().sendSuccess(() -> Component.translatable("message.nexusmind.recalled"), true);
            return Command.SINGLE_SUCCESS;
        }
        ctx.getSource().sendFailure(Component.translatable("message.nexusmind.recall_failed"));
        return 0;
    }

    private static int recall(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        var episodes = npc.roleState().episodes();
        if (episodes.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("command.nexusmind.recall.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.recall.header", episodes.size()), false);
        for (Episode episode : episodes) {
            ctx.getSource().sendSuccess(() -> Component.literal("- " + episode.text())
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int dump(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        String dump = "persona=" + npc.personaId()
                + " affinity=" + npc.affinity()
                + " mood=" + npc.roleState().mood().id()
                + " episodes=" + npc.roleState().episodes().size()
                + " facts=" + npc.roleState().relationFacts().size()
                + " turns=" + npc.conversation().size();
        ctx.getSource().sendSuccess(() -> Component.literal(dump), false);
        NexusMindMod.LOGGER.info("[NexusMind] memory dump {}", dump);
        for (Episode episode : npc.roleState().episodes()) {
            NexusMindMod.LOGGER.info("[NexusMind] episode {} salience={} {}",
                    episode.kind(), episode.salience(), episode.text());
        }
        for (RelationFact fact : npc.roleState().relationFacts()) {
            NexusMindMod.LOGGER.info("[NexusMind] fact source={} confidence={} {}",
                    fact.source(), fact.confidence(), fact.text());
        }
        for (String place : CompanionData.get(ctx.getSource().getServer()).placeLabels()) {
            NexusMindMod.LOGGER.info("[NexusMind] place {}", place);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int clearMemory(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.roleState().clearEpisodes();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.nexusmind.memory.cleared"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int persona(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        if (!PersonaRegistry.exists(id)) {
            ctx.getSource().sendFailure(Component.translatable("command.nexusmind.persona.unknown", id));
            return 0;
        }
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        if (!PersonaSwitch.apply(npc, id)) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.nexusmind.persona.set", npc.persona().displayName()), false);
            return Command.SINGLE_SUCCESS;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.persona.set", npc.persona().displayName()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int affinity(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        float value = FloatArgumentType.getFloat(ctx, "value");
        npc.setAffinityUnits(Math.round(value * AiNpcEntity.AFFINITY_UNITS_PER_POINT));
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.affinity.set", Math.round(npc.affinity())), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int mood(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        Mood mood = Mood.fromId(StringArgumentType.getString(ctx, "id"));
        npc.roleState().setResolvedMood(mood);
        if (mood == Mood.COLD) {
            npc.roleState().setColdUntil(npc.level().getGameTime() + 20L * 60 * 3);
        } else {
            npc.roleState().clearCold();
            npc.roleState().setResolvedMood(mood);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.mood.set", mood.id()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int wait(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.setOrderedWait(true);
        npc.getNavigation().stop();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.nexusmind.wait"), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int follow(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.setOrderedWait(false);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.nexusmind.follow"), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int listTools(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.tool.list", String.join(", ", ToolRegistry.ids())), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int runTool(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.translatable("command.nexusmind.tool.player_only"));
            return 0;
        }
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        String id = StringArgumentType.getString(ctx, "id");
        String extra = "";
        try {
            extra = StringArgumentType.getString(ctx, "args");
        } catch (IllegalArgumentException ignored) {
            extra = "";
        }
        String raw = extra == null || extra.isBlank()
                ? "[[tool:" + id + "]]"
                : "[[tool:" + id + " " + extra.trim() + "]]";
        ToolProposal proposal = ToolCallParser.parse(raw);
        ToolResult result = ToolExecutor.run(player, npc, proposal);
        if (!result.ok()) {
            ctx.getSource().sendFailure(ToolExecutor.reason(result));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.nexusmind.tool.ok", result.speech()), false);
        npc.showSpeech(result.speech(), 80);
        return Command.SINGLE_SUCCESS;
    }

    private static AiNpcEntity requireNpc(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = CompanionTracker.findLoaded(ctx.getSource().getServer());
        if (npc == null) {
            ctx.getSource().sendFailure(Component.translatable("command.nexusmind.not_loaded"));
        }
        return npc;
    }

    private ModCommands() {
    }
}
