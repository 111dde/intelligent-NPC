# Ollama NPC 开发与优化计划

本文档基于当前仓库实现（模组版本 `0.1.0`，Minecraft `1.21.1` / NeoForge `21.1.x`），对照外部给出的优化方向，给出可执行的开发顺序、接口边界与验收标准。

目标不是把模组做成通用聊天机器人，而是做成**可长期相处的游戏内智能角色**：有记忆、有状态、能响应世界事件，并且模型调用本身足够稳、可切换、可评测。

---

## 1. 当前进度（基线）

### 1.1 已经能演示的能力

| 模块 | 现状 | 对应代码 |
| --- | --- | --- |
| 世界内唯一伙伴 | 每个存档一位，自动生成或刷怪蛋补放，不因远离消失、不会死 | `world/CompanionSpawner.java`、`world/CompanionData.java` |
| 角色人设 | 硬编码 `frasnow`（默认）与 `yukino`；生成始终是弗拉斯诺，游戏内无切换入口 | `persona/PersonaRegistry.java` |
| 对话入口 | 右键对话面板（游戏不暂停）；准星对准且 ≤8 格时公聊改发给 NPC | `client/NpcDialogueScreen.java`、`client/ClientChatHandler.java` |
| 模型调用 | 服务端异步 HTTP 调本机 Ollama `/api/chat`，固定线程池 4，超时可配 | `ai/OllamaClient.java`、`ai/NpcBrain.java` |
| 短时记忆 | 实体 NBT 保存最近最多 64 条 turn；发给模型默认最近 6 轮 | `ai/Conversation.java` |
| 好感度 | 0–100，写入 system prompt 改变语气；对话 / 礼物 / 触摸 / 陪伴被动增长 | `entity/AiNpcEntity.java`、`ai/NpcInteractions.java` |
| 场景启发式 | 触摸时区分战斗 / 村庄 / 室内 / 室外，只影响好感数值 | `ai/SceneContext.java` |
| 表现层 | GeckoLib idle/walk + 摸头/拉手/摸脸/收礼；头顶气泡 | `entity/AiNpcEntity.java`、`client/SpeechBubbleRenderer.java` |
| 工程防护 | 客户端 entityId 服务端二次校验距离与视线；思考中互斥；失败显示「(说不出话来)」 | `network/*`、`NpcBrain` |

基线里已经能演示，但施工时不要当成正确约定的几点：

- `CompanionData` 只有 `Spawned` 布尔值，**没有**实体 UUID / 维度 / 坐标。她不会 despawn，但区块卸载后不再 tick，也无法被代码重新找到。
- 自动生成路径调用了 `setPersistenceRequired()`，刷怪蛋路径没有。
- 聊天框路径会双回显：客户端 `[You ->]`，服务端再发 `[你 ->]`。
- `ServerActionHandler` 只校验距离，不校验视线；开面板和聊天会校验。
- `lang` 几乎是空的，UI / 错误文案大量硬编码中文。
- 网络协议号目前是 `"1"`，后续新包必须 bump。
- `build.gradle` 没有测试源集。

### 1.2 明确尚未具备的能力

对照优化方向，当前缺口如下：

| 优先级 | 方向 | 现状差距 |
| --- | --- | --- |
| P0 | 统一记忆与角色状态 | 只有滑动窗口对话；无长期记忆、无结构化角色状态、场景几乎不进 prompt |
| P0 | 伙伴可寻址 | SavedData 不能定位卸载后的实体；P1 跟随 / 事件开口会因此做不出来 |
| P0 | 本地 / 云端模型路由 | 仅 Ollama 单端点；无 provider 抽象、无云端、无按任务分流 |
| P1 | ASR + TTS | 无语音输入、无语音播报 |
| P1 | NPC 自主行为与游戏事件响应 | Goal 只有漂浮 / 看玩家 / 乱看；不跟随、不主动说话、不响应受伤/昼夜/战斗 |
| P1 | 请求异步、超时和降级 | 已异步 + 超时；失败即静默失败，无备用模型、无本地台词、无排队策略 |
| P2 | 多 NPC 互动 | `hasCompanion` 强制世界唯一；无 NPC↔NPC 对话、无共享世界事件 |
| P2 | NPC 评测工具 | 无离线脚本、无固定用例集、无一致性/延迟指标 |

当前阶段可以概括为：**可玩的「聊天伙伴原型」**，还不是「智能角色系统」。

---

## 2. 原则与约束

1. **服务端是真相源。** 记忆、好感、行为决策、模型调用一律在服务端完成；客户端只负责输入、UI、动画与语音播放。
2. **游戏线程永不阻塞。** 沿用现有模式：HTTP 在 `ollamanpc-http` 线程完成，结果用 `server.execute(...)` 跳回。后续任何 provider 都必须遵守这条。
3. **先状态机，后模型。** 模型只负责「说什么 / 可选地建议做什么」；能不能跟随、能不能开战、好感能不能涨，由确定性规则执行。
4. **可降级。** 模型挂了，角色仍应能站着、能用短台词反应、能完成基础互动；不能整块卡死。
5. **演示价值分层。** P0 证明「这是角色不是聊天窗」和「模型接入是架构」；P1 证明「进得了游戏循环」和「工程可靠」；P2 证明「能扩、能量」。
6. **保持 0.1.x 存档可迁移。** 已有 NBT 字段 `Persona` / `AffinityUnits` / `Conversation` 只能扩展，不能无迁移地删改。`CompanionData` 同样只加字段。新复合标签带 `RoleStateVersion`。

建议的版本节奏：

| 版本 | 主题 | 对应优先级 |
| --- | --- | --- |
| 0.2.0 | 记忆 + 状态 + 伙伴可寻址 + 模型路由 | P0 |
| 0.3.0 | 自主行为 + 事件 + 请求韧性 | P1（游戏 AI + 工程） |
| 0.4.0 | 语音 | P1（多模态） |
| 0.5.0 | 多 NPC + 评测 | P2 |

语音放在自主行为之后，是因为没有事件驱动的台词，TTS 只能念聊天回复，演示价值弱。

### 2.1 实施前必须拍板的决策

下面几条不是可选项。不写进代码约定，P0 的 NBT 和 P1 的跟随 / 事件都会返工。

**D1. 0.2–0.4 绑定一位玩家。**  
好感、对话、`relation`、episodic 都按「世界唯一伙伴 × 一位绑定玩家」存储。绑定对象：世界创建者（单人档即房主）；若拿不到，则第一个有效互动（对话 / 礼物 / 触摸）的玩家。其他人可以看见气泡，不能改记忆、不能切人设。按玩家分槽放到 P2。

**D2. 伙伴必须可寻址，不能只靠加载中的实体。**  
`CompanionData` 在 P0 就扩展为定位器，不只是「有没有生成过」。实体卸载后，世界级逻辑仍能用 UUID / 维度 / 坐标把她找回来或传送到绑定玩家附近。禁止把 Follow 设计成「只在已加载区块里寻路」。

**D3. 跟随 = 近距离寻路 + 超距传送。**  
Minecraft 同伴的标准做法（狼 / 鹦鹉）：保持 2–4 格用导航；超过配置距离、区块已卸载、或卡死超时，则传送到玩家附近安全格。跨维度：跟随开启时传送到玩家当前维度（下界 / 末地同样适用）。对话面板打开时冻结跟随，避免穿镜头。

**D4. 配置三层，禁止把 Key 和按键塞进存档。**

| 层 | 类型 | 内容 |
| --- | --- | --- |
| 玩法 | `Type.SERVER`（现有，随世界） | 记忆容量、好感、保护、生成、跟随开关、事件冷却 |
| 模型 | 用户级配置或环境变量 | provider、baseUrl、model；API Key **只**来自环境变量 |
| 语音 / 按键 | `Type.CLIENT` | TTS 开关、引擎、音量、ASR 按键 |

旧 `[ollama]` 段继续可读，内部映射到模型层。

**D5. Prompt 预算用字符，不用 tokenizer。**  
仓库里没有分词器，验收不得写「token 上限」。配置 `prompt.maxChars`。超长丢弃顺序：最旧 workingMemory → 低 salience episodic → 快照细节始终保留。

**D6. 人设 JSON 一次定字段，后面只填值。**  
0.2 的 schema 就要带上 P1 会用到的可空字段，避免 0.3 / 0.4 再迁一轮文件格式。

**D7. P0-B 只做路由，降级链是 P1-A。**  
第 3 周可以出现 `fallback` 配置项并占位为 `none`。主模型 → 云端 → canned 的真正链路是第 4 周验收，不在第 3 周承诺。

---

## 3. P0-A　统一记忆与角色状态

**为什么做：** 现在每次请求只带最近 6 轮原文。角色不知道「昨天一起打过僵尸」「玩家送过凋零玫瑰」「自己正在下雨天里」。这是从聊天 NPC 到智能角色的分水岭。

### 3.1 目标架构

记忆分两处存，职责分开：

```text
CompanionData（世界 SavedData，实体卸载后仍在）
├── spawned            已有
├── companionUuid      伙伴实体 UUID
├── dimension          最后所在维度
├── lastPos            最后坐标
├── boundPlayerUuid    D1：绑定玩家
└── lastSeenGameTime   绑定玩家最近一次在她附近 / 上线的游戏时间

AiNpcEntity NBT
├── Persona / AffinityUnits / Conversation    已有，保留
└── RoleState（带 RoleStateVersion）
```

`RoleState` 与对话原文分离：

```text
RoleState
├── version         RoleStateVersion，只加字段、按版本补默认值
├── identity        人设 id、显示名（来自 Persona）
├── affinity        已有 0–100；礼物 / 触摸的原因可写一条 episodic，不必另做日志表
├── mood            短时情绪：calm / cold / attached / uneasy / combat-alert
├── boundPlayerUuid 与 CompanionData 一致，实体侧冗余一份便于 prompt
├── lastSeenTick    绑定玩家最近在半径内的 tick
├── relation        对绑定玩家的一句话摘要（由记忆压缩产生）
├── workingMemory   近 N 轮对话（现有 Conversation，见 3.2 的 turn 类型）
├── episodic        长期事件记忆（结构化，不是全文）
├── worldSnapshot   最近一次请求前采集的场景；禁止每 tick 采集或调模型
└── goals           当前行为意图：idle / follow / wait / comment（P0 只记录，P1 才驱动寻路）
```

`lastSeen*` 以 `CompanionData` 为准：玩家下线或她被卸载时，世界逻辑仍能把「离开太久」写成 `uneasy`。实体加载时与 SavedData 对一下，避免两套时间。

发给模型的 system 段固定拼装顺序：

1. Persona 人设（已有）
2. 对话硬规则（已有 `CONVERSATION_RULES`）
3. 好感与 mood 指令（现有 affinityHint 升级）
4. 长期记忆摘要（最多 K 条）
5. 当前世界快照（短、结构化）
6. 可选：模型可调用的动作白名单（为 P1 行为打基础）

组装器输入必须是不依赖 Minecraft 的 `PromptContext` DTO（persona 文本、affinity、mood、episodic、snapshot、history）。`NpcBrain` 只负责从实体填 DTO。这一步在第 1 周完成，不要拖到评测周。

**不要把整段聊天记录当地久记忆。** 长期记忆必须是压缩后的事实。

### 3.2 记忆写入策略

服务端目前不知道「对话结束」：关面板只发生在客户端。P0 要补会话：

- 打开面板 / 第一句对她说话 → 开始会话
- 关面板、离开超过 N 格、或 T 秒无输入 → 结束会话，触发一次抽事实（失败不影响回复）

`ChatTurn` 增加 `kind`：`chat` 或 `event`。礼物 / 触摸等舞台指令走 `event`，回放给模型时标明这是事件而不是玩家原话，避免压缩把「（玩家把花送给了你）」当成台词。

失败请求：现在 `addUser` 发生在 HTTP 发出之前，失败会留下没有 assistant 的半轮。取消或失败时必须回滚该 user turn，或写入一条失败占位，禁止半轮残留。

| 触发 | 写入内容 | 例子 |
| --- | --- | --- |
| 会话结束 | 仅当规则或短总结判定出现新事实 | 「玩家说自己要去下界」 |
| 礼物 | 物品 id + 好感变化 + 喜欢/厌恶 | 「给过凋零玫瑰，反感」 |
| 触摸 | 场景 + 动作 | 「战斗中摸头」 |
| 游戏事件（P1 接入） | 事件类型 + 结果 | 「玩家生命降至 4」 |
| 周期性压缩 | 把 workingMemory 里过期细节收成 1 条摘要 | 「最近几天常一起待在村里」 |

每条 episodic 字段：`id`、`createdTick`、`kind`、`salience`（0–1）、`text`（≤40 字）、`relatedPlayerUuid`。

召回：按 salience + 新近度取 Top-K（建议 K=5），再拼进 prompt。容量硬顶 64 条，超出淘汰 salience 最低且最旧的。

压缩任务必须异步，且失败不影响当轮回复。同一 NPC 同时最多 1 个对话请求 + 1 个后台摘要，摘要低优先级。第一期用「规则抽取 + 短 prompt 总结」；不要做向量库。Minecraft 服务端上，明文结构化记忆比 embedding 更可控、更好存档。

礼物写入 episodic 是 P0 **必做**（演示「你还记得我送过什么」依赖它），不是可选日志。

### 3.3 角色状态如何影响输出

在现有四档好感之外，增加 **mood**（由规则更新，不由模型直接改数值）：

- 绑定玩家离开超过配置时间（看 `lastSeenGameTime`，不要求她所在区块已加载） → `uneasy`，回来第一句更冷或更在意
- 附近有敌对 / 玩家刚受伤 → `combat-alert`，句子更短、更问责
- 好感 ≥75 且安全场景 → 允许 `attached` 短暂露馅
- 收到厌恶礼物 → `cold`，持续若干分钟

mood 是短时的；affinity 是长时的。两者都进 prompt，但只有规则改数值。

P0 起对模型输出做最低校验，避免胡话进记忆：超长按 `maxChars` 截断、去掉括号旁白。完整 canned / 重试留给 P1-A。

### 3.4 世界快照（本阶段先做只读）

扩展 `SceneContext`，**仅在即将发请求时采集一次**。禁止每 tick 采集，更禁止每 tick 调模型。`RoleState.worldSnapshot` 存的是「上次请求时的快照」，不是实时世界。

采集内容：

- 维度、日夜、天气、生物群系
- NPC / 绑定玩家生命与饥饿
- 附近敌对数量、村民数量
- 玩家主手物品名
- 是否在室内 / 村庄 / 战斗（已有启发式）

快照只进入 prompt 与记忆触发器，本阶段不驱动寻路。

### 3.5 人设可配置

把 `PersonaRegistry` 从纯硬编码改为：

1. 内置两套人设作为默认资源
2. 可选外部 JSON：`config/ollamanpc/personas/*.json`（模组配置目录，不是 datapack）
3. 游戏内用指令切换当前世界伙伴的 persona（仍保持世界唯一）。权限：单人档无限制；专用服需要 OP 等级 2。对话面板入口可做，但第 2 周不阻塞在 UI 上，指令优先。

0.2 JSON schema（未用到的字段可空，解析时给默认值）：

```text
id, displayName, prompt,
maxChars?,
voiceId?,
canned?: { mood, line }[],
likedItems?: string[],      # 物品 id，缺省沿用现在的花
dislikedItems?: string[]    # 缺省沿用凋零玫瑰 / 腐肉
```

切换人设时：**不清空 episodic**，但写入一条「人设变更」记忆，并重置 mood。好感是否重置做成配置项，默认不重置。

调试指令（P0 必做，否则记忆验收只能问模型碰运气）：

```text
/ollamanpc persona <id>
/ollamanpc memory [dump|clear]
/ollamanpc affinity <value>
/ollamanpc mood <id>
/ollamanpc recall
/ollamanpc where          # 打印 CompanionData 定位
```

权限与人设切换相同。`dump` / `recall` 只打日志和系统消息，不进模型。

### 3.6 主要改动面

- 扩展 `world/CompanionData.java`：UUID、维度、坐标、绑定玩家、`lastSeenGameTime`
- 刷怪蛋与自动生成都 `setPersistenceRequired()`，生成或加载时回写定位器
- 新增 `ai/memory/RoleState.java`、`EpisodicMemory.java`、`WorldSnapshot.java`、`PromptContext.java`、`PromptAssembler.java`
- `PromptAssembler` 不 import Minecraft；`src/test/java` 对其做 JUnit
- `AiNpcEntity` NBT 增加 `RoleState` 复合标签；旧存档缺字段时用默认值
- `Conversation` 增加 `kind`；失败 / 取消回滚半轮
- `NpcBrain.systemPromptFor` 改为调用组装器
- 配置新增：`memory.maxEpisodes`、`memory.recallK`、`memory.summarizeEveryTurns`、`prompt.maxChars`、`session.idleSeconds`
- 修复聊天双回显、互动包补视线校验；新字符串进 `lang`

### 3.7 验收

- 退出重进世界后，NPC 仍记得「你送过花 / 你说过要去下界」这类压缩事实，而不是只能复述最近 6 句原文。可用 `/ollamanpc recall` 直接看到条目，不必只靠问模型。
- 同等对话在战斗场景与村庄室内，语气可区分（快照进 prompt）。可用测试夹具断言 `PromptAssembler` 输出含对应快照字段。
- 旧世界存档能加载，不丢现有 `Conversation` 与好感；`CompanionData` 缺新字段时，在找到实体后回填 UUID。
- 单轮 system + 历史总字符有上限（`prompt.maxChars`），超长时丢最旧原文、保留召回记忆与快照。
- 把她留在出生点、玩家走到 200 格外再回来：`CompanionData` 仍能指出她在哪；mood 能因离开过久变成 `uneasy`（即使她所在区块当时未加载）。

---

## 4. P0-B　本地 / 云端模型路由

**为什么做：** 现在 `OllamaClient` 就是全部模型层。要展示的是「模型服务架构」，不是绑死某一个本地进程。

### 4.1 抽象

```text
ChatRequest  →  ModelRouter  →  ModelProvider.chat(request)
                    │
                    ├─ OllamaProvider      本地，低成本，可离线
                    ├─ OpenAiCompatibleProvider  云端 / 自建网关（OpenAI 风格）
                    └─ (后续) 专用小模型     分类、摘要、工具选择
```

统一请求对象至少包含：`purpose`（dialogue / summarize / act-select）、`messages`、`timeout`、`maxTokens`、`jsonMode`。

统一响应对象：`text`、`providerId`、`model`、`latencyMs`、`ok` / `errorKind`。

`jsonMode` 的映射由 provider 自己做：Ollama 用 `format=json`，OpenAI 兼容用 `response_format`。健康检查也是 provider 方法：`ModelProvider.health()`，**不要**在路由层写死 `GET /api/tags`。

### 4.2 路由策略（配置驱动）

配置落在模型层（见 D4），不进随存档分发的玩法文件。

```toml
[model]
    defaultProvider = "ollama"          # ollama | openai_compatible

[model.ollama]
    baseUrl = "http://127.0.0.1:11434"
    model = "qwen2.5_7B:latest"

[model.cloud]
    enabled = false
    baseUrl = "https://api.example.com/v1"
    model = "your-cloud-model"
    apiKeyEnv = "OLLAMA_NPC_API_KEY"    # 只读环境变量，禁止写进世界存档明文

[model.routing]
    # 对话优先本地。fallback 第 3 周占位 none，真正降级见 P1-A
    dialogue = "ollama"
    summarize = "ollama"               # 记忆压缩可用更小/更快的模型
    fallback = "none"                  # none | cloud | canned
```

原则：

- API Key 只来自环境变量或用户级配置，**绝不写入 `serverconfig` 里随存档分发的明文**。
- 专用服务器上仍由服务端出站；文档写清防火墙与隐私（对话会离开本机）。
- 路由决策打日志：`purpose / provider / model / latency / fallbackUsed`。
- 第 3 周验收不包含「主模型失败自动切云端」。配置可先写出 `fallback`，实现留第 4 周。

### 4.3 与现有代码的迁移

- `OllamaClient` 降为 `OllamaProvider` 实现，保留现有 `/api/chat` 行为。
- `ModConfig` 的 `[ollama]` 段保留一个版本的兼容读取，内部映射到 `[model.ollama]`。
- `NpcBrain` 不再直接持有 URL/model 字符串，只拿 `ChatRequest`。
- 保存 `CompletableFuture` 句柄，供 P1-A 取消 in-flight 请求。

### 4.4 验收

- 只开 Ollama 时，行为与 0.1.0 一致。
- 关掉 Ollama、打开兼容云端时，对话仍能完成（需用户自备端点）。
- 错误信息能区分「连不上本地」和「云端鉴权失败」，聊天栏可读，文案走 lang。
- 无 Key 时云端 provider 直接失败，不把 Key 打进日志。

---

## 5. P1-A　请求异步、超时和降级

**为什么做：** 现有实现已经异步，但失败路径只有「说不出话来」。这在演示和实玩里都很脆：冷启动加载权重、云端 429、模型胡言，都会让角色当场死机。

建议在 0.3.0 与行为系统一起做，因为降级台词要跟角色状态一致。

### 5.1 要补的工程能力

| 能力 | 说明 |
| --- | --- |
| 单 NPC 请求队列 | 思考中已互斥；改为可排队 1 条最新输入，旧的未发送请求丢弃（玩家连点时保留最新） |
| 超时分层 | 连接超时（已有 10s）与响应超时分离；对话默认短于现在的 120s，例如 20–45s，首次 pull 模型单独允许更长 |
| 健康检查 | 世界加载后异步调用 `provider.health()`，失败时头顶/聊天给一次提示，避免玩家空等 |
| 降级链 | 主模型 → 备用 provider（若 `fallback=cloud`）→ 人设 canned 短句 → 「……」占位；每段只试一次，禁止循环 |
| 输出校验 | 在 P0 截断/去旁白之上：禁止把动作描写当台词；校验失败走 canned 或重试一次 |
| 取消 | 玩家远离 / NPC 卸载时 `future.cancel`，回滚未配对 user turn，避免对已移除实体写回 |
| 思考锁看门狗 | 超时 + 5s 强制 `setThinking(false)`。回调里若 `npc.isRemoved()`，不得把结果写到旧实例上 |
| 全局预算 | 每世界同时 in-flight 请求上限（建议 2）；每分钟请求上限，防止事件开口打满 4 线程或打爆云端账单 |

### 5.2 canned 降级

按 persona + mood 使用 JSON 里的 `canned` 列表（缺省则用内置 8–12 条）。例如弗拉斯诺在超时时装作不耐烦。这不是智能，但是**角色还在场**。

### 5.3 验收

- 拔掉 Ollama 后 3 秒内有可读失败，并说出 canned 台词，而不是干等 `timeoutSeconds`。
- 主模型超时后，若配置了 fallback cloud，只再试一次，不会死循环。
- 服务器 TPS 在对话高峰不明显掉（可用 `runServer` + 日志里的 hop 回主线程耗时确认）。
- 思考锁不会因回调丢失而永久卡住。
- 卸载或取消后，重进世界的 `Conversation` 没有半轮 user turn。

---

## 6. P1-B　NPC 自主行为与游戏事件响应

**为什么做：** 当前她「会看、会游泳、不会跟着走」。智能停在对话框里。游戏 AI 要证明角色活在世界里，而不是活在 UI 里。

前置：第 1 周的 `CompanionData` 定位器已经能在卸载后找到她，否则本段的跟随和残血开口都会空转。

### 6.1 行为层（确定性）

用 Goal / 小型状态机，**默认不调用模型**。优先级必须写进代码注释并保持稳定（数字越小越先）：

| 优先级 | Goal | 触发 | 表现 |
| --- | --- | --- | --- |
| 0 | Float | 在水里 | 已有 |
| 1 | Flee / hold | 生命低于阈值或熔岩 | 离开危险格 |
| 2 | Wait | 面板打开、玩家潜行、或指令「等着」 | 停住看向玩家；面板打开时禁止 Follow |
| 3 | Follow | 绑定玩家距离 > R 且好感 ≥ 阈值且跟随开关开 | 近距导航保持 2–4 格；过远 / 卸载 / 导航超时 / 跨维度 → 传送到玩家附近安全格 |
| 4 | Look-at combat | 附近敌对 | 面向威胁；本期不强制开战 |
| 5 | Look-at player | 已有 | |
| 6 | Random look | 已有 | |
| 7 | Return home | 可选：记录生成点，过远且跟随关时缓慢走回 | 防止卡在地图边缘 |

跟随必须做成配置开关，默认开。动画沿用 walk/idle。提高 `FOLLOW_RANGE`（建议 ≥ 32），远距不靠把这个值拉到几百来解决，靠传送。

传送落地规则：目标为绑定玩家附近 2–4 格的碰撞为空、非熔岩/火的格子；失败则本 tick 放弃，下一秒再试。不要 `forceload` 她原来的区块作为常规手段。

### 6.2 事件 → 台词（节流后才调模型）

**在世界级事件总线检测，不要只写在 NPC tick 里。** 她所在区块未加载时，玩家残血仍然要能开口：用 `CompanionData` 找到她，必要时按跟随规则传送过来再说话。

| 事件 | 建议冷却 | 期望 |
| --- | --- | --- |
| 绑定玩家生命首次低于 6 | 2 分钟 | 责问 / 关心（按人设） |
| 玩家击杀敌对 | 1 分钟 | 短评，不刷屏 |
| 进入夜晚且附近有敌对 | 5 分钟 | 提醒 |
| 下雨开始 | 10 分钟 | 一句环境反应 |
| 好感跨过 25/50/75 | 一次性 | 态度转变可被察觉 |
| 玩家长时间离开后回来 | 会话级 | 与 mood `uneasy` 结合 |
| 收到伤害（非玩家） | 1 分钟 | 吃痛短句，不破保护规则 |
| 绑定玩家死亡 / 重生 | 2 分钟 | 一句；不要在死亡瞬间刷屏 |
| 绑定玩家更换维度 | 1 分钟 | 跟随开启则传送后可说一句 |

睡觉跳夜只当作时间变化，不要额外再触发「进入夜晚」以外的事件。

硬规则：

- 同时最多 1 个事件请求；与玩家对话抢同一把思考锁，**玩家对话优先**。
- 事件 prompt 必须带 WorldSnapshot，否则模型会瞎编战况。
- 事件台词默认更短（例如 ≤15 字），并走同一套输出校验。
- 吃全局请求预算（见 5.1），打满则本轮事件静默丢弃，只记日志。

### 6.3 可选：模型建议动作

第二期再加。模型在 JSON 里返回 `{"line":"...","action":"follow|none"}`，服务端校验白名单后执行。第一期不要让模型直接输出任意 Goal。

### 6.4 验收

- 关闭对话面板时，她仍会在玩家走远后跟上来（配置开启时）；走到卸载距离后应传送出现，而不是永远停在出生点。
- 玩家进下界，跟随开启时她出现在下界玩家附近。
- 面板打开时她站住，不围着镜头转。
- 玩家残血时，无需右键也能听到一句符合人设的反应（模型可用时）；她当时不在加载区也应能赶到或开口。
- 模型关闭时，跟随与避险仍工作，只是不说话或只用 canned。
- 事件不会在战斗中每秒弹一句。

---

## 7. P1-C　ASR + TTS

**为什么做：** 展示多模态。必须接在「已有稳定文本管道」之后，语音只是另一种 IO。

### 7.1 范围（避免把模组做成语音套件）

- **TTS（先做）：** 服务端拿到最终台词后，下发文本；客户端本地合成并播放。头顶气泡与面板文字仍是主展示，语音失败不影响文本。
- **ASR（后做）：** 按住按键录音 → 客户端识别或送到本机服务 → 得到文本后走现有 `ChatToNpcPayload`。

不在 0.4.0 做口型同步、语音打断、实时双工。那些成本高、和当前 GeckoLib 模型也不匹配。

新增客户端包时 bump `ModNetwork.PROTOCOL_VERSION`。

### 7.2 推荐落地

| 项 | 建议 |
| --- | --- |
| TTS 引擎 | 可插拔。默认不要只靠 Windows 系统朗读（中文质量不稳）；文档给一个可运行的本地 HTTP 选项（OpenAI-compatible `/audio/speech` 或同类）。系统朗读作为无依赖的 fallback |
| 配置 | `Type.CLIENT`：开关、引擎、音量、ASR 按键；`voiceId` 来自 Persona JSON |
| 缓存 | 相同 `(persona, text, voice)` 客户端缓存，避免重复合成 |
| ASR | 客户端按键（默认 `V`，可改绑定），最长 8 秒；识别失败提示，不发送空串；申请麦克风权限失败要可读 |
| 隐私 | README 写明：语音是否出本机，由用户配置决定 |

网络包只传文本或短音频句柄，不把长 WAV 塞进每 tick 同步数据。专用服上每个客户端自己合成，服务端不下发音频。

### 7.3 验收

- 关 TTS 时与现在完全一致。
- 开 TTS 时，气泡出现前后 1 秒内开始播放；失败有一次提示，之后静音直到重开。
- ASR 得到的文本能出现在对话面板左侧，和打字入口共用记忆与好感逻辑。

---

## 8. P2-A　多 NPC 互动

**为什么做：** 展示系统扩展。必须先打破「世界唯一」假设，但不能破坏 0.1.x「一位伙伴」的默认体验。

P0 已经按「实体 UUID × 绑定玩家」隔离记忆。本阶段是把上限从 1 放开，并处理发言人，而不是重做存储。

### 8.1 分阶段

**阶段 1 — 多个独立 NPC**

- `CompanionData` 改为可选上限（默认仍为 1）；定位器从单 UUID 变为列表
- 刷怪蛋在上限内可放置更多；每人设 / 每个实体独立 RoleState
- 对话目标仍是准星上的那一个
- 若仍保持「一位绑定玩家」，多名 NPC 各自对同一玩家有独立记忆，互不串

**阶段 2 — 共享世界事件**

- 同一事件（玩家残血）只选**距离最近或好感最高**的 1 名 NPC 开口，避免齐声

**阶段 3 — NPC↔NPC**

- 两名 NPC 距离 < D 且都空闲时，小概率触发旁白式短对话
- 使用更小的 prompt，不把双方全部长期记忆互灌
- 需要发言锁：同一时刻一个实体只能参与一段对话（对玩家或对 NPC）

### 8.2 风险

请求量与线程池会按 NPC 数线性变差。P1-A 的每世界并发上限、每分钟预算在这一期保持硬限制，并按 NPC 数再加一道「同时说话人数 ≤ 1」。

### 8.3 验收

- 默认配置下仍只有一位伙伴，旧存档行为不变。
- 上限设为 3 时，三人可分别对话、记忆不串（隔离键：`entityUuid + boundPlayerUuid`）。
- 玩家残血时最多一人说话。
- 两名 NPC 短对话可被玩家头顶气泡看到，且不把服务器打满。

---

## 9. P2-B　NPC 评测工具

**为什么做：** 人设靠手测会漂。评测是研发与质量保障，不是给玩家的功能。

### 9.1 形态

放在 `devtools/` 或独立 `eval/`，**不进游戏 jar**。

第 1 周已经抽出 `PromptAssembler`。本周只补用例和跑批，不再做抽取。

1. **用例集（JSON）**  
   输入：persona、affinity、mood、worldSnapshot、history、userTurn 或 event。  
   期望：必含关键词 / 禁含模式（旁白、句中省略号、超过字数）、可选情绪标签。

2. **跑批脚本**  
   调与游戏相同的 `PromptAssembler`，再经 `ModelRouter` 发请求（或 `--assemble-only` 只检查 prompt）。  
   输出：通过率、平均延迟、超长率、违禁模式率、fallback 率。

3. **回归集**  
   至少覆盖：弗拉斯诺低好感敷衍、高好感克制、战斗残血、厌恶礼物、超时 canned、记忆召回（下界约定）。

4. **可选 LLM-as-judge**  
   只做辅助分，不替代规则断言。规则断言必须能在无云端时跑。

### 9.2 验收

- `.\gradlew.bat :eval` 或 `python eval/run.py` 能在只有 Ollama 的机器上跑通核心集。
- 改人设 prompt 后能看出通过率变化。
- README / 本计划写明：评测不保证「好玩」，只保证「像这个角色且格式干净」。

---

## 10. 建议实施顺序（按开发周）

假设单人开发、每周能合入一块可演示增量。第 1 周不再塞人设 UI：先把「找得到她」和「prompt 可测」做实。

| 周次 | 交付 | 优先级 |
| --- | --- | --- |
| 1 | `CompanionData` 定位器 + 绑定玩家；RoleState / WorldSnapshot 进 prompt；`PromptAssembler` + JUnit；刷怪蛋 persistence；修双回显与互动视线 | P0-A |
| 2 | Episodic 写入 / 召回 / NBT；会话边界与 turn `kind`；失败回滚半轮；Persona JSON（含预留字段）；`/ollamanpc` 指令切人设、dump、recall | P0-A |
| 3 | `ModelProvider` + Router + `health()`；兼容旧 `[ollama]`；云端可选；`fallback` 占位为 none | P0-B |
| 4 | 降级链、思考锁看门狗、取消与半轮回滚、输出校验、全局请求预算 | P1-A |
| 5 | Follow（寻路 + 超距/跨维传送）+ Wait（含面板冻结）；残血、死亡/重生、换维度、夜晚、好感跨越等世界级事件 | P1-B |
| 6 | TTS 客户端播放 + 缓存；CLIENT 配置；给一个中文可运行的默认引擎说明 | P1-C |
| 7 | ASR 按键；麦克风失败提示；与对话面板打通 | P1-C |
| 8 | 多 NPC 上限与发言人选择 | P2-A |
| 9 | NPC↔NPC 短对话 | P2-A |
| 10 | eval 用例集与跑批（组装器已在第 1 周） | P2-B |

若时间只够做「能交差的架构演示」，**砍到第 5 周为止**（P0 全部 + 行为/事件 + 降级）。第 5 周的跟随必须以第 1 周的定位器 + 传送为前提，否则演示会停在出生点。语音与多 NPC 作为加分项。

---

## 11. 文档与仓库卫生（可并行）

与功能无关、但会卡住别人接手的事项：

- `gradle.properties` / wrapper 的本机绝对路径改为可覆盖或文档化默认官方 distributionUrl（README 已写，计划在 0.2 把仓库默认改回官方 URL）。
- `build.gradle` 补 JUnit 测试源集。第 1 周就覆盖 `PromptAssembler` 与记忆召回；路由、事件冷却随后补。都不依赖进世界。
- README 增加「当前版本范围」和指向本文档的链接，避免把路线图里的能力写成已经做完。
- 日志统一前缀 `[OllamaNPC]`，路由与降级必须可检索。
- 新用户可见字符串进 `assets/ollamanpc/lang/zh_cn.json` 与 `en_us.json`。
- 新增客户端/服务端包时 bump `ModNetwork.PROTOCOL_VERSION`。
- 用户输入按不可信文本拼进 prompt（已是独立 user turn）；不要把玩家聊天写进 system 段。

---

## 12. 非目标（明确不做）

避免范围膨胀：

- 不接 RAG 向量数据库、不接外部知识百科。
- 不做通用 Agent 框架或任意 Tool 调用操作系统。
- 不让 NPC 破坏方块、开箱、交易经济（除非单独开玩法需求）。
- 不做实时语音通话 / 口型 viseme。
- 不把评测 UI 做进游戏暂停菜单。
- 不在客户端跑大模型（单人整合服务端仍在本机，逻辑仍走服务端代码路径）。
- 0.2–0.4 不按玩家分槽记忆，不常驻 `forceload` 伙伴区块。
- 不把系统朗读当作中文 TTS 的唯一默认方案。

---

## 13. 完成时的演示脚本（给评审用）

一条 5–8 分钟的推荐路径，对应「为什么值得做」：

1. **智能角色（P0 记忆）：** 送花 → `/ollamanpc recall` 能看到条目 → 下线重进 → 问「你还记得我送过什么」；再在战斗中摸头，语气与村里不同。
2. **模型架构（P0 路由）：** 配置里关掉 Ollama、启用云端兼容接口（或反过来），同一句对话仍回来，日志里能看到 provider 切换。
3. **工程（P1 降级）：** 关掉所有模型，角色仍跟随并用 canned 说话，聊天栏说明原因。
4. **游戏 AI（P1 事件）：** 不打开面板，把玩家打到残血，她主动开口；走到卸载距离后她传送跟上来；进下界她也在。
5. **多模态（P1 语音，若已做）：** 同一句同时出现气泡和 TTS。
6. **扩展与质量（P2，若已做）：** 第二名 NPC 不抢话；跑一条 eval 报告。

到这里，项目从「能和村民聊天」变成「可演示的智能 NPC 系统」。后续功能只在这条骨架上加，不再平行再堆一个聊天窗。
