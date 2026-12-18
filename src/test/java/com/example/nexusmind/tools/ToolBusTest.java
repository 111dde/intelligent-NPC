package com.example.nexusmind.tools;

import com.example.nexusmind.ai.prompt.AssembledPrompt;
import com.example.nexusmind.ai.prompt.Mood;
import com.example.nexusmind.ai.prompt.PromptAssembler;
import com.example.nexusmind.ai.prompt.PromptContext;
import com.example.nexusmind.ai.memory.WorldSnapshot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolBusTest {

    @BeforeEach
    void registerLook() {
        ToolRegistry.clear();
        ToolRegistry.register(new LookAroundTool());
    }

    @AfterEach
    void reset() {
        ToolRegistry.clear();
        ToolCooldowns.clear();
    }

    @Test
    void parserStripsMarkerAndKeepsSpeech() {
        ToolProposal parsed = ToolCallParser.parse("先看着。[[tool:nexus.look]]");
        assertEquals("nexus.look", parsed.toolId());
        assertEquals("先看着。", parsed.speechWithoutMarker());
        assertTrue(parsed.args().isEmpty());
    }

    @Test
    void parserReadsKeyValueArgs() {
        ToolProposal parsed = ToolCallParser.parse("[[tool:demo.x foo=bar]]");
        assertEquals("bar", parsed.args().get("foo"));
    }

    @Test
    void boundPlayerCanRunLook() {
        ToolResult gate = ToolGate.check(okCtx(), new LookAroundTool(),
                new ToolProposal("nexus.look", Map.of(), ""));
        assertTrue(gate.ok());
        ToolResult done = new LookAroundTool().execute(okCtx(), Map.of());
        assertTrue(done.ok());
        assertTrue(done.speech().contains("村庄"));
    }

    @Test
    void unboundPlayerIsRejected() {
        ToolContext ctx = new ToolContext(true, false, false, 2, 10, 100, 0, 40,
                "村庄", true, "clear", "plains", "overworld");
        ToolResult gate = ToolGate.check(ctx, new LookAroundTool(),
                new ToolProposal("nexus.look", Map.of(), ""));
        assertFalse(gate.ok());
        assertEquals("message.nexusmind.tool.not_bound", gate.reasonKey());
    }

    @Test
    void illegalArgsAreRejected() {
        ToolResult gate = ToolGate.check(okCtx(), new LookAroundTool(),
                new ToolProposal("nexus.look", Map.of("force", "1"), ""));
        assertFalse(gate.ok());
        assertEquals("message.nexusmind.tool.bad_args", gate.reasonKey());
    }

    @Test
    void disabledBusDeniesEvenBoundPlayer() {
        ToolContext ctx = new ToolContext(false, true, false, 2, 10, 100, 0, 40,
                "村庄", true, "clear", "plains", "overworld");
        ToolResult gate = ToolGate.check(ctx, new LookAroundTool(),
                new ToolProposal("nexus.look", Map.of(), ""));
        assertFalse(gate.ok());
        assertEquals("message.nexusmind.tool.disabled", gate.reasonKey());
    }

    @Test
    void promptHintOmittedWhenBusOff() {
        String hint = ToolRegistry.promptHint(false);
        assertTrue(hint.isBlank());
        AssembledPrompt prompt = PromptAssembler.assemble(new PromptContext(
                "你是艾薇拉。", 10, Mood.CALM, "", List.of(), 0,
                WorldSnapshot.empty(), List.of(), 4000, List.of(), "", 0L, hint));
        assertFalse(prompt.system().contains("nexus.look"));
    }

    @Test
    void promptHintListsWhitelistWhenBusOn() {
        String hint = ToolRegistry.promptHint(true);
        assertTrue(hint.contains("nexus.look"));
        AssembledPrompt prompt = PromptAssembler.assemble(new PromptContext(
                "你是艾薇拉。", 10, Mood.CALM, "", List.of(), 0,
                WorldSnapshot.empty(), List.of(), 4000, List.of(), "", 0L, hint));
        assertTrue(prompt.system().contains("nexus.look"));
    }

    @Test
    void unavailableToolIsNotRegistered() {
        ToolRegistry.register(new CompanionTool() {
            @Override
            public String id() {
                return "mod.missing";
            }

            @Override
            public String description() {
                return "skip";
            }

            @Override
            public boolean available() {
                return false;
            }

            @Override
            public ToolResult execute(ToolContext ctx, Map<String, String> args) {
                return ToolResult.success("no");
            }
        });
        assertTrue(ToolRegistry.get("mod.missing").isEmpty());
        assertFalse(ToolRegistry.ids().contains("mod.missing"));
    }

    @Test
    void optionalModBuiltinsStaySilentWithoutTargetMods() {
        for (CompanionTool tool : OptionalModPresenceTool.builtins()) {
            ToolRegistry.register(tool);
            assertTrue(ToolRegistry.get(tool.id()).isEmpty(), tool.id());
        }
        assertFalse(ToolRegistry.ids().contains("nexus.create"));
    }

    @Test
    void optionalModPresenceToolKeepsExpectedIds() {
        List<String> ids = OptionalModPresenceTool.builtins().stream().map(CompanionTool::id).toList();
        assertTrue(ids.contains("nexus.jade"));
        assertTrue(ids.contains("nexus.xaeroworldmap"));
        assertTrue(ids.contains("nexus.xaerominimap"));
        assertTrue(ids.contains("nexus.create"));
        assertFalse(ids.contains("nexus.farmersdelight"));
        assertFalse(ids.contains("nexus.modhint"));
    }

    @Test
    void itemIdNormalizeAcceptsShortAndFullIds() {
        assertEquals("minecraft:stick", com.example.nexusmind.compat.ItemIdNormalize.normalize("stick"));
        assertEquals("minecraft:bread", com.example.nexusmind.compat.ItemIdNormalize.normalize("minecraft:bread"));
        assertEquals(null, com.example.nexusmind.compat.ItemIdNormalize.normalize(""));
        assertEquals(null, com.example.nexusmind.compat.ItemIdNormalize.normalize("bad id"));
    }

    private static ToolContext okCtx() {
        return new ToolContext(true, true, false, 2, 10, 100, 0, 40,
                "村庄", true, "clear", "minecraft:plains", "minecraft:overworld");
    }
}
