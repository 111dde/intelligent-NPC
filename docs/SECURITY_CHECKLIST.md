# 0.8.3 安全与数据自查清单

对照 Plan §0.8.3。自动化见 `SecuritySuiteTest` / `StabilitySuiteTest`；本表记录人工勾选。

**填写：** 日期 ________　测试人 ________　构建 ________

图例：`[ ]` 未做　`[x]` 通过　`[!]` 失败（附笔记）

---

## A. API Key 与敏感日志

| # | 检查项 | 期望 | 结果 |
| --- | --- | --- | --- |
| A1 | Key 存放位置 | 仅安装目录 `config/nexusmind/player-model.json` 和/或环境变量；**不**在世界存档 NBT | [√] |
| A2 | 常规日志 | `toSafeLogLine` 只写 `llmKey/ttsKey/asrKey=set\|empty`；`Route.logLine` 无明文 | [√] |
| A3 | 错误体 | HTTP 错误经 `SecretRedactor` 后再记（若开 debug） | [√] |
| A4 | 配置 toml | `apiKeyEnv` 仅为变量名，不是密钥本身 | [√] |

自动化：`SecuritySuiteTest`、`PlayerModelOverlayTest`、`ModelRouterTest`、`ProviderBodyTest`。

---

## B. 客户端 / 服务端边界

| # | 检查项 | 期望 | 结果 |
| --- | --- | --- | --- |
| B1 | 对话 / 动作 / 人设包 | 服务端校验距离、视线、`tryAuthorize`；客户端不决定效果 | [√] |
| B2 | 非绑定玩家 | 不能打开私密面板、不能拿对话 JSON；最多世界气泡 | [ ] |
| B3 | 关面板 | 仅绑定写入者可改 `panelOpen` / 结束会话 | [ ] |
| B4 | 人设 | 聊天 payload 无人设字段；改人设仅面板/指令/授权路径 | [√] |
| B5 | 语音 S→C | `NpcSpeechPayload` 仅 `entityId` + `text` + `voiceId`；无音频字节 | [√] |
| B6 | 动作字符串 | 空 / 过长（>64）在服务端丢弃 | [ ] |

---

## C. 私人记忆与路径

| # | 检查项 | 期望 | 结果 |
| --- | --- | --- | --- |
| C1 | 记忆 / 好感 / 对话 | 世界存档；绑定玩家可写 | [√] |
| C2 | 安装目录 | `player-model.json`、`personas/`、`nexusmind-common.toml` | [√] |
| C3 | 世界目录 | `CompanionData` SavedData + 实体 NBT（Persona / Affinity / Conversation / RoleState） | [√] |
| C4 | 文档 | INSTALL §8、README「隐私」、[STORE_PRIVACY.md](STORE_PRIVACY.md) 路径表一致 | [√] |

---

## D. 第三方与隐私说明

| # | 检查项 | 期望 | 结果 |
| --- | --- | --- | --- |
| D1 | 对话是否出网 | 完全由玩家配置的 `baseUrl` 决定 | [√] |
| D2 | 语音是否出网 | 由 TTS/ASR 端点决定；默认关 | [√] |
| D3 | README 隐私段 | 中英 README 各有独立小节 | [√] |
| D4 | 商店草稿 | [STORE_PRIVACY.md](STORE_PRIVACY.md) 可直接粘贴 | [√] |
| D5 | 不捆绑云 SDK | 文档写明；模组不内置某一家云客户端 SDK 作为硬依赖 | [√] |

---

## 结论

- [ ] A–D 已勾（失败项有笔记或已修）
- [ ] `.\gradlew.bat test` 通过（含 `SecuritySuiteTest`）
- [ ] 无已知「Key 进存档 / Key 进常规日志 / 非绑定读完整对话」问题

**0.8.3 门禁：** 本表 A、B、C、D 与自动化全绿；商店隐私草稿可用。
