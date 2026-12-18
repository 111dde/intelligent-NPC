# 工具总线（0.8.5）

跨模组交互靠**服务端命名工具注册**，不是 MCP。MCP / 外接大脑若以后做，只作为「谁来点工具」的前端，挂在同一条总线上。

## 默认行为

- 未装其它模组时，主体验与 0.8.4 相同：跟随、对话、记忆都还在。
- 内置示例工具：`nexus.look`（环顾四周）。
- 可选适配（目标模组在才注册，缺席静默跳过，**不**硬依赖对方 jar）：

  | 工具 id | 检测的 mod id | 深度 | 说明 |
  |---------|---------------|------|------|
  | `nexus.jei.recipe` | `jei` | **真适配** | 按 `item=` 查合成/熔炼/高炉/烟熏；可省略参数用手持主手物品 |
  | `nexus.farmersdelight.recipe` | `farmersdelight` | **真适配** | 查灶台锅烹饪与砧板切割；可按产物或砧板原料匹配 |
  | `nexus.jade` | `jade` | 软 | 玉 / Jade 在场提示（真适配暂缓） |
  | `nexus.xaeroworldmap` | `xaeroworldmap` | 软 | Xaero's World Map 在场提示 |
  | `nexus.xaerominimap` | `xaerominimap` 或 `xaerominimapfair` | 软 | Xaero's MiniMap（含公平版）在场提示 |
  | `nexus.create` | `create` | 软 | 机械动力 Create 在场提示 |

  真适配示例：

  ```text
  /nexusmind tool nexus.jei.recipe item=minecraft:stick
  /nexusmind tool nexus.farmersdelight.recipe item=farmersdelight:cabbage
  [[tool:nexus.farmersdelight.recipe item=farmersdelight:tomato_sauce]]
  ```

  服务端用 `RecipeManager`（JEI 用原版合成/熔炼类型；农夫乐事用 `farmersdelight:cooking` / `cutting`）。缺对应模组时静默不注册。Jade 真适配暂缓。
- 关闭：世界配置 `tools.enabled = false`。关掉后提示词不带工具段，指令也会拒绝执行。

## 谁可以跑

绑定玩家，距她 10 格内，非旁观。服务端校验：开关、白名单、距离、绑定、冷却、参数。模型只能**提议**，不能直接改世界。

绑定玩家可用：

```text
/nexusmind tool list
/nexusmind tool nexus.look
```

非法参数、非绑定、过远会返回可读原因；文字对话照常。

模型若写出 `[[tool:nexus.look]]`，服务端剥掉标记后再播报台词，并单独执行工具。

## 其它模组怎么接

在自己的模组里监听 NeoForge 游戏总线事件 `com.example.nexusmind.tools.RegisterCompanionToolsEvent`，调用 `event.register(tool)`。

实现 `CompanionTool`：

- `id()`：`[a-z0-9_.-]{1,64}`
- `available()`：缺依赖时返回 `false`（注册阶段会跳过）
- `allowedArgs()`：空集合表示禁止任何参数
- `execute(...)`：只在门禁通过后调用

不要把 Key、完整对话原文写进工具日志。

## 资源包

工具总线适配的是**其它模组是否在场**，与资源包正交：

- 装上述玩法模组时，它们自己的资源包 / 材质包仍可正常使用；本模组不会改写对方资源。
- NexusMind 自身外观（`assets/nexusmind/` 下贴图、语言、geo/动画 JSON 等）可被客户端资源包按同路径覆盖。
- 资源包**不能**代替模组 jar：没有 JEI/Create 等 jar 时，对应可选工具不会注册。

## 开发环境实测记录（runClient + run/mods）

环境：`run/mods` 含 JEI、Jade、农夫乐事、Xaero 地图/小地图、Create 等。日期：2026-12-18。

| # | 项 | 结果 | 备注 |
|---|----|------|------|
| 1 | `/nexusmind tool list` | 通过 | 当时列出 `nexus.look`、`nexus.jei.recipe`、软适配等；农夫乐事真适配后应为 `nexus.farmersdelight.recipe`（不再是软提示 id） |
| 2 | `nexus.jei.recipe item=minecraft:stick` | 通过 | 竹子合成 1×木棍；木板合成 4×木棍（多木板变体） |
| 3 | `item=minecraft:iron_ingot` | 通过 | 铁粒合成；深层铁矿石熔炼 |
| 4 | `item=minecraft:bread` | 通过 | 小麦合成；另检出 `farmersdelight:wheat_dough`、`create:dough` 熔炼路径（RecipeManager 已吃到模组配方） |
| 5 | 对话 `[[tool:nexus.jei.recipe item=minecraft:stick]]` | 部分 | 面板可见标记；艾薇拉有相关回复（「造根棍子？」）。配方正文以命令路径「工具完成」为准已验证 |
| 6 | 无效物品 `minecraft:not_a_real_item_xyz` | 未完全确认 | 截图见对该字符串的交互；建议再用 `/nexusmind tool nexus.jei.recipe item=minecraft:not_a_real_item_xyz` 确认拒绝文案 |
| 7 | 软适配在场 | 通过 | list 中 Jade / 农夫乐事 / Xaero×2 / Create 均已出现 |
| 8 | 回归：礼物好感 | 通过 | `[礼物 面包] 好感度 +0.5` 仍正常 |

## 安全边界

- 工具在**服务端**跑；客户端不能直接执行。
- 非绑定玩家不能跑工具（与记忆/人设同一绑定规则）。
- 未知工具、多余参数一律拒绝。
- 文档与日志不把 MCP 写成必选项。
