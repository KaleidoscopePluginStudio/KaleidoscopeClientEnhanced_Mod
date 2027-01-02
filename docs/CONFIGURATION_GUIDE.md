# 客户端增强 · 配置说明

[返回首页](../README.md) · [网络协议与多版本架构开发手册](PROTOCOL_AND_ARCHITECTURE.md) · [配置读取与范围校验](../common/src/main/java/ict/minesunshineone/kaleido/enhanced/wire/EnhancedConfigData.java)

这是玩家本地的显示与音效偏好，不需要复制到服务器。关闭方块 HUD 不会停掉作物生长；改变产量、采收或时运必须由服主修改服务端规则。

配置文件位于游戏目录 **`config/kaleidoscope_client_enhanced.json`**（首次启动自动生成，游戏内按 `F3+T` 重载资源时支持热重载）。仅首次缺失时创建文件，读取失败不会改写原文件，热重载失败时保留上一份有效配置。

## 默认值与字段表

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
| `blockHudEnabled` | `true` | 是否启用注视方块 HUD 信息卡片（Jade 模式下仍作为总开关） |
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


## 常用改法

- 与其他模组的方块信息重叠：把 `blockHudOffsetY` 改为 `36`，或将 `blockHudEnabled` 设为 `false`。只想隐藏最下面的计数，用 `blockHudBottomCounter`。
- 使用 Jade 显示：保持 `blockHudUseJade` 为 `true`（默认）。安装了 Jade 时，卡片内容（生长进度、酿造时间、品质、物品等）会并入 Jade 的方块或 `interaction` 家具提示；只有 Jade 确实接收并显示了当前卡片，本模组悬浮卡片才会隐藏。Jade 没有为该目标显示提示时（被 Jade 忽略/隐藏的方块或实体、无目标等）自动回退到本模组悬浮卡片，不会出现两边都不显示。标题由 Jade 自带的方块名承担，原卡片标题不重复显示；与 Jade 已有文字、卡片内重复的进度数值或底部计数会折叠为一行。也可以在 Jade 的插件设置里单独开关“森罗物语方块 HUD”（`config.jade.plugin_ict_kaleidoscope.block_hud`）。Jade 自身的显示/隐藏切换只控制 Jade 提示本身；要完全禁用方块卡片，把 `blockHudEnabled` 设为 `false`。想改回本模组悬浮卡片，把 `blockHudUseJade` 设为 `false`；未安装 Jade 时无论此项如何都自动回退到悬浮卡片。
- 不想画面倾斜、也不想出现暗角：设 `tipsyRollMultiplier` 为 `0`、`tipsyVignetteEnabled` 为 `false`。不改变服务器上的状态或持续时间。

## 文件格式和排错

仅接受一个 UTF-8 平铺 JSON 对象，文件不超过 64 KiB。字段名区分大小写，值只写布尔或数字；不要写注释、重复键、尾逗号、数组、嵌套对象或带引号的数字。没写的字段用默认值，不继承上次值；未知字段不产生作用。偏移量必须为整数，超界会截断。两个强度值超过上限会截断，负数恢复 1.0。只在对应功能和服务端数据存在时显示。若热重载没有变化，先核对当前实例目录和客户端日志，再检查服务端是否已启用相应能力。
