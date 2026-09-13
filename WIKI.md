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
```

## 生存流程概览

1. 挖掘“遗恨”获得“留痕”，两个留痕可制作一个“怨骨柄”。
2. 挖掘“赤怨矿脉”获得“黯蚀液金粗品”，使用高炉或黯蚀反应釜加工成“黯蚀液金”。
3. 两个遗恨与两个黯蚀液金无序合成一个“怨凝粒”。也可在反应釜中用四个怨棘加工一个怨凝粒。
4. 在反应釜中将怨凝粒加工成怨铸粉末，四个粉末合成一个怨铸锭。
5. 用怨骨柄代替木棍、怨铸锭代替原版材料，制作怨铸工具组。

注意：矿石、植物及感染方块目前只在“怨林”群系中生成，见下文《怨林群系》。除怨林、生物生成及感染蔓延外，没有来源的内容仍需先从创造模式标签页或命令取得。

深海线：怨渊海（见下文《怨渊海群系》）提供赤怨矿脉、黯蚀液金块与沉没怨祠。进入怨渊海水下前应准备“净水药水”（任意药水 + 怨绒），否则会积累溺怨并触发幻觉与挖掘/攻击减速。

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
| 怨祠砖 | `spd:grudge_shrine_bricks` | 镐 / 石 | 掉落自身 | 属性基于砂岩，是当前唯一被 `spd:infectious_blocks` 标签识别的感染方块；每两分钟感染六个相邻方块 |

### 植物与装饰

| 名称 | 注册 ID | 获取与掉落 | 特性 |
| --- | --- | --- | --- |
| 怨髓原木 | `spd:grudge_marrow_log` | 斧挖掘，掉落自身 | 可沿 X、Y、Z 轴放置；属性基于橡木原木，属于原木及可燃原木标签 |
| 恨芒叶 | `spd:grudge_leaves` | 锄挖掘，当前始终掉落自身 | 属性基于橡树树叶，使用 `cutout_mipped` 透明渲染，属于原版树叶标签 |
| 怨缠藤 | `spd:grudge_entangling_vine` | 掉落自身 | 十字透明模型；只能放在怨祠砖或同类藤蔓上方，每 30 秒向上生长一节，最高 16 节 |
| 怨纤草 | `spd:grudge_fine_grass` | 掉落自身 | 13 像素高的十字透明模型，生存条件沿用原版灌木类方块 |
| 怨簇矮草 | `spd:grudge_short_grass` | 掉落自身 | 9 像素高的十字透明模型，生存条件沿用原版灌木类方块 |
| 怨棘 | `spd:grudge_thorns` | 仅使用剪刀时掉落自身 | 十字透明模型；接触者每秒受到 1 点伤害，并获得缓慢 II 5 秒及怨恨 30 秒 |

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
- 当前没有工作台合成配方，只能通过创造模式或命令取得。

反应釜加工表：

| 输入 | 数量 | 输出 | 数量 | 时间 |
| --- | ---: | --- | ---: | ---: |
| 黯蚀液金粗品 | 1 | 黯蚀液金 | 1 | 10 秒 |
| 怨凝粒 | 1 | 怨铸粉末 | 1 | 10 秒 |
| 怨棘 | 4 | 怨凝粒 | 1 | 10 秒 |

燃料点燃后会持续计时；即使输入被取走或输出被堵塞，剩余燃烧时间仍会消耗。加工过程中输入无效或没有输出空间时，当前加工进度会归零。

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

### 工作台配方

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

四种生物均使用 GeckoLib 模型和动画，并有各自的创造模式刷怪蛋。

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

怨祠砖被放置或由感染产生时，会安排 2400 tick（2 分钟）后的扩散。每次扩散会检查上、下、东、西、南、北六个相邻位置，并把所有符合条件的方块转化为怨祠砖；新方块会继续安排下一轮扩散。

可感染目标必须同时满足：不是空气、怨祠砖或怨缠藤；不含流体；没有方块实体；可破坏。箱子、机器等方块实体和基岩类不可破坏方块不会被感染。每个新放置的怨祠砖另有 30% 概率尝试在正上方生成一节怨缠藤。

怨祠砖会在怨林中以散落的“怨祠斑块”形式自然生成（见《怨林群系》），这是当前世界生成中唯一的初始感染源。

## 怨林群系

```text
注册 ID：spd:grudge_grove
中/英文名：怨林 / Grudge Grove
```

怨林是模组目前唯一的自定义生物群系，通过 TerraBlender 以权重 `2`（区域偏移 `0.35`）注入主世界，气候参数为：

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

整条岩石柱都被替换，因此两种石块同时加入了 `#minecraft:base_stone_overworld`、`#minecraft:stone_ore_replaceables` 与 `#minecraft:deepslate_ore_replaceables`：矿石以及泥土、砂砾、花岗岩、闪长岩、安山岩、凝灰岩团簇照常在感染群系的地下生成。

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
| 赤怨矿脉 | `spd:scarlet_grudge_ore` | 地下 6 簇，大小 4，Y −48～32 |
| 饱含恨意的铁矿石 | `spd:hateful_iron_ore` | 地下 8 簇，大小 8，Y −24～80 |
| 饱含恨意的金矿石 | `spd:hateful_gold_ore` | 地下 3 簇，大小 6，Y −48～32 |
| 饱含恨意的红石矿石 | `spd:hateful_redstone_ore` | 地下 5 簇，大小 7，Y −48～16 |
| 饱含恨意的青金石矿石 | `spd:hateful_lapis_ore` | 地下 2 簇，大小 6，Y −32～32 |
| 饱含恨意的钻石矿石 | `spd:hateful_diamond_ore` | 地下 2 簇，大小 4，Y −48～16 |
| 饱含恨意的绿宝石矿石 | `spd:hateful_emerald_ore` | 地下 6 簇，大小 3，Y −16～64 |

上述矿石的 `discard_chance_on_air_exposure` 均为 0，即暴露在空气中也不会消失。怨林是“遗恨 → 留痕”与“赤怨矿脉 → 黯蚀液金”两条主线的唯一自然来源。

### 音效与粒子

- 背景音乐沿用原版森林音乐 `minecraft:music.overworld.forest`。
- 环境粒子为 `minecraft:ash`，概率 `0.05`。
- 雾色、天色、水色保持原有的深灰暗色调，洞穴氛围音沿用 `minecraft:ambient.cave`。

### 刷怪

| 类别 | 内容 |
| --- | --- |
| 怪物 | 怨骸僵尸权重 95、蜘蛛/苦力怕/骷髅各 100（怨骸僵尸只有站在怨祠斑块等感染方块上才能落地） |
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

| 内容 | 特征 ID | 生成方式 |
| --- | --- | --- |
| 怨绞藻森林 | `spd:grievetangle_kelp_forest` | 每区块 25 次尝试，海床上生成 2～13 节的怨绞藻 |
| 血髓珊瑚 | `spd:bloodmarrow_coral_patch` | 每区块 16 次尝试，水下成簇生长 |
| 血髓珊瑚扇 | `spd:bloodmarrow_coral_fan` | 每区块 10 次尝试 |
| 血髓珊瑚块 | `spd:bloodmarrow_coral_blocks` | 每区块 8 簇，直接嵌进黯蚀黑砂海床 |
| 怨流沙斑块 | `spd:grudge_quicksand_patch` | 每区块 4 次，替换海床表层 |
| 怨渊板岩矿脉 | `spd:grudge_abyssal_deepslate_blob` | 地下 8 簇、大小 33，Y −64～16，替换深板岩（深板岩层现已整体为怨渊板岩，因此该特征不再产生可见变化） |
| 液金涌泉 | `spd:quicksilver_vents` | 每区块 1 次尝试、1/14 概率 |
| 沉没的怨祠 | `spd:sunken_grievetemple` | 每区块 1 次尝试、1/40 概率 |

为避免海床在洞穴或临空边缘生成时大量下落并变成掉落物，黯蚀黑砂与怨流沙均不继承原版下落方块；怨流沙只保留无碰撞与减速效果。同时，怨绞藻与怨绞藻茎不再带有水源流体状态，放置后不会在方块内部填充水。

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
| 原版生物 | 鳕鱼、鱿鱼、海豚、发光鱿鱼、蝙蝠，沿用原版深海刷怪表 |

### 怨骸守卫者

| 项目 | 内容 |
| --- | --- |
| 实体 ID | `spd:grudge_guardian` |
| 刷怪蛋 ID | `spd:grudge_guardian_spawn_egg` |
| 基础属性 | 继承原版溺尸；最大生命 40、攻击 5、护甲 6、抗击退 0.6 |
| 模型 | 复用怨渊溺尸的 GeckoLib 骨骼与动画，使用独立的金属化贴图 |
| 特性 | 命中生物时直接施加 20 秒两级“溺怨”，把玩家更快推向幻觉状态 |

## 感染群系岩石替换

怨林与怨渊海（统称“感染群系”）的整条岩石柱都会被替换：

| 原版方块 | 替换为 | 说明 |
| --- | --- | --- |
| 石头 | 怨蚀岩 `spd:grudge_eroded_rock` | 属性基于石头，挖掘手感与原版石头一致 |
| 深板岩 | 怨渊板岩 `spd:grudge_abyssal_deepslate` | 分层曲线与原版深板岩完全相同 |

- 分层沿用原版 `minecraft:overworld` 中的 `minecraft:deepslate` 随机梯度：Y ≤ 0 恒为深板岩层、Y ≥ 8 恒为石头层、中间随机过渡，因此替换边界与原版深板岩逐块一致。
- 基岩层不受影响：`minecraft:bedrock_floor` 曲线范围内模组规则不返回方块状态，交还原版规则处理。
- 水、空气、泥土、矿物等方块不受影响——地表规则只作用于噪声默认方块（主世界即石头）。
- 由于岩石本体被替换，两种石块已加入原版 `#minecraft:base_stone_overworld`、`#minecraft:stone_ore_replaceables` 与 `#minecraft:deepslate_ore_replaceables` 标签，保证矿石及泥土/砂砾/花岗岩/闪长岩/安山岩/凝灰岩团簇仍然生成。
- 怨蚀蠹虫的侵蚀目标改由 `spd:erodible_blocks` 标签给出（原版石头、怨蚀岩、怨渊板岩），因此它在感染群系地下仍能把岩石侵蚀成孕怨蚀岩。

## 世界生成与刷怪现状

| 内容 | 当前状态 |
| --- | --- |
| 自定义矿石世界生成 | 已在怨林配置（7 种矿石）；怨渊海另有赤怨矿脉（涌泉伴生）与怨渊板岩矿脉 |
| 自定义植物/地表世界生成 | 怨林：树木、草、怨棘、怨祠斑块、怨蚀岩与遗恨巨石；怨渊海：怨绞藻、血髓珊瑚（块/植株/珊瑚扇）、怨流沙斑块、黯蚀黑砂海床 |
| 自定义生物群系 | 怨林、怨渊海，均经 TerraBlender 注入主世界并带专属地表规则 |
| 自定义结构 | 沉没的怨祠（怨渊海，1/40 概率）；原版海底神殿已被排除在怨渊海之外 |
| 怨骸僵尸 | 已注入主世界刷怪表，但仍要求感染方块地面（怨林中的怨祠斑块满足该条件） |
| 怨烬尸壳 | 已注入沙漠、恶地与热带草原刷怪表 |
| 怨渊溺尸 | 已注入主世界刷怪表（Y≤30），并在怨渊海额外注入权重 70 |
| 怨骸守卫者 | 仅注入怨渊海刷怪表（水中、Y≤40） |
| 怨蚀蠹虫 | 未注入生物群系刷怪表，仅能通过刷怪蛋或孕怨蚀岩爆发出现 |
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
spd:grudge_marrow_log            spd:grudge_leaves
spd:grudge_quicksand             spd:cyst
spd:grudge_eroded_rock           spd:grudge_abyssal_deepslate
spd:grudge_soil                  spd:grudge_stigma
spd:scarlet_grudge_ore           spd:grudge_entangling_vine
spd:grudge_fine_grass            spd:grudge_short_grass
spd:grudge_thorns                spd:grudge_shrine_bricks
spd:dark_erosion_reaction_vessel
spd:blightgrit                   spd:grievetangle_kelp
spd:grievetangle_kelp_plant      spd:bloodmarrow_coral
spd:bloodmarrow_coral_block      spd:bloodmarrow_coral_fan
spd:dark_eroded_liquid_gold_block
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
```

### 状态效果 ID

```text
spd:hysteria                     spd:grudge
spd:hatred                       spd:thirst
spd:drowning_grudge              spd:purified
```

### 实体与刷怪蛋 ID

```text
spd:mold_zombie                  spd:mold_zombie_spawn_egg
spd:mold_husk                    spd:mold_husk_spawn_egg
spd:abyssal_drowned              spd:abyssal_drowned_spawn_egg
spd:abyssal_eroded_silverfish    spd:abyssal_eroded_silverfish_spawn_egg
spd:grudge_guardian              spd:grudge_guardian_spawn_egg
```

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
                spd:grievetangle_kelp            spd:quicksilver_vent
                spd:sunken_grievetemple          spd:bloodmarrow_coral_patch
                spd:bloodmarrow_coral_fan        spd:bloodmarrow_coral_blocks
                spd:grudge_quicksand_patch       spd:grudge_abyssal_deepslate_blob
已放置特征      同名（spd:grudge_grove_plants / spd:grudge_grove_trees 为原有两个）
```

## 技术说明

- 黯蚀反应釜 GUI 使用 LDLib2，并加载其 GDP 样式表。
- 黯蚀反应釜、怨骸僵尸、怨烬尸壳、怨渊溺尸和怨蚀蠹虫使用 GeckoLib 模型及动画。
- 噬怨肉颚和干渴各有一套客户端全屏后处理着色器，同一时间只加载优先级最高的一套。
- 怨骸僵尸、怨烬尸壳和怨渊溺尸已加入原版 `undead` 与 `zombies` 实体标签。
- 怨髓原木、恨芒叶及六种常规矿石分别接入了对应的原版方块/物品标签，便于其他模组及配方识别。
- 怨林群系通过 TerraBlender `Regions.register` 注入主世界，地表使用 `SurfaceRuleManager.addSurfaceRules` 注册的命名空间规则；区域与地表规则都在 `FMLCommonSetupEvent` 的 `enqueueWork` 中登记，以确保方块已完成注册。
- 感染群系的岩石替换同样由 `SpdSurfaceRules` 的命名空间规则完成：TerraBlender 会让命名空间规则先于原版规则求值，仅在返回 `null` 时回退原版，因此深板岩分层与基岩曲线都由模组规则按原版参数复刻（复用 `minecraft:deepslate` 与 `minecraft:bedrock_floor` 的随机名，保证边界逐块一致）。
- 怨渊海的怨绞藻、液金涌泉与沉没怨祠都使用自定义 `Feature`（`spd:grievetangle_kelp`、`spd:quicksilver_vent`、`spd:sunken_grievetemple`），其余内容全部由数据包特征实现。
- 溺怨与干渴一样使用客户端全屏后处理（`shaders/post/drowning_grudge.json` + `shaders/program/drowning_grudge.fsh`）。后处理优先级为：干渴 > 溺怨满级 > 噬怨肉颚。
- 怨骸守卫者复用怨渊溺尸的 GeckoLib 骨骼与动画（`geo/mold_drowned.geo.json`），只替换贴图与属性，因此不额外增加模型资源。
- 净水药水是普通物品而非原版药水：饮用时清除溺怨、给予 90 秒净水效果并返还玻璃瓶，因此可以在酿造之外通过工作台获得。
