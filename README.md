# Soulfire (魂焰)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-49f0ff?style=flat-square)](https://www.minecraft.net/)
[![Loader](https://img.shields.io/badge/Loader-NeoForge%2021.1-9b42e8?style=flat-square)](https://neoforged.net/)
[![License](https://img.shields.io/badge/License-MIT-brightgreen?style=flat-square)](LICENSE)

> **围绕「灵魂火 × 哭泣的黑曜石 × 灵魂沙峡谷」构建的原版风（Vanilla+）Minecraft 1.21.1 NeoForge 战斗与机制扩展模组。**
>
> A vanilla-plus Minecraft 1.21.1 (NeoForge) expansion built around **Soul Fire**, the **Soul Burn** combat loop, **Crying Obsidian** tear catalysis, cross-dimensional **Soul Anchors**, and **Soul Sand Valley** exploration.

---

## 核心闭环玩法 / Core Gameplay Loop

`Soulfire` 不是简单的「蓝火换皮」，而是把原版中存在感薄弱的**灵魂火、灵魂沙、灵魂土、哭泣的黑曜石与灵魂沙峡谷**串联成一个自洽的生存—战斗—自动化闭环：

1. **零门槛起手（自然交互）**
   - **魂火穿箭**：任何普通箭矢穿过自然灵魂火（或点燃的泣曜火盆），自动转化为**灵魂火矢**，命中施加「魂燃」。
   - **丢物淬魂（Zero-GUI）**：将特定物品丢入灵魂土上的灵魂火或泣曜火盆中（冷焰不烧毁掉落物！），40 tick 后自动淬炼为灵魂变体：
     - `火焰弹 → 灵魂火焰弹` / `烈焰粉 → 灵魂烈焰粉` / `火把 → 灵魂火把` / `灯笼 → 灵魂灯笼` / `沙子 → 灵魂沙` / `紫水晶碎片 → 余魂微尘` / `各类生肉 → 魂炙肉`
   - **紫泪淬火（自动化结晶）**：在点燃的**泣曜火盆**（或灵魂土上的灵魂火）正上方 `1~3` 格悬空放置**哭泣的黑曜石**，紫色泪滴落入蓝火后逐渐凝结出**泣魂晶（Crying Soul Crystal）**——火盆底部可直接接原版漏斗全自动收集！

2. **核心状态：「魂燃（Soul Burn）」与「魂焰迸裂（Soul Burst）」**
   - **森冷幽蓝火焰**：独立实体状态 + 客户端真蓝火包裹渲染（与原版橘火清晰区分）。
   - **冷焰特性**：**不引燃方块、不烧毁掉落物、淋雨不熄灭**，并穿透原版下界生物的 `fireImmune()` 免疫造成更高伤害。
   - **灵魂沙 / 灵魂土地形联动**：
     - 处于魂燃的敌人踩在**灵魂沙**上 → 获得强力减速，且**禁止末影人传送**！
     - 处于魂燃的敌人踩在**灵魂土**上 → **魂焰迸裂**爆炸半径由 `3.5m` 扩增至 `5.0m`！
   - **魂焰迸裂（主动引爆闭环）**：用**灵魂火焰弹**或**招魂权杖（潜行+右键）**命中/引爆魂燃敌人，瞬间结算剩余持续伤害并释放不破坏方块的幽蓝冲击波，将魂燃扩散至周围敌人（内置 `30t` 防递归冷却锁）。
   - **击杀收割（余魂微粒）**：魂燃状态下被击杀的怪物会飘出**余魂微粒（Soul Ember）**，自动飞向 `16m` 内未满充能的**泣魂碑 / 泣曜火盆**，或飞向手持**招魂提灯**的玩家！

3. **哭泣的黑曜石联动：跨维度「泣魂碑（保魂锚）」**
   - 由 `哭泣的黑曜石 + 泣魂晶 + 灵魂烈焰棒 + 灵魂沙/土` 合成，**主世界 / 下界 / 末地全维度安全使用，永不爆炸！**
   - 支持灵魂烈焰粉（+1）、泣魂晶（+2）、招魂提灯或吸收余魂微粒充能（上限 4 层）。
   - 右键绑定后，玩家在**任意维度、哪怕锚点所在区块已卸载**时死亡（受 `keepInventory` 保护，绝不刷物），自动消耗 1 层充能，跨维度接管全部死亡掉落物与 **70% 经验**封存入主世界 `SavedData`；返回锚点右键即可无损一键取回！

4. **新生物与灵魂沙峡谷遗迹**
   - **灵魂烈焰人（Soul Blaze）**：自然生成于灵魂沙峡谷与泣魂塔；自带 **60% 减伤的幽蓝魂盾**（需用魂燃、灵魂火矢、灵魂火焰附加或**近战弹反其灵魂火焰弹**击碎！），半血以下会吸取附近亡灵生物生命回血（可被打断！），掉落**灵魂烈焰棒**。
   - **不灭枯骨（Cindered Skeleton）**：手持灵魂火矢长弓；若未在魂燃状态下将其击杀，会坍塌成颤抖的**余烬骨堆（5 秒）**并于 5 秒后以 60% 血量复燃——必须在其倒地期间用灵魂火/魂燃工具将其彻底净化（额外高概率掉落泣魂晶）！
   - **泣魂塔（Crying Soul Tower）**：自然生成于灵魂沙峡谷的玄武岩与巨骨遗迹塔，中央自带悬空哭泣黑曜石 + 泣曜火盆的「紫泪淬火」现场奇观，并藏有泣魂碑残龛与战利品箱。

5. **工具、附魔、药水与红石自动化**
   - **附魔**：`灵魂火焰附加（Soul Aspect I–II）`、`灵魂火矢（Soul Flame）`（与原版火焰附加/火矢互斥；亦可在铁砧中用灵魂烈焰棒或泣魂晶将原版火焰附魔书/武器直接升级！）。
   - **道具**：`招魂权杖`、`招魂提灯`、`灵魂火焰弹`（右键直抛 + 发射器支持）、`灵魂烟花侦察弹`（升空爆裂照亮 32 格内全部敌对生物）、`引魂之眼`（下界寻泣魂塔 / 主世界寻远古城市 / 潜行寻上次死亡点）、`灵魂打火石`、`魂炙肉`。
   - **红石与建筑方块**：
     - **灵魂火喷射口（Soul Flame Vent）**：红石驱动 4 格冷焰射流，**只伤怪不烧掉落物**，刷怪塔处死利器！
     - **窥魂灯（Soul Sensor Lantern）**：8 格内探测生物并按距离输出 `0..15` 模拟红石信号，右键循环切换 `全部生物 / 仅玩家 / 仅敌对怪物`。
     - **魂焰长烛（Soul Rod）** & **流泪魂纹黑曜石（Soul-Runed Obsidian）**。
   - **酿造药水**：`粗制的药水 + 灵魂烈焰粉 → 灵视药水`（透视高亮周围敌怪）；`粗制的药水 + 泣魂晶 → 镇魂药水`（免疫并立即清除魂燃）。

---

## 美术、3D 模型、生物与结构预览 / Visual & Structure Showcase

### 01. 全部像素贴图总览（11 物品 + 18 方块 + 3 实体 UV）
![Soulfire Textures Catalog](docs/showcase/01_textures_catalog.png)

### 02. 全定制 3D 方块模型状态实机渲染（6 方块 · 12 状态）
![Soulfire 3D Blocks Showcase](docs/showcase/02_3d_blocks_showcase.png)

### 03. 3D 生物模型状态机与投射物家族
![Soulfire 3D Entities Showcase](docs/showcase/03_3d_entities_showcase.png)

### 04. 灵魂沙峡谷结构：泣魂塔（`13×19×13` · 1,556 方块）
![Crying Soul Tower Structure](docs/showcase/04_crying_soul_tower_structure.png)

---

## 架构与状态机文档 / Architecture & State Machines

所有复杂机制在编码前均完成了显式有限状态机（FSM）与边界条件设计，详见：
- [docs/ARCHITECTURE_AND_STATE_MACHINES.md](docs/ARCHITECTURE_AND_STATE_MACHINES.md)
- [docs/ASSET_MANIFEST.md](docs/ASSET_MANIFEST.md)

---

## 构建与运行 / Build & Install

### 安装（玩家）
1. 安装 **Minecraft 1.21.1** 与 **NeoForge 21.1.x**（推荐 `21.1.250` 或兼容版本）。
2. 从 [Releases](https://github.com/WhoAmI1919810/Soulfire/releases) 下载 `soulfire-1.0.0.jar` 放入 `.minecraft/mods/` 目录即可。

### 从源码构建（开发者）
需要 **JDK 21**：
```bash
./gradlew build
```
编译产物位于 `build/libs/soulfire-1.0.0.jar`。

---

## 开源协议 / License

本项目基于 [MIT License](LICENSE) 开源。
