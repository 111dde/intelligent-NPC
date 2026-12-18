# 第三方许可声明

NexusMind（模组 ID `nexusmind`）本身以 **MIT** 许可发布，见仓库根目录 [LICENSE](../LICENSE)。

下列为运行或构建时依赖的主要第三方组件。上架 CurseForge / Modrinth 时请按商店要求附带摘要；完整许可证以各上游仓库为准。

| 组件 | 用途 | 许可（常见） | 说明 |
| --- | --- | --- | --- |
| [NeoForge](https://neoforged.net/) | 模组加载器 | LGPL（以官方为准） | 玩家需自行安装对应版本 |
| [Minecraft](https://www.minecraft.net/) | 游戏本体 | 专有 | Mojang / Microsoft |
| [GeckoLib](https://github.com/bernie-g/geckolib) | 实体动画与模型 | MIT | **必需依赖**；首发 `4.9.x`（NeoForge 1.21.1） |
| [JEI](https://github.com/mezz/JustEnoughItems) | 可选配方查询适配 | MIT | **可选**；未安装时 `nexus.jei.recipe` 不注册 |
| [Farmer's Delight](https://github.com/vectorwing/FarmersDelight) | 可选灶台锅/砧板配方查询 | MIT | **可选**；未安装时 `nexus.farmersdelight.recipe` 不注册 |
| JUnit 5 | 单元测试 | EPL 2.0 | 仅开发 / CI，不打进玩家运行时 jar |
| Gson | JSON（测试与部分配置） | Apache-2.0 | 构建/测试与运行时按 classpath 实际引入为准 |

## 运行时必需（玩家）

1. Minecraft 1.21.1  
2. NeoForge 21.1.x  
3. GeckoLib 4.9.x（NeoForge 1.21.1）  
4. 本模组 jar  

## 可选外部服务（玩家自备）

对话 / TTS / ASR 端点（如本机 Ollama、云厂商 OpenAI 兼容 API 等）**不是**本模组分发包的一部分。是否把内容发到远程，由玩家自己的配置决定。本模组**不捆绑**这些服务的客户端 SDK。

## 资源

实体贴图与几何动画资源随本模组分发，许可同本仓库 MIT，除非文件内另有声明。
