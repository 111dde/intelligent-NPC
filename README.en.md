# Ollama NPC

A **local-LLM companion** for Minecraft: powered by [Ollama](https://ollama.com) on the machine that runs the game, not a cloud roleplay bot with a skin on top.

She remembers recent conversation, and affinity is written into the prompt so it changes how she speaks. Version `0.1.0` is a playable chat-companion prototype — one companion per world, she looks at you, talks, and reacts to gifts and touch, but she will not follow on her own or act when you are silent. Longer-term memory, model routing, autonomous behavior, and voice are described in the [development plan](docs/Plan.md) (Chinese).

| Item | Version |
| --- | --- |
| Mod ID | `ollamanpc` |
| Mod version | 0.1.0 |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.259 |
| Java | 21 |
| GeckoLib | 4.9.3 (NeoForge 1.21.1) |
| License | MIT |

Each world has only one companion. The default character is **Frasnow** (弗拉斯诺). **Yukino** (雪乃) is also registered in the code, but the current version has no in-game switch; newly spawned companions are always Frasnow.

## What This Version Can Do

- **She is there when you load the world:** spawned near Overworld spawn by default, never despawns from distance, health never drops below 1.
- **Two ways to talk:** right-click opens a dialogue panel that does not pause the game; with the crosshair on her and close enough, vanilla chat is sent only to her.
- **Persona-driven short replies:** the server calls Ollama asynchronously; `...` appears above her head while thinking; a successful line shows in the bubble and the panel.
- **Affinity changes attitude:** talking, gifts, touch, and standing nearby move a 0–100 value that goes into the prompt, not only the UI.
- **Scene-aware interaction:** pat / hold hands / caress face grant different affinity in combat, a village, indoors, or outdoors; she actually holds the item you give her.

## What This Version Does Not Do Yet

These items are on the roadmap. Do not treat them as shipped in `0.1.0`:

| Direction | 0.1.0 |
| --- | --- |
| Long-term memory / structured role state | Sliding window of recent turns only |
| Cloud or other model providers | Local Ollama only |
| Speech recognition and TTS | None |
| Follow, unsolicited lines, combat events | None (she will not follow you) |
| Spoken fallback when the model fails | "(speechless)" on failure |
| Several NPCs talking to each other | One companion per world |
| Offline persona evaluation | None |

Plan and acceptance criteria: **[docs/Plan.md](docs/Plan.md)**.

## What You Need

1. Install [Ollama](https://ollama.com) and keep it running on the machine where you play. For single-player, the integrated server also runs on the same machine, so local is enough.
2. Pull a chat model whose name exactly matches `model` in the configuration. The default is `qwen2.5_7B:latest`:

   ```powershell
   ollama list
   ```

   If that name is not in the list, either pull it and tag it with that name, or change the configuration (see below) to the name actually shown by `ollama list`.
3. Confirm the API is reachable. Visiting `http://127.0.0.1:11434` in a browser should show that Ollama is running.

On a dedicated server, requests are sent by the **server**. `baseUrl` must be an address the server itself can reach. Ollama on a player's computer will not be used. Dialogue leaves the game process and is sent to the model service at that address.

## Installing into the Game

Put the built `ollamanpc-0.1.0.jar` into the instance's `mods` folder, and also install **GeckoLib 4.9.x** (NeoForge 1.21.1). `neoforge.mods.toml` lists it as a required dependency.

When running `runClient` in the development environment, Gradle puts GeckoLib on the classpath automatically, so no manual installation is needed.

## Development Environment

This repository's Gradle configuration was written for the current development machine. When switching machines, change two places first:

- `org.gradle.java.home` and `org.gradle.java.installations.paths` in `gradle.properties` point to the local JDK 21. Use forward slashes, e.g. `D:/JDK21`.
- `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties` currently points to a local file `D:/tools/gradle-8.10.2-bin.zip`. Place that archive at the same path, or change it back to the official URL:

  ```properties
  distributionUrl=https\://services.gradle.org/distributions/gradle-8.10.2-bin.zip
  ```

From the project root:

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat build
```

The `build` output is at `build/libs/ollamanpc-0.1.0.jar`.

`devtools/` contains local probe scripts for spawning and damage rules; you do not need it to play.

## After Entering the World

`spawnOnWorldStart` is enabled by default. The first time the world loads, the companion appears near the Overworld spawn point, with a default offset of 4 blocks. She does not disappear with distance, and her health never drops below 1.

The **AI Villager Spawn Egg** is in the "Spawn Eggs" tab of the creative inventory. If a companion already exists in the world, using the spawn egg on air shows "She is already here." and does not summon another one. The spawn egg is useful when auto-spawn is turned off, or when you need to put her back into a world that does not have a companion yet.

She looks at nearby players and can swim, but she will not follow you on her own.

## How to Talk to Her

Stand **within 10 blocks** of her with no obstruction blocking your line of sight:

- **Right-click** to open the dialogue panel. The left side shows the chat log, the right side shows health, affinity, and interaction buttons, and the bottom is the input box. The game does not pause while the panel is open, so her reply can come back into the game.
- When your crosshair is on her and she is within **8 blocks**, the normal chat box also sends the message to her instead of public chat. You will see a gray `[You -> Frasnow]`.

While she is thinking, `...` appears above her head first. If you speak again before the previous reply comes back, you will see "Still thinking about the last sentence...". On success, the reply appears in the dialogue panel and in the speech bubble above her head; the bubble stays for about 10 seconds (200 ticks) by default. If Ollama is unreachable or times out, "(speechless)" appears above her head, and the chat bar shows the failure reason in red.

A single input is limited to 200 characters (dialogue panel) or 256 characters (chat box). By default, the history sent to the model keeps the most recent 6 turns.

## Interactions and Affinity

The right side of the dialogue panel has four buttons:

| Button | Effect |
| --- | --- |
| Give the held item | Consumes 1 item from the main hand. She holds it; whatever she was holding drops to the ground. |
| Pat head | Increases affinity based on the current scene and makes her react accordingly. |
| Hold hands | Same as above. |
| Caress face | Same as above. |

Gifts:

- Flowers: **+1** by default
- Other items (including food): **+0.5** by default
- Wither roses, rotten flesh: **-2** by default

Touch bonuses depend on the scene. Combat applies if a hostile mob is within 16 blocks, or if you have been hit by a mob in the last 10 seconds:

| Scene | Default affinity |
| --- | --- |
| Combat | +2.0 |
| Village (at least 2 villagers within 32 blocks) | +1.5 |
| Indoors (no sky above) | +1.5 |
| Outdoors | +0.5 |

Other default gains:

- Initial affinity **10 / 100**
- **+0.2** per conversation message
- About **+0.4** per minute while the player stays within 12 blocks of her

Affinity is written into her prompt, so the number changes her tone:

| Affinity | Attitude |
| --- | --- |
| Below 25 | Very short, perfunctory, distant |
| 25 to 49 | Guarded, on the cold side |
| 50 to 74 | Already cares, but will not admit it |
| 75 and above | Lets attachment show, then covers it with coldness |

Player attacks, melee, and arrows cannot hit her. Damage from other mobs is reduced to 40% of the original by default, and environmental damage such as fall damage, lava, and drowning is reduced to 15% by default. Her health stops at a minimum of 1, so she cannot die.

## Configuration

This is a server configuration, one per save:

```text
<save directory>/serverconfig/ollamanpc-server.toml
```

When running the client, saves are under `run/saves/<world name>/`. On a dedicated server, it is under that world's directory. The file is generated after entering the world for the first time. Re-enter that world after changing it.

```toml
[ollama]
    # Do not end with a trailing slash
    baseUrl = "http://127.0.0.1:11434"
    # Must match the name in `ollama list`
    model = "qwen2.5_7B:latest"
    # Per-request timeout in seconds. Range 5–600
    timeoutSeconds = 120

[dialogue]
    # Used only when the character has no prompt of her own
    systemPrompt = "你是一个 Minecraft 世界里的村民 NPC。只输出你要说的话本身，不要旁白、不要动作描写、不要引号，用中文，不超过 40 字。"
    # Number of history turns sent to the model, 0–32
    maxHistoryTurns = 6
    # How long the speech above her head stays, in ticks. 20 ticks = 1 second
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
    # Health will not drop below this value
    minHealth = 1.0

[spawn]
    # When disabled, she no longer appears automatically; place her with the spawn egg
    spawnOnWorldStart = true
    # Distance from the world spawn point in blocks, 0–64
    spawnOffset = 4
```

## FAQ

**She says "(speechless)".** Check the red reason in the chat bar. Common causes are Ollama not running, a wrong `baseUrl`, or `model` not matching `ollama list`. The default timeout is 120 seconds; when a large model loads its weights for the first time, you can raise `timeoutSeconds` first.

**The message was sent, but she does not react.** The crosshair must be on her, and the distance must not exceed 8 blocks. Farther away, chat remains ordinary public chat. The right-click dialogue limit is 10 blocks, and you must also be able to see her.

**She is not in the world.** Check whether `spawnOnWorldStart` is `true`. If there is no standable position around the spawn point, this attempt is skipped and retried the next time you enter the world. The log will contain `[OllamaNPC] no room for the companion`. You can also turn off auto-spawn and place her yourself with the spawn egg.

**I want to change the model.** Change `model` in that save's `serverconfig/ollamanpc-server.toml`, save, and re-enter the world. Do not edit the Java source.

**I want a different character, or for her to remember older events.** This version has no in-game persona switch and no long-term memory. Both are P0 in [docs/Plan.md](docs/Plan.md).
