package com.example.ollamanpc.ai.model;

import com.example.ollamanpc.config.PlayerModelPrefs;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Primary model, then one spare cloud call when configured, then a canned line.
 * Each step runs once. A bad line is retried once and then becomes canned.
 */
public final class DialogueChain {

    public enum Stage {
        PRIMARY,
        CLOUD,
        CANNED
    }

    public record Attempt(Stage stage, Route route, boolean callHttp) {
    }

    public record Outcome(
            String text,
            boolean canned,
            boolean fallbackUsed,
            boolean aborted,
            ChatResponse failure
    ) {
        public static Outcome speech(String text, boolean fallbackUsed) {
            return new Outcome(text == null ? "" : text, false, fallbackUsed, false, null);
        }

        public static Outcome canned(String text, ChatResponse failure, boolean fallbackUsed) {
            return new Outcome(text == null ? "" : text, true, fallbackUsed, false, failure);
        }

        public static Outcome cancelled() {
            return new Outcome("", false, false, true, null);
        }
    }

    public static List<Attempt> plan(ProviderSettings settings, Function<String, String> keys,
                                     Predicate<String> down) {
        return plan(settings, keys, down, PlayerModelPrefs.empty());
    }

    /**
     * Same as {@link #plan(ProviderSettings, Function, Predicate)} but applies installation-local
     * prefs (UI Key / overlays) when choosing routes.
     */
    public static List<Attempt> plan(ProviderSettings settings, Function<String, String> keys,
                                     Predicate<String> down, PlayerModelPrefs prefs) {
        PlayerModelPrefs safe = prefs == null ? PlayerModelPrefs.empty() : prefs;
        List<Attempt> steps = new ArrayList<>();
        Route primary = ModelRouter.choose(Purpose.DIALOGUE, settings, keys, safe);
        steps.add(attempt(Stage.PRIMARY, primary, down));
        if (wantsCloud(settings, primary)) {
            Route cloud = ModelRouter.choose(Purpose.DIALOGUE,
                    settings.withDialogue(ProviderSettings.OPENAI), keys, safe);
            steps.add(attempt(Stage.CLOUD, cloud, down));
        }
        steps.add(new Attempt(Stage.CANNED, null, false));
        return steps;
    }

    public static CompletableFuture<Outcome> execute(
            List<Attempt> plan,
            Function<Route, CompletableFuture<ChatResponse>> http,
            Predicate<String> accept,
            BooleanSupplier active,
            String cannedLine) {
        CompletableFuture<Outcome> done = new CompletableFuture<>();
        Run run = new Run();
        step(plan, 0, run, http, accept, active, cannedLine == null ? "" : cannedLine, done);
        return done;
    }

    private static void step(
            List<Attempt> plan,
            int index,
            Run run,
            Function<Route, CompletableFuture<ChatResponse>> http,
            Predicate<String> accept,
            BooleanSupplier active,
            String cannedLine,
            CompletableFuture<Outcome> done) {
        if (done.isDone()) {
            return;
        }
        if (active != null && !active.getAsBoolean()) {
            done.complete(Outcome.cancelled());
            return;
        }
        if (index >= plan.size()) {
            done.complete(Outcome.canned(cannedLine, run.failure, run.fallbackUsed));
            return;
        }
        Attempt current = plan.get(index);
        if (current.stage() == Stage.CANNED || !current.callHttp()) {
            if (current.stage() == Stage.CANNED) {
                done.complete(Outcome.canned(cannedLine, run.failure, run.fallbackUsed));
                return;
            }
            rememberSkip(run, current);
            step(plan, index + 1, run, http, accept, active, cannedLine, done);
            return;
        }
        http.apply(current.route()).whenComplete((response, error) ->
                afterHttp(plan, index, run, current, response, error, false, http, accept, active, cannedLine, done));
    }

    private static void afterHttp(
            List<Attempt> plan,
            int index,
            Run run,
            Attempt current,
            ChatResponse response,
            Throwable error,
            boolean isRetry,
            Function<Route, CompletableFuture<ChatResponse>> http,
            Predicate<String> accept,
            BooleanSupplier active,
            String cannedLine,
            CompletableFuture<Outcome> done) {
        if (done.isDone()) {
            return;
        }
        if (active != null && !active.getAsBoolean()) {
            done.complete(Outcome.cancelled());
            return;
        }
        ChatResponse result = response;
        if (error != null || result == null) {
            result = ChatResponse.failure(current.route().providerId(), current.route().model(),
                    ErrorKind.fromThrowable(error), "failed");
        }
        if ("budget".equals(result.safeMessage())) {
            if (run.failure == null) {
                run.failure = result;
            }
            done.complete(Outcome.canned(cannedLine, run.failure, run.fallbackUsed));
            return;
        }
        boolean spare = current.stage() == Stage.CLOUD;
        if (result.ok() && accept.test(result.text())) {
            done.complete(Outcome.speech(result.text(), spare || run.fallbackUsed));
            return;
        }
        if (result.ok()) {
            if (!isRetry && !run.retried) {
                run.retried = true;
                http.apply(current.route()).whenComplete((again, againError) ->
                        afterHttp(plan, index, run, current, again, againError, true,
                                http, accept, active, cannedLine, done));
                return;
            }
            done.complete(Outcome.canned(cannedLine, run.failure, run.fallbackUsed));
            return;
        }
        if (run.failure == null) {
            run.failure = result;
        }
        if (spare) {
            run.fallbackUsed = true;
        }
        step(plan, index + 1, run, http, accept, active, cannedLine, done);
    }

    private static void rememberSkip(Run run, Attempt current) {
        if (run.failure != null || current.route() == null) {
            return;
        }
        if (!current.route().ok()) {
            ErrorKind kind = current.route().error() == null ? ErrorKind.UNKNOWN : current.route().error();
            run.failure = ChatResponse.failure(current.route().providerId(), current.route().model(), kind, kind.name());
            return;
        }
        run.failure = ChatResponse.failure(current.route().providerId(), current.route().model(),
                ErrorKind.UNREACHABLE, "down");
    }

    private static Attempt attempt(Stage stage, Route route, Predicate<String> down) {
        boolean knownDown = route.ok() && down != null && down.test(route.providerId());
        return new Attempt(stage, route, route.ok() && !knownDown);
    }

    private static boolean wantsCloud(ProviderSettings settings, Route primary) {
        return "cloud".equalsIgnoreCase(settings.fallback())
                && !ProviderSettings.OPENAI.equals(primary.providerId());
    }

    private static final class Run {
        private boolean retried;
        private boolean fallbackUsed;
        private ChatResponse failure;
    }

    private DialogueChain() {
    }
}
