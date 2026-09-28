# SPD 模组 Wiki

> 本文档对应当前仓库中的 `SPD 1.0.0` 实现。数值、配方、掉落和生成规则均以源码及数据包为准，而不是以早期设计描述为准。

## 基本信息

| 项目 | 内容 |
| --- | --- |
| 模组名称 | SPD |
| Mod ID | `spd` |
| 模组版本 | `1.0.0` |
| Minecraft | `1.21.1` |
| 模组加载器 | NeoForge `21.1.244` 或更高的兼容版本 |
| Java | Java 21 |
| 必需依赖 | LDLib2 `2.2.35+`、GeckoLib `4.9.2+`、TerraBlender `4.1.0.8+` |
| 许可证 | All Rights Reserved |

模组提供独立的 **SPD** 创造模式标签页，图标为“抱有恨意的草方块”，位置在原版“自然方块”标签页之前。当前注册的全部方块、材料、工具和刷怪蛋均可在该标签页中取得。

常用命令格式：

```mcfunction
/give @s spd:<物品或方块 ID>
/summon spd:<实体 ID>
/effect give @s spd:<效果 ID>
/spd difficulty            # 查看当前 SPD 难度
/spd difficulty set <档位>  # 改难度（需要权限等级 2）
/spd weather               # 查看血雨天气状态
/spd weather bloodrain [秒] # 立刻下一场血雨（需要权限等级 2）
/spd weather clear         # 停掉血雨（需要权限等级 2）
```

## SPD 难度（模组自己的难度）

这是**本模组**的难度，和原版的和平 / 简单 / 普通 / 困难**没有关系**：原版难度管的是怪物生成与饥饿，这里管的是「感染有多凶」。
难度是**按世界**存的（写在世界存档里），换存档就换难度。

**建世界时选**：「创建新的世界 → 游戏」页签里，原版难度下面多了一行「SPD 难度」，五档循环切换，鼠标悬停有说明。

**进游戏后改**：`/spd difficulty set <id 或中文名>`（需要作弊 / OP），改完立刻生效 —— 连已经刷出来的怪都会当场换算属性。没权限的玩家也能用 `/spd difficulty` 与 `/spd difficulty list` 查看。

| 档位 | id | 怪物生命 | 怪物攻击 | 自然生成率 | 转化上限 | 融合概率 / 进化所需次数 | 对视处决时长 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 超简单 | `very_easy` | ×0.6 | ×0.5 | ×0.4 | 关 | 15% / 5 次 | 3 秒 |
| 有点简单 | `easy` | ×0.8 | ×0.75 | ×0.7 | 8 | 20% / 4 次 | 4 秒 |
| 普通 | `normal` | ×1 | ×1 | ×1 | 16 | 30% / 3 次 | 5 秒 |
| 有点难 | `hard` | ×1.4 | ×1.5 | ×1 | 32 | 50% / 2 次 | 7 秒 |
| 这他妈是给人玩的吗 | `inhuman` | ×2.5 | ×2.5 | ×2 | 64 | 80% / 1 次 | 10 秒 |

- **普通档就是本模组原本的数值**：老存档、老平衡完全不受影响，第一次装本模组打开旧存档也会落在普通档。
- 「怪物生命 / 攻击」作用于全部 `spd` 命名空间下的怪物，**包含觉醒态**；改档时场上已有的怪会一起换算。
- 「自然生成率」只作用于**自然生成**：刷怪蛋、刷怪笼、`/summon`、繁殖都不受影响，摆场景不会被难度干扰。
- 「转化上限」是「模组怪击杀原版生物、尸体里额外爬出一只怨骸爬噬者」这一条的封顶数量（尸体周围 32 格内），**超简单档为「关」**，即整条转化链停摆。
- 「融合概率 / 进化所需次数」见《怨骸爬噬者 · 群体融合》：`inhuman` 档融一次就进化。
- 「对视处决时长」见《怨骸末影》：盯满这个时间才会发动处决，而「怨念侵蚀」的起步与加深节奏也随难度变化 —— `inhuman` 档第 10 tick 就开始侵蚀，却要盯满 10 秒。

## 血雨天气

**血雨**是本模组自己的天气，和原版的雨 / 雷暴各下各的（可以同时下，互不影响）。

- 只发生在**主世界**。服务端自己抽签：平均约二十分钟一场，每场 2～5 分钟，结束之后至少安静 3 分钟；
  原版正在打雷时抽中的概率更高。服务器重启会重新抽签（天气不写进存档）。
- 想马上看：`/spd weather bloodrain 60` 下 60 秒，`/spd weather clear` 停掉，`/spd weather` 看状态。
- **雨里的感染地形会疯长**：怨缠藤一节一节往上窜（平时 30 秒才长一格），怨恨草把周围的怨恨土更快吃成草，
  细怨草 / 短怨草 / 怨棘 / 怨痕会往旁边扩散。**只有感染地形上的模组植物**会这样 —— 判定看脚下是不是感染方块，
  或者你人是不是站在怨林 / 怨渊海里。
- 血雨的视觉是 Photon2 实时粒子：天色压下来的纱幕、正面雨幕、贴地血雾、落地溅射，屏幕边缘会压一层暗红。
  粒子跟着你走，但已经落下的雨滴留在世界里。
## 生存流程概览

1. 挖掘“遗恨”获得“留痕”，两个留痕可制作一个“怨骨柄”。
2. 挖掘“赤怨矿脉”获得“黯蚀液金粗品”，使用高炉或黯蚀反应釜加工成“黯蚀液金”。
3. 两个遗恨与两个黯蚀液金无序合成一个“怨凝粒”。也可在反应釜中用四个怨棘加工一个怨凝粒。
4. 在反应釜中将怨凝粒加工成怨铸粉末，四个粉末合成一个怨铸锭。
5. 用怨骨柄代替木棍、怨铸锭代替原版材料，制作怨铸工具组。

注意：植物与感染方块目前只在“怨林”群系中生成，矿石则同时生成在两座感染群系（怨林与怨渊海）的地下，见下文《怨林群系》与《怨渊海群系》。除感染群系与生物生成外，没有来源的内容仍需先从创造模式标签页或命令取得。

深海线：怨渊海（见下文《怨渊海群系》）提供赤怨矿脉、黯蚀液金块与沉没怨祠。进入怨渊海水下前应准备“净水药水”（任意药水 + 怨绒），否则会积累溺怨并触发幻觉与挖掘/攻击减速。黯蚀反应釜本身可在工作台用“顶层 3 玻璃 + 中层铁块 + 底层 3 铁锭”合成，也可在沉没怨祠的中央祭坛直接找到。

## 成就

模组注册了 **44 个成就**，组成一棵独立的「怨由心生」成就树（根成就背景为原版幽匿方块贴图），叙事线为：遗恨 → 怨铸 → 窥视 → 下潜 → 觉醒。

| 支线 | 成就 |
| --- | --- |
| 序章 | 怨由心生 `spd:root` |
| 遗恨与怨铸 | 石中留痕、以骨为柄、金色的伤口、液态的记忆、恨意凝成颗粒、研磨成灰、怨念铸锭、以怨铸兵、恨意武装 |
| 怨林 | 恨意成林、割舍、净水洗怨、无人祭拜的祠、越挣越紧、扎手的恨、尸体里的恨、干渴的恨、歇斯底里 |
| 怨骸爬噬者 | 残骸中的清道夫、理智的缺口、养虎为患、同类相食 |
| 怨渊海 | 下潜、深处的低语、幻觉缠身、沉没的怨祠、残骸中的反应釜、液金涌泉、海床的黑金、赌一把、深海里的光、守卫者的账单、浅水不容、怨渊海学者 |
| 怨骸末影 | 被看见了、断线、恨火熄灭、残骸中的遗产、恨火核心、觉醒、被处决、以怨制怨、怨念缠身 |

- 普通进度尽量使用原版触发器：`minecraft:inventory_changed`、`minecraft:player_killed_entity`、`minecraft:location`、`minecraft:effects_changed`、`minecraft:enter_block`。
- 模组特有条件（爬噬者融合 / 三阶爬噬者、液金涌泉、黯金沉泥加工、浅水压力、处决、凝视断线、全部怨渊海成就等）使用 `minecraft:impossible`，并在对应代码点调用 `SpdAdvancements.award(...)` 发放。
- 隐藏挑战使用 `"hidden": true`，包括：歇斯底里、同类相食、液金涌泉、赌一把、浅水不容、断线、被处决、恨火核心、以怨制怨、怨念缠身。
- 成就定义位于 `data/spd/advancement/`，标题与描述位于 `assets/spd/lang/{zh_cn,en_us}.json` 的 `advancements.spd.<id>.title` / `.description`。

## 方块

### 矿石

| 名称 | 注册 ID | 有效工具 / 最低等级 | 普通掉落 | 精准采集与时运 | 经验 |
| --- | --- | --- | --- | --- | --- |
| 饱含恨意的绿宝石矿石 | `spd:hateful_emerald_ore` | 镐 / 铁 | 绿宝石 ×1 | 精准采集掉落自身；时运增加数量 | 3～7 |
| 饱含恨意的红石矿石 | `spd:hateful_redstone_ore` | 镐 / 铁 | 红石粉 ×4～5 | 精准采集掉落自身；时运增加数量 | 1～5 |
| 饱含恨意的钻石矿石 | `spd:hateful_diamond_ore` | 镐 / 铁 | 钻石 ×1 | 精准采集掉落自身；时运增加数量 | 3～7 |
| 饱含恨意的铁矿石 | `spd:hateful_iron_ore` | 镐 / 石 | 粗铁 ×1 | 精准采集掉落自身；时运增加数量 | 无 |
| 饱含恨意的青金石矿石 | `spd:hateful_lapis_ore` | 镐 / 石 | 青金石 ×4～9 | 精准采集掉落自身；时运增加数量 | 2～5 |
| 饱含恨意的金矿石 | `spd:hateful_gold_ore` | 镐 / 铁 | 粗金 ×1 | 精准采集掉落自身；时运增加数量 | 无 |
| 赤怨矿脉 | `spd:scarlet_grudge_ore` | 镐 / 铁 | 黯蚀液金粗品 ×1 | 当前掉落表不响应精准采集或时运 | 3～7 |

前六种矿石分别加入了对应的原版矿石标签，因此可被识别为绿宝石、红石、钻石、铁、青金石或金矿石。这七种矿石目前只在“怨林”群系的地下生成，具体参数见《怨林群系》。

### 感染与地表方块

| 名称 | 注册 ID | 有效工具 / 最低等级 | 获取与掉落 | 特性 |
| --- | --- | --- | --- | --- |
| 遗恨 | `spd:lingering_regret` | 镐 / 无限定 | 挖掘固定掉落留痕 ×1 | 属性基于石头 |
| 抱有恨意的泥土 | `spd:hateful_dirt` | 锹 / 无限定 | 掉落自身 | 可被附近的抱有恨意的草方块蔓延覆盖 |
| 抱有恨意的草方块 | `spd:hateful_grass_block` | 锹 / 无限定 | 精准采集掉落自身，否则掉落抱有恨意的泥土 | 草方块式明暗退化和蔓延；剪刀修剪获得怨绒 ×1，并变成抱有恨意的泥土 |
| 怨流沙 | `spd:grudge_quicksand` | 锹 / 无限定 | 掉落自身 | 不再受重力影响；无常规碰撞，生物会陷入并减速，高处坠落的实体会撞上接近方块顶部的碰撞面 |
| 怨蚀岩 | `spd:grudge_eroded_rock` | 镐 / 无限定 | 掉落自身 | 属性基于石头 |
| 怨渊板岩 | `spd:grudge_abyssal_deepslate` | 镐 / 石 | 掉落自身 | 属性基于深板岩 |
| 怨壤 | `spd:grudge_soil` | 锹 / 无限定 | 掉落自身 | 属性基于泥土，并加入原版泥土标签 |
| 怨渍块 | `spd:grudge_stigma` | 镐 / 石 | 掉落自身 | 属性基于深板岩；实际挖掘进度乘以 `0.7`，即比同条件深板岩多耗时约 42.9% |
| 孕怨蚀岩 | `spd:cyst` | 镐 / 石 | 掉落自身 | 怨蚀蠹虫可将普通石头侵蚀成此方块；附近怨蚀蠹虫受伤时会被引爆并释放虫群 |
| 怨祠砖 | `spd:grudge_shrine_bricks` | 镐 / 石 | 掉落自身 | 属性基于砂岩，是当前唯一被 `spd:infectious_blocks` 标签识别的方块（该标签现仅用于刷怪与怨缠藤附着）；**不具有感染扩散能力**，放置时有 30% 概率在正上方长出一节怨缠藤 |

> **石料通用兼容**：`lingering_regret`、`grudge_eroded_rock`、`grudge_abyssal_deepslate`、`grudge_stigma`、`cyst`、`grudge_abyssal_rock` 统一加入 `#spd:infected_stones`，并作为原版原石（cobblestone）和石头（stone）的替代品接入工作台：`#minecraft:stone_crafting_materials`、`#minecraft:stone_tool_materials` 已合并该标签；23 个硬编码 `minecraft:cobblestone` / `minecraft:stone` 的原版合成配方已用 `#spd:cobblestone_substitutes` / `#spd:stone_substitutes` 覆盖。石切与熔炼配方不在本次兼容范围内。

#### 怨蚀石衍生方块

以 `spd:grudge_eroded_rock`（怨蚀岩）为基础，按木质衍生方块的做法补齐一套石质建材。所有方块模型都复用 `spd:block/grudge_eroded_rock` 一张基础贴图，通过 blockstate / model JSON 把楼梯、台阶、墙、栅栏、栅栏门、门、活板门、按钮、压力板各自的面映射到该贴图；门的物品栏图标则使用独立的门形贴图 `spd:item/grudge_eroded_rock_door`。方块与物品均已注册，并加入对应的原版方块标签与创造模式物品栏。

| 名称 | 注册 ID | 合成 |
| --- | --- | --- |
| 怨蚀石楼梯 | `spd:grudge_eroded_rock_stairs` | 6 个 `#spd:stone_substitutes` → 4 个 |
| 怨蚀石台阶 | `spd:grudge_eroded_rock_slab` | 3 个 `#spd:stone_substitutes` → 6 个 |
| 怨蚀石墙 | `spd:grudge_eroded_rock_wall` | 6 个 `#spd:stone_substitutes` → 6 个 |
| 怨蚀石栅栏 | `spd:grudge_eroded_rock_fence` | 4 个 `#spd:stone_substitutes` + 2 根木棍 → 3 个 |
| 怨蚀石栅栏门 | `spd:grudge_eroded_rock_fence_gate` | 4 个 `#spd:stone_substitutes` + 2 根木棍 → 1 个 |
| 怨蚀石门 | `spd:grudge_eroded_rock_door` | 6 个 `#spd:stone_substitutes` → 3 个 |
| 怨蚀石活板门 | `spd:grudge_eroded_rock_trapdoor` | 6 个 `#spd:stone_substitutes` → 2 个 |
| 怨蚀石按钮 | `spd:grudge_eroded_rock_button` | 1 个 `#spd:stone_substitutes` → 1 个 |
| 怨蚀石压力板 | `spd:grudge_eroded_rock_pressure_plate` | 2 个 `#spd:stone_substitutes` → 1 个 |

### 植物与装饰

| 名称 | 注册 ID | 获取与掉落 | 特性 |
| --- | --- | --- | --- |
| 怨髓原木 | `spd:grudge_marrow_log` | 斧挖掘，掉落自身 | 可沿 X、Y、Z 轴放置；属性基于橡木原木，属于原木及可燃原木标签 |
| 怨髓木板 | `spd:grudge_marrow_planks` | 斧挖掘，掉落自身 | 由 1 个怨髓原木合成 4 个；属性基于橡木木板，并加入 `#minecraft:planks` |
| 恨芒叶 | `spd:grudge_leaves` | 锄挖掘，当前始终掉落自身 | 属性基于橡树树叶，使用 `cutout_mipped` 透明渲染，属于原版树叶标签 |
| 怨缠藤 | `spd:grudge_entangling_vine` | 掉落自身 | 十字透明模型；只能放在怨祠砖或同类藤蔓上方，每 30 秒向上生长一节，最高 16 节 |
| 怨纤草 | `spd:grudge_fine_grass` | 掉落自身 | 13 像素高的十字透明模型，生存条件沿用原版灌木类方块 |
| 怨簇矮草 | `spd:grudge_short_grass` | 掉落自身 | 9 像素高的十字透明模型，生存条件沿用原版灌木类方块 |
| 怨棘 | `spd:grudge_thorns` | 仅使用剪刀时掉落自身 | 十字透明模型；接触者每秒受到 1 点伤害，并获得缓慢 II 5 秒及怨恨 30 秒 |

#### 怨髓木板衍生方块

以 `spd:grudge_marrow_planks`（怨髓木板）为基础，按原版木质衍生建材补齐楼梯、台阶、墙、栅栏、栅栏门、门、活板门、按钮、压力板。所有方块模型都复用 `spd:block/grudge_marrow_planks` 一张基础贴图，门的物品栏图标使用独立门形贴图 `spd:item/grudge_marrow_planks_door`。方块与物品均已注册，加入 `#minecraft:planks`、通用/木质方块标签与创造模式物品栏。

> **普通木板兼容**：怨髓木板已加入 `#minecraft:planks`；同时原版所有硬编码具体木板（`minecraft:*_planks`）的工作台配方（楼梯、台阶、门、活板门、栅栏、栅栏门、按钮、压力板、船、告示牌等，共 108 个）已覆盖为使用 `#minecraft:planks`，因此怨髓木板可直接替代原版任意木板参与这些合成。

| 名称 | 注册 ID | 合成 |
| --- | --- | --- |
| 怨髓木楼梯 | `spd:grudge_marrow_planks_stairs` | 6 个木板 → 4 个 |
| 怨髓木台阶 | `spd:grudge_marrow_planks_slab` | 3 个木板 → 6 个 |
| 怨髓木墙 | `spd:grudge_marrow_planks_wall` | 6 个木板 → 6 个 |
| 怨髓木栅栏 | `spd:grudge_marrow_planks_fence` | 4 个木板 + 2 根木棍 → 3 个 |
| 怨髓木栅栏门 | `spd:grudge_marrow_planks_fence_gate` | 4 个木板 + 2 根木棍 → 1 个 |
| 怨髓木门 | `spd:grudge_marrow_planks_door` | 6 个木板 → 3 个 |
| 怨髓木活板门 | `spd:grudge_marrow_planks_trapdoor` | 6 个木板 → 2 个 |
| 怨髓木按钮 | `spd:grudge_marrow_planks_button` | 1 个木板 → 1 个 |
| 怨髓木压力板 | `spd:grudge_marrow_planks_pressure_plate` | 2 个木板 → 1 个 |

### 功能方块

#### 噬怨肉颚

- 注册 ID：`spd:grudge_flesh_jaw`
- 属性基于石头，镐是有效工具，没有额外采掘等级要求。
- 生物处在方块内部时，每 100 tick（5 秒）受到一次 5 点魔法伤害，即 2.5 颗心。
- 本地玩家站在方块上时启用黑白、压暗的全屏后处理效果；离开后关闭。
- 若玩家同时具有“干渴”，干渴的屏幕效果优先显示。

#### 黯蚀反应釜

- 注册 ID：`spd:dark_erosion_reaction_vessel`
- 属性基于高炉，需要铁级或更高等级的镐。
- 使用 GeckoLib 方块实体模型渲染；空手右键打开 LDLib2 制作的 GDP 风格界面。
- 界面左侧上方为输入槽、下方为燃料槽，中间为无文字进度条，右侧为 `4×4` 共 16 个输出槽，下方连接玩家背包。
- 只能使用煤炭作为燃料。一个煤炭燃烧 1600 tick（80 秒），一次加工需要 200 tick（10 秒），连续加工时可支持 8 次操作。
- 输出槽不可手动放入物品；破坏方块时会掉出内部全部物品。
- 玩家距离反应釜超过 8 格后，容器不再有效。
- 黯金沉泥的加工不保证产出：80% 概率产出下列副产物中的 1 种——钻石 5%、下界合金锭 1%，其余 74% 由 11 种常见副产物（金锭 / 铁锭 / 青金石 / 红石 + 赤怨矿脉与六种恨意矿）平分，每种约 6.7%；常见的那一档每次 1~2 个，稀有那两种固定 1 个，剩下 20% 什么都不出。无论是否产出，输入照常消耗，时间照常计。
- 工作台配方（有序，3×3）：顶层 3 块玻璃、中层正中 1 个铁块、底层 3 个铁锭，共 7 个材料产出 1 台；此外也能在沉没怨祠的中央祭坛直接找到残骸形态。
- **EMI 适配**：反应釜的加工表硬编码在方块实体里（没有登记成原版 `RecipeType`），EMI 默认看不到它，因此模组写了一个 EMI 插件（`com.example.spd.compat.emi.SpdEmiPlugin`，用 `@EmiEntrypoint` 注册）把上表登记为独立类别——分类 ID `spd:reaction_vessel`、显示名语言键 `emi.category.spd.reaction_vessel`、工作台方块即反应釜（对着它按 R/U 可直接查配方）。黯金沉泥那一条会把 13 种可能产出排成网格，钻石与下界合金锭排在最前面，每个产出格上标注它自己的概率与数量，下方再写「80% 出货」与「其余情况不产出」。
- 往功能槽里放物品不需要额外适配：LDLib2 自己的 EMI 插件已为所有 ModularUI 界面注册了通用拖放处理器。
- EMI 是**可选**依赖（`compileOnly` + 开发期 `localRuntime`，`neoforge.mods.toml` 里声明为 `optional`/`CLIENT`）：没装 EMI 时插件的类不会被加载，模组照常运行。
- `data/spd/recipe/` 下的 12 个合成 / 高炉配方都是原版配方类型，EMI 会自动读取，无需任何适配代码。

反应釜加工表：

| 输入 | 数量 | 输出 | 数量 | 时间 |
| --- | ---: | --- | ---: | ---: |
| 黯蚀液金粗品 | 1 | 黯蚀液金 | 1 | 10 秒 |
| 怨凝粒 | 1 | 怨铸粉末 | 1 | 10 秒 |
| 怨棘 | 4 | 怨凝粒 | 1 | 10 秒 |
| 黯金沉泥 | 1 | 80% 概率产出副产物中的 1 种：钻石 5%、下界合金锭 1%、其余 11 种常见副产物（金锭 / 铁锭 / 青金石 / 红石 + 赤怨矿脉与六种恨意矿）各约 6.7%；20% 无产出 | 常见 1~2，稀有 1 | 10 秒 |

燃料点燃后会持续计时；即使输入被取走或输出被堵塞，剩余燃烧时间仍会消耗。加工过程中输入无效或没有输出空间时，当前加工进度会归零。黯金沉泥照常进入加工流程，只是结算时才有 80% 的概率产出，失败的那一次同样会消耗 1 个黯金沉泥与 10 秒进度。

## 材料与物品

| 名称 | 注册 ID | 获取方式 | 用途 |
| --- | --- | --- | --- |
| 留痕 | `spd:lingering_trace` | 挖掘遗恨固定掉落 | 两个无序合成怨骨柄 |
| 黯蚀液金粗品 | `spd:dark_eroded_liquid_gold_raw` | 挖掘赤怨矿脉固定掉落 | 高炉或反应釜加工为黯蚀液金 |
| 黯蚀液金 | `spd:dark_eroded_liquid_gold` | 加工黯蚀液金粗品 | 制作怨凝粒 |
| 怨凝粒 | `spd:grudge_condensate` | 工作台合成、反应釜加工怨棘、怨骸僵尸掉落 | 反应釜加工为怨铸粉末；持有时会被怨骸僵尸主动锁定 |
| 怨铸粉末 | `spd:grudge_forged_powder` | 反应釜加工怨凝粒 | 四个无序合成怨铸锭 |
| 怨铸锭 | `spd:grudge_forged_ingot` | 四个怨铸粉末无序合成 | 制作及修复怨铸工具 |
| 怨绒 | `spd:grudge_fleece` | 剪刀修剪抱有恨意的草方块；怨骸僵尸掉落池 | 与任意药水无序合成净水药水 |
| 怨骨柄 | `spd:grudge_bone_handle` | 两个留痕无序合成；怨骸僵尸掉落池 | 代替木棍制作怨铸工具；物品名称固定显示为橙色 |
| 净水药水 | `spd:purifying_water` | 任意药水（通常是水瓶）+ 怨绒无序合成 | 饮下后清除溺怨，并免疫溺怨积累 90 秒；返还玻璃瓶 |
| 怨骸骨片 | `spd:grudge_bone_shard` | 怨骸末影必掉 1～3 | 两个无序合成怨骨柄（代替「两个留痕」的高级路线） |
| 镰刃残骸 | `spd:scythe_blade_remains` | 怨骸末影 25%、觉醒态 50% | 设计稿预留：合成怨铸锭的辅助催化剂 / 制作专属武器 |
| 萎缩翼膜 | `spd:shrivelled_wing_membrane` | 怨骸末影 10%、觉醒态 25% | 设计稿预留：制作滑翔类饰品 |
| 恨火核心 | `spd:hatefire_core` | 怨骸末影 5%、觉醒态 12% | 设计稿预留：制作永久光源 |

### 工作台配方

有序配方：

| 输出 | 摆法（3×3） | 材料 |
| --- | --- | --- |
| 黯蚀反应釜 ×1 | 顶层 3 玻璃、中层正中铁块、底层 3 铁锭 | 玻璃 ×3、铁块 ×1、铁锭 ×3 |

```
玻璃 玻璃 玻璃
  .  铁块  .
铁锭 铁锭 铁锭
```

所有无序配方：

| 输出 | 输入 |
| --- | --- |
| 怨骨柄 ×1 | 留痕 ×2 |
| 怨凝粒 ×1 | 遗恨 ×2、黯蚀液金 ×2 |
| 怨铸锭 ×1 | 怨铸粉末 ×4 |
| 净水药水 ×1 | 任意药水 ×1、怨绒 ×1 |

高炉配方：黯蚀液金粗品 ×1 → 黯蚀液金 ×1，耗时 100 tick（5 秒），给予 1 点熔炼经验。普通熔炉没有对应配方。

## 怨铸工具组

怨铸工具统一使用以下材料等级：

| 属性 | 数值 |
| --- | ---: |
| 耐久 | 250（与铁工具相同） |
| 挖掘速度 | 14.4（黄金工具 12 的 120%） |
| 采掘等级 | 铁级 |
| 攻击伤害加成 | 2.0 |
| 附魔能力 | 14（与铁工具相同） |
| 修复材料 | 怨铸锭 |

配方中的 `M` 表示怨铸锭，`H` 表示怨骨柄：

| 工具 | 注册 ID | 配方 |
| --- | --- | --- |
| 怨铸斧 | `spd:grudge_forged_axe` | `MM / MH / _H` |
| 怨铸锄 | `spd:grudge_forged_hoe` | `MM / _H / _H` |
| 怨铸镐 | `spd:grudge_forged_pickaxe` | `MMM / _H_ / _H_` |
| 怨铸锹 | `spd:grudge_forged_shovel` | `M / H / H` |
| 怨铸剑 | `spd:grudge_forged_sword` | `M / M / H` |

## 生物

五种生物均使用 GeckoLib 模型和动画，并有各自的创造模式刷怪蛋。

### 怨骸僵尸

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:mold_zombie` |
| 刷怪蛋 ID | `spd:mold_zombie_spawn_egg` |
| 生成注入 | 主世界，权重 95，每组 1～4 只 |
| 实际落地条件 | 脚下必须是 `spd:infectious_blocks` 标签方块，并满足原版怪物黑暗生成规则 |
| 基础属性 | 继承原版僵尸 |

- 会优先寻找手持怨凝粒的玩家；对于未手持怨凝粒的玩家，攻击判定会拒绝该目标。
- 站在感染方块上时，每秒刷新一次持续 5 分钟的“歇斯底里”。
- 死亡固定掉落怨渍块 ×1，并从怨骨柄、怨绒、怨凝粒中等概率选择一种额外掉落 ×1；当前掉落不受抢夺影响。

### 怨烬尸壳

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:mold_husk` |
| 刷怪蛋 ID | `spd:mold_husk_spawn_egg` |
| 生成注入 | 沙漠、恶地标签、热带草原标签，权重 80，每组 1～4 只 |
| 实际落地条件 | 同时满足原版尸壳生成规则 |
| 基础属性 | 继承原版僵尸/尸壳 |

- 不会在阳光下燃烧。
- 白天、头顶可见天空、未下雨、未处于水中且天空光照至少为 14 时，每 40 tick（2 秒）恢复 1 点生命。
- 成功攻击生物后施加 30 秒“干渴”。
- 当前没有专用实体掉落表，因此不会使用原版尸壳掉落表。

### 怨渊溺尸

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:abyssal_drowned` |
| 刷怪蛋 ID | `spd:abyssal_drowned_spawn_egg` |
| 生成注入 | 整个主世界，权重 35，每组 1～2 只 |
| 实际落地条件 | 水中、Y ≤ 30，并满足原版溺尸生成规则 |
| 基础属性 | 继承原版溺尸 |

- 在水中追击 8 格内玩家时，每 tick 将玩家轻微拉向自身并向下拖拽。
- 在水中成功击中玩家后，会额外施加一次更强的水平及向下拉力。
- 在水中且周围横向 2 格、向下 2 格至向上 1 格范围内存在怨渍块时，持续刷新隐身效果。
- 当前没有专用实体掉落表，因此不会使用原版溺尸掉落表。

### 怨蚀蠹虫

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:abyssal_eroded_silverfish` |
| 刷怪蛋 ID | `spd:abyssal_eroded_silverfish_spawn_egg` |
| 自然生成 | 当前没有生物群系刷怪注入 |
| 其他出现方式 | 刷怪蛋或孕怨蚀岩爆发 |
| 基础属性 | 继承原版蠹虫 |

- 在允许生物破坏方块时，每 40 tick（2 秒）尝试 12 次，在自身周围 X/Y/Z 各 ±2 格范围寻找 `spd:erodible_blocks` 标签内的方块；每轮最多将一个变成孕怨蚀岩。
- 每次成功受伤都会扫描 X/Y/Z 各 ±8 格的立方区域，引爆其中所有孕怨蚀岩。
- 每个被引爆的孕怨蚀岩生成 1～2 只怨蚀蠹虫，单次受伤事件最多生成 64 只，同时播放音效及粒子。
- 当前没有专用实体掉落表。

### 怨骸爬噬者

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:grudge_remains_crawler` |
| 刷怪蛋 ID | `spd:grudge_remains_crawler_spawn_egg` |
| 生成注入 | 怨林、怨渊海刷怪表（地面刷怪，权重 60、每次 1～3 只，群系标签 `spd:grudge_remains_crawler_spawns`），详见《怨林群系 · 刷怪》与《怨渊海群系 · 刷怪》 |
| 阶数 | 三个融合等级：一阶 / 二阶 / 三阶；进食残骸与同类融合都会提升阶数 |
| 融合次数 | 单独计数（0～5，上限由**难度**决定）：**融合满难度要求的次数即进化**，见下文《进化》 |
| 基础属性 | 见下文《属性》 |

#### 属性

| 项目 | 一阶 | 二阶 | 三阶 |
| --- | ---: | ---: | ---: |
| 最大生命 | 4 点（2 颗心） | 8 点（4 颗心） | 12 点（6 颗心） |
| 攻击力 | 2 点 | 2 点 | 2 点 |
| 体型倍率 | 0.85× | 1.15× | 1.45× |

- 半颗心记为 1 点：一/二/三阶分别为 4 / 8 / 12 点，即 2 / 4 / 6 颗心，每提升一阶固定 +4 点。
- 移动速度为 `0.28`；原版蠹虫为 `0.25`，因此“比蠹虫快一点”。
- 体型每升一阶都明显变大：一/二/三阶为 `0.85×` / `1.15×` / `1.45×`。碰撞箱与视高同步放大、模型跟着缩放，都出自 `getScale()` 这一处覆写（渲染器里**不能**再乘一次，否则会双重放大）。

#### 行为基调：不主动攻击，见到模组外活体就逃

- **没有任何主动索敌**：目标选择器里只剩「被打之后的还手」。没挨打时它永远没有目标，因此永远不会主动发起战斗——原来那套「按玩家怨恨值锁定玩家」的目标 AI（`SenseGrudgeTargetGoal`）已按需求删除。
- 反过来，它见到**一切不属于 `spd` 命名空间的活体**都会跑开：原版动物、原版怪物、其它模组的生物，**以及玩家**。判定入口是 `entity/ai/SpdPrey#isForeignLivingEntity`，与「模组生物敌视非模组生物」共用同一套命名空间规则。
- 具体数值：8 格内发现威胁就开始逃（寻路速度 ×1.3），逃到 14 格外收工；搜索每 10 tick 一次并按实体 id 相位错开。**没有**用原版 `AvoidEntityGoal`——它在 `canUse()` 里每 tick 查一次实体列表，而爬噬者是 1～3 只成组刷出来的群居怪。
- 玩家的“怨恨值”（`entity/GrudgeSense`）仍按原规则累积与衰减，但**当前没有任何 AI 消费它**：这套判定本来就是为爬噬者的仇恨感知写的，随该 AI 一起停用，接口原样保留给后续内容。

#### 残骸趋性（进食）

- 对三种东西有极强的吸引力，会主动爬过去吞噬：`spd:grudge_stigma`（怨渍块）方块、`spd:grudge_fleece`（怨绒）掉落物，以及任何死亡生物的掉落物（物品实体）。
- 每吞噬一次升一阶（最多三阶）并恢复生命值；满阶后继续吞噬只回血。逃跑的优先级高于进食，因此逃跑路上不会顺路捡垃圾。

#### 群体融合

- 两只**还没融满**（次数上限与融合概率都随难度变化，见《SPD 难度》）的爬噬者靠近时，有概率融合成一只更高一阶的个体。
- **融合不看体型**：一阶可以和二阶、三阶合并，结果取两者中较高的一阶 +1；融合次数同理取较高者 +1。
- 融合瞬间新个体短暂无敌，并向周围释放一次“怨恨脉冲”：对附近生物施加 `spd:grudge`（怨恨），怨恨会驱使附近生物攻击它。
- 融合是消耗性的：两只个体消失，在中间位置留下更高一阶的一只。

#### 进化（融合满难度要求的次数）

- 融合次数达到**当前难度**的要求（普通 3 次、有点难 2 次、最难档 1 次）后不再产出爬噬者：新个体原地进入 **1.5 秒（30 tick）进化前摇**，期间定住不动、无敌，粒子从脚下向外扩张。
- 前摇结束时随机进化成一只**比较高级的感染生物**：怨骸末影 30%、赤臂裂口者 30%、怨骸守卫者 20%、怨渊溺尸 20%（权重见 `GrudgeRemainsCrawlerEntity#EVOLUTION_POOL`）。**觉醒态（Boss）与怨骸僵尸 / 怨烬尸壳不在池子里**——前者不该由食腐生物随机刷出，后者算不上“比较高级”；要加回来只需往那张表里加一条。
- 演出：新身体走一次「血肉重构」特效（与觉醒态挨重击时的再生同一套），配 SCULK 粒子与 `warden_emerge` 音效；进化出来的个体**不参与自然消失**，玩家赶到时不会只剩一堆粒子。
- 兜底：万一结果实体创建失败，这只三阶爬噬者会原地解除无敌、恢复正常 AI，而不是让两只融合体凭空消失。进化前摇的剩余时间写进 NBT，因此在前摇中存档、读档后能接着进化。

#### 还手（唯一的攻击手段）

- 只有**被打中之后**才会还手（`HurtByTargetGoal`）：撕咬造成近战物理伤害，并给目标挂上“怨念注入”`spd:grudge_injection`（持续掉血，并让目标在效果期间持续处于 `spd:grudge` 怨恨状态）——这就是本模组表达“降低理智”的方式，模组里没有独立的理智数值系统。
- 还手期间不再逃跑：近战行为目标的优先级高于逃跑。

### 血肉碎块

> **已停用（按用户要求）**：怨骸爬噬者原本「受击溅射碎块 / 死亡崩解成碎块 → 碎块落地 5 秒后重新聚合成一只一阶爬噬者」这条循环已**整体移除**，也就是“打死它反而多出一只”不再存在。爬噬者现在受击与死亡都不会喷出任何碎块（代码里的 `spawnFleshChunks`、`aggregate()` 与相关常量都已删除）。

`spd:grudge_flesh_chunk` 实体类型仍然注册着，但它现在**没有任何产生来源**。它自身的两个表现（落地污染地形、被火 / 岩浆 / 净水清除）保留在代码里，以便日后需要时重新接上来源：

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:grudge_flesh_chunk` |
| 产生方式 | **无**（原有来源已移除） |
| 落地表现 | 一小块“临时怨渍块”，外观取自 `spd:grudge_stigma`（怨渍块） |

- 被甩出后受重力影响落地；落地后表现为一小块“临时怨渍块”，并每 1 秒污染一次脚下地形。
- **不再聚合**：落地后不会重新长成爬噬者。

- 清除方式：被火烧或接触岩浆，或玩家身上带有 `spd:purified`（净水）效果时靠近它（半径 6 格），都会让它永久消失，不再聚合。它没有生命值，普通攻击与爆炸都打不散，只有上述两种方式能清掉它。

### 赤臂裂口者

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:crimson_ripper` |
| 刷怪蛋 ID | `spd:crimson_ripper_spawn_egg` |
| 生成注入 | 怨林、怨渊海刷怪表（地面刷怪，权重 30、每次 1 只，群系标签 `spd:crimson_ripper_spawns`） |
| 基础属性 | 生命 25、攻击力 13、攻击击退 1.0（约 5 格）、移速 0.30 |
| 模型 / 动画 / 贴图 | 用户提供的 `crimson_ripper.geo.json`、`crimson_ripper.png`，`idle` / `walk` / `attack` / `spit` 四段动画 |

- **近距离攻击**：目标进入 4 格内时使用近战；每次命中造成 13 点伤害，并借由 `Attributes.ATTACK_KNOCKBACK = 1.0` 把目标拍飞约 5 格。
- **远距离喷吐**：目标在 4 格以外时使用喷吐。喷出的粘液弹命中造成 2 点伤害，并附加 5 秒缓慢 II、5 秒虚弱 II、5 秒中毒 I；有 30% 概率额外造成 30 秒黑暗 I。
- 与模组其他怪物一样，会主动猎杀非 `spd` 命名空间的生物，同时也会攻击玩家。
- 贴图使用用户提供的 `assets/spd/textures/entity/crimson_ripper.png`（256×256）。

### 怨骸末影

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:grievewraith`（基础与三种变种） |
| 刷怪蛋 ID | `spd:grievewraith_spawn_egg` |
| 模型 | 用户提供的 GeckoLib 骨骼 `geo/grievewraith.geo.json`，动画片段 `idle` / `walk` / `roar` / `wing_spread` / `wing_flap` |
| 生成 | 感染群系（怨林、怨渊海）以及沙漠 / 恶地；亮度 ≤ 7、Y ≤ 40；权重 8、每次 1 只 |
| 变种 | `variant` 同步值 0 默认 / 1 溺怨 / 2 烬怨 / 3 藤怨，仅贴图与少量行为不同 |

**属性**：生命 60、护甲 6、攻击 8、移速 0.35、攻击距离 3.5 格、仇恨范围 24 格、抗击退 50%。

**攻击距离的实现**：原版 `Mob.getAttackBoundingBox` 用固定常量 `DEFAULT_ATTACK_REACH`（= √2.04 − 0.6 ≈ 0.83）膨胀判定箱，等价于中心到中心约 1.43 格——所以**光设 `ENTITY_INTERACTION_RANGE` 属性是没有用的**。这里覆写了 `getAttackBoundingBox()`，改用该属性并按原版同样的换算扣掉双方半宽（0.3 + 0.3），3.5 格才真正生效。

**凝视的 AI 旗标**：`GazeGoal` **故意不声明 `Goal.Flag.LOOK`**。声明了就会把 `MeleeAttackGoal`（需要 MOVE + LOOK）永久挡在门外——凝视只要有目标就一直满足 `canUse`，LOOK 旗标被长期占用，而 `GoalSelector` 只允许优先级更高的目标抢占旗标，`MeleeAttackGoal` 优先级更低，于是永远无法启动，表现就是**只会闪现/处决、从不近战**。凝视是并行的被动行为，直接调 `LookControl` 即可。

**眼中的恨火（Photon2）**：眼睛位置由模型几何量得（头骨 cube 2 的 y 为 48～56 单位、前表面 z = −11 单位；但头和 cube 都带 22.5° 的 X 轴旋转，最终眼睛中心在脚底上方约 3.10 格、身前约 0.84 格，再留约 0.1 格前向余量避免与脸部三角面深度打架，两眼左右各偏 0.16 格）。这里**不用原版粒子**，而是用 **Photon2** 这个 GPU 粒子/特效引擎：给每只眼睛各挂一个 `EntityEffectExecutor`——Photon2 专为模组提供的“把特效钉在实体上”的 API，它会把特效根节点固定在 `entity.getEyePosition()` 上并按 `AutoRotate.LOOK` 跟随视线旋转。两眼的世界坐标偏移由我们自己每 tick 写入（`offset` 是世界轴对齐的、不随实体旋转，所以必须按朝向算），并乘上 `getScale()` 以适配觉醒态的 1.5 倍体型。表现分两档：平时只是暗红的余烬（缩放 0.85），一旦凝视锁定就烧起来（缩放 1.0），配合已有的 `grudge_gaze` 屏幕扭曲与凝视音效形成“被盯上”的压迫感。特效资源是 `assets/spd/fx/hatefire_eyes.fx`（常驻余烬）与 `hatefire_eyes_flare.fx`（**点燃瞬间的一次性爆燃**，锁定开始时每只眼睛放一次——这一次“突然烧起来”是压迫感的关键）。格式是 Photon2 自己的 **gzip 压缩 NBT**，正常应由它的编辑器导出；这两个文件是**离线生成**的：用 Photon2 自己的序列化 API 构造后写盘，再按 `FXHelper.loadFX` 的同一条路径（`NbtIo.readCompressed` + `FX.deserializeNBT`）读回校验过，独立复核也确认了根标签、关键字段与贴图引用。粒子贴图用的是 Photon2 自带的 `photon:textures/particle/circle.png`（柔边白色圆点），没有新增任何美术素材。若文件缺失，代码只在日志里警告一次并安静跳过，不会崩游戏。

**怨恨凝视**（核心机制，把原版“不要看它”反转成“玩家盯住它才会挨打”）：怨骸末影默认对玩家中立，不会因为看见玩家就开打。它靠两个行为目标把对视演出来——`SeekGazeGoal` 每 20 tick 重算一次「玩家视线正中央」的落点：玩家此刻没在看它时就直接**闪现**过去（落点优先取视线正前方约 4 格处站得住的地面格；玩家在飞、或正对着一堵墙时退为视线上的一个点，由原版 `randomTeleport` 自己往下贴到最近的地面），闪现落位后立刻 `lookAt(..., 360, 360)` 转身正对玩家，原地留一块怨渍块并播闪现音效；只有落点被判为不安全时才退回「走过去」的老逻辑。**玩家躲视线也没用**：它每秒都会再闪回你眼前 —— 这就是「它会一直尝试与我对视」。`GazeGoal` 每 2 tick 做一次「玩家是否正在看我」的双向判定（固定 41° 视线锥 + 「玩家→它」「它→玩家」两次射线），并累计玩家已经看了它多久；对视期间它站定不动（任何走位 / 闪现都只会把自己带出玩家视线、把计时打回 0）。

节奏：对上眼第 1 tick 播凝视音效并点亮红眼（客户端 Photon2 特效）；随后逐级挂上「怨念侵蚀」（掉血 + 屏幕血红扭曲，等级一路爬到 IV），侵蚀的起步与加深节奏随难度变化；**盯满该难度要求的时长**（普通 5 秒、超简单 3 秒、最难档 10 秒，见《SPD 难度》）时把玩家设为目标并立刻**处决闪现**（瞬移到背后，14 点伤害 + 3 秒「心智侵蚀」），此后按普通近战追杀。

打断规则（四条都是踩过的坑）：

- 玩家移开视线、躲到墙后、或跑出 24 格 → 计时清零（重新对上眼要重新攒满那一段时长）；但**先给 0.25 秒宽限**（`GAZE_LOST_GRACE_TICKS`）：`hasLineOfSight` 的射线会被路过的生物、粒子或玩家一瞬间的手抖挡掉一 tick，一次判定失败就清零会让 5 秒永远攒不满（表现就是「它一直盯着我却不还手」）。
- **只有被盯着的那位还手才算打断**：`hurt` 里仅当伤害来源正是当前盯着的那位时才清计时。以前是任何一次 `hurt` 都清零，而怨骸末影自己就会周期性受伤（白天阳光每 20 tick 2 点、溺怨变种离水每 20 tick 1 点、站在怨棘上每秒 1 点），任何一条都会让玩家的对视计时永远攒不满。
- **创造模式的玩家同样有效**（只排除旁观）：`canBeGazed` 不再排除创造模式，`disengageLostPlayerTarget` 也用 `canBeGazed` 而不是 `canAttack` —— 后者对创造模式和和平难度恒为 false，会让处决打完的下一 tick 就把目标清掉，于是「瞪完一眼又变回雕像」。创造模式的无敌照旧由原版 `Player.hurt` 保证：对视、处决、追杀全部照常发生，只是伤害进不去（调试与录像时能看到完整演出）。
- **猎物 AI 让位**：`SpdPreyTargetGoal` 在 `isBusyGazing()` 为真时不再索敌 —— 凝视只要有目标就会结束（`GazeGoal` 要求 `getTarget() == null`），否则一只路过的牛 / 羊就能把玩家攒到一半的对视计时打断。

**怨恨闪现**：目标在 12 格内且距离超过 4 格时瞬移，优先落到目标背后或侧方；原地留下 1 块怨渍块，落点放出一圈小范围击退冲击波。

**三阶段攻击**：近战在「镰刃横斩」（8 点 + 3 秒流血）与「怨恨突刺」（6 点，用魔法伤害实现**无法被盾牌格挡**，并带 3 格前冲）之间交替；处决闪现与**俯冲斩**（从 4 格以上滑翔突进，落地 10 点 + 半径 3 格震波 4 点 + 3～4 块怨渍块）是独立触发的技能。

**怨恨拾骨**：会主动捡拾地上的怨凝粒、怨绒与骨头，最多叠 3 层，每层 +2 攻击力并回复 6 点生命——不清理战场它就越打越强。

**抗性与弱点**：免疫跌落伤害、中毒与流血；烬怨变种免疫火焰；受火焰伤害 ×1.5、被带「净水」效果的玩家打中 ×2、白天暴露在阳光下每秒掉 2 点血。

**怨骸末影·觉醒态**（`spd:awakened_grievewraith`，Boss）：体型 1.5 倍、生命 150、攻击 12，常驻半径 8 格的「怨恨领域」（领域内玩家无法使用末影珍珠与紫颂果），处决斩升级为**怨恨收割**（格挡可减到 6 点，否则 20 点无视护甲的魔法伤害）。

**掉落**（设计稿第五节，`spd:entities/grievewraith`）：

| 掉落物 | 概率 | 数量 |
| --- | ---: | ---: |
| 怨骸骨片 `spd:grudge_bone_shard` | 100% | 1～3 |
| 怨凝粒 `spd:grudge_condensate` | 60% | 1～2 |
| 镰刃残骸 `spd:scythe_blade_remains` | 25% | 1 |
| 萎缩翼膜 `spd:shrivelled_wing_membrane` | 10% | 1 |
| 恨火核心 `spd:hatefire_core` | 5% | 1 |

两个怨骸骨片可无序合成一个怨骨柄（`spd:grudge_bone_handle_from_shards`），即设计稿给「怨骨柄」指定的高级替代配方。觉醒态另有一张掉落表（`spd:entities/awakened_grievewraith`）：同样五项但更丰厚——骨片 2～4 与凝粒 1～3 必掉，镰刃 50%、翼膜 25%、核心 12%。这套 Boss 数值是设计稿没写、由掉落表按“更高价值”外推的。

**音效**：模组首批自定义音频（此前所有声音都复用原版 `SoundEvents`）。四段 Ogg Vorbis 放在 `assets/spd/sounds/entity/grievewraith/`，由 `assets/spd/sounds.json` 映射，注册在 `SpdSounds` 里：待机（骨骼摩擦 + 液金滴落，走 `getAmbientSound`）、凝视锁定（心跳与金属嗡鸣，**锁定一开始就播放**，音频约 7.8 秒，覆盖普通档的 5 秒锁定并留有余韵）、怨恨闪现（金属撕裂 + 叹息）、死亡（骨架崩解 + 释然叹息，走 `getDeathSound`）。四段都带字幕。注意：Minecraft 用 JOrbis 解码，**只认 Ogg Vorbis、不认 MP3**，用户提供的 MP3 已用 ffmpeg（libvorbis，44.1 kHz 单声道）转码。

**翅膀与飞行**：动画文件里有 `wing_spread`（一次性播完停在最后一帧，对应 `hold_on_last_frame`）与 `wing_flap`（循环）两段。基础形态只在**俯冲**时展开翅膀滑翔；觉醒态则真正飞起来——只要有攻击目标就取消重力，把自己拉到目标眼部上方约两格处悬停、并借地面寻路滑翔接近，移动时振翅（`wing_flap`）、悬停时保持展翅（`wing_spread`），失去目标就落回地面。飞行状态走同步数据，否则渲染端选不出动画。**这是“悬停 + 滑翔”，不是完整的三维飞行寻路**（那需要替换 `MoveControl` 与飞行导航）。

> **尚未落地的部分**：设计稿里消耗怨骸末影掉落物的衍生物品（怨骸镰、怨恨滑翔翼、怨渊灯笼）还没做。

## 状态效果

### 歇斯底里

- 效果 ID：`spd:hysteria`
- 类型：增益。
- 总攻击伤害 +20%。
- 总护甲值 +20%。
- 最大生命值 +50%。
- 怨骸僵尸站在感染方块上时获得并持续刷新该效果。

### 怨恨

- 效果 ID：`spd:grudge`
- 类型：减益，怨棘施加 30 秒。
- 只对有 AI 的 `Mob` 实体执行主动攻击逻辑；玩家等非 `Mob` 生物虽然可显示效果，但不会由该逻辑自动选取目标。
- 每 10 tick（0.5 秒）在 16 格内寻找最近的有效生物作为目标，并以 1.15 的导航速度追击。
- 没有攻击伤害属性的被动生物会使用兜底攻击：每 20 tick（1 秒）近战造成 2 点伤害。
- 不会选择自身、死亡、旁观、无敌或创造模式玩家为目标；效果结束时清除强制攻击目标。
- 带有怨恨的生物对另一生物造成有效伤害后，受害者获得 30 秒“仇恨”。

### 仇恨

- 效果 ID：`spd:hatred`
- 类型：增益标记，持续 30 秒。
- 当前只作为“被怨恨生物攻击过”的标记，本身没有属性修饰或主动攻击行为，也不会单独继续传播。

### 干渴

- 效果 ID：`spd:thirst`
- 类型：减益，怨烬尸壳攻击后施加 30 秒。
- 玩家无法开始或继续食用任何带食物组件的物品，也不能食用蛋糕。
- 玩家无法使用工具、武器、弓弩类投射武器、钓鱼竿、打火石、刷子、望远镜和盾牌；相关挖掘、攻击及交互会被阻止。
- 客户端显示 VHS 风格的模糊、色差、扫描线和噪点后处理。该效果优先于噬怨肉颚的黑白压暗效果。

### 溺怨

- 效果 ID：`spd:drowning_grudge`
- 类型：减益。在怨渊海的水下每停留 15 秒提升一级，最高 III 级。
- 该群系的水下不会因为氧气耗尽而窒息（`LivingBreatheEvent` 被改为可以呼吸），改为积累溺怨。
- 满级后：挖掘速度 −45%、攻击速度 −30%，脚下与视野边缘出现黑色触手幻觉（客户端后处理），并循环播放不存在的溺尸低语。
- 离开水面后不再刷新，效果在剩余时间内自然消退。
- 效果本身不带属性修饰器，减速由事件监听在满级时施加，因此低等级只有警示作用。

### 净水

- 效果 ID：`spd:purified`
- 类型：增益，饮用净水药水后获得 90 秒。
- 效果期间不会积累溺怨；净水药水本身会立刻清除已有的溺怨。

### 怨念注入

- 效果 ID：`spd:grudge_injection`
- 类型：减益，由怨骸爬噬者的撕咬攻击施加——它不主动出击，因此只可能来自「被打之后的还手」（见上文《怨骸爬噬者 · 还手》）。
- 持续 10 秒；每 2 秒造成一次 1 点魔法伤害，即效果期间持续掉血。
- 每次掉血同时刷新 3 秒 `spd:grudge`（怨恨），因此效果期间目标始终处于怨恨状态，会“降低理智”地被迫攻击：本模组没有独立的理智数值系统，这一点完全由掉血加怨恨状态表达。

## 感染与生态机制

当前 `spd:infectious_blocks` 标签只包含：

```text
spd:grudge_shrine_bricks
```

因此，目前只有怨祠砖能够：

- 作为怨骸僵尸及怨蚀蠹虫生成判定中的感染地面；
- 让怨骸僵尸刷新歇斯底里；
- 支撑怨缠藤。

侵蚀目标由 `spd:erodible_blocks` 标签定义：

```text
minecraft:stone
spd:grudge_eroded_rock
spd:grudge_abyssal_deepslate
```

怨蚀蠹虫会把标签内的方块侵蚀成孕怨蚀岩，因此感染群系地下的怨蚀岩（石头层）与怨渊板岩（深板岩层）现在都能被转化；原版深板岩等未列入的方块不受影响，数据包可以自行扩写该标签。

怨祠砖**不再具有感染扩散能力**。早期版本会在放置时排一个 2400 tick（2 分钟）后的方块刻，把上、下、东、西、南、北六个相邻方块转化为怨祠砖，被转化的方块再继续感染它们的邻居——也就是无上界地向外扩张。它既是设计上不需要的行为，也是本模组最重的性能负担之一：永久方块刻的数量随砖块体积一起增长，并且每 2 分钟成片触发一次 `setBlock` 级联（光照 + 6 次邻居更新）。按用户要求，这条路径已**整体移除**：`GrudgeShrineBricksBlock` 里的 `tick` / `neighborChanged` / `spreadToNeighbors` / `canInfect` 与 `SPREAD_INTERVAL_TICKS` 常量都不复存在，现在它只是一块普通装饰方块。

怨祠砖现在唯一的自动行为是**放置时**有 30% 概率在正上方长出一节怨缠藤——一次性的竖向装饰，不会把别的方块变成怨祠砖。怨缠藤自身每 30 秒向上长一节、最高 16 节，属于与海带同类的“生长”，同样不是感染。

怨祠砖在怨林中以散落的“怨祠斑块”形式自然生成（见《怨林群系》）；此外沉没怨祠与怨骸末影巢穴也大量使用它作为建材。因为不再扩散，砖块只会出现在这些世界生成结构与玩家自己放置的地方。

## 怨林群系

```text
注册 ID：spd:grudge_grove
中/英文名：怨林 / Grudge Grove
```

怨林是模组目前唯一的自定义生物群系，通过 TerraBlender 以权重 `2`（区域偏移 `0.35`）注入主世界。
**环境音乐**：走进怨林会响起本模组的感染群系背景乐（`spd:music.grudge_grove`，约 176 秒），播完立刻接下一遍，
所以是**循环播放**；它会让原版的森林音乐让位，走出群系就恢复原版音乐。

气候参数为：

```text
温度 COOL / 湿度 HUMID / 大陆性 MID_INLAND
侵蚀度 EROSION_1 / 怪异度 MID_SLICE_NORMAL_ASCENDING / 深度 FULL_RANGE
```

群系同时加入 `#minecraft:is_overworld` 与 `#minecraft:is_forest` 标签（NeoForge 会镜像为 `c:is_overworld`、`c:is_forest`），因此可以生成要塞、废弃矿井和标准传送门遗迹。

### 地表

地表由模组地表规则替换，而非 TerraBlender 的默认主世界规则：

| 位置 | 方块 |
| --- | --- |
| 水面及以上的表层 | 抱有恨意的草方块 |
| 水下表层 | 怨壤 |
| 表层以下 1～3 格 | 怨壤 |
| 更深 | 怨蚀岩；深板岩层替换为怨渊板岩（基岩层仍由原版规则生成） |

整条岩石柱都被替换，因此三种石块都加入了 `#minecraft:base_stone_overworld`；矿石的替换目标按岩石所在层位分配：怨蚀岩（浅层石头位）→ `#minecraft:stone_ore_replaceables`，怨渊板岩（深板岩位）→ `#minecraft:deepslate_ore_replaceables`，而深海里两层都可能出现的怨渊海岩原先只登记在 `base_stone_overworld`，矿石换不掉它——本次把它补进了这两个标签。矿石以及泥土、砂砾、花岗岩、闪长岩、安山岩、凝灰岩团簇照常在感染群系的地下生成。

**地表不再冒出矿石**：感染群系的地表是裸岩，而岩石又可以被矿石替换，于是原版矿石会直接长在地面上（`ore_iron_upper` 的高度范围是 Y 80～384、`ore_coal_lower` 是 Y 0～192，都覆盖地表高度），看起来像地上凭空冒出一块铁矿。修法不是删掉矿石，而是给矿石的放置参数追加 `minecraft:surface_relative_threshold_filter`：该谓词的 `min_inclusive`/`max_inclusive` 是**相对地表高度的偏移**（判定式为 `地表 + min ≤ y ≤ 地表 + max`），所以 `max_inclusive: -8` 就表示“必须位于地表以下至少 8 格”。`heightmap` 取 `OCEAN_FLOOR_WG`（世界生成期的固体地表、忽略水），因此怨渊海的海床也被当作地表，矿石不会贴着海床露出来。

具体做法：16 个原版矿石的 placed_feature 在 `spd` 命名空间下做了同名副本（`spd:ore_iron_upper`、`spd:ore_diamond_buried` 等，内容只在 `placement` 末尾多这一项谓词），模组自己的 7 个矿石特征（`spd:scarlet_grudge_ore` 与六个 `spd:hateful_*_ore`）则直接就地追加；两个群系的特征表已全部改用这些副本。**这一改动只动了过滤谓词，没动分布**：当时地下矿石的簇数与 Y 范围原样保留，只有靠近地表的那些被拒掉了（模组那 7 种矿脉后来另做过一轮调整：簇数上调、深度下限下压，见下文《世界生成内容》表）。砂砾 / 花岗岩 / 闪长岩 / 安山岩 / 凝灰岩这 8 种岩石团簇**没有**加过滤，如果也想让它们不露头，说一声即可。

### 世界生成内容

| 内容 | 特征 ID | 生成方式 |
| --- | --- | --- |
| 怨髓树 | `spd:grudge_grove_trees` | 每区块 9 次尝试，树干高 9～16，叶为恨芒叶，树下泥土为抱有恨意的泥土 |
| 怨纤草 | `spd:grudge_grove_plants` | 每区块 24 次尝试、8 分之 1 概率 |
| 怨簇矮草 | `spd:grudge_grove_short_grass` | 每区块 10 次成簇生成 |
| 怨棘 | `spd:grudge_grove_thorns` | 每区块 4 次尝试、6 分之 1 概率 |
| 怨祠斑块 | `spd:grudge_grove_shrine_patch` | 每区块 1 次尝试、12 分之 1 概率；半径 2～5 的怨祠砖斑块，25% 概率在其上播种怨缠藤 |
| 怨蚀岩巨石 | `spd:grudge_grove_rocks` | 每区块 2 次，地表格 |
| 遗恨巨石 | `spd:grudge_grove_regret_rocks` | 每区块 4 分之 1 概率，地表格 |
| 赤怨矿脉 | `spd:scarlet_grudge_ore` | 地下 9 簇，大小 4，Y −60～32 |
| 饱含恨意的铁矿石 | `spd:hateful_iron_ore` | 地下 12 簇，大小 8，Y −60～80 |
| 饱含恨意的金矿石 | `spd:hateful_gold_ore` | 地下 5 簇，大小 6，Y −60～32 |
| 饱含恨意的红石矿石 | `spd:hateful_redstone_ore` | 地下 8 簇，大小 7，Y −60～16 |
| 饱含恨意的青金石矿石 | `spd:hateful_lapis_ore` | 地下 3 簇，大小 6，Y −32～32 |
| 饱含恨意的钻石矿石 | `spd:hateful_diamond_ore` | 地下 3 簇，大小 4，Y −60～16 |
| 饱含恨意的绿宝石矿石 | `spd:hateful_emerald_ore` | 地下 9 簇，大小 3，Y −48～64 |
| 抱有恨意的泥土 | `spd:hateful_dirt_ore` | 取代原版 `minecraft:ore_dirt`：地下 7 簇，大小 12，Y 0～160（放置参数照抄原版，仅把团块尺寸从 33 收到 12 以降低生成开销） |

上述矿石的 `discard_chance_on_air_exposure` 均为 0，即暴露在空气中也不会消失。**这 7 个 placed_feature 由两座感染群系共用**：怨林与怨渊海的 `UNDERGROUND_ORES` 阶段都列出了它们（以及 16 个原版矿石的 `spd` 副本），所以“遗恨 → 留痕”与“赤怨矿脉 → 黯蚀液金”两条主线在怨渊海地下同样可以直接开采，涌泉伴生的赤怨矿脉只是额外的高产点位。与最初的配置相比，7 种矿脉的簇数都上调了（见上表），且除青金石外的六种把下限压到了 Y −60 或更低，以覆盖怨渊海那条一直延伸到 Y −60 的深海岩柱。

**实测**（开发服务端，种子 123456789，单个区块的 Y −64～127 岩柱，用 RCON 的 `fill … air replace <矿石>` 计数）：怨林数到赤怨矿脉 12、恨意铁 59、恨意金 21、恨意红石 38、恨意青金石 10、恨意钻石 4、恨意绿宝石 9；怨渊海同规格的区块数到 7 / 56 / 21 / 26 / 10 / 5 / 6。两座感染群系的地下都稳定产出全部 7 种模组矿石。

### 音效与粒子

- 背景音乐沿用原版森林音乐 `minecraft:music.overworld.forest`。
- 环境粒子为 `minecraft:ash`，概率 `0.05`。
- 雾色、天色、水色保持原有的深灰暗色调，洞穴氛围音沿用 `minecraft:ambient.cave`。

### 刷怪

| 类别 | 内容 |
| --- | --- |
| 怪物 | 怨骸僵尸权重 95、蜘蛛/苦力怕/骷髅各 100（怨骸僵尸只有站在怨祠斑块等感染方块上才能落地）；怨骸爬噬者也已加入地面刷怪（权重 60、每次 1～3 只）；赤臂裂口者权重 30、每次 1 只（群系标签 `spd:crimson_ripper_spawns`） |
| 被动 | 羊、猪、鸡、牛 |
| 环境 | 蝙蝠 |
| 地下水生 | 发光鱿鱼 |

## 怨渊海群系

```text
注册 ID：spd:abyssal_grudge_sea
中/英文名：怨渊海 / Abyssal Grudge Sea
```

怨渊海是模组的第二座自定义群系，同样通过 TerraBlender 注入主世界，气候参数为：

```text
温度 COOL / 湿度 HUMID / 大陆性 DEEP_OCEAN
侵蚀度 EROSION_1 / 怪异度 MID_SLICE_NORMAL_ASCENDING / 深度 FULL_RANGE
```

群系加入 `#minecraft:is_ocean`、`#minecraft:is_overworld` 与 `#minecraft:has_closer_water_fog`。**刻意没有加入 `#minecraft:is_deep_ocean`**，因此原版海底神殿不会在怨渊海生成，由“沉没的怨祠”取而代之。

### 水体与视觉

| 项目 | 数值 / 表现 |
| --- | --- |
| `water_color` | `#2F3B33`（浑浊暗灰绿） |
| `water_fog_color` | `#0A100D`（越往下越暗） |
| `fog_color` / `sky_color` | `#23282B` / `#2E3742` |
| 视野 | 属于 `#minecraft:has_closer_water_fog`，水下能见度显著缩短，形成贴地黑雾 |
| 粒子 | 水下持续飘散 `minecraft:ash`（黑色金属颗粒），并偶发 `minecraft:lava`（暗红色金属冷光） |

### 地形与植被

地表规则把海床表层与表层以下替换为**黯蚀黑砂**，海床以下的岩石柱则与怨林相同：石头替换为怨蚀岩、深板岩替换为怨渊板岩；再通过特征生成怨流沙斑块、血髓珊瑚、珊瑚扇与怨绞藻森林。

本次新增的怨渊海岩层、黯金沉泥淤泥层与恨脉海刺簇同样由特征在世界生成阶段铺设，因此可以覆盖地表规则写下的黯蚀黑砂。

| 内容 | 特征 ID | 生成方式 |
| --- | --- | --- |
| 怨绞藻森林 | `spd:grievetangle_kelp_forest` | 每区块 18 次尝试，海床上生成 2～13 节的怨绞藻 |
| 血髓珊瑚 | `spd:bloodmarrow_coral_patch` | 每区块 12 次尝试、每次 16 轮，水下成簇生长 |
| 血髓珊瑚扇 | `spd:bloodmarrow_coral_fan` | 每区块 8 次尝试、每次 8 轮 |
| 血髓珊瑚块 | `spd:bloodmarrow_coral_blocks` | 每区块 6 簇，直接嵌进黯蚀黑砂海床 |
| 怨流沙斑块 | `spd:grudge_quicksand_patch` | 每区块 4 次，替换海床表层 |
| 怨渊板岩矿脉 | `spd:grudge_abyssal_deepslate_blob` | 地下 8 簇、大小 12，Y −64～16，替换深板岩（深板岩层现已整体为怨渊板岩，因此该特征不再产生可见变化） |
| 液金涌泉 | `spd:quicksilver_vents` | 每区块 1 次尝试、1/14 概率 |
| 沉没的怨祠 | `spd:sunken_grievetemple` | 每区块 1 次尝试、1/40 概率 |
| 怨渊海岩层 | `spd:grudge_abyssal_rock_blob`、`spd:grudge_abyssal_rock_seabed` | 地下 3 簇、大小 16，Y −60～30，替换石头与深板岩层；海床另有 1 簇、大小 16 的平铺岩层，直接嵌进黯蚀黑砂 |
| 模组矿脉 | `spd:scarlet_grudge_ore` 与 6 个 `spd:hateful_*_ore` | 与怨林共用同一套 placed_feature（簇数与 Y 范围见《怨林群系 · 世界生成内容》）：地下 3～12 簇，除青金石外下限均为 Y −60 或更低，在海床以下的怨渊板岩 / 怨渊海岩里直接成脉 |
| 黯金沉泥淤泥层 | `spd:dark_gold_silt_layer` | 每区块 3 次，把黯蚀黑砂、沙砾与沙子的海床表层换成黯金沉泥，并在沉没怨祠周围铺一圈淤泥环带 |
| 恨脉海刺簇 | `spd:hatevein_sea_pickle` | 每区块 10 次尝试，在海床上成簇生长 1～4 株 |

**岩层先于矿脉生成（本次修掉的 bug）**：`UNDERGROUND_ORES` 阶段里特征严格按群系 JSON 的列表顺序执行，而原顺序把大小 16 的 `spd:grudge_abyssal_deepslate_blob` 与 `spd:grudge_abyssal_rock_blob` 排在整张矿脉表的**最后**——等于每次都用整片岩层把刚放好的矿脉又替换掉了，怨渊海地下因此几乎挖不到任何矿石。现在这两个岩层特征移到该阶段最前面，矿脉（含 16 个原版矿石副本与 7 个模组矿脉）排在它们之后，矿脉才能真正替换岩层成矿。

为避免海床在洞穴或临空边缘生成时大量下落并变成掉落物，黯蚀黑砂与怨流沙均不继承原版下落方块；怨流沙只保留无碰撞与减速效果。同时，怨绞藻与怨绞藻茎不再带有水源流体状态，放置后不会在方块内部填充水。怨渊海岩虽然保留重力，但地下与海床岩层的数量刻意保守，以免海床成片塌陷。

黯金沉泥淤泥层与恨脉海刺簇同在 `VEGETAL_DECORATION` 末尾，按群系 JSON 中的先后顺序执行，因此淤泥先铺好、海刺后长在其上。

### 液金涌泉

- 坐落于海床，由半径 2～3 的怨渊板岩外壳与中央 2～5 格高的黯蚀液金柱组成。
- 外壳周围会以 35% 概率把海床替换成赤怨矿脉，是最高效的深海采矿点。
- 站在黯蚀液金块上会持续受到 2 点高温伤害；玩家在涌泉周围 2 格内每秒额外受到 2 点高温伤害。

### 沉没的怨祠

- 半径 7、高 7 的密封祭坛：地基为怨渊板岩，墙体与屋顶为怨祠砖，**内部是空气而不是水**（外壳完全封闭，玩家需要自己破墙进入）。
- 中央祭坛放置一台**黯蚀反应釜残骸**（`spd:dark_erosion_reaction_vessel`），四角与中心环绕 16 块黯蚀液金块照明，因此内部不需要火把。
- 内部散落怨祠砖与怨渊板岩碎块。
- 周围海域由怨渊溺尸与怨骸守卫者把守（见刷怪表）。

### 刷怪

| 实体 | 生成方式 |
| --- | --- |
| 怨渊溺尸 | 怨渊海刷怪表权重 70（另有全局主世界注入权重 35，Y≤30） |
| 怨骸守卫者 | 怨渊海刷怪表权重 25（水中、Y≤40） |
| 怨骸爬噬者 | 怨渊海刷怪表权重 60（地面刷怪，每次 1～3 只，群系标签 `spd:grudge_remains_crawler_spawns`） |
| 赤臂裂口者 | 怨渊海刷怪表权重 30（地面刷怪，每次 1 只，群系标签 `spd:crimson_ripper_spawns`） |
| 原版生物 | 鳕鱼、鱿鱼、海豚、发光鱿鱼、蝙蝠，沿用原版深海刷怪表 |

### 怨骸守卫者

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:grudge_guardian` |
| 基础属性 | 继承原版溺尸；最大生命 40、攻击 5、护甲 6、抗击退 0.6 |
| 模型 | 复用怨渊溺尸的 GeckoLib 骨骼与动画，使用独立的金属化贴图 |
| 特性 | 命中生物时直接施加 20 秒两级“溺怨”，把玩家更快推向幻觉状态 |

## 怨渊海新方块

怨渊海新增四种方块，均可在 SPD 创造模式标签页取得。除恨脉海刺外都是深海建材，其中怨渊海岩与黯蚀海晶石带有**深度压力**机制：被搬运到浅水区后会崩解为普通沙砾。

| 名称 | 注册 ID | 有效工具 / 最低等级 | 硬度 | 核心机制 |
| --- | --- | --- | ---: | --- |
| 怨渊海岩 | `spd:grudge_abyssal_rock` | 镐 / 无限定 | 0.6 | 重力方块，下落时强制带动正下方一格（每块至多一次）；深度压力；两档视觉 |
| 黯蚀海晶石 | `spd:dark_eroded_sea_crystal` | 镐 / 石 | 1.5 | 需要正确工具才有掉落；深度压力 |
| 黯金沉泥 | `spd:dark_gold_silt` | 镐 或 锹 / 无限定 | 0.5 | 海床淤泥；黯蚀反应釜的矿石输入 |
| 恨脉海刺 | `spd:hatevein_sea_pickle` | 任意 / 瞬间破坏 | 0 | 海泡菜式叠层光源植物，替代原版海泡菜在该群系里的生态位 |

### 怨渊海岩

- 注册 ID：`spd:grudge_abyssal_rock`，属性基于原版沙子（音效为沙砾，硬度与抗性均为 `0.6`，不要求正确工具），因此像沙子一样受重力影响。
- 下落时会**强制把正下方那一格方块也变成下落实体**，形成一格深的天坑：把怨渊海岩放在实心地面上，2 tick 后下方方块被拽落，它自己随即下沉一格。堆叠 N 块最多造成 N 格深坑。
- 连锁边界：只有怨渊海岩自身会带动下方，**被带动的普通方块不会再带动它下面的方块**，因此普通岩层只被带走一格，不存在无限递归。
- **每块怨渊海岩至多带动一次**：带动前先把自身的 `spent` 状态属性置为 `true` 再下落，该状态会随下落实体落地一起写回，因此同一块岩块不会二次挖掘。
- 不会被带动的对象：空气、任何含流体的方块、基岩类不可破坏方块（`destroyTime < 0`）、带方块实体的方块（箱子、机器等），以及超出世界高度的位置。怨渊海岩之间互相带动，所以堆叠会逐格塌陷。
- 两个方块状态属性：`depth`（0 = 浅档 / 1 = 深档，见《视觉渐变》）与 `spent`（`false` / `true`，是否已经泄力）。

#### 视觉渐变

- 材质按 Y 高度分两档：`depth=0`（浅档）在 Y ≥ 20 使用，仍能看到少量水藻与斑驳锈迹；`depth=1`（深档）在 Y < 20 使用，方块被黑色液态金属完全包裹，表面有猩红流光流动。
- 放置、活塞推动、被上方掉落的方块替换以及相邻方块变化时都会重新按当前 Y 定档（`getStateForPlacement` + `updateShape` + `neighborChanged`，`tick` 内还有一次兜底纠正），因此状态不会错档。
- 贴图主题是“越深越危险”：Y=50 附近仍残留水藻与锈迹，Y=20 以下则完全是液态金属与猩红流光，材料本身就在警告玩家不要把它带到浅水。

#### 深度压力

- 作用对象为怨渊海岩与黯蚀海晶石：放置后每 40 tick（2 秒）自检一次。
- 自检时若方块位于 **Y ≥ 40**，它立刻崩解成普通的 `minecraft:gravel`（沙砾），并释放一团“怨恨气体”。
- 怨恨气体由 `minecraft:ash`（黑色金属颗粒）与 `minecraft:lava`（暗红余烬）粒子组成，沿用怨渊海群系的环境粒子；**4 格内的玩家**会获得 **10 秒**的“怨恨”（`spd:grudge`）效果。
- 只要还在 Y < 40，自检只续排下一轮，方块本身不发生变化。
- 设计目的：阻止玩家把深海建材成批搬运到浅水区使用——材料离开深水就会崩解，并顺带惩罚搬运者。

### 黯蚀海晶石

- 注册 ID：`spd:dark_eroded_sea_crystal`，怨渊海的深海高级建材，外观为液态金属包裹的晶体。
- 属性基于石头，硬度为 `1.5`，需要镐且要求石级或更高等级才能获得掉落。
- 同样受深度压力约束：每 40 tick 自检一次，位于 Y ≥ 40 时崩解为沙砾并释放怨恨气体。

### 黯金沉泥

- 注册 ID：`spd:dark_gold_silt`，海床淤泥方块，可放置、可挖取获得自身。
- 镐与锹都是有效工具，没有额外采掘等级要求；硬度 `0.5`。
- 是黯蚀反应釜的矿石输入：放入 1 个，10 秒后有 80% 概率产出 1 种副产物（钻石 5%、下界合金锭 1%，其余 74% 由 11 种常见副产物平分，常见的那档每次 1~2 个），20% 无产出，但输入照常消耗。
- 在海床以及“沉没的怨祠”周围以淤泥层形式自然生成（见《怨渊海群系 · 地形与植被》）。

### 恨脉海刺

- 注册 ID：`spd:hatevein_sea_pickle`，行为照原版海泡菜：可叠 1～4 株、只在水下存活、亮度随数量提升、可用骨粉增殖。
- 亮度为 `3 + 3 × 株数`，即 1～4 株分别为 6 / 9 / 12 / 15；`waterlogged=false`（脱水）时为 0，即“已死”的海刺不发光。
- 骨粉增殖会在 2 格半径内寻找水下海床播种本模组海刺（与原版相同的 1/6 概率）；一株都没种上时才退回原版逻辑，因此不会种出原版海泡菜。
- 它替代的是原版海泡菜在怨渊海群系里的生态位：怨渊海不是 warm ocean，原版海泡菜本来就不会在该群系生成，因此这是“补位”而不是删除原版方块。

## 感染群系岩石替换

怨林与怨渊海（统称“感染群系”）的整条岩石柱都会被替换：

| 原版方块 | 替换为 | 说明 |
| --- | --- | --- |
| 石头 | 怨蚀岩 `spd:grudge_eroded_rock` | 属性基于石头，挖掘手感与原版石头一致 |
| 深板岩 | 怨渊板岩 `spd:grudge_abyssal_deepslate` | 分层曲线与原版深板岩完全相同 |

- 分层沿用原版 `minecraft:overworld` 中的 `minecraft:deepslate` 随机梯度：Y ≤ 0 恒为深板岩层、Y ≥ 8 恒为石头层、中间随机过渡，因此替换边界与原版深板岩逐块一致。
- 基岩层不受影响：`minecraft:bedrock_floor` 曲线范围内模组规则不返回方块状态，交还原版规则处理。
- 水、空气、矿物等方块不受影响——地表规则只作用于噪声默认方块（主世界即石头）。
- 由于岩石本体被替换，两种石块已加入原版 `#minecraft:base_stone_overworld`、`#minecraft:stone_ore_replaceables` 与 `#minecraft:deepslate_ore_replaceables` 标签，保证矿石及砂砾/花岗岩/闪长岩/安山岩/凝灰岩团簇仍然生成；同时已给全部矿石追加"至少位于地表以下 8 格"的过滤，避免它们在地表裸岩上冒头（详见下文《感染群系岩石替换》）。
- **泥土不生成**：原版 `minecraft:ore_dirt` 的目标谓词是 `#minecraft:base_stone_overworld`，而感染群系的岩石已被加入该标签，所以原本会在地下刷出真正的泥土团簇。两个感染群系的特征表已把 `minecraft:ore_dirt` 换成 `spd:hateful_dirt_ore`（`minecraft:ore`，size 12、count 7、Y 0～160，放置参数照抄原版，只把产物从 `minecraft:dirt` 换成 `spd:hateful_dirt`，并把团块尺寸从 33 收到 12），因此感染群系里出现的泥土一律是**抱有恨意的泥土**。怨林树木自带的垫土同样使用 `spd:hateful_dirt`（见 `spd:grudge_grove_tree`）。
- 怨蚀蠹虫的侵蚀目标改由 `spd:erodible_blocks` 标签给出（原版石头、怨蚀岩、怨渊板岩），因此它在感染群系地下仍能把岩石侵蚀成孕怨蚀岩。

## 世界生成与刷怪现状

| 内容 | 当前状态 |
| --- | --- |
| 自定义矿石世界生成 | 两座感染群系共用同一套 7 个矿脉特征（赤怨矿脉 + 6 种恨意矿石）与抱有恨意的泥土团簇（取代原版泥土），另含 16 个原版矿石的 `spd` 副本；怨渊海额外有涌泉伴生的赤怨矿脉、怨渊板岩矿脉与怨渊海岩层，且岩层已改为先于矿脉生成 |
| 自定义植物/地表世界生成 | 怨林：树木、草、怨棘、怨祠斑块、怨蚀岩与遗恨巨石；怨渊海：怨绞藻、血髓珊瑚（块/植株/珊瑚扇）、怨流沙斑块、黯蚀黑砂海床、黯金沉泥淤泥层与恨脉海刺簇 |
| 自定义生物群系 | 怨林、怨渊海，均经 TerraBlender 注入主世界并带专属地表规则 |
| 自定义结构 | 沉没的怨祠（怨渊海，1/40 概率）；原版海底神殿已被排除在怨渊海之外 |
| 怨骸僵尸 | 已注入主世界刷怪表，但仍要求感染方块地面（怨林中的怨祠斑块满足该条件） |
| 怨烬尸壳 | 已注入沙漠、恶地与热带草原刷怪表 |
| 怨渊溺尸 | 已注入主世界刷怪表（Y≤30），并在怨渊海额外注入权重 70 |
| 怨骸守卫者 | 仅注入怨渊海刷怪表（水中、Y≤40） |
| 怨蚀蠹虫 | 未注入生物群系刷怪表，仅能通过刷怪蛋或孕怨蚀岩爆发出现 |
| 怨骸爬噬者 | 已加入怨林与怨渊海刷怪表（地面刷怪，权重 60、每次 1～3 只）；血肉碎块由受击溅射与死亡崩解产生 |
| 孕怨蚀岩、怨渍块 | 暂未配置世界生成（怨蚀岩已作为感染群系的地下岩石本体，见《感染群系岩石替换》） |

“浅水只出现怨骸僵尸”不是额外转换规则：当前实现是用 `Y≤30` 阻止怨渊溺尸在更高位置生成，而怨骸僵尸仍需站在感染方块上并满足陆地怪物生成条件。

## 注册 ID 速查

### 方块 ID

```text
spd:hateful_emerald_ore          spd:hateful_redstone_ore
spd:hateful_diamond_ore          spd:hateful_iron_ore
spd:hateful_lapis_ore            spd:hateful_gold_ore
spd:lingering_regret             spd:hateful_dirt
spd:hateful_grass_block          spd:grudge_flesh_jaw
spd:grudge_marrow_log            spd:grudge_marrow_planks
spd:grudge_marrow_planks_stairs  spd:grudge_marrow_planks_slab
spd:grudge_marrow_planks_wall    spd:grudge_marrow_planks_fence
spd:grudge_marrow_planks_fence_gate spd:grudge_marrow_planks_door
spd:grudge_marrow_planks_trapdoor spd:grudge_marrow_planks_button
spd:grudge_marrow_planks_pressure_plate
spd:grudge_leaves
spd:grudge_quicksand             spd:cyst
spd:grudge_eroded_rock           spd:grudge_abyssal_deepslate
spd:grudge_eroded_rock_stairs    spd:grudge_eroded_rock_slab
spd:grudge_eroded_rock_wall      spd:grudge_eroded_rock_fence
spd:grudge_eroded_rock_fence_gate spd:grudge_eroded_rock_door
spd:grudge_eroded_rock_trapdoor  spd:grudge_eroded_rock_button
spd:grudge_eroded_rock_pressure_plate
spd:grudge_soil                  spd:grudge_stigma
spd:scarlet_grudge_ore           spd:grudge_entangling_vine
spd:grudge_fine_grass            spd:grudge_short_grass
spd:grudge_thorns                spd:grudge_shrine_bricks
spd:dark_erosion_reaction_vessel
spd:blightgrit                   spd:grievetangle_kelp
spd:grievetangle_kelp_plant      spd:bloodmarrow_coral
spd:bloodmarrow_coral_block      spd:bloodmarrow_coral_fan
spd:dark_eroded_liquid_gold_block
spd:grudge_abyssal_rock          spd:dark_eroded_sea_crystal
spd:dark_gold_silt               spd:hatevein_sea_pickle
```

### 独立物品 ID

```text
spd:lingering_trace              spd:dark_eroded_liquid_gold_raw
spd:dark_eroded_liquid_gold      spd:grudge_condensate
spd:grudge_forged_powder         spd:grudge_forged_ingot
spd:grudge_fleece                spd:grudge_bone_handle
spd:grudge_forged_axe            spd:grudge_forged_hoe
spd:grudge_forged_pickaxe        spd:grudge_forged_shovel
spd:grudge_forged_sword          spd:purifying_water
spd:grudge_bone_shard            spd:scythe_blade_remains
spd:shrivelled_wing_membrane     spd:hatefire_core
```

### 状态效果 ID

```text
spd:hysteria                     spd:grudge
spd:hatred                       spd:thirst
spd:drowning_grudge              spd:purified
spd:grudge_injection
```

### 实体与刷怪蛋 ID

```text
spd:mold_zombie                  spd:mold_zombie_spawn_egg
spd:mold_husk                    spd:mold_husk_spawn_egg
spd:abyssal_drowned              spd:abyssal_drowned_spawn_egg
spd:abyssal_eroded_silverfish    spd:abyssal_eroded_silverfish_spawn_egg
spd:grudge_guardian              （无刷怪蛋）
spd:grudge_remains_crawler       spd:grudge_remains_crawler_spawn_egg
spd:crimson_ripper               spd:crimson_ripper_spawn_egg
spd:crimson_spit
spd:grudge_flesh_chunk
```

> **刷怪蛋贴图**：现有 8 个刷怪蛋（僵尸 / 尸壳 / 溺尸 / 蠹虫 / 爬噬者 / 怨骸末影 / 觉醒态 / 赤臂裂口者）已各自改用独立的刷怪蛋贴图，不再共享同一基础贴图再做调色。`grudge_guardian` 按前次要求不提供刷怪蛋。

### 世界生成 ID

```text
群系            spd:grudge_grove                 spd:abyssal_grudge_sea
配置特征        spd:grudge_grove_tree            spd:grudge_grove_plant
                spd:grudge_grove_short_grass     spd:grudge_grove_thorns
                spd:grudge_grove_shrine_patch    spd:grudge_grove_rocks
                spd:grudge_grove_regret_rocks    spd:scarlet_grudge_ore
                spd:hateful_iron_ore             spd:hateful_gold_ore
                spd:hateful_redstone_ore         spd:hateful_lapis_ore
                spd:hateful_diamond_ore          spd:hateful_emerald_ore
                spd:hateful_dirt_ore
                spd:grievetangle_kelp            spd:quicksilver_vent
                spd:sunken_grievetemple          spd:bloodmarrow_coral_patch
                spd:bloodmarrow_coral_fan        spd:bloodmarrow_coral_blocks
                spd:grudge_quicksand_patch       spd:grudge_abyssal_deepslate_blob
                spd:grudge_abyssal_rock_blob     spd:grudge_abyssal_rock_seabed
                spd:dark_gold_silt_layer         spd:hatevein_sea_pickle
已放置特征      同名（spd:grudge_grove_plants / spd:grudge_grove_trees 为原有两个）
```

### 物品标签 ID

```text
spd:infectious_materials
```

`spd:infectious_materials` 是“感染材料”物品标签，由 `entity/GrudgeSense` 读取：玩家携带标签内物品会被判为“不平静”。爬噬者已不主动攻击，因此这个标签当前不驱动任何 AI 行为（数值照旧累积，见《怨骸爬噬者 · 行为基调》）。当前包含怨绒、怨凝粒、怨铸粉末、怨骨柄、孕怨蚀岩、黯蚀黑砂、怨渍块、怨壤、怨蚀岩、怨渊板岩、黯蚀液金粗品等物品。

## 技术说明

- **SPD 难度系统**（见《SPD 难度》）：难度本身是 `difficulty/SpdDifficulty` 一个枚举，五档的九个数值全写在那里，是唯一真相来源；存档写在主世界的 `data/spd_difficulty.dat`（`difficulty/SpdDifficultyState`，普通档 = 加难度之前的源码数值，所以旧存档不受影响）。消费点在 `difficulty/SpdDifficultyEvents`（怪物属性缩放 / 自然生成率 / 建世界接管档位）与怨骸转化、爬噬者融合、怨骸末影对视三处。**建世界界面那一行是唯一一处 mixin**：原版没给模组留扩展点，`CreateWorldScreen$GameTab` 是包内私有的内部类，只能在它构造完成时自己加一行（`client/mixin/*`，配置里只登记在 `client` 列表，专用服务器不加载；布局字段在父类上，所以另有一个 `GridLayoutTabAccessor` 接口 mixin）。客户端选的档位通过 `difficulty/SpdDifficultySetup` 这个静态交接棒传给服务端，并且只有「存档里本来没有难度数据 **且** 原版触发 `CreateSpawnPosition`（只在新世界）」时才消费，因此读旧存档永远不会被误改。
- 黯蚀反应釜 GUI 使用 LDLib2，并加载其 GDP 样式表。
- **Photon2**（`com.lowdragmc.photon:photon-neoforge-1.21.1`，LowDragMC 的 GPU 粒子/特效引擎）作为**必需依赖**声明在 `neoforge.mods.toml` 里、`side="CLIENT"`（专用服务器不需要装）。2.2.6 的 POM 依赖的正是本项目已在用的 ldlib2 2.2.35，不会拉进第二份 LDLib2；它自己还要求 kilagraph ≥ 21.1.0.14。红眼特效是纯客户端的，所以通用代码里**不出现任何 Photon2 类的引用**：实体只通过 `com.example.spd.fx.EyeFxDispatcher` 转发，真正的实现 `client/GrievewraithEyeFx` 在 `FMLClientSetupEvent` 里把处理函数注册进去——否则专用服务器在链接实体方法时就会去找只有客户端的 Photon2 类。
- **已知不兼容（particle_core）**：`particle_core` 这个性能模组的 Particle mixin 会直接读 vanilla 的 `Particle.level` **字段**，而 Photon2 的 `FXObject` 覆写了 `setLevel/getLevel`、把 level 存在自己的 `realLevel` 字段里，vanilla 那个字段因此**始终是 null** → 粒子引擎 tick 时抛 `NullPointerException`（崩溃点 `particle_core_getCachedState`）。这是 **Photon2 与 particle_core 的冲突**，任何 Photon2 特效都会触发，不是本模组集成方式的问题。为免每次被凝视都把客户端崩掉，检测到 `particle_core` 时会**自动禁用红眼特效**并在日志里写明原因；玩家移除 particle_core 后特效自动恢复。
- **模组生物默认敌视非模组生物**：除**怨骸爬噬者**（它是吃尸体与掉落物的食腐生物，不加这项敌意，反而会用同一套判定**躲开**非模组活体，见《怨骸爬噬者 · 行为基调》）外，模组的全部怪物（怨骸僵尸 / 怨烬尸壳 / 怨渊溺尸 / 怨蚀蠹虫 / 怨骸守卫者 / 怨骸末影及其觉醒态）都会主动攻击**所有非 `spd` 命名空间的生物**——按用户要求**包括牛、羊、猪、村民等被动生物**。共用的判定与目标写在 `entity/ai/SpdPrey`（命名空间判定 + `isValidPrey`）与 `entity/ai/SpdPreyTargetGoal`。后者**没有**用原版的 `NearestAttackableTargetGoal`：那条路要经过 `TargetingConditions` 的战斗条件（`canAttack` / `canAttackType` / `!isAlliedTo`）与旗标抢占，而这些规则本是为“同类不互殴 / 打不了恶魂”设计的，与“模组外一切都是猎物”相反，出问题时也难以定位。现在它自己实现最小逻辑——每 20 tick 用谓词做一次实体查询，把最近的猎物直接 `setTarget` 下去，之后交给该生物**原有的近战行为目标**去追打（那些行为目标本来就只看 `getTarget()`，与目标是怎么选出来的无关）。为避免抢掉原有智能：生物已有存活目标时完全不动（玩家/村民/铁傀儡优先）、一次赋值后立即结束（只短暂占用 TARGET 旗标）、搜索距离取 `min(FOLLOW_RANGE, 16)` 格、垂直只查 8 格；并用实体 id 做相位错开，避免同批刷出的怪在同一 tick 一起查询实体。
- **击杀转化为怨骸爬噬者**：上述模组生物击杀非模组生物时，会在尸体位置**额外**长出一只**一阶**（tier 1，与血肉碎块重新聚合时一致）怨骸爬噬者，并播放一套 SCULK 粒子与音效。规则写在 `entity/GrudgeConversionEvents`（`LivingDeathEvent`，事件驱动、无每 tick 扫描）：击杀者必须是 `spd` 的 `Mob`，受害者必须是非 `spd` 的 `Mob` 且**永远不包括玩家**；**不取消事件、掉落照常**（该事件在原版 `die()` 最开头触发、早于 `dropAllDeathLoot`，取消它连掉落都会没有）。为避免刷怪场把实体数量无限叠高，尸体周围 32 格内已有若干只爬噬者时不再继续转化，这个上限**按难度取**（普通 16、有点难 32、最难档 64；超简单档为 0 = 整条转化链关掉），见《SPD 难度》；普通战斗不受影响。因为 `LivingEntity#handleEntityEvent` 在客户端也会调用 `die()`，入口处挡掉了客户端，否则会凭空生成实体。
- 配方查看器适配只针对反应釜：其加工表硬编码在 `DarkErosionReactionVesselBlockEntity` 中，没有原版 `RecipeType`，所以由 `com.example.spd.compat.emi` 下的 `@EmiEntrypoint` 插件手动登记 EMI 类别与配方（数据源直接复用方块实体的公开常量与 `oreOutputs()`，避免第二份硬编码漂移）。EMI 为 `compileOnly` + 开发期 `localRuntime`，并在 `neoforge.mods.toml` 里声明为 `optional` / `CLIENT`。
- **EMI Loot 适配**：真实的战利品表（36 个方块表 + `spd:entities/mold_zombie`）EMI Loot 会自动读取，无需任何额外数据；只有**代码里硬塞的掉落**需要补 spoof 表。目前这类只有一处——用剪刀修剪抱有恨意的草方块掉落怨绒，因此补了 `data/spd/direct_drops/blocks/hateful_grass_block.json`（EMI Loot 会把该表并进同 id 的真实表，并打上“直接掉落”标记）。
- 为了让 EMI Loot 的「生物掉落」页能列出“确实不掉落物品”的生物，给怨骸爬噬者与怨蚀蠹虫补了**空战利品表**（`data/spd/loot_table/entities/{grudge_remains_crawler,abyssal_eroded_silverfish}.json`）：EMI Loot 对没有真实表的生物类型直接跳过、完全不可见，只有存在真实表（哪怕是空的）才会显示为“无掉落”。空表与“没有表”在游戏里行为一致，因此这两条是纯展示层补充。
- 黯蚀反应釜、怨骸僵尸、怨烬尸壳、怨渊溺尸、怨蚀蠹虫和怨骸爬噬者使用 GeckoLib 模型及动画。
- 噬怨肉颚和干渴各有一套客户端全屏后处理着色器，同一时间只加载优先级最高的一套。
- 怨骸僵尸、怨烬尸壳和怨渊溺尸已加入原版 `undead` 与 `zombies` 实体标签。
- 怨髓原木、恨芒叶及六种常规矿石分别接入了对应的原版方块/物品标签，便于其他模组及配方识别。
- 怨林群系通过 TerraBlender `Regions.register` 注入主世界，地表使用 `SurfaceRuleManager.addSurfaceRules` 注册的命名空间规则；区域与地表规则都在 `FMLCommonSetupEvent` 的 `enqueueWork` 中登记，以确保方块已完成注册。
- 感染群系的岩石替换同样由 `SpdSurfaceRules` 的命名空间规则完成：TerraBlender 会让命名空间规则先于原版规则求值，仅在返回 `null` 时回退原版，因此深板岩分层与基岩曲线都由模组规则按原版参数复刻（复用 `minecraft:deepslate` 与 `minecraft:bedrock_floor` 的随机名，保证边界逐块一致）。
- 怨渊海的怨绞藻、液金涌泉、沉没怨祠、黯金沉泥层与恨脉海刺都使用自定义 `Feature`（`spd:grievetangle_kelp`、`spd:quicksilver_vent`、`spd:sunken_grievetemple`、`spd:dark_gold_silt_layer`、`spd:hatevein_sea_pickle`），其余内容全部由数据包特征实现。
- 深度压力集中在 `SpdDepthPressure` 工具类里，由怨渊海岩与黯蚀海晶石在 `onPlace` 排程、在 `tick` 中调用；崩解阈值 `Y ≥ 40`、自检间隔 `40` tick、气体半径 `4` 格与怨恨时长 `10` 秒都是该类里的常量。
- 溺怨与干渴一样使用客户端全屏后处理（`shaders/post/drowning_grudge.json` + `shaders/program/drowning_grudge.fsh`）。后处理优先级为：干渴 > 溺怨满级 > 噬怨肉颚。
- 怨骸守卫者复用怨渊溺尸的 GeckoLib 骨骼与动画（`geo/mold_drowned.geo.json`），只替换贴图与属性，因此不额外增加模型资源。
- 净水药水是普通物品而非原版药水：饮用时清除溺怨、给予 90 秒净水效果并返还玻璃瓶，因此可以在酿造之外通过工作台获得。
