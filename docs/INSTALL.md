# NexusMind 安装与配置指南

面向玩家与整合包作者。开发计划见 [Plan.md](Plan.md)。更完整的玩法说明见根目录 [README.md](../README.md)。

## 1. 首发版本矩阵（锁定）

| 项目 | 首发支持 |
| --- | --- |
| Minecraft | **1.21.1** |
| NeoForge | **21.1.x**（构建验证用过 `21.1.259`） |
| Java | **21** |
| GeckoLib | **4.9.x**（构建依赖 `4.9.3`） |
| 模组 jar 版本号 | **0.8.0-rc.1**（正式号在 **0.8.6** 再定） |

只保证上表组合。其它 MC / 加载器版本不在首发支持范围。

## 2. 安装（玩家）

1. 安装 **Minecraft 1.21.1** + **NeoForge 21.1.x**。
2. 安装 **GeckoLib 4.9.x**（NeoForge 1.21.1 版），放入 `mods`。
3. 放入本模组 jar（例如 `ollamanpc-0.8.0-rc.1.jar`）到同一 `mods`。
4. 启动游戏。

**不要求必须安装 Ollama。** 没有对话端点时：她仍会生成、跟随、互动；说话会降级为人设短句，并提示原因。

依赖关系也写在 `neoforge.mods.toml`：缺 GeckoLib / 版本不对时加载器会报错。

## 3. 第一次进世界

- 默认会在主世界出生点附近生成伙伴（可关 `spawnOnWorldStart`）。
- 默认人设：**Aevira（艾薇拉）**；也可换成雪乃或自创人设。
- **右键**她打开对话面板；准星对准且够近时，原版聊天也会只发给她。
- 每个世界**只有一位**伙伴，绑定一位玩家（单人档即你自己）。

## 4. 配置对话模型（可选，但推荐）

对话走**协议优先**端点，不绑死某一家云。

### 简易方式（推荐）

1. 游戏内打开伙伴面板 → **模型**，或模组列表打开本模组配置。
2. 填写对话 LLM 的 **URL / 模型名 / API Key**（本机无密钥端点可留空 Key）。
3. 保存。写入安装目录：`config/ollamanpc/player-model.json`。  
   **不会写入世界存档**；密钥也不会进常规日志。

### 进阶：`config/ollamanpc-common.toml`

```toml
[model]
    protocol = "openai_compatible"   # 或 "ollama"
    baseUrl = "http://127.0.0.1:11434/v1"
    model = "qwen2.5_7B:latest"
    apiKeyEnv = "OLLAMA_NPC_API_KEY"
    fallback = "canned"
    timeoutSeconds = 30
```

说明：

- `openai_compatible`：任意兼容 `/v1/chat/completions` 的服务（本机网关、云厂商等）。
- `ollama`：原生 `/api/chat`。
- **不是「必须开 Ollama」**；默认地址只是方便本机调试。
- 远程 Key：设环境变量（默认名 `OLLAMA_NPC_API_KEY`），或写在 `player-model.json`（仍只在本机安装目录）。

### 专用服务器

- 对话 HTTP 由**服务器进程**发出；`baseUrl` 必须是**服务器能访问**的地址。
- 在**服务器本机**改 `player-model.json` / common 配置；只改客户端无效。
- 对话内容会发往你配置的模型地址。

## 5. 可选语音（TTS / ASR）

默认**关闭**。

1. 模型配置里勾选启用 TTS / ASR。
2. 填写语音端点（可与对话共用 Key/地址）。
3. ASR：控制设置里绑定 **按住说话**（默认 **V**）；松开结束识别，文本走与打字同一条对话路径。
4. TTS：她的最终台词在**客户端**合成播放；失败不影响文字。

语音是否离开本机，取决于你填的 TTS/ASR 地址。

## 6. 人设文件

- 自定义人设：`config/ollamanpc/personas/{id}.json`
- 内置 id（如 `aevira`、`yukino`）不能被文件覆盖；请另存新 id。
- 旧存档里的 `frasnow` 会映射为 `aevira`。

## 6b. 工具总线（可选）

世界配置 `tools.enabled` 默认开。无其它模组时只有内置 `nexus.look`。关闭后对话体验与 0.8.4 相同。说明见 [TOOLS.md](TOOLS.md)。不要求 MCP。

## 7. 多人 / 局域网（首发边界）

- **主打单人。**
- 局域网 / 专用服可以安装运行，但体验是：世界**唯一伙伴**，仅**绑定玩家**可改记忆与人设、打开私密对话面板；其他人最多看见气泡。
- 首发**不承诺**「每位玩家一位伙伴」或完整多人社交。

## 8. 隐私摘要

| 数据 | 位置 |
| --- | --- |
| API Key / 端点偏好 | 安装目录配置（如 `player-model.json`），**不进世界存档** |
| 记忆、好感、对话历史 | 世界存档（服务端权威） |
| 发给模型的对话内容 | 发往你配置的 `baseUrl`（本机或远程由你决定） |

商店页可用长文案：[STORE_PRIVACY.md](STORE_PRIVACY.md)。安全自查：[SECURITY_CHECKLIST.md](SECURITY_CHECKLIST.md)。

## 9. 构建（开发者）

见根目录 README「开发环境」与 [RC_CHECKLIST.md](RC_CHECKLIST.md)。仓库 Gradle 已可移植；本机 JDK 覆盖写到用户目录 `~/.gradle/gradle.properties`。
