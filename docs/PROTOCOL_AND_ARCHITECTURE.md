# 客户端增强模组 · 网络协议与多版本架构开发手册

[返回首页](../README.md) · [玩家本地配置说明](CONFIGURATION_GUIDE.md) · [核心编解码源码](../common/src/main/java/ict/minesunshineone/kaleido/enhanced/wire/EnhancedWire.java)

本文档面向服务端插件与客户端开发者，说明 `KaleidoscopeClientEnhanced_Mod` 的自定义载荷通信协议、能力槽位协商机制、二进制包结构及覆盖 Minecraft `1.21–26.3`（共 17 个官方正式版、10 个产物 JAR）的四层架构设计。

## 1. 设计原则与向后兼容契约

- **零 Fabric API 依赖**：仅依赖 Fabric Loader 与 Sponge Mixin，所有网络收发直接挂接原版 `ClientCommonPacketListenerImpl` / `CustomPacketPayload` 与字节缓冲编解码，避免跨小版本等待外部 API 适配。
- **逐通道独立握手（无硬版本号锁死）**：服务端与客户端不比对插件/模组语义版本号；每类能力通过独立频道或 `offer/ACK` 激活，旧版客户端遇到未知频道时由原版协议层安全丢弃，不影响已有 HUD 与预测。
- **单向信任边界**：客户端仅渲染 HUD、平滑移动/碰撞预测或本地动画，最终移动合法性、伤害、方块交互与战利品结算均由服务端权威裁定；所有客户端解码器均强制执行长度上限、非负区间与 `Float.isFinite` 校验，遇到畸形帧立即原子丢弃。

## 2. 通道命名空间与通用握手

所有自定义载荷频道均位于固定命名空间 **`ict_kaleidoscope`** 下：

| 频道路径（`ict_kaleidoscope:<path>`） | 方向 | 载荷长度 | 用途与协商流程 |
| --- | --- | --- | --- |
| `client_enhanced_no_hud/v1` | 双向 | `0` 字节 | 服务端在玩家进服时**先发**该空包，探测客户端是否支持方块 HUD 开关选项；若玩家本地 `blockHudEnabled = false`，客户端在此频道回复 `0` 字节 ACK |
| `client_enhanced/v1` | 双向 | `0` 字节 | 服务端紧随其后发送通用增强握手空包；若玩家本地 `blockHudEnabled = true`，客户端在此频道回复 `0` 字节 ACK（热重载 `F3+T` 切换开关时可再次发送单包更新偏好） |
| `effect_sync/v1` | S → C | 变长（`<= 131072` B） | 按提供方 `sourceKey` 同步玩家当前生效的自定义状态效果列表（驱动右上角 24×24 图标与物品栏状态面板） |
| `block_hud/v1` | S → C | 变长（`<= 131072` B） | 服务端 `BlockHudService` 按 2-tick 射线检测推送准星方块卡片（空包或超时自动收起卡片；对未握手原版玩家零开销） |

## 3. 动态能力槽位协商（`capabilities/v1` 与 `cap/<slot>/v1`）

为保证客户端代码与具体下游插件名称完全解耦，移动、外观、形状、动画及高亮能力统一绑定到客户端预定义的**行为槽位**（`cap/<slot>/v1`）。

### 3.1 两种绑定方式

1. **直接发送至标准槽位频道**：服务端直接向 `ict_kaleidoscope:cap/<slot>/v1` 发送载荷。
2. **连接期别名声明（`ict_kaleidoscope:capabilities/v1`）**：服务端各扩展插件在 `META-INF/kaleidoscope/<PluginName>.channels` 中声明 `槽位=自定义频道路径`（ASCII 文本，每行一对，单包上限 `CapabilityBindings.MAX_BYTES = 4096` 字节）。客户端 `CapabilityBindings.accept(payload)` 校验通过后，在当前 Play 连接周期内将该自定义路径映射到对应槽位：
   - 仅接受客户端白名单内的已知槽位名；
   - 自定义路径必须匹配 `[a-z0-9_][a-z0-9_./-]{0,95}`，且**禁止**以 `cap/` 开头、包含 `..` 或 `//`；
   - 同一连接内不允许将同一路径重绑到不同槽位，也不允许将两个不同路径绑到同一槽位；断连时自动清空。

### 3.2 内置能力槽位与固定频道总表

| 标准频道 / 槽位（`ict_kaleidoscope:*`） | 载荷格式 | 对应客户端增强表现 |
| --- | --- | --- |
| `tundra_prediction/tracked_v1` | `Tracked`（21 B） | 寒带疾行摩擦系数移速预测（`EnhancedWire.tundraSpeed`）与细雪行走支撑 |
| `tropical_prediction/tracked_v1` | `Tracked`（21 B） | 热带疾行移速与灵魂疾行效率混合预测（`EnhancedWire.tropicalSpeed`） |
| `grass_stealth_render/tracked_v1` | `Tracked`（21 B） | 草丛隐匿半透明模型渲染 |
| `tipsy_prediction/tracked_v1` | `Tracked`（21 B） | 微醺视角平滑摇晃（`tipsyRoll`）与暖色暗角 |
| `numb_crosshair/self_v1` · `numb_tracked/v1` | `Tracked`（21 B） | 麻木准星圆周漂移（半径 `24px`）与受击表现 |
| `dream_motion/tracked_v1` | `Tracked`（21 B） | 梦境空气游动姿态与视角俯仰漂浮预测 |
| `ghost_prediction/self_v1` | `Tracked`（21 B） | 幽灵穿墙/悬浮本地预测（`SelfEffect` 弱引用绑定当前连接与本地实体） |
| `flatulence_self/v1` | 空包 / 脉冲 | 胀气本地后坐冲量表现 |
| `trash_can_seat/v1` | `Tracked`（21 B） | 垃圾桶藏身入座视角与模型隐藏适配 |
| `shaker_use/v1` | `ShakerUsePacket`（9 B） | 雪克杯摇制第一/第三人称手臂摆动与音效节拍 |
| `painting_wet_floor/v1` · `painting_shapes/v1` | 变长坐标/形态帧 | 湿滑告示牌与多格挂画自定义选框同步 |
| `cap/fluid/swim/v1` | `Tracked`（21 B） | 岩浆潜泳流体阻力预测与岩浆水下浓雾削减 |
| `cap/fluid/offer/v1` + `cap/fluid/walk/v1` | 空包协商 + `Tracked` | 水面行走流体顶面碰撞盒预测 |
| `cap/motion/offer/v1` + `cap/motion/inverted/v1` | 空包协商 + `Tracked` | 逆重力翻转物理、摄像机滚转、实体倒置渲染与骑乘载具转向同步 |
| `cap/motion/jumps/v1` | 大端 `i32`（4 B，`-1..255`） | 多段跳空中剩余段数状态机（`EnhancedWire.MultiJump`，`-1` 关闭） |
| `cap/motion/boat/v1` | 大端 `i32`（4 B，`-1..255`） | 船只驾驭加速倍率预测（`readAmplifier`） |
| `cap/appearance/uniform/v1` | 实体外观同步帧 | 厨师村民与僵尸村民职业服饰外观渲染 |
| `cap/shape/vessel/v1` | `1` 字节载体模式（`0/1/2`） | 玻璃酒杯载体碰撞箱切换（`0` 关闭、`1` 旧双层台阶、`2` 非遮挡铜格栅） |
| `cap/animation/dance/v1` | `Tracked`（21 B） | 欢舞肢体动画与可选 `ict_kaleidoscope:effects/dance_loop` 循环音乐 |
| `cap/highlight/containers/v1` | `TreasureSensePacket` | 寻宝感知方块坐标（`<= 256`）与容器实体（`<= 128`）线框透视高亮 |
| `cap/highlight/hostiles/v1` | 实体 ID 列表帧 | 敌意感知周围敌对生物高亮提示 |

## 4. 专项子协议：油流体预测与区块级精准碰撞箱

### 4.1 油流体移动预测（`OilMotion`）
- **握手**：服务端在通用增强握手完成后向 `ict_kaleidoscope:oil_motion/offer/v1` 发送 `0` 字节邀请，客户端在同频道回复 `0` 字节 ACK 后进入 `negotiated = true`。
- **实时接触帧（`ict_kaleidoscope:oil_motion/self/v1`）**：固定 **20 字节**大端序：`entityId (i32) + blockX (i32) + blockY (i32) + blockZ (i32) + fluidHeight (f32, (0..1])`；发送空包立即清空接触态。
- **租约防滞留**：每帧采样仅在 **4 tick 且 400 ms**（`LEASE_TICKS = 4`、`LEASE_NANOS = 400_000_000L`）内有效，过期或坐标不匹配立即失效，杜绝断连或跨格残留滑行。

### 4.2 按坐标同步方块轮廓与碰撞箱（`ShapeSections`）
- **握手**：`ict_kaleidoscope:shape/offer/v1` 空包双向确认。支持增量字典的客户端先发 `ict_kaleidoscope:shape/append/v1` 空包，再发原 ACK。服务端只在同一会话收到该能力声明和 ACK 后使用 `op=5`；未声明时继续用 `op=1`。
- **数据通道（`ict_kaleidoscope:shape/section/v1`）**：单帧上限 `MAX_BYTES`（字典单帧最多 `512` 项，每项最多 `16` 个轮廓盒 + `16` 个碰撞盒，盒坐标为大端 `i16`，单位 `1/256` 格，范围 `-256..512`；单连接最多缓存 `128` 个 `16×16×16` 区段，租期 **4 秒**）：
  - 空包（`0` 字节）：清空当前世界的字典与全部区段；
  - `op = 1`：全量替换形状字典（槽位 `0` 恒为空，每个定义绑定预期的原版载体 ID `minecraft:*`）；
  - `op = 2`：写入/替换单个 `16×16×16` 区段稀疏表；
  - `op = 3`：对既有区段应用局部坐标增量更新并续期；
  - `op = 4`：对单个已缓存区段续期；
  - `op = 5`：连续字典页，`u16` 起始 ID、`u16` 定义数，定义省略 ID，碰撞盒数量 `255` 表示复用轮廓。起始 ID `1` 重建，否则只允许在已有字典尾部追加，不清空区段或延长租期。每连接最多 `4096` 项；旧版整表仍为 `512` 项。
- **原子性与调试**：任何越界或载体不匹配的帧均原子拒收，绝不污染既有字典或延长租期；启动参数添加 `-Dkaleidoscope.shapeDebug=true` 可每 5 秒输出 `[shape]` 命中与拒收统计。

## 5. 核心二进制载荷编码规范（`EnhancedWire`）

所有数值均采用**网络大端序（Big-Endian）**，变长包总长度上限 `MAX_VARIABLE_PAYLOAD_BYTES = 131072`（128 KiB），UTF-8 字符串统一采用 `u16 字节长度 + UTF-8 字节`：

1. **`Tracked`（固定 21 字节）**：
   `entityId (i32) + uuidMostSigBits (i64) + uuidLeastSigBits (i64) + enabled (u8: 0 或 1)`。尾部字节非 `0/1` 或长度不等直接返回 `null`。
2. **`EffectSyncPacket`（`effect_sync/v1`）**：
   `version (u8 = 1) + sourceKey (utf8) + count (u16 <= 256)`，随后重复 `count` 次：
   `effectId (utf8) + amplifier (u8) + remainingTicks (i32 >= 0) + category (u8: 0 有益 / 1 中性 / 2 有害) + rgbColor (i32) + displayName (utf8)`；读完后若缓冲区仍有剩余字节则整包拒收。
3. **`BlockHudPacket`（`block_hud/v1`）**：
   `version (u8 = 1) + title (utf8) + accentColor (i32) + subtitle (utf8) + bottomCounter (utf8)`
   `+ itemCount (u16 <= 64) × [baseItemId (utf8) + itemModelId (utf8) + customModelData (i32) + tintColor (i32) + flags (u8: 0x01 附魔光效 | 0x02 紧凑网格) + count (i32) + label (utf8)]`
   `+ barCount (u16 <= 16) × [label (utf8) + progress (f32, 非有限数归零并钳制 0..1) + fillColor (i32) + valueText (utf8)]`
   `+ lineCount (u16 <= 32) × [text (utf8) + color (i32)]`。
4. **`ShakerUsePacket`（`shaker_use/v1`，固定 9 字节）**：
   `active (u8: 0 或 1) + ticksUsing (i32 >= 0) + maxTicks (i32 >= 0)`。
5. **`TreasureSensePacket`（`cap/highlight/containers/v1`）**：
   `version (u8 = 1) + blockCount (u16 <= 256) × [x (i32) + y (i32) + z (i32)] + entityCount (u16 <= 128) × [entityId (i32)]`。

## 6. 四层多版本源码架构与构建校验

仓库采用严格单向依赖的四层工程结构，一份协议与业务逻辑同时编译出 10 个独立版本 JAR：

```text
fabric-client-enhanced/
├── common/               纯 Java 21 零 MC 依赖层：EnhancedWire、CapabilityBindings、OilMotion、ShapeSections、EnhancedConfigData、数学与布局计算
├── core/                 跨版本共享客户端状态协调层（接口抽象、会话生命周期、HUD 纹理与排版缓存）
├── compat/               按渲染/网络代际拆分的中间适配层（如 1.21.1 vs 1.21.2+ 渲染管线、26.1+ 原生去混淆映射适配；jade-121/jade-1216/jade-26 为可选 Jade 集成层，仅通过 fabric.mod.json 的 jade entrypoint 在安装 Jade 时加载）
├── v1_21_1/ .. v26_3/    10 个薄 Mixin 终端模块：仅负责各自 MC 版本的 Mixin 注入点、fabric.mod.json 声明与参数转发
└── tools/verify_client_jars.py  产物字节码主版本号（1.21.x = Java 21 major 65；26.x = Java 25）、入口类与能力槽位静态校验脚本
```

### 常用构建与产物校验命令

```sh
# 一次性编译全部 10 个 MC 版本分支产物（输出至 build/libs/）
./gradlew buildAllClientJars

# 运行协议编解码单元测试与产物字节码/能力表校验
./gradlew test
python tools/verify_client_jars.py
```

## 7. 查看器扩展：`inspect/v1` 与 `catalog/v1`

两个扩展均以基础握手成功为前提。服务端分别在 `ict_kaleidoscope:inspect_offer/v1`、`ict_kaleidoscope:catalog_offer/v1` 发空邀请，支持该能力的客户端在同一频道回空包。均不需要客户端发送世界坐标、物品 NBT、权限或配方内容。

- `inspect/v1`：独立于 `block_hud/v1` 的短期身份记录。带目标坐标或交互实体 ID、来源、名称、图标、作物位、有效工具位、最低等级和破坏力。每条不超过 8192 字节，空包撤销。只在当前连接和瞄准位置一致时生效。持续更新的业务卡片不重置查看器的绘制确认；查看器停止绘制后，最多 250 ms 恢复独立卡片。客户端不修改方块注册表或全局黑名单。
- `catalog/v1`：大端序，每帧最多 24000 字节。`0` 开始事务，`1` 发送连续分片（Java UTF 分区键、原始长度、压缩长度、偏移、zlib 数据），`3` 删除键，`2` 原子提交。不允许同一事务内重复替换同一键或乱序拼接。分区键为 `items/<namespace>` 或 `recipes/<namespace>`。每个分区解压后最多 8 MiB，整个目录最多 512 段、压缩 24 MiB / 解压 48 MiB。未改变的分区沿用旧对象。断线清空，拒绝将上一连接的异步任务结果发布到新世界。
- `ClientGuide` 在后台解压，在客户端线程分批解析物品。JEI 和 REI 共享按物品 ID 建立的配方和用途索引，不以原版载体合并自定义物品。仅对本模组登记的物品做增删；不往原版全局物品表注册伪物品。创造搜索只接受带匹配 `craftengine:id` 的可用物品栈。

### 可选查看器的所有权

客户端按每次连接单独维护目录。`ViewerItems` 只记录自己插入的条目；仅配方变更时不重新登记未改变的物品。若存在兼容的 CE Bridge 目录，`ViewerHooks.changed()` 开始时先撤回交集，等对方的刷新结束后再接管对方不再提供的条目。反射仅在目录事件与目录提交时访问公开成员，不在每次 HUD 绘制、每次物品查询或每个 tick 轮询。展示用的第三方物品表示不会替代服务端授权的创造物品数据。

配方去重限制在原生 `ce/` 分类，按照类型、完整配方 ID 与输出物品 ID 三者共同判定。JEI 和 REI 共用一份实时双向索引，输入、工具、容器、液体与工作站图标均参与用途查询，主产物和副产物参与结果查询。支持 `@来源名` 和 `@命名空间 关键词` 搜索，模板物品的身份由服务端数据确认。
