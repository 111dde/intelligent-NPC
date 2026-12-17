# CurseForge / Modrinth 页面文案（0.8.4 RC 草稿）

上架正式发布在 **0.8.6**；本页供 RC 预填商店草稿。隐私段全文见 [STORE_PRIVACY.md](STORE_PRIVACY.md)。

---

## 标题

**NexusMind** — AI Living Companion（NeoForge）

## 一句话

Minecraft 里的大模型伙伴：记得你、跟着你，人设由模组注入；对话协议优先，**不要求 Ollama**。

## 摘要（短）

NexusMind（模组 ID `nexusmind`）在 NeoForge 1.21.1 提供一位可对话的 AI 伙伴（默认 Aevira / 艾薇拉）。记忆、好感、跟随与避险开箱可用；大模型端点可选；TTS/ASR 默认关。每个世界只有一位伙伴，首发以单人为主。

## 正文（中文）

**需要**

- Minecraft **1.21.1**
- NeoForge **21.1.x**
- GeckoLib **4.9.x**
- Java **21**（仅运行游戏本身时由启动器处理）

**能做什么**

- 进世界生成伙伴；跟随 / 停留 / 召回 / 坐下 / 住所  
- 对话面板 + 近距离聊天；模型失败时人设短句降级  
- 重要记忆可查看；好感阶段影响行为  
- 可选 OpenAI 兼容（或 Ollama 原生）对话端点；可选 TTS/ASR  

**不做 / 边界**

- 不替你打完生存；不口型同步；不主打多人「每人一位」  
- 局域网可装：非绑定玩家最多看见气泡，不能改记忆/人设  

**配置提示**

- Key 与端点在安装目录 `config/nexusmind/`，**不进世界存档**  
- 无端点也能玩跟随与互动  

**许可证：** MIT  

---

## Summary (English)

**Requires:** MC 1.21.1 · NeoForge 21.1.x · GeckoLib 4.9.x  

NexusMind (`nexusmind`) adds one AI companion per world (default **Aevira**). Memory, affinity, follow, and safety work without a model. Dialogue is protocol-first (OpenAI-compatible; Ollama optional — **not required**). Optional TTS/ASR (off by default). Single-player first; on LAN only the bound player may change memory/persona.

API keys stay in the install config folder, never in world saves. MIT license.

---

## 分类建议

- Adventure / Technology / Utility  
- 标签：`ai`, `npc`, `companion`, `neoforge`

## 依赖声明（商店勾选）

- NeoForge（required）  
- GeckoLib（required）  
- Minecraft 1.21.1  

## 版本号

- RC jar：`0.8.0-rc.1`（见 `build/libs/nexusmind-0.8.0-rc.1.jar`）  
- 正式版号在 0.8.6 再定（可去掉 `-rc`）
