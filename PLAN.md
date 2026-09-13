# SPD 怨渊海新方块与机制 —— 实施方案（A 环 PLAN）

> 编写者：方案代理（A 环）。本文件只做规划，不含实现；实现由 B/C 环完成，D 环核查。
> 核对基准：NeoForge 21.1.244 / Minecraft 1.21.1 / Java 21 / ModDevGradle 2.0.143。
> 所有 API 签名均取自本机真实反编译源码与真实客户端资源 jar（见 §4 的出处列），未核对项一律标注 **UNVERIFIED**。

---

## 0. 主代理订正（**优先级高于下文所有章节**，B/C/D 环先读本节）

> 由汇总代理在 A 环交付后审阅 PLAN.md 时追加。以下 4 条覆盖下文对应内容；冲突时以本节为准。

### 0.1 决策 1 修正：带动下方是**单次**行为（防止无限自挖）

**问题**：§5.1 伪代码 ④ 的条件是"下方不是自由空间就带动"，而 ③④ 每轮 tick 后又 `scheduleTick` 自己一轮。由于带动后下方变成空气 → 自己下落 → 落到新地面 → 再次满足 ④ → 再带动 …… 结果是**每块怨渊海岩每 2 tick 自挖一格、一路挖到基岩**。世界生成会成片铺下这种方块（海床 3 簇 ×48 + 地下 6 簇 ×33），等于地形自毁 + 刷屏 FallingBlockEntity。这不是需求里说的"天坑"，是 bug。

**订正**：带动改为**每块怨渊海岩至多一次**。新增布尔状态属性 `spent`（默认 `false` = 未泄力）：

```java
public static final BooleanProperty SPENT = BooleanProperty.create("spent");
// 默认态：.setValue(DEPTH, SHALLOW).setValue(SPENT, false)
```

`tick` 内的行为改为：

```
override tick(state, level, pos, random):
    if SpdDepthPressure.run(level, pos, state): return          # 深度压力优先（原 ①）
    state = refreshDepth(level, pos, state)                     # 视觉渐变兜底（原 ②）

    # ③ 未泄力时：先带动正下方一格，再让自己下落（同一 tick 内只推进这一层）
    if !state.getValue(SPENT) and canDragDown(level, pos.below()):
        BlockState belowState = level.getBlockState(pos.below())
        BlockState spent = state.setValue(SPENT, true)          # ★ 先标记已泄力
        level.setBlock(pos, spent, Block.UPDATE_ALL)
        FallingBlockEntity.fall(level, pos.below(), belowState)  # 下方整格变成下落实体（落地方块被带走）
        FallingBlockEntity.fall(level, pos, spent)               # 自己随即下落（携带 spent=true）
        return

    super.tick(state, level, pos, random)                        # ④ 已泄力 / 无法带动 → 走原版重力
```

- **递归边界**：一次 `tick` 内最多带动一格、且只带动一格；被带动的方块（石头/怨渊板岩/沙砾…）没有这段逻辑，不会再带动。因此"每块怨渊海岩 = 最多 1 格天坑"，不会自毁、不会刷屏。
- **`spent` 会随下落实体落地一起写回**（`FallingBlockEntity.fall` 携带的是 `spent=true` 的状态），所以落地后不会二次挖掘。
- **玩家可见行为**：把怨渊海岩放在实心地面上 → 2 tick 后它下方的方块被拽落，自己随即下沉一格，留一个 1 格深坑；之后它只是一块普通重力方块。堆叠 N 块 = 最多 N 格深坑。
- **若不想要"一次"限制**（想要持续自挖）：把 ③ 的 `!state.getValue(SPENT)` 判断去掉即可，但**必须同时**把 §0.4 的世界生成数量砍到接近 0，否则地形会被成片吃掉 —— 默认**不**采用。

### 0.2 状态属性与资源影响（C 环分片 ③ 必读）

- `depth`（0/1） + `spent`（false/true）→ **4 个 variant 键**：`depth=0,spent=false`、`depth=0,spent=true`、`depth=1,spent=false`、`depth=1,spent=true`。只需 **2 个模型**（`grudge_abyssal_rock_shallow` / `..._deep`），4 个 variant 共用；**不需要**额外贴图。
- `createBlockStateDefinition` 必须同时注册 `DEPTH` 与 `SPENT`。
- 物品栏模型（A17）仍用深档模型（`spent` 与 `depth` 用默认值渲染即可）。

### 0.3 世界生成参数收紧（C 环分片 ② 必读，覆盖 §6）

| 项 | A 环原值 | **订正后（以此为准）** |
| --- | --- | --- |
| `grudge_abyssal_rock_blob`（地下岩层） | size 33 / count 6 / Y −60..40 | **size 24 / count 4 / Y −60..30** |
| `grudge_abyssal_rock_seabed`（海床岩层） | size 48 / count 3 | **size 16 / count 1** |
| 地下岩层的目标谓词 | 仅 `tag_match: minecraft:stone_ore_replaceables` | **两条 target**：`stone_ore_replaceables` + `deepslate_ore_replaceables`（各对应 `spd:grudge_abyssal_rock`），以覆盖 Y<8 的怨渊板岩层，避免岩层只出现在上半段 |
| `dark_gold_silt_layer` | count 5 | 维持 count 5 |
| `hatevein_sea_pickle` | count 14 | 维持 count 14 |

理由：怨渊海岩是重力方块且带动下方，数量必须保守；落地后仍由 D 环实测（若海床仍见大片塌陷，再把 `seabed` 的 count 降到 0、只保留地下岩层）。

### 0.4 材质脚本与中间产物放仓库外（C 环分片 ③ 必读）

A 环建议的 `tools/` 目录**不要建在仓库里**（会被误提交）。改用仓库外目录：

```
D:\tmp\spd_tools\textures_src\      # 用户原图复制到这里（先改成 .png）
D:\tmp\spd_tools\gen_shallow_texture.java
D:\tmp\spd_tools\gen_crystal_texture.java
```

运行方式不变：`D:\MC\jdk\jdk-21.0.2\bin\java.exe D:\tmp\spd_tools\gen_shallow_texture.java <输入.png> <输出.png>`。生成的 PNG 再拷进 `src/main/resources/assets/spd/textures/block/`。**仓库内不得留下任何脚本或中间图**。

---

## 1. 目标与已确认决策清单（原样继承，不得修改）

项目绝对路径：`D:\code\MC模组\spd`（已存在，**禁止 mc_scaffold**）。NeoForge 1.21.1（`neo_version=21.1.244`）、Java 21、mod id `spd`、包名 `com.example.spd`、主类 `src/main/java/com/example/spd/Spd.java`（`DeferredRegister.Blocks/Items/EntityType/MobEffect/CreativeModeTab/Feature` 全部集中在这里，方块与物品成对注册，创造标签页也在 `Spd.java` 内）。依赖 TerraBlender 4.1.0.8、GeckoLib、LDLib2 已配好，**禁止新增依赖**。已有群系 `spd:grudge_grove`（怨林）、`spd:abyssal_grudge_sea`（怨渊海）。

### 1.1 已核对的既有世界生成事实（用户已核对，本方案沿用，并已由本方案独立复核）

| 事实 | 本方案的独立核对结果 |
| --- | --- |
| TerraBlender 命名空间地表规则**先于**原版求值，返回 `null` 才回退原版 | 沿用（现有 `SpdSurfaceRules` 依赖此语义；该语义由 TerraBlender `SurfaceRuleManager.addSurfaceRules` 实现，**本次未反编译 TerraBlender 内部核对**，标注为沿用事实） |
| 地表规则只作用于噪声默认方块（主世界即石头），水/空气/泥土不受影响 | **已复核**：`D:\tmp\spd_ref\net\minecraft\world\level\levelgen\SurfaceSystem.java` 的 `buildSurface` 只改写噪声默认方块所在的岩石柱 |
| **地表规则在 `SURFACE` 状态执行，全部特征在 `FEATURES` 状态执行 —— 地表规则先于特征** | **本次新核对（关键）**：`ChunkStatus.java:25-27`（`SURFACE` → `CARVERS` → `FEATURES`）、`ChunkPyramid.java:29`（SURFACE → `ChunkStatusTasks::generateSurface`）、`ChunkPyramid.java:40`（FEATURES → `ChunkStatusTasks::generateFeatures`）、`ChunkStatusTasks.java:116-119`（`buildSurface`）、`ChunkStatusTasks.java:149-154`（先 `primeHeightmaps` 再 `applyBiomeDecoration`） |

**结论（本方案最重要的一个前置事实）**：`SURFACE` 状态早于 `FEATURES` 状态，因此**特征可以覆盖地表规则写下的黯蚀黑砂**。这意味着“贴在海床表层的特征”是可行的（详见 §5.5 与 §6.5）。

### 1.2 七项决策（用户已确认，逐字继承）

**决策 1 —— 怨渊海岩 `spd:grudge_abyssal_rock`（中文：怨渊海岩 / 英文：Grudge Abyssal Rock）**
- 自身像沙子一样受重力影响（可参考原版 FallingBlock）。
- 额外机制：开始下落时**强制让正下方那一格方块也变成下落方块**（任意方块都强制，含石头、怨渊板岩；用户明确选了最激进档）。
- 连锁边界：只有怨渊海岩自己会触发“带动下方”，被带动的普通方块不再继续带动下方 → 因此怨渊海岩堆叠会逐格塌陷，普通岩层只被带走一格，不存在无限递归。
- 必须排除的对象：空气/流体、基岩类不可破坏方块（destroyTime < 0）、带方块实体的方块、以及超出世界高度的情况；这些一律不带动。
- 必须核对 `FallingBlockEntity`（`fall` 静态方法、对**任意 blockstate** 是否安全、有无对 `FallingBlock` 的强制转型）与 `FallingBlock` 的 tick/falling 钩子签名；若有转型风险，给出自定义 FallingBlockEntity 子类 + EntityType 的备选方案。
  → **核对结论：无转型风险，备选方案无需启用**（依据见 §4.1，备选方案留档见 §8-R1）。

**决策 2 —— 黯蚀海晶石 `spd:dark_eroded_sea_crystal`（中文：黯蚀海晶石 / 英文：Dark Eroded Sea Crystal）**
- 本次一起新增的深海高级建材，走怨渊海视觉（液态金属包裹的晶体）。
- 深度压力机制的作用对象之一（见决策 6）。

**决策 3 —— 黯金沉泥 `spd:dark_gold_silt`（中文：黯金沉泥 / 英文：Dark Gold Silt）**
- 按**方块**处理（可放置、挖取获得自身、镐类工具按材质定），参与怨渊海世界生成。
  → **注意**：用户原文说“镐类工具按材质定”，但下文改写为“镐类工具”。本方案按**镐**处理并加入 `minecraft:mineable/pickaxe`（见 §3.4-D15 的取舍说明与 §8-R15）。
- 放进**黯蚀反应釜**（现有方块 `spd:dark_erosion_reaction_vessel`，加工逻辑在 `src/main/java/com/example/spd/block/entity/DarkErosionReactionVesselBlockEntity.java`，现有加工表见 WIKI.md）：1 个输入 → 10 秒 → **30% 概率产出 1 个模组矿石（赤怨矿脉 + 六种恨意矿，7 选 1 等概率）**，70% 无产出；输入与时间照常消耗。需要改动的点见 §5.3。

**决策 4 —— 恨脉海刺 `spd:hatevein_sea_pickle`（中文：恨脉海刺 / 英文：Hatevein Sea-Pickle）**
- 定位为怨渊海海床的光源植物，**替代原版海泡菜**在这个群系里的生态位（怨渊海不是 warm ocean，原版海泡菜本来也不生成，所以是“补位”而非删除原版方块）。
- 行为照原版海泡菜：可叠 1～4、需水、亮度随数量提升、骨粉可增殖。
- 继承 `SeaPickleBlock` 的可行性与所需 JSON 清单见 §4.2 与 §5.6。**光色由贴图表现，光等级走属性。**

**决策 5 —— 世界生成（全部在怨渊海群系内，且都进 SPD 创造标签页）**
- 怨渊海岩：地下/海床的岩层。
- 黯金沉泥：海床与“沉没的怨祠”周围的淤泥层。
- 恨脉海刺：海床成簇（对应原版海泡菜在海床的成簇方式）。
- 沿用项目既有做法（`data/spd/worldgen/configured_feature` + `placed_feature` + biome JSON 的 feature 列表 + 必要时自定义 Feature，参考 `QuicksilverVentFeature` / `GrievetangleKelpFeature`）。怨渊海地表规则已把海床表层替换成黯蚀黑砂，顺序/冲突处理见 §5.5 与 §6.5。

**决策 6 —— 深度压力机制（作用对象：怨渊海岩 + 黯蚀海晶石）**
- 每 40 tick 自检一次（沿用 `src/main/java/com/example/spd/block/GrudgeShrineBricksBlock.java` 的“放置后 scheduleTick 循环”写法）。
- 若该方块 Y ≥ 40 → 崩解为**普通沙砾**（`minecraft:gravel`），并释放一团“怨恨气体”：粒子 + 4 格内玩家获得现有状态效果 `spd:grudge`（怨恨）10 秒。

**决策 7 —— 视觉渐变（怨渊海岩两档 Y 轴材质）**
- Y ≥ 20 用“浅档”材质（带少量水藻与锈迹），Y < 20 用“深档”材质（黑液态金属 + 猩红流光）。
- 实现方式由本方案定：**整数属性 `depth`（0=SHALLOW，1=DEEP）**，在 `getStateForPlacement` + `updateShape` / `neighborChanged` 按 Y 自动设置，blockstate JSON 出两套模型。放置、被推动、上方掉落后状态能否正确刷新 —— 论证见 §5.4。
  → **为什么不按用户建议用枚举属性**：`EnumProperty.create(String, Class<T>, Codec<T>)` 的 3 参重载**未核对**（本机未解出 `EnumProperty.java`），而 `IntegerProperty.create(String, int, int)` 已核对（§4.3）。用整数属性等价且零风险。JSON 写 `"depth=0"` / `"depth=1"`。
- 贴图：深档用用户给的原图，浅档由脚本从深档生成调亮/锈绿版本（JDK 21 单文件 `java Foo.java`，用 `ImageIO` 读写 PNG）。黯蚀海晶石没有专属贴图，用现有 `dark_eroded_liquid_gold_block.png` 改色/派生做占位。

### 1.3 收尾项
`zh_cn.json` / `en_us.json` 语言条目（含 en 名）、loot table、创造标签页条目、`WIKI.md` 新增《怨渊海新方块》与深度压力说明，以及“新方块是否加入原版标签”的判断 —— **已核对并给出结论**见 §4.6。

### 1.4 成功标准（可验证）
1. `mc_gradle` 的 `:compileJava` / `:processResources` / `:build` 均通过。
2. 4 个新方块可在 SPD 创造标签页取得，放置后：
   - 怨渊海岩悬空会下落；下落开始时若正下方是普通方块（石头 / 怨渊板岩等），该方块也变成下落实体；被带动的方块不再带动它自己下方；空气 / 流体 / 基岩 / 带方块实体 / 越界一律不带动。
   - Y ≥ 40 的怨渊海岩与黯蚀海晶石在 40 tick 后变成沙砾并释放粒子；4 格内玩家获得 10 秒 `spd:grudge`。
   - 怨渊海岩在 Y ≥ 20 显示浅档模型、Y < 20 显示深档模型；被活塞推动、被上方掉落的方块替换后仍然正确。
   - 恨脉海刺可叠 1～4、只在水中存活、亮度随数量提升、骨粉可增殖（不被原版珊瑚块逻辑劫持）。
3. 黯金沉泥放进黯蚀反应釜，10 秒后 30% 概率产出 7 种矿石之一（等概率），70% 无产出且输入被消耗。
4. 怨渊海群系的世界生成中出现怨渊海岩地下岩层、黯金沉泥海床淤泥层（含沉没怨祠周围）、恨脉海刺成簇。
5. `WIKI.md` 更新完毕；`git status` 里用户未提交的 7 个文件（§2.4(b)）保持未改动。

---

## 2. 平台与版本决策

### 2.1 纪元判定（era 识别）
- 构建插件：`net.neoforged.moddev` 2.0.143（ModDevGradle）→ 现代 NeoForge 线（`build.gradle:4`）。
- `gradle.properties:15,21`：`minecraft_version=1.21.1`、`neo_version=21.1.244`。
- 元数据文件：`src/main/templates/META-INF/neoforge.mods.toml`，由 `generateModMetadata`（`build.gradle:150-173`）展开写入 `build/generated/sources/modMetadata`。**`src/main/resources/META-INF/` 下没有 mods.toml**（已确认不存在）。
- `build.gradle:42` → `java.toolchain.languageVersion = JavaLanguageVersion.of(21)`。
- 物品模型格式：**1.21.1 没有 `assets/<ns>/items/*.json`**（真实客户端资源 jar 里 `assets/minecraft/items/` 命中 0 / 23519 条），本项目使用 `assets/spd/models/item/*.json`（50 个文件），**这是正确布局，无需改动**（§4.5）。

**结论：现代线 1.20.5–1.21.x，JDK 21，NeoForge 元数据用 `neoforge.mods.toml`，官方 mojmap + Parchment 2024.11.17 参数名。** 本次是纯增量功能，不需要任何纪元迁移。

### 2.2 平台 = NeoForge 1.21.1（已定，无需重选）
所有注册走 `Spd.java` 内已有的 `DeferredRegister`；不新建注册中心类，不新建独立 `DeferredRegister` 字段。

### 2.3 依赖与工具链
- **不新增依赖**，不动 `build.gradle:121-146` 的 `dependencies` 块。
- 世界生成数据包 JSON 优先；只有“放置逻辑必须自定义”的才写 `Feature` 子类（本方案只有 **2 个**新 `Feature`：恨脉海刺、黯金沉泥层）。
- 无需 mixin、无需 accesstransformer（`build.gradle:54` 保持注释状态）。

### 2.4 硬约束（必须写进执行说明）

**（a）构建方式**
宿主没有 `JAVA_HOME`。构建**只能通过 `mc_gradle` 工具**，禁止直接调 `gradlew`。执行前临时在 `gradlew.bat` 的 `setlocal` 之后插入一行：

```bat
setlocal
set "JAVA_HOME=D:\MC\jdk\jdk-21.0.2"
```

然后通过 `mc_gradle` 调用；构建结束后执行 `git checkout -- gradlew.bat` 还原。**该 JAVA_HOME 已实测指向 JDK 21.0.2 且可正常启动单文件源码程序（`openjdk version "21.0.2" 2024-01-16`，exit 0）。**

**（b）禁止改动的文件（用户另一条工作线，git 未提交状态）—— 共 7 个**
```
src/main/java/com/example/spd/block/BlightGritBlock.java
src/main/java/com/example/spd/block/GrievetangleKelpBlock.java
src/main/java/com/example/spd/block/GrievetangleKelpPlantBlock.java
src/main/java/com/example/spd/block/GrudgeQuicksandBlock.java
src/main/resources/assets/spd/models/block/grievetangle_kelp.json
src/main/resources/assets/spd/models/block/grievetangle_kelp_plant.json
src/main/resources/assets/spd/textures/block/grievetangle_kelp_plant.png
```
注意：**新方块不要继承这 4 个类**。黯金沉泥继承 `net.minecraft.world.level.block.Block`（**不**继承 `BlightGritBlock`），理由见 §8-R5。

**（c）代码风格（已核对现有源码）**
现有 `BlightGritBlock` / `DarkErodedLiquidGoldBlock` / `GrudgeQuicksandBlock` 的统一写法是：
```java
public class X extends Block {
    public static final MapCodec<X> CODEC = simpleCodec(X::new);
    public X(BlockBehaviour.Properties properties) { super(properties); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
}
```
**用户要求的“final class + 私有构造”只适用于纯工具类**（本方案新增的 `SpdDepthPressure`）。方块类**必须**有公开构造（`simpleCodec` 需要 `Function<Properties, B>`），因此方块类**不**加 `final`、**不**加私有构造，以现有 `BlightGritBlock` 为准。**不要**为了凑“final class”破坏 `simpleCodec`（见 §8-DR-1）。注释与 javadoc 一律中文。

**（d）不执行 `git commit` / `git push`**（由主代理统一处理）。

---

## 3. 逐文件改动表（N = 新增，M = 修改）

### 3.0 分片索引
- **B 环骨架**：`Spd.java` 全部注册项 + 4 个方块类空壳 + `SpdDepthPressure` + 2 个 Feature 空壳。
- **C 环分片 ①**：四个方块类 + 两个机制（连锁塌陷 / 深度压力 / depth 刷新）。
- **C 环分片 ②**：反应釜配方 + 世界生成（含 2 个自定义 Feature）。
- **C 环分片 ③**：材质 / 模型 / blockstate / lang / loot / 创造标签。
- **C 环分片 ④**：`WIKI.md`（可与 ②③ 并行）。

### 3.1 修改 `Spd.java`（M）

绝对路径：`D:\code\MC模组\spd\src\main\java\com\example\spd\Spd.java`

新增 import：`DarkErodedSeaCrystalBlock`、`GrudgeAbyssalRockBlock`、`DarkGoldSiltBlock`、`HateveinSeaPickleBlock`、`HateveinSeaPickleFeature`、`DarkGoldSiltLayerFeature`、`IntegerProperty`、`SoundType`、`MapColor`、`PushReaction`（若未 import）。

新增注册项（放在现有“怨渊海相关方块”段之后，追加注释块 `// ---- 怨渊海新方块（abyssal grudge sea building blocks） ----`）：

```java
public static final DeferredBlock<GrudgeAbyssalRockBlock> GRUDGE_ABYSSAL_ROCK = BLOCKS.register(
        "grudge_abyssal_rock",
        () -> new GrudgeAbyssalRockBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                .mapColor(MapColor.COLOR_BLACK)
                .sound(SoundType.GRAVEL)
                .strength(0.6F, 0.6F)));
public static final DeferredItem<BlockItem> GRUDGE_ABYSSAL_ROCK_ITEM =
        ITEMS.registerSimpleBlockItem("grudge_abyssal_rock", GRUDGE_ABYSSAL_ROCK);

public static final DeferredBlock<DarkErodedSeaCrystalBlock> DARK_ERODED_SEA_CRYSTAL = BLOCKS.register(
        "dark_eroded_sea_crystal",
        () -> new DarkErodedSeaCrystalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                .mapColor(MapColor.COLOR_BLACK)
                .strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops()));
public static final DeferredItem<BlockItem> DARK_ERODED_SEA_CRYSTAL_ITEM =
        ITEMS.registerSimpleBlockItem("dark_eroded_sea_crystal", DARK_ERODED_SEA_CRYSTAL);

public static final DeferredBlock<DarkGoldSiltBlock> DARK_GOLD_SILT = BLOCKS.register(
        "dark_gold_silt",
        () -> new DarkGoldSiltBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                .mapColor(MapColor.COLOR_BROWN)
                .sound(SoundType.SAND)
                .speedFactor(0.85F)));
public static final DeferredItem<BlockItem> DARK_GOLD_SILT_ITEM =
        ITEMS.registerSimpleBlockItem("dark_gold_silt", DARK_GOLD_SILT);

public static final DeferredBlock<HateveinSeaPickleBlock> HATEVEIN_SEA_PICKLE = BLOCKS.register(
        "hatevein_sea_pickle",
        () -> new HateveinSeaPickleBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_GREEN)
                .lightLevel(state -> HateveinSeaPickleBlock.isDead(state)
                        ? 0
                        : 3 + 3 * state.getValue(HateveinSeaPickleBlock.PICKLES))
                .sound(SoundType.SLIME_BLOCK)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY)));
public static final DeferredItem<BlockItem> HATEVEIN_SEA_PICKLE_ITEM =
        ITEMS.registerSimpleBlockItem("hatevein_sea_pickle", HATEVEIN_SEA_PICKLE);

public static final DeferredHolder<Feature<?>, HateveinSeaPickleFeature> HATEVEIN_SEA_PICKLE_FEATURE =
        FEATURES.register("hatevein_sea_pickle",
                () -> new HateveinSeaPickleFeature(NoneFeatureConfiguration.CODEC));
public static final DeferredHolder<Feature<?>, DarkGoldSiltLayerFeature> DARK_GOLD_SILT_LAYER_FEATURE =
        FEATURES.register("dark_gold_silt_layer",
                () -> new DarkGoldSiltLayerFeature(NoneFeatureConfiguration.CODEC));
```
> 属性调用已逐个核对签名（§4.3）。`ofFullCopy(Blocks.SAND)` 已带 `mapColor/sound/strength`，上面的链式调用是**显式覆写**（后者覆盖前者），语义正确。
> `SoundType` / `PushReaction` / `MapColor` / `IntegerProperty` 需要 import；`PushReaction` 的完整限定名标注为 **UNVERIFIED**（见 §4.7-2），C 环编译报错时按 IDE 提示补全包名。

创造标签页 `displayItems` 追加（放在 `output.accept(DARK_ERODED_LIQUID_GOLD_BLOCK_ITEM);` 之后）：
```java
output.accept(GRUDGE_ABYSSAL_ROCK_ITEM);
output.accept(DARK_ERODED_SEA_CRYSTAL_ITEM);
output.accept(DARK_GOLD_SILT_ITEM);
output.accept(HATEVEIN_SEA_PICKLE_ITEM);
```
`FEATURES.register(modEventBus)` 已存在（`Spd.java:488`），构造器无需改。

### 3.2 新增 Java 类（C 环分片 ①）

| # | 绝对路径 | 内容 |
| --- | --- | --- |
| N1 | `src\main\java\com\example\spd\block\GrudgeAbyssalRockBlock.java` | `extends net.minecraft.world.level.block.FallingBlock`。带整数 `depth` 属性；覆写 `codec()`、`createBlockStateDefinition`、`getStateForPlacement`、`updateShape`、`neighborChanged`、`onPlace`、`tick`、`getDelayAfterPlace`。伪代码见 §5.1 + §5.4。 |
| N2 | `src\main\java\com\example\spd\block\DarkErodedSeaCrystalBlock.java` | `extends net.minecraft.world.level.block.Block`。覆写 `codec()`、`onPlace`（`scheduleTick`）、`tick`（深度压力自检）。类头照 `DarkErodedLiquidGoldBlock.java`，调度写法照 `GrudgeShrineBricksBlock.java:32-36`。 |
| N3 | `src\main\java\com\example\spd\block\DarkGoldSiltBlock.java` | `extends net.minecraft.world.level.block.Block`（**不**继承 `BlightGritBlock`，见 §8-R5）。只覆写 `codec()`。 |
| N4 | `src\main\java\com\example\spd\block\HateveinSeaPickleBlock.java` | `extends net.minecraft.world.level.block.SeaPickleBlock`（**不**继承 `GrievetangleKelpBlock`）。覆写 `codec()`、`performBonemeal`。见 §5.6。 |
| N5 | `src\main\java\com\example\spd\block\SpdDepthPressure.java` | `public final class` + 私有构造的纯工具类：集中深度压力常量与“崩解 + 怨恨气体”逻辑，供 N1 / N2 共用。伪代码见 §5.2。 |

> **不新增**独立的 `depth` 枚举文件：`depth` 用 `IntegerProperty.create("depth", 0, 1)`，常量 `SHALLOW = 0` / `DEEP = 1` 作为 N1 的 `public static final int`。

### 3.3 新增 Java 类（C 环分片 ②）

| # | 绝对路径 | 内容 |
| --- | --- | --- |
| N6 | `src\main\java\com\example\spd\worldgen\HateveinSeaPickleFeature.java` | `extends Feature<NoneFeatureConfiguration>`；结构照 `GrievetangleKelpFeature.java`。伪代码见 §5.6。 |
| N7 | `src\main\java\com\example\spd\worldgen\DarkGoldSiltLayerFeature.java` | `extends Feature<NoneFeatureConfiguration>`；放置海床与沉没怨祠周围的淤泥层。伪代码见 §5.5。 |

### 3.4 修改反应釜方块实体（C 环分片 ②）

| # | 绝对路径 | 改动 |
| --- | --- | --- |
| M1 | `src\main\java\com\example\spd\block\entity\DarkErosionReactionVesselBlockEntity.java` | 5 个改动点见 §5.3。 |

### 3.5 Data —— 新增/修改

| # | 绝对路径 | 动作 | 内容 |
| --- | --- | --- | --- |
| D1 | `data\spd\worldgen\configured_feature\grudge_abyssal_rock_blob.json` | N | `minecraft:ore`，`size` 33，`tag_match` = `minecraft:stone_ore_replaceables` → `spd:grudge_abyssal_rock`（JSON 全文见 §6.1） |
| D2 | `data\spd\worldgen\placed_feature\grudge_abyssal_rock_blob.json` | N | count 6、in_square、`height_range` + `trapezoid`（Y −60..40）、biome（JSON 全文见 §6.1） |
| D3 | `data\spd\worldgen\configured_feature\grudge_abyssal_rock_seabed.json` | N | `minecraft:ore`，`size` 48，`block_match` = `spd:blightgrit` → `spd:grudge_abyssal_rock` |
| D4 | `data\spd\worldgen\placed_feature\grudge_abyssal_rock_seabed.json` | N | count 3、in_square、`heightmap` `OCEAN_FLOOR_WG`、biome |
| D5 | `data\spd\worldgen\configured_feature\dark_gold_silt_layer.json` | N | `{"type": "spd:dark_gold_silt_layer", "config": {}}` |
| D6 | `data\spd\worldgen\placed_feature\dark_gold_silt_layer.json` | N | count 5、in_square、`heightmap` `OCEAN_FLOOR_WG`、biome |
| D7 | `data\spd\worldgen\configured_feature\hatevein_sea_pickle.json` | N | `{"type": "spd:hatevein_sea_pickle", "config": {}}` |
| D8 | `data\spd\worldgen\placed_feature\hatevein_sea_pickle.json` | N | count 14、in_square、`heightmap` `OCEAN_FLOOR_WG`、biome |
| D9 | `data\spd\worldgen\biome\abyssal_grudge_sea.json` | **M** | 索引 6 追加 `spd:grudge_abyssal_rock_blob`；索引 10 在 `minecraft:freeze_top_layer` **之前**插入 `spd:grudge_abyssal_rock_seabed`、`spd:dark_gold_silt_layer`、`spd:hatevein_sea_pickle`（详见 §6.5） |
| D10 | `data\spd\loot_table\blocks\grudge_abyssal_rock.json` | N | 照 `grudge_abyssal_deepslate.json` 写，`random_sequence: spd:blocks/grudge_abyssal_rock` |
| D11 | `data\spd\loot_table\blocks\dark_eroded_sea_crystal.json` | N | 同上 |
| D12 | `data\spd\loot_table\blocks\dark_gold_silt.json` | N | 同上 |
| D13 | `data\spd\loot_table\blocks\hatevein_sea_pickle.json` | N | **必须照原版海泡菜的 `set_count` 结构**（按 `pickles` 属性 2/3/4 给 2/3/4 个），原版 JSON 全文见 §6.4 |
| D14 | `data\minecraft\tags\block\mineable\pickaxe.json` | **M** | 追加 `spd:grudge_abyssal_rock`、`spd:dark_eroded_sea_crystal`、`spd:dark_gold_silt` |
| D15 | `data\minecraft\tags\block\mineable\shovel.json` | **M** | 追加 `spd:dark_gold_silt`（“锹也能挖”的最低成本实现） |
| D16 | `data\minecraft\tags\block\needs_stone_tool.json` | **M** | 追加 `spd:dark_eroded_sea_crystal`（1.5 硬度 + `requiresCorrectToolForDrops`） |
| D17 | `data\minecraft\tags\block\base_stone_overworld.json` | **M** | 追加 `spd:grudge_abyssal_rock`（供其它 `stone_ore_replaceables` 派生特征识别；见 §8-R4） |
| D18 | `data\minecraft\tags\block\stone_ore_replaceables.json` | **不改** | **明确决定：不加入**，避免怨渊海岩成为矿石特征的替换目标（§8-R4） |
| D19 | `data\minecraft\tags\block\deepslate_ore_replaceables.json` | **不改** | 同上 |

> 关于 D14/D15：用户原文写“镐类工具按材质定”，但同一句后半写“镐类工具”。本方案**同时**加入 `minecraft:mineable/pickaxe` 与 `minecraft:mineable/shovel`（两者并存不会冲突，1.21 的挖掘判定是“命中任一 mineable 标签即按该工具的 tier 判定”），并在 WIKI 里写“镐 / 锹”。**如果用户只要镐，删掉 D15 一行即可**（§8-R15）。

### 3.6 Assets

| # | 绝对路径 | 动作 | 内容 |
| --- | --- | --- | --- |
| A1 | `assets\spd\blockstates\grudge_abyssal_rock.json` | N | 两个 variant：`"depth=0"` → `spd:block/grudge_abyssal_rock_shallow`；`"depth=1"` → `spd:block/grudge_abyssal_rock_deep` |
| A2 | `assets\spd\blockstates\dark_eroded_sea_crystal.json` | N | `"": { "model": "spd:block/dark_eroded_sea_crystal" }`（照 `blightgrit.json`） |
| A3 | `assets\spd\blockstates\dark_gold_silt.json` | N | 同上 |
| A4 | `assets\spd\blockstates\hatevein_sea_pickle.json` | N | **8 个 variant 键**（`pickles=1..4` × `waterlogged=true/false`），每个给 4 个 `y` 旋转（0/90/180/270）。结构**逐字照抄**原版（§6.4 全文），只替换模型命名空间为 `spd:block/...` |
| A5 | `assets\spd\models\block\grudge_abyssal_rock_shallow.json` | N | `parent: minecraft:block/cube_all`，`textures.all: spd:block/grudge_abyssal_rock_shallow` |
| A6 | `assets\spd\models\block\grudge_abyssal_rock_deep.json` | N | `textures.all: spd:block/grudge_abyssal_rock_deep` |
| A7 | `assets\spd\models\block\dark_eroded_sea_crystal.json` | N | `cube_all` |
| A8 | `assets\spd\models\block\dark_gold_silt.json` | N | `cube_all` |
| A9 | `assets\spd\models\block\hatevein_sea_pickle.json` | N | 1 株活体：1 个立方体 + 1 个顶盖面 + 2 个交叉叶片。**照抄** `D:\tmp\spd_vanilla\assets\minecraft\models\block\sea_pickle.json`（47 行），把 `"block/sea_pickle"` 换成 `"spd:block/hatevein_sea_pickle"` |
| A10 | `assets\spd\models\block\two_hatevein_sea_pickles.json` | N | 照抄 `two_sea_pickles.json`（86 行）改贴图 |
| A11 | `assets\spd\models\block\three_hatevein_sea_pickles.json` | N | 照抄 `three_sea_pickles.json`（125 行）改贴图 |
| A12 | `assets\spd\models\block\four_hatevein_sea_pickles.json` | N | 照抄 `four_sea_pickles.json`（164 行）改贴图 |
| A13 | `assets\spd\models\block\dead_hatevein_sea_pickle.json` | N | 照抄 `dead_sea_pickle.json`（27 行，仅立方体 + 顶盖面）改贴图 |
| A14 | `assets\spd\models\block\two_dead_hatevein_sea_pickles.json` | N | 照抄 `two_dead_sea_pickles.json`（46 行） |
| A15 | `assets\spd\models\block\three_dead_hatevein_sea_pickles.json` | N | 照抄 `three_dead_sea_pickles.json`（65 行） |
| A16 | `assets\spd\models\block\four_dead_hatevein_sea_pickles.json` | N | 照抄 `four_dead_sea_pickles.json` |
| A17 | `assets\spd\models\item\grudge_abyssal_rock.json` | N | `{ "parent": "spd:block/grudge_abyssal_rock_deep" }`（物品栏用深档） |
| A18 | `assets\spd\models\item\dark_eroded_sea_crystal.json` | N | `{ "parent": "spd:block/dark_eroded_sea_crystal" }` |
| A19 | `assets\spd\models\item\dark_gold_silt.json` | N | `{ "parent": "spd:block/dark_gold_silt" }` |
| A20 | `assets\spd\models\item\hatevein_sea_pickle.json` | N | `{ "parent": "minecraft:item/generated", "textures": { "layer0": "spd:item/hatevein_sea_pickle" } }` |
| A21 | `assets\spd\textures\block\grudge_abyssal_rock_deep.png` | N | **用户原图复制**（16×16，8-bit 索引色，367 B） |
| A22 | `assets\spd\textures\block\grudge_abyssal_rock_shallow.png` | N | **脚本生成**（从 A21 调亮 + 锈绿） |
| A23 | `assets\spd\textures\block\dark_gold_silt.png` | N | **用户原图复制**（16×16，4-bit 索引色，301 B） |
| A24 | `assets\spd\textures\block\hatevein_sea_pickle.png` | N | **用户原图复制**（16×16，4-bit 索引色，343 B） |
| A25 | `assets\spd\textures\block\dark_eroded_sea_crystal.png` | N | **脚本生成**（从现有 `dark_eroded_liquid_gold_block.png` 派生，16×16 RGBA，271 B） |
| A26 | `assets\spd\textures\item\hatevein_sea_pickle.png` | N | **脚本生成**（从 A24 派生物品栏图标；原版海泡菜的 item 与 block 贴图不同，可先用 A24 副本占位） |
| A27 | `assets\spd\lang\zh_cn.json` | **M** | 追加 4 条 `block.spd.*` |
| A28 | `assets\spd\lang\en_us.json` | **M** | 追加 4 条 `block.spd.*` |

**用户贴图（只读规范化副本，必须先复制到以 `.png` 结尾的可写路径）**
```
怨渊海岩深档 = C:\Users\P傲娇34\.dsh\attachments\v1\objects\0b\0b674127dc8d864af6eaf9e150bd395b61178a72d963ba620fe8ff5f903a7674
黯金沉泥     = C:\Users\P傲娇34\.dsh\attachments\v1\objects\8f\8f28a860c19ac5793cd367ac2dbefd8a38860fb1e0f70a1088ceedc0dbd79cb5
恨脉海刺     = C:\Users\P傲娇34\.dsh\attachments\v1\objects\13\132fd9fd3e948d5a9d59162b8d9a0851cfa35764c8bef3f0dc4c847e64003c10
```
**已实测**（本方案独立核对）：三个文件都是**真 PNG**（签名 `89504E470D0A1A0A`），**均为 16×16**；#1 为 8-bit 索引色（color type 3），#2/#3 为 **4-bit** 索引色。`ImageIO` 可正常读取全部三种。复制流程建议：
```
tools\textures_src\grudge_abyssal_rock_deep.png   ← 复制自 #1
tools\textures_src\dark_gold_silt.png             ← 复制自 #2
tools\textures_src\hatevein_sea_pickle.png        ← 复制自 #3
```
再从 `tools\textures_src\` 拷进 `assets\spd\textures\block\`（A21/A23/A24）。**不要直接读原路径**（路径无 `.png` 后缀，部分工具会拒绝）。

**脚本（新建 `tools\`，不参与打包）**
```
D:\code\MC模组\spd\tools\gen_shallow_texture.java      # A22：深档 → 浅档（调亮 + 锈绿）
D:\code\MC模组\spd\tools\gen_crystal_texture.java      # A25/A26：液金块 → 黯蚀海晶石；海刺 → 物品图标
```
运行（**已实测可用**：JDK 21 单文件源码启动器 exit 0，`javax.imageio` 16 个 reader）：
```
D:\MC\jdk\jdk-21.0.2\bin\java.exe D:\code\MC模组\spd\tools\gen_shallow_texture.java <输入.png> <输出.png>
```
脚本要求：纯 `ImageIO` 读写、零第三方依赖、输出必须是 16×16 PNG（`BufferedImage.TYPE_INT_ARGB`）。

### 3.7 文档（C 环分片 ④）

| # | 绝对路径 | 改动 |
| --- | --- | --- |
| W1 | `D:\code\MC模组\spd\WIKI.md` | 新增《怨渊海新方块》章节；《怨渊海群系》“地形与植被”表补 3 行；反应釜加工表补 1 行；注册 ID 速查补 4 个方块 ID |

WIKI 追加要点（完整文案由 C 环写）：
- 怨渊海岩 `spd:grudge_abyssal_rock`：重力方块、下落时带动正下方一格（仅怨渊海岩自身会带动，被带动的方块不再带动）、排除空气/流体/基岩/方块实体/越界、深度压力（Y ≥ 40）、两档材质（Y 20 分界）。
- 黯蚀海晶石 `spd:dark_eroded_sea_crystal`：深海高级建材、镐（石级）、硬度 1.5、深度压力。
- 黯金沉泥 `spd:dark_gold_silt`：海床淤泥、镐/锹、硬度 0.5、可放置。
- 恨脉海刺 `spd:hatevein_sea_pickle`：海泡菜式光源植物（1～4 叠、亮度 0/6/9/12，脱水为 0）、骨粉可增殖、只在水下。
- 深度压力：每 40 tick 自检；Y ≥ 40 → 普通沙砾 + 怨恨气体（粒子 + 4 格内玩家 10 秒怨恨）。
- 反应釜加工表新增行：`黯金沉泥 ×1 → 30% 概率产出 1 个模组矿石（赤怨矿脉 + 六种恨意矿，7 选 1 等概率）／70% 无产出；10 秒；输入照常消耗`。

---

## 4. 关键 API 签名核对表

> **出处缩写**
> - **V** = 原版反编译源码 jar `C:\Users\P傲娇34\.gradle\caches\neoformruntime\intermediate_results\decompile_4912fd32332d369f785e21578b8b14c68db82a67_output.jar`，解出到 `D:\tmp\spd_ref\`
> - **VAN** = 1.21.1 客户端资源 jar `C:\Users\P傲娇34\.gradle\caches\neoformruntime\artifacts\minecraft_1.21.1_client.jar`，解出到 `D:\tmp\spd_vanilla\`（`version.json` 确认 `id: 1.21.1`、resource 34 / data 48 / protocol 767）
> - **项目** = `D:\code\MC模组\spd` 现有源码

### 4.1 FallingBlockEntity / FallingBlock / Fallable（决策 1 点名核对）

| 结论 | 签名 / 事实 | 出处 |
| --- | --- | --- |
| **`fall` 只收 `BlockState`，对任意 blockstate 安全** | `public static FallingBlockEntity fall(Level p_201972_, BlockPos p_201973_, BlockState p_201974_)` | V `net/minecraft/world/entity/item/FallingBlockEntity.java:82` |
| `fall` 会把 `WATERLOGGED` 清成 false，并把原位换成流体遗留方块 | `p_201972_.setBlock(p_201973_, p_201974_.getFluidState().createLegacyBlock(), 3);` | V `FallingBlockEntity.java:88-90` |
| **落地路径不检查 `FallingBlock`，只 `setBlock`** | `if (this.level().setBlock(blockpos, this.blockState, 3)) { ... }` | V `FallingBlockEntity.java:172` |
| **落地回调只查 `Fallable` —— 无任何 `FallingBlock` 强制转型** | `if (block instanceof Fallable) { ((Fallable)block).onLand(this.level(), blockpos, this.blockState, blockstate, this); }` | V `FallingBlockEntity.java:178-180` |
| **破损回调同样只查 `Fallable`** | `public void callOnBrokenAfterFall(Block p_149651_, BlockPos p_149652_) { if (p_149651_ instanceof Fallable) {...} }` | V `FallingBlockEntity.java:234-238` |
| 另有 `causeFallDamage` 里的 `instanceof Fallable`（仅用于取伤害源；我们的方块不会设置 hurtEntities） | `this.blockState.getBlock() instanceof Fallable fallable ? fallable.getFallDamageSource(this) : ...` | V `FallingBlockEntity.java:250-252` |
| 逐 tick 方法是**无参 public** `tick()` | `public void tick()` | V `FallingBlockEntity.java:129` |
| `time` 是 public 字段 | `public int time;` | V `FallingBlockEntity.java:55` |
| 实体类型用的是原版 `EntityType.FALLING_BLOCK` | `this(EntityType.FALLING_BLOCK, p_31953_);` | V `FallingBlockEntity.java:71` |
| `FallingBlock` 是 abstract、继承 `Block`、实现 `Fallable` | `public abstract class FallingBlock extends Block implements Fallable` | V `net/minecraft/world/level/block/FallingBlock.java:19` |
| 抽象 codec（子类必须实现） | `protected abstract MapCodec<? extends FallingBlock> codec();` | V `FallingBlock.java:24-25` |
| **“开始下落”钩子就是 `falling`** | `protected void falling(FallingBlockEntity p_53206_) {}` | V `FallingBlock.java:46-47` |
| `onPlace` protected，会 `scheduleTick` | `protected void onPlace(BlockState p_53233_, Level p_53234_, BlockPos p_53235_, BlockState p_53236_, boolean p_53237_)` → `p_53234_.scheduleTick(p_53235_, this, this.getDelayAfterPlace());` | V `FallingBlock.java:27-30` |
| `updateShape` protected，也会 `scheduleTick` | `protected BlockState updateShape(BlockState p_53226_, Direction p_53227_, BlockState p_53228_, LevelAccessor p_53229_, BlockPos p_53230_, BlockPos p_53231_)` | V `FallingBlock.java:32-36` |
| **`tick` 是 protected，签名固定** | `protected void tick(BlockState p_221124_, ServerLevel p_221125_, BlockPos p_221126_, RandomSource p_221127_)` | V `FallingBlock.java:38-39` |
| **`isFree` 是 public static，可复用** | `public static boolean isFree(BlockState p_53242_)` → `isAir() \|\| is(BlockTags.FIRE) \|\| liquid() \|\| canBeReplaced()` | V `FallingBlock.java:53-55` |
| 延迟可覆写（默认 2） | `protected int getDelayAfterPlace() { return 2; }` | V `FallingBlock.java:49-51` |
| 可选钩子：`setHurtsEntities(float,int)` / `disableDrop()` | `public void setHurtsEntities(float p_149657_, int p_149658_)` / `public void disableDrop()` | V `FallingBlockEntity.java:311` / `:317` |
| `Fallable` 只有 3 个 default 方法，无抽象方法 | `default void onLand(Level, BlockPos, BlockState, BlockState, FallingBlockEntity)` / `default void onBrokenAfterFall(Level, BlockPos, FallingBlockEntity)` / `default DamageSource getFallDamageSource(Entity)` | V `net/minecraft/world/level/block/Fallable.java:10-19` |
| 最小正确子类样板（本项目同款风格） | `public class ColoredFallingBlock extends FallingBlock` + `public MapCodec<ColoredFallingBlock> codec()` | V `net/minecraft/world/level/block/ColoredFallingBlock.java:12-22` |

**→ 决策 1 核对结论**：`FallingBlockEntity.fall(Level, BlockPos, BlockState)` 对**任意** `BlockState` 安全；落地与破损路径**只检查 `Fallable` 接口**（`FallingBlock` 已实现），**不存在对 `FallingBlock` 的强制转型**。因此**不需要**自定义 `FallingBlockEntity` 子类 + `EntityType`。备选方案仅在 D 环实测发现真实崩溃时才启用（§8-R1）。

### 4.2 SeaPickleBlock（决策 4 点名核对）

| 结论 | 签名 / 事实 | 出处 |
| --- | --- | --- |
| 类声明（可继承；构造器 `protected`，子类可调） | `public class SeaPickleBlock extends BushBlock implements BonemealableBlock, SimpleWaterloggedBlock` | V `net/minecraft/world/level/block/SeaPickleBlock.java:27` |
| `CODEC` 是 `simpleCodec` | `public static final MapCodec<SeaPickleBlock> CODEC = simpleCodec(SeaPickleBlock::new);` | V `SeaPickleBlock.java:28` |
| 最大叠数 | `public static final int MAX_PICKLES = 4;` | V `SeaPickleBlock.java:29` |
| **两个属性都是 public static，子类可直接引用** | `public static final IntegerProperty PICKLES = BlockStateProperties.PICKLES;` / `public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;` | V `SeaPickleBlock.java:30-31` |
| 构造器把默认状态设为 `pickles=1, waterlogged=true` | `protected SeaPickleBlock(BlockBehaviour.Properties p_56082_)` …… `.setValue(PICKLES, 1).setValue(WATERLOGGED, true)` | V `SeaPickleBlock.java:42-45` |
| **光等级函数在方块属性里，不在方块类方法里** | `.lightLevel(p_152680_ -> SeaPickleBlock.isDead(p_152680_) ? 0 : 3 + 3 * p_152680_.getValue(SeaPickleBlock.PICKLES))` | V `net/minecraft/world/level/block/Blocks.java:5888`（`SEA_PICKLE` 声明 `:5883-5893`） |
| **`isDead` 是 public static，可在 lambda 里调** | `public static boolean isDead(BlockState p_56133_) { return !p_56133_.getValue(WATERLOGGED); }` | V `SeaPickleBlock.java:60-62` |
| 方块状态定义 | `protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> p_56120_) { p_56120_.add(PICKLES, WATERLOGGED); }` | V `SeaPickleBlock.java:116-118` |
| 放置逻辑（同种叠加 / 按流体设 WATERLOGGED） | `public BlockState getStateForPlacement(BlockPlaceContext p_56089_)` | V `SeaPickleBlock.java:47-58` |
| 生存判定只要求下方是实心/非空碰撞顶面 | `protected boolean mayPlaceOn(...)` / `protected boolean canSurvive(BlockState, LevelReader, BlockPos)` | V `SeaPickleBlock.java:65-73` |
| `updateShape` 会在水位状态下重排流体 tick | `protected BlockState updateShape(...)` → `p_56116_.scheduleTick(p_56117_, Fluids.WATER, Fluids.WATER.getTickDelay(p_56116_));` | V `SeaPickleBlock.java:76-86`（`:81`） |
| 骨粉三件套签名（1.21.1 的 `isValidBonemealTarget` **无** `RandomSource` 参数） | `public boolean isValidBonemealTarget(LevelReader p_255984_, BlockPos p_56092_, BlockState p_56093_)` / `public boolean isBonemealSuccess(Level, RandomSource, BlockPos, BlockState)` / `public void performBonemeal(ServerLevel p_222413_, RandomSource p_222414_, BlockPos p_222415_, BlockState p_222416_)` | V `SeaPickleBlock.java:120-131` |
| **`performBonemeal` 硬编码 `BlockTags.CORAL_BLOCKS` 与 `Blocks.SEA_PICKLE`** → 继承后必须覆写，否则长的是**原版**海泡菜 | `:132`（`is(BlockTags.CORAL_BLOCKS)`）、`:150`（`Blocks.SEA_PICKLE.defaultBlockState()`）、`:168` | V `SeaPickleBlock.java:131-170` |
| 碰撞箱按 `pickles` 分 4 档 | `protected VoxelShape getShape(...)` + `ONE_AABB/TWO_AABB/THREE_AABB/FOUR_AABB` | V `SeaPickleBlock.java:32-35`, `:96-108` |
| 流体状态 | `protected FluidState getFluidState(BlockState p_56131_)` | V `SeaPickleBlock.java:110-113` |
| 可替换（同种叠加最多到 4） | `protected boolean canBeReplaced(BlockState p_56101_, BlockPlaceContext p_56102_)` | V `SeaPickleBlock.java:88-93` |

**→ 可行性结论：继承 `SeaPickleBlock` 完全可行。** 必须覆写的只有 `codec()` 与 `performBonemeal`；**不要**覆写 `canSurvive` / `mayPlaceOn` / `updateShape`。

### 4.3 属性、注册、调度（决策 6 / 7 点名核对）

| 结论 | 签名 | 出处 |
| --- | --- | --- |
| **`scheduleTick` 定义在 `LevelAccessor`（default 方法）** | `default void scheduleTick(BlockPos p_186461_, Block p_186462_, int p_186463_)` | V `net/minecraft/world/level/LevelAccessor.java:52`；另 `:48`（带 `TickPriority`）、`:58`/`:62`（Fluid 版） |
| `LevelAccessor` 的父接口 | `public interface LevelAccessor extends CommonLevelAccessor, LevelTimeAccess` | V `LevelAccessor.java:30` |
| `Level` 实现 `LevelAccessor`；`ServerLevel` 继承 `Level`，因此二者都能用 3 参 `scheduleTick` | `public abstract class Level implements LevelAccessor, AutoCloseable` | V `net/minecraft/world/level/Level.java:79` |
| `ServerLevel` 只提供 tick 队列容器 | `public LevelTicks<Block> getBlockTicks()` | V `net/minecraft/server/level/ServerLevel.java:1174` |
| `Level` 的 `setBlock` / `getBlockState` | `public boolean setBlock(BlockPos, BlockState, int)` / `public BlockState getBlockState(BlockPos)` | V `Level.java:206` / `:344` |
| `ServerLevel` 发粒子 | `public <T extends ParticleOptions> int sendParticles(...)` | V `ServerLevel.java:1196` |
| **`tick` 覆写点签名** | `protected void tick(BlockState p_222945_, ServerLevel p_222946_, BlockPos p_222947_, RandomSource p_222948_)` | V `net/minecraft/world/level/block/state/BlockBehaviour.java:330` |
| `onPlace` | `protected void onPlace(BlockState p_60566_, Level p_60567_, BlockPos p_60568_, BlockState p_60569_, boolean p_60570_)` | V `BlockBehaviour.java:158` |
| `updateShape` | `protected BlockState updateShape(BlockState p_60541_, Direction p_60542_, BlockState p_60543_, LevelAccessor p_60544_, BlockPos p_60545_, BlockPos p_60546_)` | V `BlockBehaviour.java:146` |
| `neighborChanged` | `protected void neighborChanged(BlockState p_60509_, Level p_60510_, BlockPos p_60511_, Block p_60512_, BlockPos p_60513_, boolean p_60514_)` | V `BlockBehaviour.java:154` |
| `randomTick`（本方案不用） | `protected void randomTick(BlockState, ServerLevel, BlockPos, RandomSource)` | V `BlockBehaviour.java:327` |
| `canSurvive` | `protected boolean canSurvive(BlockState p_60525_, LevelReader p_60526_, BlockPos p_60527_)` | V `BlockBehaviour.java:295` |
| `simpleCodec` 静态助手 | `public static <B extends Block> MapCodec<B> simpleCodec(Function<BlockBehaviour.Properties, B> p_304394_)` | V `BlockBehaviour.java:126` |
| `ofFullCopy` | `public static BlockBehaviour.Properties ofFullCopy(BlockBehaviour p_312473_)` | V `BlockBehaviour.java:985` |
| **`lightLevel`（决策 4 的光等级走属性）** | `public BlockBehaviour.Properties lightLevel(ToIntFunction<BlockState> p_60954_)` | V `BlockBehaviour.java:1075` |
| `strength(float)` / `strength(float,float)` | `:1088` / `:1080` | V `BlockBehaviour.java` |
| `sound(SoundType)` | `:1070` | V `BlockBehaviour.java` |
| `mapColor(MapColor)` | `:1034` | V `BlockBehaviour.java` |
| `noOcclusion()` | `:1050` | V `BlockBehaviour.java` |
| `speedFactor(float)` | `:1060` | V `BlockBehaviour.java` |
| `pushReaction(PushReaction)` | `:1134` | V `BlockBehaviour.java` |
| `requiresCorrectToolForDrops()` | `:1174` | V `BlockBehaviour.java` |
| **整数状态属性工厂** | `public static IntegerProperty create(String p_61632_, int p_61633_, int p_61634_)` | V `net/minecraft/world/level/block/state/properties/IntegerProperty.java:56` |
| **布尔状态属性工厂** | `public static BooleanProperty create(String p_61466_)` | V `net/minecraft/world/level/block/state/properties/BooleanProperty.java:19` |

### 4.4 状态效果（决策 6 点名核对）

| 结论 | 签名 | 出处 |
| --- | --- | --- |
| **`MobEffectInstance` 的 (Holder, 时长, 等级) 构造器** | `public MobEffectInstance(Holder<MobEffect> p_316819_, int p_216888_, int p_216889_)` | V `net/minecraft/world/effect/MobEffectInstance.java:61` |
| 另有 1 参 / 2 参构造器 | `:53` / `:57` | V `MobEffectInstance.java` |
| **`LivingEntity.addEffect`** | `public boolean addEffect(MobEffectInstance p_147208_, @Nullable Entity p_147209_)` / `public final boolean addEffect(MobEffectInstance p_21165_)` | V `net/minecraft/world/entity/LivingEntity.java:931` / `:927` |
| `hasEffect` / `getEffect` | `public boolean hasEffect(Holder<MobEffect> p_316430_)` `:918` / `public MobEffectInstance getEffect(Holder<MobEffect> p_316375_)` `:923` | V `LivingEntity.java` |
| **既有先例：`DeferredHolder<MobEffect, X>` 可直接当 `Holder<MobEffect>` 用** | `Spd.java:566` → `new MobEffectInstance(HATRED, HatredEffect.DURATION_TICKS)`；`GrudgeEffect.java:36` → `entity.getEffect(Spd.GRUDGE)` | 项目 |

**→ 施放写法（已由既有代码证明可行）**：`player.addEffect(new MobEffectInstance(Spd.GRUDGE, 10 * 20, 0));`
`GrudgeEffect.DURATION_TICKS`（`GrudgeEffect.java:15`）= `30 * 20`，是 30 秒版的常量；本机制要 10 秒，**自己写 `10 * 20`，不要复用该常量**。

### 4.5 世界生成（决策 5）

| 结论 | 签名 / 事实 | 出处 |
| --- | --- | --- |
| **构造器与 place** | `protected Feature(Codec<FC>)` / `public boolean place(FeaturePlaceContext<FC>)` | V `SeaPickleFeature.java:13-19`、`GrievetangleKelpFeature.java:26-31`（项目同类） |
| `FeaturePlaceContext` 暴露 `level()/origin()/random()/config()` | `p_160316_.config().count().sample(randomsource)` 等 | V `net/minecraft/world/level/levelgen/feature/SeaPickleFeature.java:21-24` |
| 原版海泡菜特征用 `CountConfiguration` | `public class SeaPickleFeature extends Feature<CountConfiguration>` | V `SeaPickleFeature.java:13` |
| `CountConfiguration.CODEC` = `{"count": int}`，范围 0..256 | `IntProvider.codec(0, 256).fieldOf("count")...` | V `net/minecraft/world/level/levelgen/feature/configurations/CountConfiguration.java:8-11` |
| **原版海泡菜放置模式（可照抄）** | 在 ±8 网格内取 `OCEAN_FLOOR` 高度；`PICKLES = random.nextInt(4) + 1`；仅当目标是 `WATER` 且 `canSurvive` 才放 | V `SeaPickleFeature.java:26-35` |
| 原版海泡菜的世界生成 JSON（参考） | `{"type":"minecraft:sea_pickle","config":{"count":20}}` + placed: `rarity_filter/16` + `in_square` + `heightmap OCEAN_FLOOR_WG` + `biome` | VAN `data/minecraft/worldgen/configured_feature/sea_pickle.json`、`placed_feature/sea_pickle.json` |
| `HeightmapPlacement` 接受 6 个大小写敏感的枚举名 | `WORLD_SURFACE_WG`、`WORLD_SURFACE`、`OCEAN_FLOOR_WG`、`OCEAN_FLOOR`、`MOTION_BLOCKING`、`MOTION_BLOCKING_NO_LEAVES` | V `net/minecraft/world/level/levelgen/Heightmap.java:139-151`、`placement/HeightmapPlacement.java:12-15` |
| **`height_range` + `trapezoid` 的确切 JSON 形状已被项目现有文件证实** | 见 `scarlet_grudge_ore.json:11-22`：`{"type":"minecraft:height_range","height":{"type":"minecraft:trapezoid","min_inclusive":{"absolute":-48},"max_inclusive":{"absolute":32}}}` | **项目** `data/spd/worldgen/placed_feature/scarlet_grudge_ore.json` |
| 1.21.1 **没有** `assets/<ns>/items/*.json`（1.21.4+ 才有） | 客户端资源 jar 中 `assets/minecraft/items/` 命中 **0 / 23519** 条 | VAN jar 全量列举；`version.json` = `1.21.1` |
| 原版 1.21.1 blockstate/model 命名（**不是** `sea_pickle_1..4`） | `sea_pickle.json` / `two_sea_pickles.json` / `three_sea_pickles.json` / `four_sea_pickles.json` + `dead_*` 四个 | VAN `assets/minecraft/models/block/` |

### 4.6 原版标签判断（收尾项，已核对）

| 结论 | 声明 / 事实 | 出处 |
| --- | --- | --- |
| `minecraft:base_stone_overworld` | `public static final TagKey<Block> BASE_STONE_OVERWORLD = create("base_stone_overworld");` | V `net/minecraft/tags/BlockTags.java:117` |
| `minecraft:stone_ore_replaceables` | `:118` | V `BlockTags.java` |
| `minecraft:deepslate_ore_replaceables` | `:119` | V `BlockTags.java` |
| `minecraft:coral_blocks` | `:77` | V `BlockTags.java` |
| `minecraft:mineable/pickaxe` | `:141` | V `BlockTags.java` |
| `minecraft:mineable/shovel` | `:142` | V `BlockTags.java` |
| `minecraft:needs_stone_tool` / `needs_iron_tool` / `needs_diamond_tool` | `:146` / `:145` / `:144` | V `BlockTags.java` |
| **`minecraft:falling_block` 标签在 1.21.1 不存在** | `BlockTags.java` 全文对 `falling` **0 命中**；jar 里也没有 `data/minecraft/tags/block/falling_block.json` | V `BlockTags.java` + VAN jar 全量列举 |

**→ 标签决定**
1. `spd:grudge_abyssal_rock` → 加入 `minecraft:mineable/pickaxe`（D14）与 `minecraft:base_stone_overworld`（D17）；**不加** `stone_ore_replaceables` / `deepslate_ore_replaceables`（§8-R4）。
2. `spd:dark_eroded_sea_crystal` → 加入 `minecraft:mineable/pickaxe`（D14）与 `minecraft:needs_stone_tool`（D16）。
3. `spd:dark_gold_silt` → 加入 `minecraft:mineable/pickaxe`（D14，按用户“镐类工具按材质定”）与 `minecraft:mineable/shovel`（D15）；**不加** `minecraft:sand`（它不是沙，加进去会被误认为可烧制玻璃/被沙类逻辑命中）。
4. `spd:hatevein_sea_pickle` → **不加任何原版标签**（原版海泡菜本身也不在任何 `mineable` 标签里；它靠 `instabreak` 短挖掘时间）。
5. 1.21.1 **没有** `falling_block` 标签，因此无法把重力属性“贴标签”，重力完全由方块类继承关系决定（我们继承 `FallingBlock` 即可）。

### 4.7 已核实项（本轮补核）与仍未核实项

**已核实（来源 `D:\tmp\spd_ref\net\minecraft\world\level\EntityGetter.java`）**
- `getEntitiesOfClass` **不在 `Level` 上**，而是 `EntityGetter` 的 default 方法：
  - `EntityGetter.java:21` → `public interface EntityGetter {`
  - `:26` → `default <T extends Entity> List<T> getEntitiesOfClass(Class<T> p_45979_, AABB p_45980_, Predicate<? super T> p_45981_) { return this.getEntities(EntityTypeTest.forClass(p_45979_), p_45980_, p_45981_); }`
  - `:53` → `default <T extends Entity> List<T> getEntitiesOfClass(Class<T> p_45977_, AABB p_45978_) { return this.getEntitiesOfClass(p_45977_, p_45978_, EntitySelector.NO_SPECTATORS); }`
  - `Level.java:79` → `public abstract class Level implements LevelAccessor, AutoCloseable`，而 `LevelAccessor` 继承 `EntityGetter`，因此 **3 参 `level.getEntitiesOfClass(Player.class, box, predicate)` 与 2 参重载都合法**，§5.2 伪代码可原样实现（无降级需求）。
- `PICKLES` 的取值范围是 **1..4**（`IntegerProperty.create("pickles", 1, 4)`，`BlockStateProperties.java:114`），因此 §5.6 的 `random.nextInt(4) + 1` 与 `random.nextInt(MAX_PICKLES) + 1` 都是**正确**写法，无需修改。另核实行号：`WATERLOGGED`（`BlockStateProperties.java:37`）、`SNOWY`（`:34`）。
- `Feature` 的构造器是 **`public Feature(Codec<FC>)`**（`Feature.java:165`，**不是** `protected`）；`public abstract boolean place(FeaturePlaceContext<FC>)`（`Feature.java:187`）；`FeaturePlaceContext` 访问器 `level()`（`:38`，返回 **`WorldGenLevel`**，不是 `Level`）、`random()`（`:46`）、`origin()`（`:50`）、`config()`（`:54`）。本方案两个新 Feature 只用 `level()/random()/origin()`，不受影响。
- `DeferredRegister` 的工厂方法真实名称是 **`createBlocks(String)` / `createItems(String)`**（NeoForge `DeferredRegister.java:155` / `:142`），`Spd.java` 现有写法正确，B 环照抄即可。另核对到 `DeferredRegister.Blocks.register(String, Supplier<? extends B>)`（`:416`）、`DeferredRegister.Items.registerSimpleBlockItem(String, Supplier<? extends Block>)`（`:546`）、`registerItem(String, Function<Item.Properties, ? extends I>)`（`:607`）—— 与 §3.1 的注册代码完全一致。
- `DeferredHolder` 声明为 `public class DeferredHolder<R, T extends R> implements Holder<R>, Supplier<T>`（`DeferredHolder.java:32`），因此 `Spd.GRUDGE` 可直接传给 `new MobEffectInstance(Holder<MobEffect>, int, int)`（`MobEffectInstance.java:61-63`），§5.2 写法成立。**`asHolder` 方法不存在，不要使用。**
- `FallingBlockEntity` 里的 `instanceof Fallable` 共有 **3 处**（`:178` 落地回调、`:235` 破损回调、`:250` 取坠落伤害源），均为接口判定，**无 `FallingBlock` 强制转型**。
- **TerraBlender 4.1.0.8 不提供注册自定义 `SurfaceRules.ConditionSource` 的任何机制**（全 63 个类 javap 扫描无 `MATERIAL_CONDITION` / `material_condition` / `surface_condition_source` / `SurfaceRuleCondition` 符号）。自定义条件源只能经 NeoForge `RegisterEvent` 注册进原版注册表 `minecraft:worldgen/material_condition`（`Registries.java:167-170`、`BuiltInRegistries.java:237-242`、`SurfaceRules.java:127-129/238-258`）。**本方案不需要它**（海床内容走 `FEATURES` 状态的普通 Feature，见 §5.5），故**明确不采用自定义条件源方案**。
- TerraBlender 命名空间规则优先级**已确证**：`NamespacedSurfaceRuleSource$NamespacedRule.tryApply`（`:58-67`）先按生物群系命名空间取规则，**返回 `null` 时才回退基线（原版）规则**；注入点是 `MixinNoiseGeneratorSettings` 对 `NoiseGeneratorSettings.surfaceRule()` 的 `@Inject(at = HEAD, cancellable = true)`。这独立印证了 §1.1 的沿用事实。

**仍未核实（UNVERIFIED，交给 C/D 环）**
1. **UNVERIFIED**：`PushReaction` 的完整限定名（`BlockBehaviour.java:405` 显示字段类型名为 `PushReaction`，`Blocks.java:5881` 显示用法 `PushReaction.DESTROY`，但该枚举文件本身未解出）。**降级方案**：`Blocks.SEA_PICKLE` 的属性里就是 `.pushReaction(PushReaction.DESTROY)`，C 环直接按 IDE 自动补全 import 即可；若仍不确定，可整条省略（默认 `PushReaction.NORMAL` 只让活塞推动海刺的行为略有差别，不影响本功能）。
2. **UNVERIFIED**：1.21.1 是否需要 **item 侧** `data/minecraft/tags/item/mineable/*.json`。项目现有标签只放了 block 侧。**结论：不影响编译与运行，只影响部分模组的工具提示，本方案不新增**（低优先，§8-R6）。
3. **UNVERIFIED**：`EnumProperty.create(String, Class<T>, Codec<T>)` 的 3 参重载是否存在。**本方案已规避**：`depth` 用 `IntegerProperty`（§1.2 决策 7、§5.4）。**不影响实施**。
4. **UNVERIFIED**：`minecraft:ore` 特征在 1.21.1 对 `tag_match` + `base_stone_overworld` 的组合行为（§8-R4 的连带影响）。**实证方式**：D 环检查怨渊海岩层是否被赤怨矿脉整体替换掉。
5. **UNVERIFIED**：NeoForge 修补后的 `BuiltInRegistries.getVanillaRegistrationOrder()` 是否包含 `MATERIAL_CONDITION`。**本方案不使用自定义条件源，无影响**，仅作知识留档。

---

## 5. 机制伪代码

### 5.1 决策 1 —— 连锁塌陷（`GrudgeAbyssalRockBlock`）

**防护条件 `canDragDown`（必须全部满足才带动下方）**
```
canDragDown(Level level, BlockPos below) -> boolean:
    if below.getY() < level.getMinBuildHeight() or below.getY() >= level.getMaxBuildHeight():
        return false                                   # 【排除】超出世界高度
    BlockState state = level.getBlockState(below)
    if state.isAir():                         return false   # 【排除】空气
    if not state.getFluidState().isEmpty():    return false   # 【排除】任何含流体/水合的方块
    if state.is(Spd.GRUDGE_ABYSSAL_ROCK.get()): return true   # 怨渊海岩互相带动 → 堆叠逐格塌陷
    if state.hasBlockEntity():                return false   # 【排除】带方块实体
    if state.getDestroySpeed(level, below) < 0.0F: return false   # 【排除】基岩类不可破坏
    return true
```
> `destroyTime < 0` 在 1.21.1 只能通过 `BlockState#getDestroySpeed(BlockGetter, BlockPos)` 读取。既有代码先例：`GrudgeShrineBricksBlock.java:55` → `state.getDestroySpeed(level, pos) >= 0.0F`。基岩返回 -1。

**顺序（在 `tick` 内）—— 先带走下方、再让自己下落；一次 tick 只推进一层，绝不递归**
```
override tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random):
    # ① 深度压力优先：已崩解就直接结束，方块已经不是自己了
    if SpdDepthPressure.run(level, pos, state):
        return

    # ② 视觉渐变兜底：若 depth 与当前 Y 不符则纠正
    state = refreshDepth(level, pos, state)

    # ③ 自己能否下落？
    if FallingBlock.isFree(level.getBlockState(pos.below())) and pos.getY() >= level.getMinBuildHeight():
        FallingBlockEntity.fall(level, pos, state)     # 内部会调 falling() 钩子
        return

    # ④ 下方不是自由空间 → 尝试强制带动正下方那一格
    BlockPos below = pos.below()
    if canDragDown(level, below):
        BlockState belowState = level.getBlockState(below)
        FallingBlockEntity.fall(level, below, belowState)   # 把下方整格变成下落实体
        # ★ 这里【绝不】对 belowState 做递归；被带动的方块就此为止
        #   普通岩层只被带走一格；若下方也是怨渊海岩，它只会在自己的下一次 tick 里再带一层
        level.scheduleTick(pos, this, getDelayAfterPlace())   # 自己下一轮也走

    # ⑤ 交给父类保持原版语义（父类 tick 只做 fall，不会重复带动）
    super.tick(state, level, pos, random)
```
**递归边界的两条硬保证**
1. `canDragDown` **只被 `GrudgeAbyssalRockBlock.tick` 调用**。被带动的普通方块（石头、怨渊板岩、沙砾……）都是普通 `Block`/`FallingBlock`，没有这段逻辑，因此不会继续带动。
2. 每一层带动都通过 `level.scheduleTick(pos, this, getDelayAfterPlace())` 推到**下一个 tick**（默认延迟 2），因此**同一 tick 内不会递归**。

### 5.2 决策 6 —— 深度压力（`SpdDepthPressure`）

```
public final class SpdDepthPressure {
    public static final int PRESSURE_INTERVAL_TICKS = 40;   # 每 40 tick 自检一次
    public static final int COLLAPSE_MAX_Y = 40;            # Y >= 40 崩解
    public static final double GAS_RADIUS = 4.0;            # 4 格内玩家
    public static final int GRUDGE_DURATION_TICKS = 10 * 20;# 10 秒
    private SpdDepthPressure() {}                           # 私有构造（用户要求的风格）

    # —— 供 N1 / N2 在 onPlace 里复用 ——
    public static void schedule(Level level, BlockPos pos, Block block) {
        if (!level.isClientSide) level.scheduleTick(pos, block, PRESSURE_INTERVAL_TICKS);
    }

    # —— 返回 true 表示本轮已崩解（调用方须立即 return） ——
    public static boolean run(ServerLevel level, BlockPos pos, BlockState state):
        if pos.getY() < COLLAPSE_MAX_Y:
            level.scheduleTick(pos, state.getBlock(), PRESSURE_INTERVAL_TICKS)  # 继续排下一轮
            return false
        # —— 崩解 ——
        if level.getBlockState(pos).is(state.getBlock()):     # 防重复触发
            level.setBlock(pos, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL)
        releaseGrudgeGas(level, pos)
        return true

    private static void releaseGrudgeGas(ServerLevel level, BlockPos pos):
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.6, cz = pos.getZ() + 0.5;
        # 与怨渊海群系环境粒子保持一致（黯蚀黑砂的“黑色金属颗粒 + 暗红余烬”）
        level.sendParticles(ParticleTypes.ASH,  cx, cy, cz, 20, 0.6, 0.4, 0.6, 0.02)
        level.sendParticles(ParticleTypes.LAVA, cx, cy, cz,  6, 0.4, 0.3, 0.4, 0.01)
        AABB box = new AABB(pos).inflate(GAS_RADIUS)
        for (Player player : level.getEntitiesOfClass(Player.class, box)):   # ← 见 §4.7-1
            player.addEffect(new MobEffectInstance(Spd.GRUDGE, GRUDGE_DURATION_TICKS, 0))
}
```
> **粒子选择的依据**：怨渊海群系 JSON 已在 `effects` 里使用 `minecraft:ash` + `minecraft:lava`（WIKI《怨渊海群系 · 水体与视觉》），本机制沿用同一对粒子以保持“怨恨气体”的视觉一致性。若 C 环想换更“气态”的表现，`ParticleTypes.SQUID_INK`（黑雾）/ `SCULK_SOUL`（蓝黑雾）是现成替代，**但需 D 环在客户端确认观感**。

**N1（怨渊海岩）的插入点**：见 §5.1 的 ①。
**N2（黯蚀海晶石）的 `tick`**：`SpdDepthPressure.run(level, pos, state);` 即可。
**两者的 `onPlace`**：
```
override onPlace(state, level, pos, oldState, movedByPiston):
    super.onPlace(state, level, pos, oldState, movedByPiston)     # N1 的父类会自己 scheduleTick(2)；N2 的父类是 BlockBehaviour 的空实现
    if !level.isClientSide and !state.is(oldState.getBlock()):
        SpdDepthPressure.schedule(level, pos, this)
        refreshDepth(level, pos)                                   # 仅 N1，见 §5.4
```

### 5.3 决策 3 —— 反应釜概率产出（`DarkErosionReactionVesselBlockEntity`）

**现状（已读全部 303 行）**
- `PROCESS_TIME = 200`（`:45`）→ 10 秒，**已满足**，不改。
- 配方表**硬编码**在 `getProcessResult()`（`:142-154`）与 `getRequiredInputCount()`（`:156-158`），**不支持概率产出**。
- 输出槽 16 个（`OUTPUT_START=2`、`OUTPUT_SLOTS=16`、`SLOT_COUNT=18`）。
- `canProcess()`（`:99-113`）要求“存在空槽 **或** 可堆叠的同种结果”。
- `completeProcess()`（`:115-140`）先找可堆叠槽、再找空槽；**输入只在这一步被消耗**。
- `canPlaceItem()`（`:284-290`）**只允许 3 种输入**，必须新增黯金沉泥。
- `tickProcessing()`（`:75-97`）：`progress >= PROCESS_TIME` 时 `completeProcess(); progress = 0;`，燃料照常消耗。**不需要改。**

**5 个改动点**

**改动点 1 —— 新增常量（放在 `THORNS_PER_CONDENSATE` 附近）**
```java
private static final float ORE_OUTPUT_CHANCE = 0.3F;
private static final int ORE_OUTPUT_KIND = 7;
private static final Item[] ORE_OUTPUTS = {
        Spd.SCARLET_GRUDGE_ORE_ITEM.get(),
        Spd.HATEFUL_EMERALD_ORE_ITEM.get(),
        Spd.HATEFUL_REDSTONE_ORE_ITEM.get(),
        Spd.HATEFUL_DIAMOND_ORE_ITEM.get(),
        Spd.HATEFUL_IRON_ORE_ITEM.get(),
        Spd.HATEFUL_LAPIS_ORE_ITEM.get(),
        Spd.HATEFUL_GOLD_ORE_ITEM.get(),
};   // 赤怨矿脉 + 六种恨意矿 = 7 种，等概率
```
> `ORE_OUTPUTS.length` 即 7；`ORE_OUTPUT_KIND` 只作为 javadoc 里的自证常量，可省。

**改动点 2 —— 输入白名单 `canPlaceItem(int, ItemStack)` 追加一行**
```java
return slot == INPUT_SLOT
        ? stack.is(Spd.DARK_ERODED_LIQUID_GOLD_RAW.get())
                || stack.is(Spd.GRUDGE_CONDENSATE.get())
                || stack.is(Spd.GRUDGE_THORNS_ITEM.get())
                || stack.is(Spd.DARK_GOLD_SILT_ITEM.get())      // ← 新增
        : slot == FUEL_SLOT && stack.is(Items.COAL);
```

**改动点 3 —— `getProcessResult()` 保持“代表物”语义**
```java
if (getItem(INPUT_SLOT).is(Spd.DARK_GOLD_SILT_ITEM.get())) {
    return ORE_OUTPUTS[0].getDefaultInstance();     // 代表物 = 赤怨矿脉；实际产出在完成时重掷
}
```
> 原因：既有 `canProcess()` / `completeProcess()` 的**旧路径**都依赖“结果非空且能放进输出槽”。用代表物可以让这两条旧路径在**未走新分支**时也不崩。

**改动点 4 —— `canProcess()` 对黯金沉泥走“有空槽即可”**
```java
private boolean canProcess() {
    if (getItem(INPUT_SLOT).is(Spd.DARK_GOLD_SILT_ITEM.get())) {
        if (getItem(INPUT_SLOT).isEmpty()) return false;
        for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
            if (getItem(slot).isEmpty()) return true;      // 只认空槽
        }
        return false;
    }
    ... 原逻辑不变 ...
}
```
> **明确的取舍**：黯金沉泥只在有**空**输出槽时才能加工（16 槽，实际影响极小）。不这样做就要“先掷骰再判容量”，会改动更多既有结构。**写进 §8-R7，留给 D 环决定是否收紧。**

**改动点 5 —— `completeProcess()` 在消耗输入后掷骰**
```java
private void completeProcess() {
    ItemStack input = getItem(INPUT_SLOT);
    if (input.is(Spd.DARK_GOLD_SILT_ITEM.get())) {
        input.shrink(1);                                    // 输入照常消耗
        setChanged();
        if (level != null && level.random.nextFloat() < ORE_OUTPUT_CHANCE) {   // 30%
            ItemStack rolled = ORE_OUTPUTS[level.random.nextInt(ORE_OUTPUTS.length)].getDefaultInstance();
            for (int slot = OUTPUT_START; slot < SLOT_COUNT; slot++) {
                if (getItem(slot).isEmpty()) { setItem(slot, rolled); break; }
            }
        }
        return;                                             // 70% 无产出
    }
    ... 原逻辑不变 ...
}
```
> `getRequiredInputCount()`（`:156-158`）**不需要**为黯金沉泥改（原路径对它返回 1，与新分支等价）。

**受影响的既有行为**：无。`getProcessResult()` 对黯金沉泥返回非空 → 旧路径也是“可加工”，只是产出物被新分支接管。

### 5.4 决策 7 —— `depth` 状态刷新的完整论证

属性（规避 §4.7-4 的 UNVERIFIED）：
```java
public static final int SHALLOW = 0;
public static final int DEEP = 1;
public static final int SHALLOW_MIN_Y = 20;                 // Y >= 20 → 浅档
public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, 1);
```
```
static int depthFor(int y):                 return y >= SHALLOW_MIN_Y ? SHALLOW : DEEP
static BlockState withDepth(BlockState s, int y):  return s.setValue(DEPTH, depthFor(y))

#if 放置
override getStateForPlacement(BlockPlaceContext ctx):
    return withDepth(super.getStateForPlacement(ctx), ctx.getClickedPos().getY())

#if 相邻/形状更新（活塞推动、邻块被替换、上方掉落物落地都会触发）
override updateShape(state, dir, neighborState, level, pos, neighborPos):
    return withDepth(super.updateShape(state, dir, neighborState, level, pos, neighborPos), pos.getY())

override neighborChanged(state, level, pos, block, fromPos, isMoving):
    super.neighborChanged(state, level, pos, block, fromPos, isMoving)
    BlockState refreshed = withDepth(state, pos.getY())
    if (refreshed != state) level.setBlock(pos, refreshed, Block.UPDATE_CLIENTS)

static BlockState refreshDepth(Level level, BlockPos pos, BlockState cur):   # tick 内兜底
    int want = depthFor(pos.getY())
    if (cur.getValue(DEPTH) != want):
        BlockState next = cur.setValue(DEPTH, want)
        level.setBlock(pos, next, Block.UPDATE_ALL)
        return next
    return cur
```

**三种路径的刷新论证**

| 路径 | 刷新机制 | 可靠性 |
| --- | --- | --- |
| 玩家 / 发射器放置 | `getStateForPlacement` 直接按 `getClickedPos().getY()` 定档 | ✅ 唯一权威来源 |
| 被活塞推动 | 活塞用 `state.setValue` 把状态搬到新位置后 `setBlock` → 新位置触发 `updateShape` + `onPlace` → 按**新位置的 Y** 重算 | ✅ 双保险（`updateShape` + `onPlace` 里的 `refreshDepth` + tick 兜底） |
| 上方掉落方块落地、或自己被掉落方块替换 | 落地走 `FallingBlockEntity` 的 `level.setBlock(blockpos, this.blockState, 3)`（V `FallingBlockEntity.java:172`）→ 触发邻块 `updateShape` + 自己 `onPlace` → `onPlace` 排 tick → tick 里 `refreshDepth` | ✅ 双保险 |
| 世界生成直接 `setBlock`（矿石特征） | 特征写的是 `defaultBlockState()`（= DEEP）。海床/地下 Y 大多 < 20，本来就该是 DEEP；若矿脉出现在 Y ≥ 20，则**最多 40 tick** 后被 tick 内的 `refreshDepth` 纠正 | ⚠️ **最多 40 tick 的短暂错档，可见但可接受**（§8-R2） |

**若要做到零错档**：在 `onPlace` 里**立即**调 `refreshDepth`（不要等 tick）。**本方案推荐这么做**（§5.2 的 `onPlace` 伪代码已经包含）。

### 5.5 决策 5 —— 世界生成的顺序与冲突（**已确证**）

**确证事实**：`SURFACE` 状态早于 `FEATURES` 状态。
- `ChunkStatus.java:25-27`：`SURFACE` → `CARVERS` → `FEATURES`（每个状态把前一个登记为 parent，索引顺序即执行顺序）。
- `ChunkPyramid.java:29` → SURFACE 步执行 `ChunkStatusTasks::generateSurface`；`ChunkPyramid.java:40` → FEATURES 步执行 `ChunkStatusTasks::generateFeatures`；`ChunkPyramid.java:28`（SURFACE）`blockStateWriteRadius(0)` vs `:39`（FEATURES）`blockStateWriteRadius(1)`。
- `ChunkStatusTasks.java:116-119`（`buildSurface`，SURFACE 步的函数体）；`ChunkStatusTasks.java:149-154`（先 `Heightmap.primeHeightmaps(...)`，再 `applyBiomeDecoration(...)`，FEATURES 步的函数体）。
- `ChunkGenerator.java:316-408` 是 `applyBiomeDecoration` 的完整实现（按 `GenerationStep.Decoration` 逐 step 执行 `placedfeature.placeWithBiomeCheck(...)`）。

**推论（对本方案至关重要）**
1. 地表规则写下的黯蚀黑砂，在特征阶段**已经存在**；特征**可以覆盖它**。
2. `Heightmap.primeHeightmaps` 在特征阶段前**刚**重建 `OCEAN_FLOOR` 等四个高度图，因此 `heightmap: OCEAN_FLOOR_WG` 读到的是**地表规则之后**的海床高度 —— 这解释了为什么项目现有的 `grudge_quicksand_patch`（`block_match: spd:blightgrit`）能生效。
3. 因此：**黯金沉泥层与恨脉海刺可以直接放在 `FEATURES` 状态覆盖海床**，无需改动地表规则。

**顺序/冲突结论**
1. 怨渊海岩走 index 6（`UNDERGROUND_ORES`），与地表规则的岩石柱替换**不冲突**；`GRUDGE_ERODED_ROCK` 与 `GRUDGE_ABYSSAL_DEEPSLATE` 已在 `minecraft:stone_ore_replaceables` 里（项目现有标签），所以 `tag_match` 版本能命中并替换。
2. 黯金沉泥与恨脉海刺放 index 10（`VEGETAL_DECORATION` 末尾），**假定成立**（已确证）。
3. `spd:dark_gold_silt_layer` 与 `spd:hatevein_sea_pickle` **同在 index 10**，浏览器内按 biome JSON 里的**先后顺序**执行 → **`dark_gold_silt_layer` 必须写在 `hatevein_sea_pickle` 之前**，让海刺长在淤泥上。
4. 黯金沉泥的 Feature **只替换** `spd:blightgrit` / `minecraft:gravel` / `minecraft:sand`，**不替换** `spd:hatevein_sea_pickle` / `spd:grudge_abyssal_rock`。
5. 恨脉海刺的 `mayPlaceOn`（V `SeaPickleBlock.java:65-67`）只要求“下方顶面是实心或非空碰撞面”，`spd:blightgrit` 与 `spd:dark_gold_silt` 都满足。

**`DarkGoldSiltLayerFeature` 放置参数初稿**
| 参数 | 值 | 说明 |
| --- | --- | --- |
| 斑块半径 | `3 + random.nextInt(4)` → 3～6 | 主淤泥斑块 |
| 厚度 | `1 + random.nextInt(2)` → 1～2 格 | 表层 + 可能的一层以下 |
| 替换目标 | `spd:blightgrit`、`minecraft:gravel`、`minecraft:sand` | **不替换**水/空气/岩石/海刺 |
| Y 上限 | `y < 62` 且 `y > level.getMinBuildHeight()` | 只在海床附近 |
| 水位检查 | 目标格**上方**必须是 `minecraft:water` | 避免在海平面以上铺淤泥 |
| 沉没怨祠环带 | 若在 `base ± (径向 8～14, 向下 0～4)` 内找到 `spd:grudge_shrine_bricks`，则额外铺 1～3 格厚的环形淤泥 | “沉没的怨祠周围的淤泥层” |
| 返回 | `placed > 0` | `Feature#place` 的布尔语义 |

> 参考 `SunkenGrievetempleFeature.java:40-51` 的“向下找第一块实心地面”写法来定位 `base`。

### 5.6 决策 4 —— 恨脉海刺

**`HateveinSeaPickleBlock`（覆写 `codec()` 与 `performBonemeal`）**
```java
public class HateveinSeaPickleBlock extends SeaPickleBlock {
    public static final MapCodec<HateveinSeaPickleBlock> CODEC = simpleCodec(HateveinSeaPickleBlock::new);
    public HateveinSeaPickleBlock(BlockBehaviour.Properties properties) { super(properties); }
    @Override public MapCodec<HateveinSeaPickleBlock> codec() { return CODEC; }

    /** 骨粉增殖：在原版半径 2 的范围内找海床播种本模组海刺；一株没种上才退回原版逻辑。 */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (isDead(state)) return;                              // 脱水不增殖（与原版一致）
        boolean planted = false;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (random.nextInt(6) != 0) continue;           // 与原版 performBonemeal 的 1/6 一致
                BlockPos target = pos.offset(dx, 0, dz);
                if (!level.getBlockState(target).is(Blocks.WATER)) continue;
                BlockState candidate = defaultBlockState()
                        .setValue(PICKLES, random.nextInt(MAX_PICKLES) + 1)
                        .setValue(WATERLOGGED, true);
                if (!candidate.canSurvive(level, target)) continue;
                level.setBlock(target, candidate, 3);
                planted = true;
            }
        }
        if (planted) {
            level.setBlock(pos, state.setValue(PICKLES, MAX_PICKLES), 2);
        } else {
            super.performBonemeal(level, random, pos, state);   // 兜底：保持原版行为
        }
    }
}
```
> **不要**覆写 `canSurvive` / `mayPlaceOn` / `updateShape` / `getShape` / `getFluidState`（父类已完全满足需求：`spd:blightgrit` 与 `spd:dark_gold_silt` 的顶面都是实心）。
> 骨粉兜底会走原版 `CORAL_BLOCKS` + `Blocks.SEA_PICKLE` 路径 —— 怨渊海**没有**珊瑚块，因此兜底实际不可能触发；保留它只是为了不引入未知行为。

**`HateveinSeaPickleFeature`（照 `SeaPickleFeature` 改写）**
```java
public class HateveinSeaPickleFeature extends Feature<NoneFeatureConfiguration> {
    private static final int TRIES = 8;                                  // 单次特征实例最多试 8 株
    public HateveinSeaPickleFeature(Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int placed = 0;
        for (int i = 0; i < TRIES; i++) {
            int dx = random.nextInt(8) - random.nextInt(8);              // 与原版一致的 ±8 抖动
            int dz = random.nextInt(8) - random.nextInt(8);
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, origin.getX() + dx, origin.getZ() + dz);
            BlockPos target = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
            BlockState state = Spd.HATEVEIN_SEA_PICKLE.get().defaultBlockState()
                    .setValue(SeaPickleBlock.PICKLES, random.nextInt(4) + 1)
                    .setValue(SeaPickleBlock.WATERLOGGED, true);
            if (level.getBlockState(target).is(Blocks.WATER) && state.canSurvive(level, target)) {
                level.setBlock(target, state, 2);
                placed++;
            }
        }
        return placed > 0;
    }
}
```
> 用 `NoneFeatureConfiguration`（与项目的 `QuicksilverVentFeature` / `GrievetangleKelpFeature` 一致），**不用** `CountConfiguration`。

---

## 6. 世界生成配置全文

### 6.1 怨渊海岩 —— 地下岩层
`data/spd/worldgen/configured_feature/grudge_abyssal_rock_blob.json`
```json
{
  "type": "minecraft:ore",
  "config": {
    "discard_chance_on_air_exposure": 0,
    "size": 33,
    "targets": [
      {
        "state": { "Name": "spd:grudge_abyssal_rock" },
        "target": {
          "predicate_type": "minecraft:tag_match",
          "tag": "minecraft:stone_ore_replaceables"
        }
      }
    ]
  }
}
```
`data/spd/worldgen/placed_feature/grudge_abyssal_rock_blob.json`（结构照 `scarlet_grudge_ore.json`，已确证）
```json
{
  "feature": "spd:grudge_abyssal_rock_blob",
  "placement": [
    { "type": "minecraft:count", "count": 6 },
    { "type": "minecraft:in_square" },
    {
      "type": "minecraft:height_range",
      "height": {
        "type": "minecraft:trapezoid",
        "min_inclusive": { "absolute": -60 },
        "max_inclusive": { "absolute": 40 }
      }
    },
    { "type": "minecraft:biome" }
  ]
}
```

### 6.2 怨渊海岩 —— 海床层
`data/spd/worldgen/configured_feature/grudge_abyssal_rock_seabed.json`
```json
{
  "type": "minecraft:ore",
  "config": {
    "discard_chance_on_air_exposure": 0,
    "size": 48,
    "targets": [
      {
        "state": { "Name": "spd:grudge_abyssal_rock" },
        "target": {
          "predicate_type": "minecraft:block_match",
          "block": "spd:blightgrit"
        }
      }
    ]
  }
}
```
`data/spd/worldgen/placed_feature/grudge_abyssal_rock_seabed.json`
```json
{
  "feature": "spd:grudge_abyssal_rock_seabed",
  "placement": [
    { "type": "minecraft:count", "count": 3 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" },
    { "type": "minecraft:biome" }
  ]
}
```
> 注意：这一项会让海床表层出现怨渊海岩 —— 而怨渊海岩**有重力**，海床边缘/洞穴上方会掉落。参考 WIKI《怨渊海群系》里“为避免海床在洞穴或临空边缘生成时大量下落并变成掉落物，黯蚀黑砂与怨流沙均不继承原版下落方块”的既有教训：**count 保持低（3）、size 48 只做“嵌入海床的平铺层”**，且 `discard_chance_on_air_exposure: 0` 保证暴露在空气中也不消失。**若 D 环实测发现海床大量掉落 → 把 count 降到 1 或直接删除本项**（§8-R16）。

### 6.3 黯金沉泥 / 恨脉海刺
`data/spd/worldgen/configured_feature/dark_gold_silt_layer.json`
```json
{ "type": "spd:dark_gold_silt_layer", "config": {} }
```
`data/spd/worldgen/placed_feature/dark_gold_silt_layer.json`
```json
{
  "feature": "spd:dark_gold_silt_layer",
  "placement": [
    { "type": "minecraft:count", "count": 5 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" },
    { "type": "minecraft:biome" }
  ]
}
```
`data/spd/worldgen/configured_feature/hatevein_sea_pickle.json`
```json
{ "type": "spd:hatevein_sea_pickle", "config": {} }
```
`data/spd/worldgen/placed_feature/hatevein_sea_pickle.json`
```json
{
  "feature": "spd:hatevein_sea_pickle",
  "placement": [
    { "type": "minecraft:count", "count": 14 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" },
    { "type": "minecraft:biome" }
  ]
}
```

### 6.4 原版海泡菜的 blockstate / loot / 模型（A4、D13 的抄写母本，全文）

`assets/minecraft/blockstates/sea_pickle.json`（VAN，140 行）—— **8 个 variant 键 × 4 个 y 旋转**：
```json
{
  "variants": {
    "pickles=1,waterlogged=false": [
      { "model": "minecraft:block/dead_sea_pickle" },
      { "model": "minecraft:block/dead_sea_pickle", "y": 90 },
      { "model": "minecraft:block/dead_sea_pickle", "y": 180 },
      { "model": "minecraft:block/dead_sea_pickle", "y": 270 }
    ],
    "pickles=1,waterlogged=true": [
      { "model": "minecraft:block/sea_pickle" },
      { "model": "minecraft:block/sea_pickle", "y": 90 },
      { "model": "minecraft:block/sea_pickle", "y": 180 },
      { "model": "minecraft:block/sea_pickle", "y": 270 }
    ],
    "pickles=2,waterlogged=false": [
      { "model": "minecraft:block/two_dead_sea_pickles" },
      { "model": "minecraft:block/two_dead_sea_pickles", "y": 90 },
      { "model": "minecraft:block/two_dead_sea_pickles", "y": 180 },
      { "model": "minecraft:block/two_dead_sea_pickles", "y": 270 }
    ],
    "pickles=2,waterlogged=true": [
      { "model": "minecraft:block/two_sea_pickles" },
      { "model": "minecraft:block/two_sea_pickles", "y": 90 },
      { "model": "minecraft:block/two_sea_pickles", "y": 180 },
      { "model": "minecraft:block/two_sea_pickles", "y": 270 }
    ],
    "pickles=3,waterlogged=false": [
      { "model": "minecraft:block/three_dead_sea_pickles" },
      { "model": "minecraft:block/three_dead_sea_pickles", "y": 90 },
      { "model": "minecraft:block/three_dead_sea_pickles", "y": 180 },
      { "model": "minecraft:block/three_dead_sea_pickles", "y": 270 }
    ],
    "pickles=3,waterlogged=true": [
      { "model": "minecraft:block/three_sea_pickles" },
      { "model": "minecraft:block/three_sea_pickles", "y": 90 },
      { "model": "minecraft:block/three_sea_pickles", "y": 180 },
      { "model": "minecraft:block/three_sea_pickles", "y": 270 }
    ],
    "pickles=4,waterlogged=false": [
      { "model": "minecraft:block/four_dead_sea_pickles" },
      { "model": "minecraft:block/four_dead_sea_pickles", "y": 90 },
      { "model": "minecraft:block/four_dead_sea_pickles", "y": 180 },
      { "model": "minecraft:block/four_dead_sea_pickles", "y": 270 }
    ],
    "pickles=4,waterlogged=true": [
      { "model": "minecraft:block/four_sea_pickles" },
      { "model": "minecraft:block/four_sea_pickles", "y": 90 },
      { "model": "minecraft:block/four_sea_pickles", "y": 180 },
      { "model": "minecraft:block/four_sea_pickles", "y": 270 }
    ]
  }
}
```
`data/minecraft/loot_table/blocks/sea_pickle.json`（VAN，D13 的抄写母本；只把 `minecraft:` 换成 `spd:`）
```json
{
  "type": "minecraft:block",
  "pools": [
    {
      "bonus_rolls": 0.0,
      "entries": [
        {
          "type": "minecraft:item",
          "functions": [
            {
              "add": false,
              "conditions": [
                { "block": "minecraft:sea_pickle", "condition": "minecraft:block_state_property",
                  "properties": { "pickles": "2" } }
              ],
              "count": 2.0,
              "function": "minecraft:set_count"
            },
            {
              "add": false,
              "conditions": [
                { "block": "minecraft:sea_pickle", "condition": "minecraft:block_state_property",
                  "properties": { "pickles": "3" } }
              ],
              "count": 3.0,
              "function": "minecraft:set_count"
            },
            {
              "add": false,
              "conditions": [
                { "block": "minecraft:sea_pickle", "condition": "minecraft:block_state_property",
                  "properties": { "pickles": "4" } }
              ],
              "count": 4.0,
              "function": "minecraft:set_count"
            },
            { "function": "minecraft:explosion_decay" }
          ],
          "name": "minecraft:sea_pickle"
        }
      ],
      "rolls": 1.0
    }
  ],
  "random_sequence": "minecraft:blocks/sea_pickle"
}
```
> **注意**：这里的 `"block": "minecraft:sea_pickle"` 条件必须改成 `"block": "spd:hatevein_sea_pickle"`，`"name"` 也要改；`random_sequence` 改成 `spd:blocks/hatevein_sea_pickle`。

`assets/minecraft/models/block/sea_pickle.json`（VAN，47 行，A9 的抄写母本 —— 1 立方体 + 1 顶盖面 + 2 交叉叶片；`two_/three_/four_` 与 `*_dead_*` 版本同理，全部已解出到 `D:\tmp\spd_ref2\assets\minecraft\models\block\`）
```json
{
    "parent": "block/block",
    "textures": {
        "particle": "block/sea_pickle",
        "all": "block/sea_pickle"
    },
    "elements": [
        {   "from": [ 6, 0, 6 ],
            "to": [ 10, 6, 10 ],
            "faces": {
                "down":  { "uv": [  8, 1,  12, 5 ], "texture": "#all", "cullface": "down" },
                "up":    { "uv": [  4, 1,  8, 5 ], "texture": "#all" },
                "north": { "uv": [ 4, 5, 8, 11 ], "texture": "#all" },
                "south": { "uv": [ 0, 5, 4, 11 ], "texture": "#all" },
                "west":  { "uv": [ 8, 5, 12, 11 ], "texture": "#all" },
                "east":  { "uv": [ 12, 5, 16, 11 ], "texture": "#all" }
            }
        },
        {
            "from": [ 6, 5.95, 6 ],
            "to": [ 10, 5.95, 10 ],
            "faces": { "up": {"uv": [  8, 1,  12, 5 ], "texture": "#all"} }
        },
        {
            "from": [ 7.5, 5.2, 8 ],
            "to": [ 8.5, 8.7, 8 ],
            "rotation": { "origin": [ 8, 8, 8 ], "axis": "y", "angle": 45, "rescale": true },
            "shade": false,
            "faces": {
                "north": { "uv": [ 1, 0, 3, 5 ], "texture": "#all" },
                "south": { "uv": [ 3, 0, 1, 5 ], "texture": "#all" }
            }
        },
        {
            "from": [ 8, 5.2, 7.5 ],
            "to": [ 8, 8.7, 8.5 ],
            "rotation": { "origin": [ 8, 8, 8 ], "axis": "y", "angle": 45, "rescale": true },
            "shade": false,
            "faces": {
                "west": { "uv": [ 13, 0, 15, 5 ], "texture": "#all" },
                "east": { "uv": [ 15, 0, 13, 5 ], "texture": "#all" }
            }
        }
    ]
}
```
> 8 个模型的构造规则（已逐个核对行数与元素数）：`sea_pickle`=1 立方体+1 顶盖+2 叶片；`two_sea_pickles`=2 立方体(高 6,4)+2 顶盖+4 叶片；`three_sea_pickles`=3 立方体(高 6,4,6)+3 顶盖+6 叶片；`four_sea_pickles`=4 立方体(高 6,4,6,7)+4 顶盖+8 叶片；`*_dead_*` 系列只有立方体 + 顶盖（无叶片）。**全部以 `spd:block/hatevein_sea_pickle` 为统一贴图键 `all`。**

### 6.5 biome JSON 插入位置（`abyssal_grudge_sea.json`）
现有 `features` 数组（`abyssal_grudge_sea.json:22-86`）共 **11 个元素**（index 0..10）：
| index | step 语义 | 现有内容 | 本次动作 |
| --- | --- | --- | --- |
| 0 | RAW_GENERATION | `[]` | — |
| 1 | LAKES | `lake_lava_underground`、`lake_lava_surface` | — |
| 2 | LOCAL_MODIFICATIONS | `amethyst_geode` | — |
| 3 | UNDERGROUND_STRUCTURES | `monster_room`、`monster_room_deep` | — |
| 4 | SURFACE_STRUCTURES | `[]` | — |
| 5 | STRONGHOLDS | `[]` | — |
| 6 | **UNDERGROUND_ORES** | 一长串原版矿 + `spd:grudge_abyssal_deepslate_blob` | **追加 `spd:grudge_abyssal_rock_blob`** |
| 7 | UNDERGROUND_DECORATION | `[]` | — |
| 8 | FLUID_SPRINGS | `spring_water`、`spring_lava` | — |
| 9 | VEGETAL_DECORATION（前段） | `spd:sunken_grievetemple`、`spd:quicksilver_vents`、`spd:bloodmarrow_coral_blocks`、`spd:bloodmarrow_coral_patch`、`spd:bloodmarrow_coral_fan`、`spd:grudge_quicksand_patch`、`spd:grievetangle_kelp_forest` | — |
| 10 | VEGETAL_DECORATION（后段） | `minecraft:freeze_top_layer` | **在 `minecraft:freeze_top_layer` 之前插入 `spd:grudge_abyssal_rock_seabed`、`spd:dark_gold_silt_layer`、`spd:hatevein_sea_pickle`（按此顺序）** |

> **不要**增删数组元素个数。C 环动手时以**文件实际长度**为准（当前 11 个）。

---

## 7. 分片建议（C 环拆 4 片）

### 分片 ①：四个方块类 + 注册 + 两个机制
**涉及文件（1 M + 5 N）**
- M `src/main/java/com/example/spd/Spd.java`（全部注册项 + `displayItems` 4 行）
- N `src/main/java/com/example/spd/block/GrudgeAbyssalRockBlock.java`
- N `src/main/java/com/example/spd/block/DarkErodedSeaCrystalBlock.java`
- N `src/main/java/com/example/spd/block/DarkGoldSiltBlock.java`
- N `src/main/java/com/example/spd/block/HateveinSeaPickleBlock.java`
- N `src/main/java/com/example/spd/block/SpdDepthPressure.java`

**自检**
- `:compileJava` 通过（此时缺 assets，客户端会显示紫黑格，但编译不受影响）。
- `/give @s spd:grudge_abyssal_rock` 后：悬空下落；下方放石头，观察石头也变成下落实体；下方放基岩/箱子/水，观察不带动。
- 3 格高怨渊海岩柱：逐格塌陷，下方**普通岩层被带走一格后停止**。
- Y ≥ 40 放怨渊海岩与黯蚀海晶石：40 tick 内变沙砾；4 格内玩家获得 10 秒怨恨；有粒子。
- Y 19 / Y 21 各放一块怨渊海岩，用 F3 或 `/data get block ~ ~ ~` 看 `depth` 分别是 1 / 0。

### 分片 ②：反应釜配方 + 世界生成
**涉及文件（2 M + 9 N）**
- M `src/main/java/com/example/spd/block/entity/DarkErosionReactionVesselBlockEntity.java`（5 个改动点）
- M `src/main/java/com/example/spd/Spd.java`（2 个 `FEATURES.register`，若分片 ① 未加）
- N `src/main/java/com/example/spd/worldgen/HateveinSeaPickleFeature.java`
- N `src/main/java/com/example/spd/worldgen/DarkGoldSiltLayerFeature.java`
- N `data/spd/worldgen/configured_feature/{grudge_abyssal_rock_blob,grudge_abyssal_rock_seabed,dark_gold_silt_layer,hatevein_sea_pickle}.json`
- N `data/spd/worldgen/placed_feature/{grudge_abyssal_rock_blob,grudge_abyssal_rock_seabed,dark_gold_silt_layer,hatevein_sea_pickle}.json`
- M `data/spd/worldgen/biome/abyssal_grudge_sea.json`（index 6 与 index 10）
- M `data/minecraft/tags/block/{base_stone_overworld.json,mineable/pickaxe.json,mineable/shovel.json,needs_stone_tool.json}`

**自检**
- `/locate biome spd:abyssal_grudge_sea` 传送后挖开海床：看到黯蚀黑砂 / 黯金沉泥 / 恨脉海刺三段；地下看到怨渊海岩层。
- 沉没怨祠周围（若附近有）确认有淤泥环带。
- 反应釜：放入黯金沉泥 + 煤炭，采 20 次样本统计产出分布（期望 ~30% 命中、7 种各约 1/7）。

### 分片 ③：材质 / 模型 / blockstate / lang / loot / 创造标签
**涉及文件（4 M + 约 33 N）**
- N `tools/gen_shallow_texture.java`、`tools/gen_crystal_texture.java`
- N `tools/textures_src/*.png` ×3（从用户附件复制）
- N 贴图 ×6：`assets/spd/textures/block/{grudge_abyssal_rock_deep,grudge_abyssal_rock_shallow,dark_eroded_sea_crystal,dark_gold_silt,hatevein_sea_pickle}.png` + `assets/spd/textures/item/hatevein_sea_pickle.png`
- N blockstate ×4：`assets/spd/blockstates/{grudge_abyssal_rock,dark_eroded_sea_crystal,dark_gold_silt,hatevein_sea_pickle}.json`
- N 方块模型 ×12：`grudge_abyssal_rock_{shallow,deep}`、`dark_eroded_sea_crystal`、`dark_gold_silt`、`{hatevein_sea_pickle,two_hatevein_sea_pickles,three_hatevein_sea_pickles,four_hatevein_sea_pickles}`、`{dead_hatevein_sea_pickle,two_dead_hatevein_sea_pickles,three_dead_hatevein_sea_pickles,four_dead_hatevein_sea_pickles}`
- N 物品模型 ×4：`assets/spd/models/item/{grudge_abyssal_rock,dark_eroded_sea_crystal,dark_gold_silt,hatevein_sea_pickle}.json`
- N loot ×4：`data/spd/loot_table/blocks/{grudge_abyssal_rock,dark_eroded_sea_crystal,dark_gold_silt,hatevein_sea_pickle}.json`
- M `assets/spd/lang/zh_cn.json`、`assets/spd/lang/en_us.json`

**lang 条目（4 个方块，zh/en 各 4 条）**
| key | zh_cn | en_us |
| --- | --- | --- |
| `block.spd.grudge_abyssal_rock` | 怨渊海岩 | Grudge Abyssal Rock |
| `block.spd.dark_eroded_sea_crystal` | 黯蚀海晶石 | Dark Eroded Sea Crystal |
| `block.spd.dark_gold_silt` | 黯金沉泥 | Dark Gold Silt |
| `block.spd.hatevein_sea_pickle` | 恨脉海刺 | Hatevein Sea-Pickle |

**自检**
- 4 个方块在创造标签页里贴图正确。
- `/setblock ~ ~ ~ spd:hatevein_sea_pickle[waterlogged=true,pickles=4]` 显示四株模型，光照等级 12。
- `/setblock ~ ~ ~ spd:hatevein_sea_pickle[waterlogged=false,pickles=4]` 显示脱水模型（无叶片），光照等级 0。
- 挖掉 `pickles=4` 的方块得到 4 个物品。
- 活塞推 Y 19 ↔ Y 21 边界的怨渊海岩，`depth` 状态跟随刷新。

### 分片 ④：文档（可与 ②③ 并行）
- M `WIKI.md`：新增《怨渊海新方块》章节；《怨渊海群系 · 地形与植被》表补 3 行；《黯蚀反应釜》加工表补 1 行；《注册 ID 速查 · 方块 ID》补 4 行；《世界生成 ID》补 configured/placed 特征名。

---

## 8. 风险与未决点

| ID | 风险 | 影响 | 缓解 / 决策 |
| --- | --- | --- | --- |
| **DR-1** | 用户要求的“final class + 私有构造”与 `simpleCodec` 的 `Function<Properties, B>` 需求冲突 | 若强行加 `final`/私有构造 → 编译失败或需额外工厂 | **决策**：方块类保持 `public class` + 公开构造（与现有 `BlightGritBlock` 等 20+ 个方块一致）；只有纯工具类 `SpdDepthPressure` 用 `final class` + 私有构造。**B/C 环不要为凑风格破坏编译。** |
| **R1** | `FallingBlockEntity` 对任意 blockstate 的安全性 | **已核对：无风险**（§4.1：`fall` 只收 `BlockState`；落地/破损只查 `Fallable`；无 `FallingBlock` 转型） | 不需要自定义实体。**备选方案（仅当 D 环实测出现真实崩溃/异常时才启用）**：新增 `SpdFallingBlockEntity extends FallingBlockEntity` + `ENTITY_TYPES.register("spd_falling_block", () -> EntityType.Builder.<SpdFallingBlockEntity>of(SpdFallingBlockEntity::new, MobCategory.MISC).sized(0.98F, 0.98F).clientTrackingRange(10).updateInterval(20).build("spd_falling_block"))`，并在 `GrudgeAbyssalRockBlock.tick` 里改用它。**工作量约 +1 类 +1 注册项 +1 创造标签页外无影响**，本方案默认不启用 |
| **R2** | `depth` 状态在世界生成时可能短暂错档（Y ≥ 20 的地下岩脉初始是 DEEP） | 视觉瑕疵，≤40 tick | `onPlace` 里**立即**调 `refreshDepth`（§5.4 推荐）+ tick 内兜底。**接受** |
| **R3** | ~~地表规则与特征的执行顺序不确定~~ | **已消除** | §4.5/§5.5 已确证 `SURFACE` 早于 `FEATURES`（`ChunkStatus.java:25-27` + `ChunkStatusTasks.java:116-119,149-154`），因此海床特征方案成立。**D 环仍应实测一次作为回归验证** |
| **R4** | 把 `spd:grudge_abyssal_rock` 加进 `stone_ore_replaceables` 会让它自己成为矿脉替换目标（自我替换/覆盖其它矿） | 世界生成异常 | **明确决定：只加 `base_stone_overworld`（D17），不加 `stone_ore_replaceables` / `deepslate_ore_replaceables`（D18/D19 不改）。** 连带影响：`base_stone_overworld` 里的方块**可能**被其它 `tag_match` 特征命中（例如 `scarlet_grudge_ore` 用的谓词） → 需要 D 环实测确认是否出现“怨渊海岩被自家矿脉整体替换”。若出现且不可接受，把 D17 也去掉（代价：其它模组的某些岩石类逻辑不认识怨渊海岩） |
| **R5** | 黯金沉泥若继承 `BlightGritBlock`，会与用户另一条工作线耦合（`BlightGritBlock.java` 未提交） | 用户改动冲突 | **明确决定：`DarkGoldSiltBlock extends net.minecraft.world.level.block.Block`**。同理新材料**不**继承 `GrievetangleKelp*` / `GrudgeQuicksandBlock` |
| **R6** | 1.21.1 是否需要 item 侧 `mineable` 标签 | 仅影响其它模组的工具提示 | **UNVERIFIED**（§4.7-3）。**不加**，低优先，D 环可留作后续增强 |
| **R7** | 反应釜对黯金沉泥要求“有**空**输出槽”而非“可堆叠同种” | 16 槽满时无法加工 | **明确取舍**（§5.3 改动点 4）。若用户不接受，改法：把掷骰提前到 `progress == PROCESS_TIME` 之前的最后 tick，再按结果物品判容量 —— 会改动更多既有代码。**留给 D 环决定** |
| **R8** | ~~`getEntitiesOfClass` 签名未核对~~ | **已消除** | §4.7 已核实：它是 `EntityGetter.java:26`（3 参）与 `:53`（2 参）的 default 方法，`LevelAccessor` 继承 `EntityGetter`，因此 `level.getEntitiesOfClass(Player.class, box)` 合法，§5.2 可原样实现 |
| **R9** | ~~`EnumProperty.create(String, Class, Codec)` 未核对~~ | **已规避** | `depth` 用 `IntegerProperty`（§5.4），不影响实施 |
| **R10** | 贴图脚本产物命名/尺寸 | 客户端缺贴图 | 脚本必须输出 16×16 PNG 到 §3.6 指定路径。三个用户贴图已实测为 16×16 真 PNG（其中两个是 **4-bit 索引色**，`ImageIO` 可读）；重写时统一转 `TYPE_INT_ARGB` |
| **R11** | 恨脉海刺的 `blockstates` 必须写全 **8** 个 variant 键 | 缺 variant → 客户端模型缺失/渲染异常 | §3.6-A4 + §6.4 已给出全文母本；D 环必须逐个核对 8 键 × 4 旋转 |
| **R12** | 构建环境缺 `JAVA_HOME` | 无法构建 | §2.4(a)：临时改 `gradlew.bat`，构建后 `git checkout -- gradlew.bat` 还原 |
| **R13** | `height_range` / `trapezoid` 的 JSON 字段 | **已消除** | 项目现有 `placed_feature/scarlet_grudge_ore.json:11-22` 就是该写法（§4.5、§6.1） |
| **R14** | 深度压力变出的沙砾自身也有重力（`Blocks.GRAVEL` 是 `ColoredFallingBlock`） | Y ≥ 40 的沙砾可能继续下落 | **符合直觉**（用户未禁止）；且沙砾不带动下方，不会连锁。**接受** |
| **R15** | 黯金沉泥的工具归属（用户同一句里先写“镐类工具按材质定”后写“镐类工具”） | 挖掘手感 | **本方案同时加入 `minecraft:mineable/pickaxe` 与 `minecraft:mineable/shovel`**（§3.5-D14/D15 已注明）。**若用户只要镐，删掉 D15 一行** |
| **R16** | 海床层的怨渊海岩有重力，可能在洞穴/临空边缘大量掉落并生成掉落物 | 卡顿/物品堆积 | 参考 WIKI 既有教训（黯蚀黑砂刻意不继承下落方块）。**决策**：海床层 `count` 只给 3、`size` 48；**若 D 环实测掉落严重 → count 降到 1 或删除 D3/D4 两项**（地下岩层 D1/D2 不受影响） |
| **R17** | `SpdDepthPressure.run` 的返回值语义若被误用（N1 里忘了 `return`） | 已崩解的方块还会走进下落分支，可能重复放置 | §5.1 ① 已明确 `if (...run(...)) return;`；D 环在 review 时重点检查这一行 |
| **R18** | 深度压力对 Y ≥ 40 的方块每 40 tick 触发一次，若玩家在反应釜/箱子旁大量放置 | 性能 | 每次只做一次 `setBlock` + 2 次 `sendParticles` + 一次 AABB 查询，开销极低。**接受** |
| **R19** | `wgen` 相关：`dark_gold_silt_layer` 与 `hatevein_sea_pickle` 同在 index 10，执行顺序依赖 biome JSON 里的先后 | 顺序错则海刺长不到淤泥上 | **硬性要求**：`dark_gold_silt_layer` 必须排在 `hatevein_sea_pickle` **之前**（§6.5）。D 环核对 JSON 数组顺序 |

---

## 9. D 环构建与验证步骤

### 9.1 前置检查
```nushell
# 确认 7 个禁改文件处于未提交状态（用户的另一条工作线）
^git -C 'D:\code\MC模组\spd' status --porcelain
```

### 9.2 注入 JAVA_HOME（仅构建期）
在 `D:\code\MC模组\spd\gradlew.bat` 的 `setlocal` 之后插入一行：
```bat
setlocal
set "JAVA_HOME=D:\MC\jdk\jdk-21.0.2"
```

### 9.3 `mc_gradle` 任务清单（按顺序）
| 顺序 | 任务 | 目的 | 超时建议 |
| --- | --- | --- | --- |
| 1 | `:compileJava` | 最快暴露 API 签名问题（尤其 §4.7 的三项 UNVERIFIED） | 600 s（首次拉依赖可能 900 s） |
| 2 | `:processResources` | 资源合并 + `generateModMetadata` 展开 | 300 s |
| 3 | `:build` | 完整构建（含 jar） | 900 s（首次 1200 s） |
| 4 | 不要跑 `:runGameTestServer` | 项目没有 gametest，默认会直接崩（`build.gradle:70-72` 的注释已说明） | — |
| 5 | 不需要跑 `:runData` | 本项目资产/数据全部手工维护，`src/generated/resources` 未被使用 | — |

> `gradle.properties` 开了 `configuration-cache` / `parallel` / `caching`，第二次构建会快很多。**若首次超时，先只跑 `:compileJava`。**
> **如果 `:compileJava` 报 `getEntitiesOfClass` 或 `PushReaction` 相关错误** → 按 §4.7-1 / §4.7-2 的降级方案改，不要停在这里。

### 9.4 还原
```nushell
^git -C 'D:\code\MC模组\spd' checkout -- gradlew.bat
^git -C 'D:\code\MC模组\spd' status --porcelain     # 确认 gradlew.bat 不在列表里
```

### 9.5 运行期手工验证清单（逐条勾）
1. 创造标签页出现 4 个新方块，中/英文名与贴图正确。
2. `/setblock ~ ~5 ~ spd:grudge_abyssal_rock`：下落；下方放石头 → 石头也下落；下方放基岩/箱子/水 → 不带动；下方是怨渊海岩 → 逐格塌陷。
3. `~ ~41 ~` 放怨渊海岩与黯蚀海晶石：40 tick 后变成沙砾；4 格内玩家获得 10 秒怨恨；有 ASH + LAVA 粒子。
4. `~ ~19 ~` 与 `~ ~21 ~` 各放怨渊海岩，`depth` 分别为 1 与 0；活塞推过 Y=20 边界后状态刷新。
5. `/setblock ~ ~ ~ spd:hatevein_sea_pickle[waterlogged=true,pickles=4]`：4 株模型、光照 12；骨粉增殖到周围；`waterlogged=false` 时无叶片且光照 0；挖掉得 4 个物品。
6. 反应釜：黯金沉泥 + 煤炭，采 20 次样本，确认 30%（±抽样误差）命中且 7 种分布均匀。
7. `/locate biome spd:abyssal_grudge_sea` → 检查海床（黯金沉泥 / 恨脉海刺）与沉没怨祠**同时**存在（**R3 回归验证**）。
8. 检查海床是否有大量怨渊海岩掉落物（**R16**）。
9. `git status` 确认 §2.4(b) 的 7 个文件未被改动，且 `gradlew.bat` 已还原。

---

## 10. 交付前状态

- 本文件（`D:\code\MC模组\spd\PLAN.md`）是 A 环**唯一**写入的文件。
- **未执行任何构建**（未调用 `mc_gradle`）；**未运行 gradlew**。
- **未修改任何源码 / 资源 / 配置 / 文档**（除本文件）。
- 下传 B/C/D 环的 UNVERIFIED 项：§4.7 的「仍未核实」1（`PushReaction` 包名）、2（item 侧 mineable 标签）、3（`EnumProperty` 重载，已规避）、4（`tag_match` + `base_stone_overworld` 的连带行为）、5（NeoForge 注册顺序，无影响）。
- 已确认从风险清单中**消除**的项：R3（地表规则早于特征，已由 `ChunkStatus` 链确证）、R8（`getEntitiesOfClass`）、R9（枚举属性）、R13（`height_range` 写法）。
- 本方案**已核实**的额外事实：TerraBlender 4.1.0.8 不提供自定义 `SurfaceRules.ConditionSource` 注册机制 → 海床内容采用 `FEATURES` 状态普通 Feature 的方案（§5.5）是唯一正确路径。
