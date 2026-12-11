# 商店页 · 隐私说明（草稿）

供 CurseForge / Modrinth 在 **0.8.6** 上架时直接粘贴或微调。与 README「隐私」小节保持一致。

---

## 中文

**隐私（NexusMind / ollamanpc）**

API Key 与端点偏好只保存在本机安装目录（例如 `config/ollamanpc/player-model.json`）或环境变量中，**不会写入 Minecraft 世界存档**，也不会出现在常规游戏日志里。

对话与可选语音（TTS/ASR）是否离开本机，完全取决于你配置的服务地址：填本机端点（如 Ollama）则内容留在本机；填远程 OpenAI 兼容服务则会发往该地址，并遵循该服务自己的隐私政策。语音功能默认关闭。

记忆、好感与对话历史保存在世界存档，由**服务端**管理。局域网 / 专用服上，每个世界只有一位伙伴；仅**绑定玩家**可修改记忆与人设，其他人最多看见世界里的气泡。

本模组不捆绑任何云厂商 SDK；不要求必须安装 Ollama。

---

## English

**Privacy (NexusMind / ollamanpc)**

API keys and endpoint preferences stay on this machine’s install folder (e.g. `config/ollamanpc/player-model.json`) or in environment variables. They are **never written into a Minecraft world save** and do not appear in normal game logs.

Whether dialogue or optional TTS/ASR leaves your machine depends only on the URLs you configure: a local endpoint (such as Ollama) keeps content on-device; a remote OpenAI-compatible endpoint sends traffic there under that provider’s own privacy policy. Voice features are off by default.

Memories, affinity, and chat history live in the world save and are **server-authoritative**. On LAN / dedicated servers there is one companion per world; only the **bound player** may change memory or persona. Others may see in-world speech bubbles at most.

This mod does not bundle any cloud-vendor SDK and does not require Ollama.
