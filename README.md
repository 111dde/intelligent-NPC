# Ollama NPC

由本机 [Ollama](https://ollama.com) 驱动的 Minecraft 伙伴模组。她会记住你们聊过的话，并用好感度改变说话的态度。

| 项目 | 版本 |
| --- | --- |
| 模组 ID | `ollamanpc` |
| 模组版本 | 0.1.0 |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.259 |
| Java | 21 |
| GeckoLib | 4.9.3（NeoForge 1.21.1） |
| 许可证 | MIT |

每个世界只有一位伙伴。默认角色是**弗拉斯诺**。代码里还登记了**雪乃**，当前版本没有游戏内的切换入口，新生成的伙伴始终是弗拉斯诺。

## 你需要准备什么

1. 安装 [Ollama](https://ollama.com)，并让它在玩游戏的那台机器上运行。单人档的整合服务端也在本机，所以本机即可。
2. 拉取一个对话模型，名字必须和配置里的 `model` 完全一致。默认值是 `qwen2.5_7B:latest`：

   ```powershell
   ollama list
   ```

   如果列表里没有这个名字，要么拉取并打上同名标签，要么改配置（见下文）为 `ollama list` 里实际显示的名字。
3. 确认接口能打开。浏览器访问 `http://127.0.0.1:11434` 应能看到 Ollama 正在运行。

专用服务器上，请求由**服务器**发出。`baseUrl` 必须是服务器自己能访问的地址。玩家电脑上的 Ollama 不会被用到。

## 安装到游戏

把构建出的 `ollamanpc-0.1.0.jar` 放进实例的 `mods` 文件夹，并同时安装 **GeckoLib 4.9.x**（NeoForge 1.21.1）。`neoforge.mods.toml` 把它列为必需依赖。

开发环境下执行 `runClient` 时，Gradle 会自己把 GeckoLib 放进 classpath，不必再手动安装。

## 开发环境

本仓库的 Gradle 配置按当前这台开发机写过，换机器时先改两处：

- `gradle.properties` 里的 `org.gradle.java.home` 和 `org.gradle.java.installations.paths` 指向本机 JDK 21。路径用正斜杠，例如 `D:/JDK21`。
- `gradle/wrapper/gradle-wrapper.properties` 里的 `distributionUrl` 目前指向本机文件 `D:/tools/gradle-8.10.2-bin.zip`。把这份压缩包放到同一路径，或改回官方地址：

  ```properties
  distributionUrl=https\://services.gradle.org/distributions/gradle-8.10.2-bin.zip
  ```

在项目根目录：

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat build
```

`build` 的成品在 `build/libs/ollamanpc-0.1.0.jar`。

`devtools/` 是本机生成与受伤规则的探测脚本，玩游戏不需要它。

## 进入世界之后

`spawnOnWorldStart` 默认为开。世界第一次加载时，伙伴会出现在主世界出生点附近，默认偏移 4 格。她不会因远离而消失，生命也不会降到 1 点以下。

创造模式物品栏的「刷怪蛋」分类里有 **AI 村民刷怪蛋**。世界上已经有伙伴时，对空气使用刷怪蛋会提示「她已经在这里了。」，不会再召唤一位。刷怪蛋适合自动生成被关掉、或需要把她放回一个还没有伙伴的世界时使用。

她会看向附近的玩家，会游泳，不会自己跟着你走。

## 怎么对话

站在她 **10 格以内**，并且中间没有挡住视线：

- **右键**打开对话面板。左侧是聊天记录，右侧是生命、好感和互动按钮，底部是输入框。面板打开时游戏不会暂停，这样她的回复才能回到游戏里。
- 准星对准她、距离在 **8 格以内**时，平时的聊天框也会把这句话发给她，而不会发到公共聊天。你会看到灰色的 `[You -> 弗拉斯诺]`。

她思考时头顶先显示 `...`。上一句还没回来时再说，会提示「还在想上一句话...」。成功后回复出现在对话面板和头顶气泡里，气泡默认保留约 10 秒（200 tick）。Ollama 连不上或超时时，头顶会显示「(说不出话来)」，聊天栏有红色的失败原因。

单次输入最长 200 字（对话面板）或 256 字（聊天框）。发给模型的历史默认保留最近 6 轮。

## 互动与好感

对话面板右侧有四个按钮：

| 按钮 | 效果 |
| --- | --- |
| 赠送手上的物品 | 消耗主手 1 个物品。她会拿在手上；手里原来的东西掉在地上。 |
| 摸头 | 按当前场景增加好感，并让她做出对应反应。 |
| 拉手 | 同上。 |
| 摸脸 | 同上。 |

礼物：

- 花：默认 **+1**
- 其他物品（含食物）：默认 **+0.5**
- 凋零玫瑰、腐肉：默认 **-2**

触摸的加成分场景。附近 16 格内有敌对生物，或你在最近 10 秒内被生物打过，算战斗：

| 场景 | 默认好感 |
| --- | --- |
| 战斗 | +2.0 |
| 村庄（32 格内至少 2 名村民） | +1.5 |
| 室内（头顶看不到天空） | +1.5 |
| 室外 | +0.5 |

其他默认增长：

- 刚出现时好感 **10 / 100**
- 每一句对话 **+0.2**
- 玩家待在她 12 格内时，大约每分钟 **+0.4**

好感会写进她的提示词，所以数字会改变语气：

| 好感 | 态度 |
| --- | --- |
| 不到 25 | 极短、敷衍、有距离 |
| 25 到 49 | 有防备，偏冷 |
| 50 到 74 | 已经在意，嘴上不承认 |
| 75 及以上 | 会流露依恋，再用冷淡盖过去 |

玩家的攻击、近战和箭都打不中她。其他生物的伤害默认降到原来的 40%，摔落、岩浆、溺水等环境伤害默认降到 15%。生命最低停在 1 点，她不会死。

## 配置

这是服务器配置，每个存档一份：

```text
<存档目录>/serverconfig/ollamanpc-server.toml
```

客户端运行时，存档在 `run/saves/<世界名>/`。专用服务器则在该世界的目录下。文件在第一次进入世界后生成。改完后重新进入该世界。

```toml
[ollama]
    # 不要以斜杠结尾
    baseUrl = "http://127.0.0.1:11434"
    # 必须与 `ollama list` 中的名字一致
    model = "qwen2.5_7B:latest"
    # 单次请求超时，秒。范围 5–600
    timeoutSeconds = 120

[dialogue]
    # 只有角色自己没有提示词时才用这段
    systemPrompt = "你是一个 Minecraft 世界里的村民 NPC。只输出你要说的话本身，不要旁白、不要动作描写、不要引号，用中文，不超过 40 字。"
    # 发给模型的历史轮数，0–32
    maxHistoryTurns = 6
    # 头顶这句话保留多久，tick。20 tick = 1 秒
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
    # 生命不会低于这个值
    minHealth = 1.0

[spawn]
    # 关掉后不再自动出现，用刷怪蛋放置
    spawnOnWorldStart = true
    # 距离世界出生点多少格，0–64
    spawnOffset = 4
```

## 常见问题

**她说「(说不出话来)」。** 看聊天栏里的红色原因。常见情况是 Ollama 没开、`baseUrl` 错了、或 `model` 和 `ollama list` 不一致。默认超时是 120 秒，大模型第一次加载权重大时可以先把 `timeoutSeconds` 调高。

**聊天发出去了，她没反应。** 准星要放在她身上，并且距离不超过 8 格。更远时聊天仍是普通公聊。右键对话的距离上限是 10 格，还需要看得到她。

**世界上没有她。** 看 `spawnOnWorldStart` 是否为 `true`。出生点周围如果没有可站立的位置，这次会放弃，下次进入世界再试。日志里会有 `[OllamaNPC] no room for the companion`。也可以关掉自动生成，用刷怪蛋自己放。

**想换模型。** 改该存档 `serverconfig/ollamanpc-server.toml` 的 `model`，保存后重新进入世界。不要改 Java 源码。
