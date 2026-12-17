# NexusMind

An **LLM companion** for Minecraft. Dialogue uses a **protocol-first** endpoint (OpenAI-compatible by default; local Ollama `/v1` or other gateways also work). **Ollama is not required.** Persona is injected by the mod — not locked to one vendor.

She remembers important moments, affinity changes behavior, and she follows you. Release candidate: **`0.8.0-rc.1`**. One companion per world (**Aevira** by default). Optional TTS/ASR (off by default).

| Doc | Purpose |
| --- | --- |
| [Install & config](docs/INSTALL.en.md) | What to install and configure |
| [Handbook (ZH)](docs/HANDBOOK.md) | Short play notes |
| [Third-party](docs/THIRD_PARTY.md) | License notices |
| [CHANGELOG](CHANGELOG.md) | Changes |
| [Stability checklist](docs/STABLE_CHECKLIST.md) | 0.8.2 manual / regression matrix |
| [Security checklist](docs/SECURITY_CHECKLIST.md) | 0.8.3 key / C-S / privacy audit |
| [RC checklist](docs/RC_CHECKLIST.md) | 0.8.4 portable build / clean instance |
| [Store page draft](docs/STORE_PAGE.md) | CurseForge / Modrinth copy |
| [Store privacy draft](docs/STORE_PRIVACY.md) | Privacy paste-ready |
| [Tool bus](docs/TOOLS.md) | 0.8.5 cross-mod register + validate |
| [Plan](docs/Plan.md) | Roadmap (Chinese) |
| [中文 README](README.md) | Chinese overview |

## First-release matrix (locked in 0.8.1)

| Item | Version |
| --- | --- |
| Mod ID | `nexusmind` |
| Mod version | **0.8.0-rc.1** |
| Minecraft | **1.21.1** |
| NeoForge | **21.1.x** (verified 21.1.259) |
| Java | **21** |
| GeckoLib | **4.9.x** (build 4.9.3) |
| License | MIT ([LICENSE](LICENSE)) |
| Authors | Yonder |

Each world has one companion. Default persona is **Aevira**; **Yukino** is also built in. Custom personas go under `config/nexusmind/personas/{id}.json`.

**Multiplayer:** single-player first. LAN/dedicated can run; only the bound player may change memory/persona or open the private dialogue panel. See [INSTALL.en.md](docs/INSTALL.en.md).

## Privacy

- **API keys / endpoint prefs** live in the install folder (e.g. `config/nexusmind/player-model.json`) or env vars — **never in world saves**, and never as raw values in normal logs (`set` / `empty` only).
- **Whether dialogue or optional TTS/ASR leaves the machine** depends only on the URLs you configure: local endpoints stay local; remote OpenAI-compatible endpoints send traffic there under that provider’s policy. Voice is off by default.
- **Memory, affinity, and chat history** are in the world save and server-authoritative; only the bound player may change memory/persona.
- Store-page copy: [docs/STORE_PRIVACY.md](docs/STORE_PRIVACY.md). Path table: [INSTALL.en.md](docs/INSTALL.en.md).

## What This Version Can Do

- **She is there when you load the world:** spawned near Overworld spawn by default, never despawns from distance, health never drops below 1. A tip explains how to talk when you join.
- **Two ways to talk:** right-click opens a dialogue panel that does not pause the game; with the crosshair on her and close enough, vanilla chat is sent only to her.
- **Persona-driven short replies:** the server requests the configured model endpoint asynchronously; `...` appears above her head while thinking; success syncs bubble + panel. On failure she uses persona canned lines and the chat bar shows why.
- **Affinity and relation stages:** talk, gifts, touch, and standing nearby move 0–100 affinity. Stranger / Acquaintance / Close / Trusted change distance, greetings, and care. The same action within ~30s does not keep stacking. Crossing 25 / 50 / 75 triggers a care beat with a visible animation.
- **Important memory:** gifts and a few explicit phrases leave records. The panel **Memory** view shows them. They survive reloads and go into the prompt. Model-only lines are not stored as facts.
- **Follow and daily behavior:** she follows the bound player by default; teleports when far or after a dimension change. The panel can follow, stay, sit, recall, set home, go home, or resume. Idle wander and safe night rest can be interrupted by follow/stay/recall. Sneaking near her can stop her.
- **Alert:** warns and flees when hostiles are nearby; does not attack. Toggle with `combatAssist`.
- **Own inventory:** gifts go into her pouch; the panel can return everything at once.
- **World reactions:** low health, nightfall, rain, dimension changes, and revisiting shared places may trigger a short line. These share the dialogue lock with player speech (player wins).
- **Scene-aware interaction:** pat / hold hands / caress face grant different affinity in combat, village, indoors, or outdoors; she holds the item you give her.
- **Personas selectable and creatable:** default Aevira; switch to Yukino or a custom persona. Likes, dislikes, and reactions differ. Chat cannot rewrite persona fields.
- **Optional voice (off by default):** enable TTS/ASR in model settings; hold **V** (rebindable) to talk; replies can show text and play speech. Configure your own endpoints (Key can be shared with chat). Whether audio leaves this machine depends on the endpoint you set.
- **Tool bus (can disable):** server whitelist tools; the bound player may run `/nexusmind tool nexus.look`. Other mods can register tools. MCP is not required. See [docs/TOOLS.md](docs/TOOLS.md).

## What This Version Does Not Do Yet

| Direction | Now |
| --- | --- |
| Several NPCs / one companion per player | One companion per world; single-player first |
| In-game store screenshots / demo | `docs/store/` (can follow later) |
| Public store upload | 0.8.6 |

## What You Need

**To play:** NeoForge 1.21.1 + GeckoLib 4.9.x + this mod. See [docs/INSTALL.en.md](docs/INSTALL.en.md).

**For LLM dialogue (optional):** an OpenAI-compatible endpoint (local Ollama `/v1` is fine but **not required**), or `protocol = "ollama"`. Keys never go into world saves. On a dedicated server, HTTP leaves from the server process.

## Install

See **[docs/INSTALL.en.md](docs/INSTALL.en.md)**. Short version: drop this jar + **GeckoLib 4.9.x** into `mods`.

## Dev environment

Need **JDK 21** (`JAVA_HOME`). The repo is portable: Wrapper uses the official Gradle 8.10.2 zip. Do not commit machine paths into tracked `gradle.properties`. If system `JAVA_HOME` is broken, put `org.gradle.java.home` in `~/.gradle/gradle.properties` (see `gradle.properties.local.example`).

From the project root:

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat build
```

Output jar: `build/libs/nexusmind-0.8.0-rc.1.jar`.

`devtools/` holds local probe scripts; not needed to play.

## After you enter the world

`spawnOnWorldStart` defaults on. On first load she appears near Overworld spawn (default offset 4). She does not despawn from distance and health never goes below 1.

One companion per world (no spawn egg). If she is far, in another dimension, or out of sight, the bound player can run `/nexusmind bring` — same effect as the panel **Recall** button.

She looks at nearby players, swims, and follows the bound player. Opening the dialogue panel makes her stand still.

## How to talk

Stay within **10 blocks** with line of sight:

- **Right-click** opens the dialogue panel. Chat log on the left; health, affinity, and action buttons on the right; input at the bottom. The game does not pause so replies can return.
- With the crosshair on her within **8 blocks**, vanilla chat goes only to her. You see grey `[You -> Aevira]`.

While thinking, `...` shows above her head. Speaking again before the previous reply returns shows "Still thinking about the last sentence...". On success the line appears in the panel and bubble (~10s / 200 ticks by default). If the endpoint is down or times out, she falls back to a persona canned line and the chat bar shows a red reason.

Input caps: 200 chars (panel) or 256 (chat). History sent to the model defaults to the last 6 turns.

## Interaction and affinity

Besides interactions, the right side can follow, stay, sit, recall, set home, go home, resume, view memory, or return gifts:

| Button | Effect |
| --- | --- |
| Give held item | Consumes 1 from main hand. She holds it; previous held item goes to her pouch. |
| Pat / Hold hands / Caress face | Scene-based affinity and a reaction. |
| Sit / Set home / Go home / Resume | Sit in place; mark home; walk home; clear stay/sit and resume autonomy. |
| Return gifts | Returns pouch + held gift at once. |

Gifts:

- Flowers: default **+1**
- Other items (including food): default **+0.5**
- Wither rose, rotten flesh: default **-2**

Touch bonuses by scene (hostiles within 16 blocks, or you were hit by a mob in the last 10s → combat):

| Scene | Default affinity |
| --- | --- |
| Combat | +2.0 |
| Village (≥2 villagers within 32) | +1.5 |
| Indoors (no sky above) | +1.5 |
| Outdoors | +0.5 |

Other defaults:

- Starting affinity **10 / 100**
- Each chat line **+0.2**
- Player within 12 blocks ~**+0.4** per minute

Affinity goes into the prompt and changes behavior. Stages:

| Affinity | Stage | Visible difference |
| --- | --- | --- |
| &lt; 25 | Stranger | Stands farther; no unsolicited greeting |
| 25–49 | Acquaintance | Normal distance; may greet when you approach |
| 50–74 | Close | Stands nearer; may care and approach on low health |
| ≥ 75 | Trusted | Closer still; stronger animation on stage cross / care |

Player melee and arrows cannot hit her. Other mob damage defaults to 40%; fall/lava/drown etc. to 15%. Health floors at 1 — she does not die.

## Configuration

Per-world server config:

```text
<save>/serverconfig/nexusmind-server.toml
```

Client saves live under `run/saves/<world>/`. Dedicated servers use that world's folder. The file is created after first enter. Re-enter after edits.

```toml
[ollama]
    # Legacy. Mapped only while common config is still at defaults
    baseUrl = "http://127.0.0.1:11434"
    model = "qwen2.5_7B:latest"
    timeoutSeconds = 120

[dialogue]
    systemPrompt = "You are a villager NPC in Minecraft. Output only spoken lines, no narration, no quotes, keep it short."
    maxHistoryTurns = 6
    speechTtlTicks = 200

[affinity]
    initial = 10.0
    perMessage = 0.2
    giftLiked = 1.0
    giftNeutral = 0.5
    giftDisliked = -2.0
    touchOutdoor = 0.5
    touchSheltered = 1.5
    touchVillage = 1.5
    touchCombat = 2.0
    companionPerMinute = 0.4

[protection]
    mobDamageMultiplier = 0.4
    environmentDamageMultiplier = 0.15
    minHealth = 1.0

[spawn]
    spawnOnWorldStart = true
    spawnOffset = 4

[behavior]
    fleeBelowHealth = 8.0
    eventsEnabled = true
    combatAssist = true
```

Model endpoints are **not** per-world. They live in the install directory `config/nexusmind-common.toml`:

```toml
[model]
    # openai_compatible (recommended) or ollama (native /api/chat)
    protocol = "openai_compatible"
    baseUrl = "http://127.0.0.1:11434/v1"
    model = "qwen2.5_7B:latest"
    # Env var name; leave unused for local no-key gateways
    apiKeyEnv = "OLLAMA_NPC_API_KEY"
    # none | canned (legacy cloud is treated as canned)
    fallback = "canned"
    timeoutSeconds = 30
    coldStartSeconds = 120
```

Simpler path: companion panel → **Model**, or open this mod from the mods list. Top fields are **dialogue LLM** URL / model / API Key; enable **TTS / ASR** (off by default) and fill voice URLs on the right (Key/URL can be shared with chat). Saves to `config/nexusmind/player-model.json` on this machine — **never into a world save**; keys are not logged. On dedicated servers, edit that file on the server host.

With TTS on, her final line is synthesized on the client (OpenAI-compatible `/audio/speech`, WAV). Failures can fall back to Windows system speech, or mute after one tip. With ASR on, hold **V** (Controls) to record — in-world or with the dialogue panel open; a simple meter shows progress/level. Release to transcribe; the text enters the panel as a user turn on the same dialogue path. Max about 8 seconds (`asrMaxSeconds` in `player-model.json`). Whether speech leaves this machine depends on the endpoint you configure.

Legacy `[ollama]`, old `dialogue` / `[model.cloud]` still map when the main config is untouched and `player-model` is empty. Env `OLLAMA_NPC_API_KEY` still works. Remote chat/voice endpoints send content off-machine.

`fallback = canned` (or legacy `cloud`) uses persona short lines after primary failure. `none` also ends on canned. Dialogue timeout defaults to 30s; raise `coldStartSeconds` for first weight load. A failed health check skips waiting the full timeout.

## FAQ

**She says a very short line and the chat bar is red.** The model did not connect, so a persona canned line was used. Common causes: endpoint down, wrong `baseUrl`/`protocol`, or `model` mismatch. Default timeout 30s; raise `coldStartSeconds` for first load.

**Chat sent, no reaction.** Crosshair on her within 8 blocks. Farther chat is public. Right-click range is 10 with line of sight.

**She is missing.** Check `spawnOnWorldStart`. No standable spot near spawn skips this attempt. Log: `[NexusMind] no room for the companion`. If she was placed but you cannot see her, use `/nexusmind bring`.

**Change the model.** Panel → Model, or mods-list config: URL, model name, API Key → `player-model.json`. Advanced: `[model]` in `nexusmind-common.toml`.

**Change the character.** Panel → Persona: apply, create, or edit customs; built-ins need a copy. Defaults Aevira and Yukino. Level 2: `/nexusmind persona <id>`. Or drop JSON into `config/nexusmind/personas/`.

**She forgets casual talk.** Gifts and clear mentions of Nether, End, or going home leave important memory. Use panel **Memory**. Full dump: `/nexusmind memory dump` (permission 2).
