<p align="center">
  <img src="docs/assets/banner.jpg" alt="Kaleidoscope Client Enhanced" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/actions/workflows/ci-release.yml"><img src="https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/actions/workflows/ci-release.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/releases"><img src="https://img.shields.io/github/v/release/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod?logo=github&label=Release&color=1bd96a" alt="Release" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/releases"><img src="https://img.shields.io/github/downloads/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/total?logo=github&label=Downloads&color=6366f1" alt="Downloads" /></a>
  <img src="https://img.shields.io/badge/Minecraft-1.21%E2%80%9326.3-orange" alt="Minecraft 1.21-26.3" />
  <img src="https://img.shields.io/badge/Fabric-No%20Fabric%20API-4c8bf5" alt="Fabric No Fabric API" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License" /></a>
  <a href="https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info"><img src="https://img.shields.io/badge/QQ%20%E4%BA%A4%E6%B5%81%E7%BE%A4-713747443-12B7F5?logo=tencentqq&logoColor=white" alt="QQ 交流群 713747443" /></a>
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod/releases"><img src="https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD%E5%8F%91%E5%B8%83%E7%89%88-2563eb?style=flat" alt="下载发布版" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin"><img src="https://img.shields.io/badge/%E6%A0%B8%E5%BF%83%E6%9C%8D%E5%8A%A1%E7%AB%AF%E6%A1%86%E6%9E%B6-64748b?style=flat" alt="核心服务端框架" /></a>
  <a href="https://www.minebbs.com/resources/kaleidoscope-client-enhanced-craftengine-fabric.19367/"><img src="https://img.shields.io/badge/MineBBS-64748b?style=flat" alt="MineBBS" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/MIT%20License-64748b?style=flat" alt="MIT License" /></a>
</p>

---

面向全系列 Kaleidoscope CraftEngine 服务端插件的**单 JAR 统一 Fabric 客户端增强模组**。即插即用、**无需安装 Fabric API**，直接替代早期拆分的旧版配套模组（已在 `fabric.mod.json` 使用 `breaks` 阻止与旧预测模组混装，请先移除旧版）。

## 服务端配套与依赖

| 依赖项 | 运行侧 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [Fabric Loader](https://fabricmc.net/) | 客户端（**必需**） | 见下方版本表 | **无需安装 Fabric API**，纯 Mixin + 轻量协议实现 |
| [Jade](https://modrinth.com/mod/jade) | 客户端（可选） | 对应 MC 版本的 Fabric 版（Jade 本体需要 Fabric API） | 安装后把注视方块 HUD 卡片内容并入 Jade 悬浮提示，可在 `blockHudUseJade` 切回悬浮卡片；未安装时自动使用悬浮卡片 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | 服务端（**必需**） | `v26.12.12+`（无需与客户端同小版本，见下方说明） | 森罗物语厨房核心插件，提供客户端通信与同步协议 |
| 森罗物语系列附属插件 | 服务端（按需） | [烟火](https://github.com/KaleidoscopePluginStudio/KaleidoscopeGrilling_Plugin) / [酒馆](https://github.com/KaleidoscopePluginStudio/KaleidoscopeTavern_Plugin) / [世界名酒](https://github.com/KaleidoscopePluginStudio/KaleidoscopeWorldLiquor_Plugin) / [中华美食](https://github.com/KaleidoscopePluginStudio/KaleidoscopeChineseFood_Plugin) / [下界](https://github.com/KaleidoscopePluginStudio/KaleidoscopeNether_Plugin) / [末地](https://github.com/KaleidoscopePluginStudio/KaleidoscopeEnd_Plugin) 等全系列插件 | 按服务端已安装模块自动启用对应 HUD 与客户端特效 |

## 客户端与服务端版本兼容性

本模组采用**逐通道独立协商**设计，**服务端插件每次更新时，服主无需强制所有玩家同步更换客户端模组**：

- **无硬版本号锁死**：服务端与客户端之间不会校对插件版本号与模组版本号是否一致，不会因小版本不同而踢人、报错或断连。
- **可选安装、支持同服混装**：同一台 `v26.12.12+` 服务端可同时接入原版客户端（不装模组）、旧版增强模组与新版增强模组。新版本服务端新增的独立预测通道走 `offer/ACK` 协商，旧版客户端未识别时会安全忽略，不影响已有的状态效果 HUD、方块注视卡片及其他特效。
- **按需发版策略**：客户端模组仅在客户端代码、资源、构建配置或支持的 Minecraft 版本发生变化时发布新版本；服务端插件的常规玩法更新或修复不再空升客户端版本号。

### 何时需要让玩家更新客户端模组？

仅在以下 3 种情况下需要通知玩家替换客户端 JAR：
1. **服务器升级了 Minecraft 版本**（需替换为对应 MC 版本的客户端 JAR）；
2. **需要启用新版本客户端新增的某项客户端能力**（见下表）；
3. **更新日志明确标注修复了客户端渲染或预测问题**。

### 历史版本协议里程碑（`v26.12.12+` 互通）

| 客户端版本 | 相对上一版本的客户端变化 | 与服务端兼容说明 |
| --- | --- | --- |
| `v26.12.12` | 能力协商协议基准版（`cap/*/v1` + `capabilities/v1`、状态效果 HUD、方块注视卡片、全系列基础特效） | 可正常连接 `v26.12.12+` 全部新版本服务端 |
| `v26.12.14` | 增量新增油流体移动预测（`oil/offer/v1` + `oil/self/v1`） | 兼容 `v26.12.12+` 服务端；旧端连新服仅不启用油流体预测 |
| `v26.12.15` | 仅同步版本号，**无客户端代码改动** | 与 `v26.12.14` 功能完全一致，无需更新 |
| `v26.12.16` | 增量新增按坐标同步精准方块选框/碰撞箱预测（`shape/offer/v1` + `shape/section/v1`） | 兼容 `v26.12.12+` 服务端；旧端连新服保留原版载体选框 |
| `v26.12.17` | 同版本修订：修正已授权的非整格屏障将玩家推出人字梯的问题 | 需配合更新后的酒馆插件；已安装早期 `v26.12.17` 的玩家请重新下载对应 MC 版本的 JAR |
| `v26.12.20` | 补齐逆重力骑乘载具视角转向同步并收紧协议解码长度/有限数校验 | 协议格式完全向后兼容 `v26.12.12+` 服务端 |

## 支持版本与产物

单条命令即可构建全部 **10 个**独立客户端 JAR（输出至 `build/libs/`），无缝覆盖 Minecraft **`1.21`–`26.3` 全部 17 个官方正式版**：

| 覆盖 Minecraft 正式版 | `fabric.mod.json` 范围 | 产物文件名 | 字节码 / Java 要求 | Fabric Loader |
| --- | --- | --- | --- | --- |
| `1.21`、`1.21.1` | `>=1.21 <=1.21.1` | `KaleidoscopeClientEnhanced-<version>+mc1.21.1.jar` | Java 21 (`major 65`) | `>=0.16.0` |
| `1.21.2`、`1.21.3` | `>=1.21.2 <=1.21.3` | `KaleidoscopeClientEnhanced-<version>+mc1.21.3.jar` | Java 21 (`major 65`) | `>=0.16.7` |
| `1.21.4` | `1.21.4` | `KaleidoscopeClientEnhanced-<version>+mc1.21.4.jar` | Java 21 (`major 65`) | `>=0.16.14` |
| `1.21.5` | `1.21.5` | `KaleidoscopeClientEnhanced-<version>+mc1.21.5.jar` | Java 21 (`major 65`) | `>=0.16.10` |
| `1.21.6`、`1.21.7`、`1.21.8` | `>=1.21.6 <=1.21.8` | `KaleidoscopeClientEnhanced-<version>+mc1.21.8.jar` | Java 21 (`major 65`) | `>=0.16.14` |
| `1.21.9`、`1.21.10` | `>=1.21.9 <=1.21.10` | `KaleidoscopeClientEnhanced-<version>+mc1.21.10.jar` | Java 21 (`major 65`) | `>=0.17.2` |
| `1.21.11` | `1.21.11` | `KaleidoscopeClientEnhanced-<version>+mc1.21.11.jar` | Java 21 (`major 65`) | `>=0.18.4` |
| `26.1`、`26.1.1`、`26.1.2` | `~26.1` | `KaleidoscopeClientEnhanced-<version>+mc26.1.jar` | Java 25（去混淆原生映射） | `>=0.18.5` |
| `26.2` | `~26.2` | `KaleidoscopeClientEnhanced-<version>+mc26.2.jar` | Java 25（去混淆原生映射） | `>=0.19.0` |
| `26.3` | `26.3` | `KaleidoscopeClientEnhanced-<version>+mc26.3.jar` | Java 25（去混淆原生映射） | `>=0.19.3` |

## 核心功能一览

- **原版风格状态效果 HUD 与物品栏面板**（`ict_kaleidoscope:effect_sync/v1`）：右上角 24×24 原版风格 MobEffect 图标 HUD（正/中/负面边框与剩余时间闪烁），并在物品栏内统一展示全系列 **58 种**状态效果（含完整中英文本地化名称与旧键回退）。
- **截图风格注视方块 HUD 卡片**（`ict_kaleidoscope:block_hud/v1`）：注视厨具、酿造桶、酒柜、烧烤架等交互方块时渲染精美信息卡片，支持物品/精灵图标、自定义模型、附魔光效、紧凑网格、进度条与底部计数栏。安装 Jade 时可将卡片内容按 Jade 提示的方式并入（默认启用，`blockHudUseJade` 可切回悬浮卡片）；Jade 未显示该目标时自动回退悬浮卡片，与 Jade 已有内容重复的行会折叠。
- **酒馆微醺（Tipsy）视觉体验**：还原上游微醺镜头摇晃倾斜（可调倍率）与可开关的暖色微醺暗角（可调强度）。
- **全系列上游客户端特效整合**：涵盖移动物理预测（冻原/热带行者、岩浆潜泳去雾、多段跳、逆重力、幽灵、船长碰撞、梦境漂浮、航海大师、胀气、草丛潜行）及视觉交互（烫手食物角标、厨师外观、摇酒器/榨油机/交替烤串动画与音效、麻痹准星、寻宝透视、敌意探测、玻璃酒具与画作形状连接）。

## 物品、配方和注视提示

- **JEI 或 REI**：另装与你的 Fabric / Minecraft 匹配的查看器及其正常依赖。打开物品栏后，用查看器的“配方 / 用途”键（通常为 R / U）查服务器工作站。工作站图标、备选食材、顺序、容器、液体量和概率产物来自服务端。此集成只展示配方，不负责自动投料或绕过解锁条件。
- **创造物品栏**：在原版搜索页点击右侧 `»` 切换来源；可输入 `@来源名`、`@命名空间 关键词`、完整物品 ID 或本地化名称。切回“全部”或清空搜索恢复原版结果，`#标签` 保持原版行为。
- **Jade 或 WTHIT**：可选。显示服务端确认的目标名称、图标、来源、工具和业务状态。查看器隐藏时会回退独立卡片；第三方框架自行绘制的普通提示不会被全局关闭。不要同时安装两个互相冲突的查看器。
- **配套服务端**：旧版服务端可继续使用已有 HUD，但没有新的目录。服务器需要授予相应的配方浏览权限。该模组不包含查看器、Fabric API 或其他客户端桥接模组；未安装查看器仍可使用独立卡片和创造分类。各游戏版本可用的第三方查看器以对应作者发布的 Fabric 版本为准。

### 已有 CE Bridge 的服务器

不用修改 Bridge 配置。仅检测到 `cebridge` 模组不代表目录已启用。它实际发布目录后，只有标识相同的物品和 **类型、ID、产物均匹配** 的 CE 原生配方让给它展示。服务器工作站继续由本模组提供。第三方目录清空后自动恢复，不修改对方的物品注册表、权限、网络频道或 HUD 开关。若对方版本没有兼容的公开目录接口，将回退本模组的目录。

第三方查看器版本限制独立于本模组支持的 MC 版本；没有对应 Fabric 发行版时，安装本模组不会额外提供该查看器。发布校验除了验证原版引用，还会运行 `python .github/scripts/viewer_bytecode.py`，核对构建时锁定的可选 API 和 JEI 注入点。

## 服务端能力协商

移动、外观、形状、动画及高亮使用 `ict_kaleidoscope:cap/<能力>/v1`，也允许服务端在登录后先发送 `ict_kaleidoscope:capabilities/v1`。每个提供方单独发送 ASCII `能力=通道路径` 表（一行一项，最多 4096 字节），映射仅在当前连接有效。仅接受客户端已实现的能力及同命名空间的路径。常规 HUD 和握手不需要这张表。

- 支持自动协商的服务端无需手工配置；旧服可由服主提供 `config/kaleidoscope_channels.properties`，重新连接后生效。
- 效果名称和图标优先读取当前资源包；`ict_kaleidoscope:effects/dance_loop` 提供循环音效，缺失时跳过播放，不影响动画。
- 新增扩展时请同步更新服务端能力表和 `PayloadContract`，不要在客户端按插件名称分支。

### 按坐标同步方块形状

完成通用握手后，客户端对 `ict_kaleidoscope:shape/offer/v1` 的空包邀请先发送 `ict_kaleidoscope:shape/append/v1` 空包声明支持增量字典，再在原频道回复空包。旧服仍可使用原整表，新服只追加新遇到的形状，每帧最多 512 项，累计最多 4096 项。`ict_kaleidoscope:shape/section/v1` 接收形状字典、区段替换、增量和续期；空包清除字典与位置。每个定义分别提供轮廓和碰撞（各最多 16 盒），盒坐标为大端有符号 `i16`，以 1/256 格为单位，范围 `-256..512`。跨格形状保留原始尺寸，不扩大原版射线搜索范围。

仅当前连接、世界、授权坐标和原版载体名都匹配时生效，优先使用该坐标的精确形状，未收到时回退到旧版画作和杯具规则。最多缓存 128 个区段，租期 4 秒；重生或切换世界时清除位置，断开时清除整个会话。

排查时可添加 JVM 参数 `-Dkaleidoscope.shapeDebug=true`，在日志中检索 `[shape]`。`offer acknowledged` 表示客户端已发出 ACK；后续每 5 秒按活动情况汇总收包、拒收、有效区段、轮廓与碰撞命中以及载体不匹配次数。只收到字典或区段不代表已经命中形状。

## 客户端配置与协议文档

- **玩家配置手册**：[全部 13 个字段、默认值、配置示例和错误处理](docs/CONFIGURATION_GUIDE.md)
- **开发者协议与架构手册**：[通信通道协议、能力协商、二进制载荷布局与四层多版本架构](docs/PROTOCOL_AND_ARCHITECTURE.md)

配置文件位于游戏目录 **`config/kaleidoscope_client_enhanced.json`**（首次启动自动生成，游戏内按 `F3+T` 重载资源时支持热重载）。仅首次缺失时创建文件，读取失败不会改写原文件，热重载失败时保留上一份有效配置。

<details>
<summary>展开查看默认 JSON 配置与完整字段说明</summary>

```json
{
  "vanillaTopRightEffectHud": true,
  "inventoryEffectPanelEnabled": true,
  "blockHudEnabled": true,
  "blockHudUseJade": true,
  "blockHudUseWthit": true,
  "catalogEnabled": true,
  "creativeCatalogEnabled": true,
  "blockHudBottomCounter": true,
  "blockHudOffsetX": 0,
  "blockHudOffsetY": 0,
  "tipsyRollMultiplier": 1.0,
  "tipsyVignetteEnabled": true,
  "tipsyVignetteStrength": 1.0,
  "hotFoodBadgeEnabled": true,
  "ohhYeYeMusicEnabled": true,
  "treasureSenseXrayEnabled": true
}
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `vanillaTopRightEffectHud` | `true` | 是否启用右上角原版风格 24×24 状态效果 HUD |
| `inventoryEffectPanelEnabled` | `true` | 是否在物品栏状态效果面板中合并展示自定义效果（方便与第三方状态栏模组兼容） |
| `blockHudEnabled` | `true` | 是否启用注视方块 HUD 信息卡片 |
| `blockHudUseJade` | `true` | 安装 Jade 时优先把方块 HUD 内容并入 Jade 提示（方块与家具 `interaction` 实体）；Jade 未显示该目标时自动回退本模组悬浮卡片。若关闭也可由 WTHIT 接管 |
| `blockHudUseWthit` | `true` | 允许把已确认目标的信息并入 WTHIT。双查看器环境优先 Jade，两个开关都关闭时仅由本模组绘制业务卡片 |
| `catalogEnabled` | `true` | 接收当前服务器为此玩家授权的物品和配方。改动后重新连接服务器，不影响方块 HUD |
| `creativeCatalogEnabled` | `true` | 创造模式物品栏的搜索结果及分类按钮。关闭后不影响 JEI / REI |
| `blockHudBottomCounter` | `true` | 是否显示方块 HUD 底部计数栏（Jade 模式下作为最后一行文本） |
| `blockHudOffsetX` | `0` | 方块 HUD 水平像素偏移（范围 `-400`–`400`，方便与 Jade / WTHIT / AppleSkin 避让） |
| `blockHudOffsetY` | `0` | 方块 HUD 垂直像素偏移（范围 `-300`–`300`） |
| `tipsyRollMultiplier` | `1.0` | 微醺镜头摇晃倍率（范围 `0.0`–`3.0`，`0` 关闭） |
| `tipsyVignetteEnabled` | `true` | 是否启用微醺暖色暗角 |
| `tipsyVignetteStrength` | `1.0` | 微醺暖色暗角强度（范围 `0.0`–`2.0`） |
| `hotFoodBadgeEnabled` | `true` | 是否显示烫手食物物品角标 |
| `ohhYeYeMusicEnabled` | `true` | 是否启用哦耶耶客户端音乐效果 |
| `treasureSenseXrayEnabled` | `true` | 是否启用寻宝感应方块/实体透视高亮 |

</details>

## 分层源码架构

项目采用 **`common` + `core` + `compat` + 极薄版本目录** 的四层架构，消除跨版本重复代码、提升维护效率与生态兼容性：

- `common/`：纯 Java 21 通信协议编解码、数学公式、配置持久化、效果字典与离线契约单测（零 MC/Fabric 依赖）。
- `core/`：全部 10 个 MC 版本共享的核心状态机、零拷贝 NBT 缓存、布局缓存、物理预测与通用 Mixin。
- `compat/`：按 Mojang API 世代划分的共享适配层（`id-resloc`/`id-ident`、`gui-121`/`gui-26`、`cpl-gui`/`cpl-hud`、各 RenderState 与现代 Mixin 分层），全量使用 MixinExtras（零 `@Redirect`）；`jade-121`/`jade-1216`/`jade-26` 是可选 Jade 集成的三套 API 世代薄适配层。
- `v1_21_1/`–`v26_3/`：仅保留对应 MC 版本的 `McCompat`/`GuiCompat` 薄垫片、少量版本特有 Mixin 与 `fabric.mod.json` / `mixins.json`。

## 一键构建

需要 **JDK 25**（`1.21.x` 子模块通过 `--release 21` 编译输出 Java 21 字节码，`26.1`–`26.3` 子模块编译为 Java 25；Windows 使用 `gradlew.bat`）：

```sh
./gradlew buildAllClientJars
```

构建会验证 `:common` 契约以及 26.3 原生数据包编解码，并同步 10 个 JAR 到 `build/libs/`。离线手动指定编译类路径时，按目标分别使用 `-PtundraClientClasspathFile_v26_1=...`、`_v26_2`、`_v26_3`，并传入 `-PtundraClientMixinJar=...`。无后缀的旧参数只作用于 26.3。CI 统一使用 Loom。

```sh
python .github/scripts/verify_client_jars.py --strict --download
```

以上命令按固定哈希获取缺少的 Mojang 客户端和 Fabric Intermediary 映射，再检查全部 17 个正式版的类、成员、Mixin 目标及注入点。缓存齐全后可省略 `--download`。静态验证不替代游戏内实测。发布必须有对应的远端标签且与构建提交一致，不覆盖已有 Release。

## 版权与开源协议

- **开发与维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **核心服务端仓库**：[KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin)
- **开源协议**：本项目以 [MIT License](LICENSE) 开源发布。
