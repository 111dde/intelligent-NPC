package com.example.nexusmind.ai.model;

import com.example.nexusmind.config.PlayerModelPrefs;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialogueChainTest {

    @Test
    void noneSkipsTheSpareModel() {
        List<DialogueChain.Attempt> plan = DialogueChain.plan(settings("none"), Function.identity(), id -> false);
        assertEquals(List.of(DialogueChain.Stage.PRIMARY, DialogueChain.Stage.CANNED), stages(plan));
    }

    @Test
    void planUsesUiApiKeyOverEnv() {
        ProviderSettings openAi = settings("none").withDialogue(ProviderSettings.OPENAI);
        PlayerModelPrefs prefs = new PlayerModelPrefs(
                "https://api.example.com/v1", "cloud-model", "from-ui",
                "", "", "", "", true, false, false, true, "tts-1", "whisper-1", 8);
        List<DialogueChain.Attempt> plan = DialogueChain.plan(
                openAi,
                Map.of("OLLAMA_NPC_API_KEY", "from-env")::get,
                id -> false,
                prefs);
        assertTrue(plan.get(0).callHttp());
        assertEquals("from-ui", plan.get(0).route().apiKey());
    }

    @Test
    void cloudIsTriedOnceAndNotWhenDialogueIsAlreadyCloud() {
        List<DialogueChain.Attempt> plan = DialogueChain.plan(settings("cloud"), name -> "sk", id -> false);
        assertEquals(List.of(DialogueChain.Stage.PRIMARY, DialogueChain.Stage.CLOUD, DialogueChain.Stage.CANNED),
                stages(plan));

        ProviderSettings alreadyCloud = settings("cloud").withDialogue(ProviderSettings.OPENAI);
        List<DialogueChain.Attempt> once = DialogueChain.plan(alreadyCloud, name -> "sk", id -> false);
        assertEquals(List.of(DialogueChain.Stage.PRIMARY, DialogueChain.Stage.CANNED), stages(once));
    }

    @Test
    void aKnownDownProviderIsNotCalled() {
        List<DialogueChain.Attempt> plan = DialogueChain.plan(settings("none"), Function.identity(),
                ProviderSettings.OLLAMA::equals);
        assertFalse(plan.get(0).callHttp());
        AtomicInteger calls = new AtomicInteger();
        DialogueChain.Outcome outcome = DialogueChain.execute(plan, route -> {
            calls.incrementAndGet();
            return CompletableFuture.completedFuture(ChatResponse.success("不会走到这", route.providerId(), "", 1));
        }, text -> true, () -> true, "嗯。").join();
        assertEquals(0, calls.get());
        assertTrue(outcome.canned());
        assertEquals("嗯。", outcome.text());
        assertEquals(ErrorKind.UNREACHABLE, outcome.failure().errorKind());
    }

    @Test
    void primaryFailureTriesCloudOnceThenStops() {
        List<String> called = new ArrayList<>();
        DialogueChain.Outcome outcome = run(settings("cloud"), route -> {
            called.add(route.providerId());
            if (ProviderSettings.OLLAMA.equals(route.providerId())) {
                return ChatResponse.failure(route.providerId(), route.model(), ErrorKind.UNREACHABLE, "down");
            }
            return ChatResponse.success("云端这句", route.providerId(), route.model(), 4);
        });
        assertEquals(List.of(ProviderSettings.OLLAMA, ProviderSettings.OPENAI), called);
        assertEquals("云端这句", outcome.text());
        assertTrue(outcome.fallbackUsed());
        assertFalse(outcome.canned());
    }

    @Test
    void bothModelsFailOnceAndTheLineIsCanned() {
        AtomicInteger calls = new AtomicInteger();
        DialogueChain.Outcome outcome = run(settings("cloud"), route -> {
            calls.incrementAndGet();
            return ChatResponse.failure(route.providerId(), route.model(), ErrorKind.HTTP, "no");
        });
        assertEquals(2, calls.get());
        assertTrue(outcome.canned());
        assertTrue(outcome.fallbackUsed());
        assertEquals("……", outcome.text());
        assertEquals(ErrorKind.HTTP, outcome.failure().errorKind());
    }

    @Test
    void aStageDirectionIsRetriedOnceThenCannedWithoutCallingCloud() {
        List<String> called = new ArrayList<>();
        DialogueChain.Outcome outcome = run(settings("cloud"), route -> {
            called.add(route.providerId());
            return ChatResponse.success("*微笑*", route.providerId(), route.model(), 1);
        });
        assertEquals(List.of(ProviderSettings.OLLAMA, ProviderSettings.OLLAMA), called);
        assertTrue(outcome.canned());
        assertFalse(outcome.fallbackUsed());
    }

    @Test
    void aRetriedLineCanStillBeSpoken() {
        AtomicInteger calls = new AtomicInteger();
        DialogueChain.Outcome outcome = run(settings("none"), route -> {
            if (calls.incrementAndGet() == 1) {
                return ChatResponse.success("（点头）", route.providerId(), route.model(), 1);
            }
            return ChatResponse.success("嗯。", route.providerId(), route.model(), 1);
        });
        assertEquals(2, calls.get());
        assertEquals("嗯。", outcome.text());
        assertFalse(outcome.canned());
    }

    private static DialogueChain.Outcome run(ProviderSettings settings,
                                             java.util.function.Function<Route, ChatResponse> reply) {
        return DialogueChain.execute(
                DialogueChain.plan(settings, name -> "sk", id -> false),
                route -> CompletableFuture.completedFuture(reply.apply(route)),
                com.example.nexusmind.ai.prompt.ReplyCheck::speech,
                () -> true,
                "……").join();
    }

    private static List<DialogueChain.Stage> stages(List<DialogueChain.Attempt> plan) {
        return plan.stream().map(DialogueChain.Attempt::stage).toList();
    }

    private static ProviderSettings settings(String fallback) {
        return new ProviderSettings(
                ProviderSettings.OLLAMA, ProviderSettings.OLLAMA, fallback,
                "http://127.0.0.1:11434", "qwen",
                "https://api.example.com/v1", "cloud-model",
                true, "OLLAMA_NPC_API_KEY", 30, 120);
    }
}
