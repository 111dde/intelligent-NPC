# NexusMind — Install & Configuration

For players and pack authors. Roadmap: [Plan.md](Plan.md) (Chinese). Full feature notes: [README.en.md](../README.en.md).

## 1. First-release version matrix (locked)

| Item | Supported |
| --- | --- |
| Minecraft | **1.21.1** |
| NeoForge | **21.1.x** (verified with `21.1.259`) |
| Java | **21** |
| GeckoLib | **4.9.x** (build uses `4.9.3`) |
| Mod jar version | **0.8.0-rc.1** (final number in **0.8.6**) |

Only this matrix is supported for the first release.

## 2. Install (players)

1. Install **Minecraft 1.21.1** + **NeoForge 21.1.x**.
2. Install **GeckoLib 4.9.x** for NeoForge 1.21.1 into `mods`.
3. Drop this mod’s jar (e.g. `ollamanpc-0.8.0-rc.1.jar`) into the same `mods` folder.
4. Launch.

**Ollama is not required.** Without a dialogue endpoint she still spawns, follows, and reacts; speech falls back to persona canned lines with a readable reason.

## 3. First world

- She spawns near Overworld spawn by default (`spawnOnWorldStart`).
- Default persona: **Aevira**; Yukino and custom personas are available.
- **Right-click** to open the dialogue panel.
- One companion per world, bound to one player.

## 4. Dialogue model (optional, recommended)

Protocol-first endpoints — not locked to one vendor.

**Simple path:** companion panel → **Model** (or mods-list config). Save goes to `config/ollamanpc/player-model.json` on the **install** directory — **never into a world save**.

**Advanced:** `config/ollamanpc-common.toml` `[model]` block (`openai_compatible` or `ollama`). Default `baseUrl` pointing at `127.0.0.1:11434/v1` is a convenience, not a hard dependency on Ollama.

**Dedicated server:** HTTP leaves from the **server** process. Edit server-side config. Dialogue is sent to your configured endpoint.

## 5. Optional voice (TTS / ASR)

Off by default. Enable in model settings; PTT defaults to **V**. Whether audio leaves this machine depends on the TTS/ASR URLs you set.

## 5b. Tool bus (optional)

World config `tools.enabled` defaults on. Without other mods only builtin `nexus.look` is listed. Turn it off to keep 0.8.4 dialogue behavior. See [TOOLS.md](TOOLS.md). MCP is not required.

## 6. Multiplayer boundary (first release)

Single-player is the primary experience. LAN/dedicated can run, but there is still **one companion per world** and only the **bound player** may change memory/persona or open the private dialogue panel; others see in-world bubbles at most. Full multiplayer product features are **out of scope** for 0.8.

## 7. Privacy (short)

| Data | Where |
| --- | --- |
| API keys / endpoint prefs | Install config only (**not** world saves) |
| Memory, affinity, chat history | World save (server authority) |
| Dialogue content sent to the model | Your configured `baseUrl` |

Store-page paste: [STORE_PRIVACY.md](STORE_PRIVACY.md). Security audit: [SECURITY_CHECKLIST.md](SECURITY_CHECKLIST.md).
