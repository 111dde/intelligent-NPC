# Changelog

本项目遵循可读的变更记录。当前发布候选：**`0.8.0-rc.1`**。

## [Unreleased] — 0.8 产品化进行中

### 0.8.5 Cross-mod / 工具总线

- 服务端 `ToolRegistry`：命名工具、白名单、绑定/距离/冷却/参数校验；`tools.enabled` 可关。
- 内置 `nexus.look`；JEI **真适配** `nexus.jei.recipe`；农夫乐事 **真适配** `nexus.farmersdelight.recipe`（灶台锅/砧板）；可选软适配：`nexus.jade`、`nexus.xaeroworldmap`、`nexus.xaerominimap`、`nexus.create`；目标模组缺席时静默跳过。
- 绑定玩家 `/nexusmind tool`；模型可提议 `[[tool:id]]`。文档 [docs/TOOLS.md](docs/TOOLS.md)。不依赖 MCP。

## [0.8.0-rc.1] — 2026-12-11

### 0.8.4 Release Candidate

- 版本号改为 `0.8.0-rc.1`；`neoforge.mods.toml` 由 Gradle 注入。
- Gradle / Wrapper 可移植：去掉写死的本机 JDK 与本地 zip；官方 `gradle-8.10.2` 分发。
- 新增 RC / 商店文案与图标：`docs/RC_CHECKLIST.md`、`docs/STORE_PAGE.md`、`docs/store/`、`logo.png`。

### 0.8.3 Security & Data Validation

- 新增 [`docs/SECURITY_CHECKLIST.md`](docs/SECURITY_CHECKLIST.md)、[`docs/STORE_PRIVACY.md`](docs/STORE_PRIVACY.md)；中英 README 独立「隐私」小节。
- 非绑定玩家不可打开私密对话面板、不接收对话历史 JSON；关面板仅绑定写入者可改实体面板状态。
- `toSafeLogLine` 报告 `ttsKey`/`asrKey=set|empty`；动作包拒绝空/过长 action；`SecuritySuiteTest`。

### 路线图调整

- **0.8.5** 改为跨模组适配 / 工具总线；原「上架」后移为 **0.8.6**。MCP 仍留上架之后可选。

### 0.8.2 Stability & Compatibility

- 新增 [`docs/STABLE_CHECKLIST.md`](docs/STABLE_CHECKLIST.md)：模型/语音/长跑/存档/关键回归/多人边界手测表。
- 新增 `StabilitySuiteTest`：失败文案键、空云端 URL、legacy 人设映射、语音默认关、Key 日志脱敏、预算双 release、多人写入门。
- `ModelErrorMessages` / `BoundPlayerGate`：失败文案与绑定写入规则可单测。

### 0.8.1 Release Preparation

- 锁定首发版本矩阵：MC 1.21.1 / NeoForge 21.1.x / Java 21 / GeckoLib 4.9.x。
- 新增安装与配置指南、简要使用手册、第三方许可声明。
- 完善中英文 README：协议优先端点、可选语音、单人为主的多人边界、**不要求必须安装 Ollama**。
- 更新 `neoforge.mods.toml` 描述与作者元数据。

## [0.7.1] — 按键说话 UX

- PTT：按住录音、松开识别；对话面板打开时可用；HUD 进度与音量。
- 过短 / 超时 / 忙提示；`asrMaxSeconds` 可配（默认 8）。
- 双通道：识别文本进面板用户侧；回复文字 + 可选 TTS。

## [0.7.0] — 语音

- TTS：定稿台词后客户端 `/audio/speech`（WAV）+ 缓存；Windows 系统朗读兜底可关。
- ASR：麦克风 → `/audio/transcriptions` → 现有对话入口。
- `NpcSpeechPayload`（协议 v5）；TTS/ASR 默认关。

## [0.6.1] — 上下文与预算

- 分区字符预算、近轮钉住、快照分级。
- Episodic `S+R+T+C` 召回；事件触发 FactExtractor；按类型输出控量。

## [0.6.0] — 配置

- 伙伴面板人设选择 / 创建 / 编辑；内置只读另存副本。
- 协议优先模型端点；`player-model.json` 不进世界存档；UI Key 进入真实对话链。

## [0.5.0] — 关系

- 好感阶段影响距离、招呼与主动关心；互动冷却防刷满。

## [0.4.0] — 行为

- 跟随 / 停留 / 坐下 / 住所 / 闲逛 / 休息 / 警戒；物品栏与归还礼物。

## [0.3.0] — 人格

- 内置多套人设（现默认 **Aevira / 艾薇拉**，另有雪乃）；礼物与触摸反应分轨。

## [0.2.0] — 记忆

- 重要经历可查看；退出重进仍可召回。

## [0.1.x] — 底座

- 生成伙伴、对话路由、失败降级、世界事件入口。
