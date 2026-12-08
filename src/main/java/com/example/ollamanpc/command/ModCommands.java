package com.example.ollamanpc.command;

import com.example.ollamanpc.OllamaNpcMod;
import com.example.ollamanpc.ai.memory.Episode;
import com.example.ollamanpc.ai.memory.RelationFact;
import com.example.ollamanpc.world.CompanionData;
import com.example.ollamanpc.ai.prompt.Mood;
import com.example.ollamanpc.entity.AiNpcEntity;
import com.example.ollamanpc.persona.PersonaRegistry;
import com.example.ollamanpc.persona.PersonaSwitch;
import com.example.ollamanpc.world.CompanionTracker;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

@EventBusSubscriber(modid = OllamaNpcMod.MODID)
public final class ModCommands {

    private static final SuggestionProvider<CommandSourceStack> PERSONA_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(PersonaRegistry.all().keySet(), builder);

    private static final SuggestionProvider<CommandSourceStack> MOOD_IDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(Mood.values()).map(Mood::id).toList(), builder);

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ollamanpc")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("where").executes(ModCommands::where))
                .then(Commands.literal("recall").executes(ModCommands::recall))
                .then(Commands.literal("memory")
                        .then(Commands.literal("dump").executes(ModCommands::dump))
                        .then(Commands.literal("clear").executes(ModCommands::clearMemory)))
                .then(Commands.literal("persona")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(PERSONA_IDS)
                                .executes(ModCommands::persona)))
                .then(Commands.literal("affinity")
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0.0F, 100.0F))
                                .executes(ModCommands::affinity)))
                .then(Commands.literal("mood")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(MOOD_IDS)
                                .executes(ModCommands::mood)))
                .then(Commands.literal("wait").executes(ModCommands::wait))
                .then(Commands.literal("follow").executes(ModCommands::follow)));
    }

    private static int where(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        CompanionData data = CompanionData.get(server);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.ollamanpc.where", data.describe()), false);
        OllamaNpcMod.LOGGER.info("[OllamaNPC] where {}", data.describe());
        return Command.SINGLE_SUCCESS;
    }

    private static int recall(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        var episodes = npc.roleState().episodes();
        if (episodes.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("command.ollamanpc.recall.empty"), false);
            return Command.SINGLE_SUCCESS;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.ollamanpc.recall.header", episodes.size()), false);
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
        OllamaNpcMod.LOGGER.info("[OllamaNPC] memory dump {}", dump);
        for (Episode episode : npc.roleState().episodes()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] episode {} salience={} {}",
                    episode.kind(), episode.salience(), episode.text());
        }
        for (RelationFact fact : npc.roleState().relationFacts()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] fact source={} confidence={} {}",
                    fact.source(), fact.confidence(), fact.text());
        }
        for (String place : CompanionData.get(ctx.getSource().getServer()).placeLabels()) {
            OllamaNpcMod.LOGGER.info("[OllamaNPC] place {}", place);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int clearMemory(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.roleState().clearEpisodes();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.ollamanpc.memory.cleared"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int persona(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").toLowerCase(Locale.ROOT);
        if (!PersonaRegistry.exists(id)) {
            ctx.getSource().sendFailure(Component.translatable("command.ollamanpc.persona.unknown", id));
            return 0;
        }
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        if (!PersonaSwitch.apply(npc, id)) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.ollamanpc.persona.set", npc.persona().displayName()), false);
            return Command.SINGLE_SUCCESS;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.ollamanpc.persona.set", npc.persona().displayName()), true);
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
                "command.ollamanpc.affinity.set", Math.round(npc.affinity())), true);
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
                "command.ollamanpc.mood.set", mood.id()), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int wait(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.setOrderedWait(true);
        npc.getNavigation().stop();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.ollamanpc.wait"), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int follow(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = requireNpc(ctx);
        if (npc == null) {
            return 0;
        }
        npc.setOrderedWait(false);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.ollamanpc.follow"), true);
        return Command.SINGLE_SUCCESS;
    }

    private static AiNpcEntity requireNpc(CommandContext<CommandSourceStack> ctx) {
        AiNpcEntity npc = CompanionTracker.findLoaded(ctx.getSource().getServer());
        if (npc == null) {
            ctx.getSource().sendFailure(Component.translatable("command.ollamanpc.not_loaded"));
        }
        return npc;
    }

    private ModCommands() {
    }
}
