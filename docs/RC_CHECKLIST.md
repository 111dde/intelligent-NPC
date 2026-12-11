# 0.8.4 Release Candidate 清单

**版本：** `0.8.0-rc.1`  
**矩阵：** MC 1.21.1 · NeoForge 21.1.x · Java 21 · GeckoLib 4.9.x  

填写：日期 ________　测试人 ________　jar ________

---

## A. 可移植构建

| # | 项 | 期望 | 结果 |
| --- | --- | --- | --- |
| A1 | 仓库无写死本机 JDK/Gradle 路径 | `gradle.properties` 可共享；本机覆盖见 `gradle.properties.local.example` | [ ] |
| A2 | Wrapper | `distributionUrl` 为官方 `gradle-8.10.2-bin.zip` | [ ] |
| A3 | `.\gradlew.bat build`（或 `./gradlew build`） | 产出 `build/libs/ollamanpc-0.8.0-rc.1.jar` | [ ] |
| A4 | `.\gradlew.bat test` | 全绿 | [ ] |

---

## B. 干净实例安装

| # | 项 | 期望 | 结果 |
| --- | --- | --- | --- |
| B1 | 全新实例只装 NeoForge 1.21.1 + GeckoLib 4.9.x + RC jar | 能进标题画面与世界 | [ ] |
| B2 | 首次进世界 | 生成她；欢迎提示 | [ ] |
| B3 | 无模型端点 | 跟随可用；对话 canned + 可读原因 | [ ] |
| B4 | 有兼容端点（可选） | 短回复；人设仍由模组注入 | [ ] |
| B5 | 第 5 节冒烟 | Memory / 人设切换 / 跟随停留 / 礼物 / 面板模型 各点一次 | [ ] |

---

## C. 旧存档（若有）

| # | 项 | 期望 | 结果 |
| --- | --- | --- | --- |
| C1 | 旧世界加载 | 不崩；`frasnow`→艾薇拉 | [ ] |
| C2 | 记忆/好感仍在 | 抽查一条 | [ ] |

---

## D. 商店素材

| # | 项 | 期望 | 结果 |
| --- | --- | --- | --- |
| D1 | 图标 | `docs/store/nexusmind-icon.png`；模组 `logo.png` | [ ] |
| D2 | 文案 | [STORE_PAGE.md](STORE_PAGE.md) + [STORE_PRIVACY.md](STORE_PRIVACY.md) | [ ] |
| D3 | 截图 ≥3 | 见 [store/README.md](store/README.md)；缺则记「待补」不挡 RC 构建门禁 | [ ] |
| D4 | 短演示 | 可选；待补可接受 | [ ] |

---

## 结论

- [ ] A 全绿（可移植构建门禁）  
- [ ] B1–B3 通过（干净实例最低验收）  
- [ ] 文案与图标齐备；截图可标注待补  

**0.8.4 门禁：** A + B1–B3 + D1–D2；B4–B5 / C / D3–D4 尽量做，缺口写入 Plan「已落地」说明。
