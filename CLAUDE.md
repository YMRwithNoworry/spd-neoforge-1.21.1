# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概览

**SPD** 是 Minecraft 1.21.1 / NeoForge 21.1.244 的感染类模组（Mod ID `spd`，Java 21，包名 `com.example.spd`）。
视觉语言：黑色液态金属、暗红感染核心、神经/血管/触手/裂纹、少量白色高亮。

本仓库对应 1.21.1 NeoForge；配套工作树 `D:/code/MC模组/spd-1.20.1-forge` 对应 Minecraft 1.20.1 / Forge 47.4.10 / Java 17。新增玩法和资源默认两版同步，保持注册 ID、数据包语义和玩家文档一致；Java API 按各自版本实现。

`AGENTS.md` 里有目录约定与硬性规则，本文件补充「构建/验证命令」与「需要读多个文件才能看懂的大图」。

## 构建与运行

JDK 在 `D:\MC\jdk`（项目要求 Java 21）。Gradle 用项目自带的 `gradlew.bat`。

```bash
JAVA_HOME=D:/MC/jdk/jdk-21.0.2 ./gradlew.bat build
```

常用运行配置：

```bash
./gradlew.bat runClient
```

```bash
./gradlew.bat runServer -PserverPort=25577
```

```bash
./gradlew.bat runData
```

验证用的属性开关（都定义在 `build.gradle` 的 client run 里，传了才生效，平时不执行任何代码）：

| 命令 | 作用 |
|---|---|
| `runClient -PdifficultySelfTest` | 难度自检。客户端侧自动打开一次建世界界面，检查「SPD 难度」按钮在不在、点击后交接棒有没有跟着变，然后自己退出 |
| `runServer -PdifficultySelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 难度自检。服务端侧预置一个非默认档再启动（**只有全新存档才能验证「建世界选的档位生效」这一条**，所以配 `-PspdWorld` 让它去开 `run/<存档名>`，不必删掉开发用的那个世界），然后逐条打印：难度读回、改档、怪物属性缩放、自然生成率的两个方向，最后强制落盘 |
| `runServer -PcrawlerSelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 爬噬者行为自检（`entity/CrawlerSelfTest`）。真的让实体 tick 出来跑四段：不主动攻击 + 躲避模组外生物、只躲模组外的、一阶 + 二阶融合成三阶且体型变大、融合满次数后随机进化。约 3 分钟 |
| `runClient -PguideSelfTest -PclientWorld=<存档名>` | 手册自检（`client/SpdGuidebookSelfTest`）。验 Ageratum 是否在场、反射桥能不能调通、客户端是否真的打开了指南界面，并截图 `run/screenshots/guide-open.png`。**要把 Ageratum 的 jar 放进 `run/mods`**，否则它会如实报告"没装" |
| `runClient -PmusicSelfTest -PclientWorld=<存档名>` | 怨林环境音乐自检（`client/SpdMusicSelfTest`）。验群系 `effects.music` 接对没有、用游戏自己的 JOrbis 把整个 .ogg 解一遍、再真的播一次看引擎里有没有它 |
| `runServer -PvineSelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 怨缠藤野外生成率自检（`worldgen/VineWorldGenSelfTest`）。用 `/locate biome` 那套接口找最近的怨林，再数 3×3 区块里长出了多少根藤、落点是否都合法 |
| `runServer -PweatherSelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 血雨天气自检（`weather/BloodRainSelfTest`）。自己在测试点铺一块感染地种一根怨缠藤，先干等 20 秒确认不长，再开一场血雨确认疯长；同时验对照点（非感染地形）不疯长、`/spd weather` 开关生效 |
| `runServer -PserverPort=<端口>` | 在别的端口起干净专用服务器（开发机上 25565 常被占用） |

没有单元测试。验证手段是上面这些开发期自检 + 实际进游戏看。CI 只跑 `./gradlew build`（`.github/workflows/build.yml`）。

**写服务端自检必看的一条坑**：无人服务器上，出生点附近的区块可能只「加载」而没有「**实体刻**」——
实体照样能被 `getEntitiesOfClass` 查到、`isAlive` 也是 true，但 `tickCount` 会停在某个数字不动
（实测卡在 19），于是**依赖 tick 的规则全都测不出来，而且断言会假通过**（"没融合"、"没逃跑"看起来都像
"规则生效"）。做法是自检开始时对判定点周围区块 `ServerLevel#setChunkForced(true)`（= `/forceload` 的 API 版），
结束时解除；另外再放一个看门狗，每 40 tick 核对受测实体的 `tickCount` 有没有涨够（见 `entity/CrawlerSelfTest`）。


**一条会静默失败的坑**：

- **1.21 的声音事件是注册表项**，不是只写 `sounds.json` 就存在。群系 JSON 的 `effects.music.sound` 会在服务端
  加载数据包时解析，漏注册会让**整个群系解析失败、世界都进不去**（报 `Failed to get element
  ResourceKey[minecraft:sound_event / ...]`）。必须像 `sound/SpdSounds` 那样用 `DeferredRegister<SoundEvent>`
  注册，`sounds.json` 只负责把事件映射到 .ogg 文件。

## 通用代码不得接触客户端

专用服务器会加载 `com.example.spd` 下的通用类。一旦这些类的常量池里出现 MC 客户端类，服务器链接方法时就
`NoClassDefFoundError`。客户端专属的东西一律放在 `client/` 包下（实体渲染器、`SpdMusicSelfTest`、
`SpdDifficultyClientSelfTest`、建世界界面的 mixin）。

**`tools/check-dist-safety.js` 就是这条约束的守门人**：用 `javap` 扫 `build/classes/java/main`，跳过 `client/` 包，
发现 `net/minecraft/client/`、`com/lowdragmc/photon`、`com/lowdragmc/ldlib2/client` 任何一处引用即 fail。

```bash
JAVAP=D:/MC/jdk/jdk-21.0.2/bin/javap.exe node tools/check-dist-safety.js
```

另一条硬性约束：**不要把本模组的类放进 `com.lowdragmc.*` 包**——模组模块与 LDLib2 模块会同时导出该包，
ModLauncher 直接以 `ResolutionException: Modules spd and ldlib2 export package ...` 启动失败。

## 特效现状：Photon2 已整体移除

模组曾经有一整套 Photon2 特效（十个技能演出、怨骸末影红眼、血雨雨幕、屏幕后处理），**现已按需求全部删除**：
`client/vfx`、`fx`、`vfx`、`network` 四个包、`command/SpdVfxCommand`（`/spd vfx`）、`tools/fxgen`、
`docs/VFX.md`、`docs/photon2-fx-schema.txt` 与 53 份 `.fx` 资源都已移除，Photon2 依赖也从 `build.gradle` 拿掉了。

保留下来的只有「表现的事实」这一侧：伤害、音效、原版粒子（`ServerLevel#sendParticles`、`playSound`）与状态同步
（例如 `GrievewraithEntity#DATA_LOCKING` 仍然同步"正在锁定/注视"这个状态，只是没有客户端消费者了）。
以后要加"表现"，优先用原版粒子/音效，不要再往通用代码里引入客户端特效库。

## 实体行为的两套「命名空间判定」，语义不同，不要合并

- `entity/ai/SpdPrey` —— 猎物判定。模组除怨骸爬噬者外**所有怪物**都敌视一切非 `spd` 命名空间的 `Mob`，
  **包括牛/羊/猪/村民**等被动生物；玩家不是 `Mob`，永不被选中。
  配对的 `ai/SpdPreyTargetGoal` **刻意没用**原版 `NearestAttackableTargetGoal`（那条路要过 `TargetingConditions`
  的战斗条件与旗标抢占，语义与「模组外一切都是猎物」相反）：它每 20 tick 做一次谓词查询，把最近猎物直接
  `setTarget` 下去，然后交给该生物原有的近战目标去追打。已有存活目标时完全不动，避免抢掉原有智能。
- `entity/GrudgeSense` —— 怨恨值，只认 `spd` 命名空间下的 `Monster`，用于「攻击感染生物累积敌对度」。
  **当前没有 AI 消费它**，只负责记录（累积、衰减、持久化在玩家数据里）。

怨骸爬噬者是唯一方向相反的：不主动索敌，见到非模组活体就逃（`ai/FleeForeignCreaturesGoal`），只吃尸体与掉落物
（`ai/DevourCarrionGoal`，每次吞噬升一阶，最多 3 阶）。两只未满阶的靠近时可**不看体型**融合成高一阶的一只，
融合满若干次（次数与融合概率按难度变化）后进化成随机「比较高级」的感染生物，新生个体自带 30 秒抗性 II 与 1 分钟力量 II
（`GrudgeRemainsCrawlerEntity#applyNewbornBuffs`，常量公开给 `CrawlerSelfTest` 断言）。

**污海守卫**（`entity/AcidGelSlimeEntity`，`spd:acid_gel_slime`）是**史莱姆的子类**：跳动、落地压扁、挤压节奏全部复用原版
`SlimeMoveControl` / `SlimeKeepOnJumpingGoal`，不自己写一套。三处必须注意的坑：
- **原版史莱姆没有近战目标**，伤害全来自 `playerTouch`（碰到掉血）。需求要的是"每秒一下 + attack 动画"，所以
  `dealDamage` 被覆写成空、改用 `BiteGoal` 走 `doHurtTarget`；但 `isDealsDamage()` 必须**保持 true** ——
  它同时决定 `SlimeMoveControl` 的"激进程度"（跳得勤不勤），关掉会变成一只慢吞吞的史莱姆。
- **数值要在 `finalizeSpawn` 里先 `super` 再钉**：父类会随机 `setSize(1/2/4/8)`，而 `setSize` 里把生命设成 size²、
  攻击设成 size —— 先设会被父类覆盖。覆写顺序写反是这一条最容易踩的地方。
- **"半血以上才能 roar" + "召唤半血个体"会互相咬**：召唤体若正好卡在半血门槛上也能吼，10 秒翻一倍。所以召唤体被压到门槛
  **之下**（3.5/8 点）：看着是半血，规则上不能吼，召唤链到第二代就停。另外 `setHealth` 必须在 `addFreshEntity` **之后**，
  否则 `SpdDifficultyEvents` 的入世缩放会把血量顶回满。
生成限定在怨渊海`spd:abyssal_grudge_sea`（`spd:acid_gel_slime_spawns` 标签），且 `checkSpawnRules` 要求"岸边浅水"：
该格是水、水深 ≤ 4、水平 6 格内有可站立陆地。资源在 `geo/acid_gel_slime.geo.json`、
`animations/acid_gel_slime.animation.json`、`textures/entity/acid_gel_slime.png`。自发光由渲染器的 `AutoGlowingGeoLayer` 提供，掩膜文件名**必须**是 `acid_gel_slime_glowmask.png`：GeckoLib 的 `AutoGlowingTexture` 把后缀 `_glowmask` 写死、并用 `appendToPath` 插在 `.png` **之前**去找掩膜，叫成 `_glow.png` 会让掩膜加载失败、发光层拿一张不完整的贴图把整只生物盖成黑色（实测踩过，见渲染器注释）。

`entity/GrudgeConversionEvents` 在 `LivingDeathEvent` 里让模组生物击杀非模组生物时，把尸体转化成本模组的生物：先查
`COUNTERPARTS` 对应表（僵尸系 → 怨骸僵尸、尸壳 → 怨烬尸壳、溺尸 → 怨渊溺尸、守卫者 → 怨骸守卫者、
末影人 → 怨骸末影；蠹虫的条目随怨蚀蠹虫禁用一起撤掉），**表里没有的一律是一阶怨骸爬噬者**。**不取消事件**——该事件在原版 `die()` 最开头触发、早于
`dropAllDeathLoot`，取消它连掉落都会没有。尸体周围 32 格内的**转化产物**（打了 `spd_converted` 标签的实体）达到上限时
停止转化（上限按难度取，超简单档为 0 = 关掉），避免刷怪场无限叠加；只数转化产物、不数附近所有模组生物，因为自然刷出来的
怪再多也不该把转化关掉。

**脑疝**（`effect/BrainHerniaEffect`，效果 `spd:brain_hernia`）：感染生物在**生命 < 20%** 时打出的攻击会把脑疝挂给被它打中的生物
（施加点就在 `Spd#onLivingIncomingDamage` 里，紧接着「仇恨」那一段；**玩家会被跳过**，`/effect` 硬挂上也什么都不做）。效果期间
①**打自己人**（同类或盟友，做法同 `HatredEffect`：直接 `Mob#setTarget`，把追击交给生物原有的近战 AI，区别是脑疝**连模组生物一起算**），
②**打不到就耗死自己**：每秒检查一次"这一秒有没有命中"，没命中就扣**最大生命值的 10%**，十秒掉满 100% ≈ 直至死亡。两个坑：
- **目标必须每 tick 重压**，不能像 `BleedEffect` 那样每秒结算一次：原版目标选择器的 `canContinueToUse` 会 `setTarget(当前目标)`、
  而 `stop()` 会把目标清成 null，`MeleeAttackGoal#canUse` 又是每 20 tick 才查一次 —— 每秒压一次的话，僵尸会在"打自己人"和"打玩家"之间来回切。
  这条路的判定很松：`LivingEntity#canAttack` 只要求目标活着、不是旁观者、不是无敌，**不看同类也不看队友**，所以每 tick 压回去之后原版那套反而会帮忙维持。
- **自毁用 `generic_kill`**（= `/kill` 那一支，属于 `bypasses_armor / bypasses_resistance / bypasses_invulnerability`）而不是魔法伤害：
  魔法伤害会被抗性提升砍掉，带抗性的生物十秒掉不满 100%，"直至死亡"就不成立。被"受击无敌帧"吞掉时按同样数额直接补扣，致死那一下仍走 `hurt()`。

## 怨骸末影的「仇恨」AI（本项目最大的一个类）

`entity/GrievewraithEntity` 的 AI 已整体重做：它<b>不再</b>是"默认对玩家中立、要玩家先盯住它 5 秒"那套对视机制，
而是默认主动攻击绝大多数活物（玩家 / 村民 / 动物 / 普通怪物 / <b>其他末影人</b>，只有旁观者除外）。代码分成四块，
加参数一律去 `entity/ai/HatredProfile`（唯一调参处，按仇恨 / 凝视 / 瞬移 / 追杀 / 暴走 / 性能分组）：

- **仇恨值** `entity/ai/HatredTracker`：看得见缓慢涨、<b>被打大幅涨（伤害越高涨越多）</b>、附近死亡涨、长时间接近不了涨；
  涨完先有 `HATRED_HOLD_TICKS`(300) 的<b>完全不衰减</b>静默期，之后才慢慢掉 —— 所以"目标跑远"只停止累积，**不会立刻丢目标**。
  阈值 `HUNT/ENRAGE/DESPERATE` 决定它进入狂热 / 狂怒 / 垂死反扑。
- **状态机** `entity/ai/GrievewraithState` + `updateState()`：`IDLE → TARGET_SCAN → TARGET_LOCK → STARE → CHASE →
  POSITIONING / TELEPORT_ATTACK / MELEE_ATTACK / EVADE`，`ENRAGED`/`DESPERATE` 是**叠加层**（记在 `enragedSkin`/`desperateSkin` 上，
  由 `aiState()` 对外报出），所有转移条件集中在那一个方法里。
- **瞬移** `entity/ai/GrievewraithTeleportPlanner`：追击拦截（按目标速度预测前方）/ 侧翼 / 背刺（落地立刻补刀）/ 躲避 / 狂暴，
  落点统一过安全检查（不进方块、不进虚空、优先可站立、优先还够得着目标）。
- **事件** `entity/GrievewraithHatredEvents`：`LivingDeathEvent` 里做"附近死亡 → 涨仇恨"与"目标杀了别人 → 10 秒狂怒"。
  **为什么必须单列事件**：死亡是瞬时事件，靠 tick 轮询只能每 tick 记实体名单做差集，又贵又不可靠。

三个踩过的坑（改动前务必先读）：

1. **目标必须每 tick 重压**：原版目标选择器的 `canContinueToUse` 会 `setTarget(当前目标)`、`stop()` 又会把目标清成 null，
   而 `MeleeAttackGoal#canUse` 是每 20 tick 才查一次 —— 压得不勤，它会一直在"打自己人/打玩家"之间来回切。
   好消息是这条判定很松：`LivingEntity#canAttack` 只要求目标活着、不是旁观者、不是无敌，**不看同类也不看队友**。
2. **锁定 / 注视用的 `LockGoal` 只声明 MOVE、绝不声明 LOOK**：声明 LOOK 会把 `MeleeAttackGoal`（需要 MOVE+LOOK）挡在门外，
   表现就是"只会瞬移、从不近战"。朝向由状态机直接 `getLookControl().setLookAt(..., 360)` 写。
3. **瞬移有三道闸**，缺一个就会变成"无限瞬移"：基础冷却 `BLINK_COOLDOWN_TICKS` + 连击递增惩罚（连到 `BLINK_CHAIN_LIMIT` 强制走一段近战）
   + `TELEPORT_SEARCH_BUDGET_PER_TICK`（同 tick 只允许 2 只做落点搜索，避免一群末影人同 tick 堆出上千次方块读取）。

`SpdDifficulty` 里的"对视处决时长 / 侵蚀起步 / 侵蚀节奏"仍然生效，只是触发条件从"玩家盯它"换成"**它盯你**"：
STARE 期间贴脸挂 `effect/GrudgeGazeEffect`（等级一路爬到 IV），累计到 `gazeExecuteTicks()` 就 `performExecute`（瞬移到背后 + 心智侵蚀），
而 `GAZE_BREAK`（断线）改由"玩家用怨铸剑打断它的注视"发放。旧版那个 `DATA_GAZING` 已换成 `DATA_LOCKING`。
`AwakenedGrievewraithEntity` 是觉醒态（怨恨领域 + 收割），照旧继承这套 AI。

## SPD 难度系统（模组自己的难度，与 MC 原版难度无关）

`difficulty/SpdDifficulty` 是五档枚举（超简单 / 有点简单 / 普通 / 有点难 / 这他妈是给人玩的吗），九个数值全写在这一个
枚举里，是唯一真相来源；**普通档刻意等于加难度之前的源码数值**，所以老存档与既有平衡不受影响。难度按世界存，
写在主世界 `data/spd_difficulty.dat`（`difficulty/SpdDifficultyState`，读侧走一个 volatile 静态缓存）。

- 消费点：`difficulty/SpdDifficultyEvents`（怪物生命/攻击缩放、自然生成率、建世界接管档位）、`entity/GrudgeConversionEvents`
  （转化上限）、`entity/GrudgeRemainsCrawlerEntity`（融合概率与进化次数）、`entity/GrievewraithEntity`（仇恨注视的处决时长与侵蚀节奏）。
- **建世界界面里的那一行是全项目唯一的 mixin**（`client/mixin/*` + `spd.mixins.json`，配置里只登记在 `client` 列表）：
  原版没给模组留扩展点，`CreateWorldScreen$GameTab` 是包内私有内部类，只能在它 `<init>` 的 TAIL 自己加一行。
  两个坑都踩过：①`@Shadow` **只在目标类本身找字段**，而 `layout` 在父类 `GridLayoutTab` 上 → 必须另写一个接口 mixin
  `GridLayoutTabAccessor`（`@Accessor`）来取；②mixin 类放在 `client/` 包下，`tools/check-dist-safety.js` 才会跳过它。
- 客户端选的档位经 `difficulty/SpdDifficultySetup` 这个静态交接棒交给服务端（单人/局域网主机同 JVM）。只有
  「存档里没有难度数据」**且** 原版触发了 `CreateSpawnPosition`（只在新世界才有）才消费，因此读旧存档绝不会被误改。
- 改档后 `rescaleLoadedMobs` 会把已加载的怪一并换算；`Mob#setSpawnCancelled` 对**已进入世界**的实体会抛异常，
  所以取消生成前先判 `isAddedToLevel()`。

## 血雨天气与「感染地形疯长」

血雨是本模组自己的主世界天气（与 MC 原版的雨/雷暴互不干扰，可以同时下）：

- **服务端权威**：`weather/SpdBloodRain` 自己抽签、自己计时（平均二十分钟一场、每场 2～5 分钟、结束后静默 3 分钟，
  雷暴时概率提高）。**瞬时状态而不是存档属性**——服务器重启重新抽签，这点与难度系统刻意相反。
  手动控制：`/spd weather status|bloodrain [秒]|clear`（改档需要权限 2）。
- **客户端表现**（`client/weather`）：**世界里的视觉已按需求整体移除** —— 雨丝与地面溅射、雾色与雾距、天空
  罩层、屏幕压边都不再绘制（原先的 `BloodRainRenderer` / `BloodRainAtmosphere` / 截图自检与
  `textures/environment/blood_rain.png` 已删除），天空与雾完全交还原版。剩下的只有声音：
  `BloodRainSound` 复用原版雨声但压到 0.72 倍速循环播放（低八度听起来像雨压在天上），偶尔滚一声很轻的闷雷；
  服务端开始/结束时仍会给主世界玩家发一行提示，进服或换维度补一句。也就是说血雨现在是
  **"听得见、看得见影响（感染地形疯长）、但看不见雨"** 的事件 —— 要连声音也去掉，删掉
  `BloodRainClient#tick` 里的 `tickSound` / `tickThunder` 两处调用即可。
- **疯长**：`weather/BloodRainGrowth` 在血雨期间每秒在玩家周围采样，命中**感染地形**上的模组植物才催一次。
  藤蔓直接调 `GrudgeEntanglingVineBlock.growOne(...)`（爬完最上面那一节再长一格）；感染草调它自己的 `randomTick`
  加速蔓延；其它植物按概率往旁边扩散一株。**不要**用 `level.scheduleTick(pos, vine, 1)` 去"催"藤蔓：原版的方块刻
  调度对同一格会去重，实测排 6 次只长 1 格。
- **感染地形的判定**：脚下是 `spd:infected_terrain` 里的方块，**或者**身处任意感染群系（怨林、怨渊海、怨烬荒原、血髓沼泽或逆相裂谷）。用方块而不只看群系，
  是让玩家自己铺的感染地（与怨渊海床）同样算数，也让自检能随便找块地搭场景验证。
- **藤蔓的野外生成率**：`grudge_grove_vines`（configured + placed feature，用 `would_survive` 谓词只落在能活的格子上）
  已挂进怨林的地表装饰。可攀附的方块由 `spd:infected_terrain` 描述 —— 它**刻意与 `spd:infectious_blocks` 分开**：
  后者还兼作模组生物的生成判据，一并扩大会顺带改掉刷怪平衡。

## 怨林群系环境音乐

`spd:music.grudge_grove`（`assets/spd/sounds/music/grudge_grove.ogg`，约 176 秒）挂在怨林群系的 `effects.music` 上，
`min_delay` / `max_delay` 都是 0 —— 原版 `MusicManager` 在上一首失效的那一 tick 就会重开，所以听感上是无缝循环；
`replace_current_music: true` 保证进怨林时原版的森林音乐会让位。

**别只加 `sounds.json`**：1.21 的声音事件是注册表项，群系 JSON 在服务端也要解析它，漏注册会让群系整个加载失败
（见上文那条坑）。事件登记在 `sound/SpdSounds`，`sounds.json` 里的 `stream: true` 让它按流式解码而不是整段读进内存。

## 其他约定

- **世界生成**：五座群系（怨林 `spd:grudge_grove`、怨渊海 `spd:abyssal_grudge_sea`、怨烬荒原 `spd:grudge_cinder_waste`、血髓沼泽 `spd:bloodmarrow_mire`、逆相裂谷 `spd:inverse_grudge_rift`）通过 TerraBlender `Regions.register` 注入主世界，注册在 `Spd.commonSetup` 的 `enqueueWork` 里（必须在方块注册完成后）；逆相裂谷另用只挂载于该群系的专属 canyon carver。
  地表与岩石替换由 `SpdSurfaceRules` 的命名空间规则完成（TerraBlender 让命名空间规则先于原版求值，仅在返回
  `null` 时回退原版，所以深板岩分层与基岩曲线都用原版随机名复刻以保证边界逐块一致）。
- **数据包为主**：绝大多数内容（配方、战利品表、成就、群系、特征）是 `src/main/resources/data/spd/` 下的 JSON，
  **没有 datagen 输出**（`src/generated/` 不存在）。改内容优先改 JSON。
- **配方查看器只适配反应釜**：`DarkErosionReactionVesselBlockEntity` 的加工表是硬编码的、没有原版 `RecipeType`，
  所以由 `compat/emi` 下的 `@EmiEntrypoint` 插件手动登记类别。EMI 是 `compileOnly` + 开发期 `localRuntime`，
  不会成为发布产物依赖。硬塞的掉落（如剪刀修剪抱有恨意的草方块掉怨绒）需要补 `data/spd/direct_drops/` 的 spoof 表；
  「确实不掉落物品」的生物补**空**战利品表才能在 EMI Loot 里显示。
- **反应釜的每条配方都附赠副产物**（`DarkErosionReactionVesselBlockEntity.BYPRODUCT_CHANCE`，80%）：主产物照出，
  结算时额外掷一次副产物骰（钻石 5% / 下界合金锭 1% / 11 种常见副产物平分 74%，常见那档 1~2 个）。黯金沉泥没有主产物，
  整轮就是这一次掷骰。因为副产物要占一个空输出槽，`canProcess()` 现在对**所有**配方都要求至少一个空槽
  （主产物不能并入同类堆时要两个），否则会掷中了却没地方放、白白丢掉。EMI 页面读的是同一批常量，改一处两边同步。
- **反应釜也吃原版粗矿物**：粗铁 / 粗铜 / 粗金 → 对应锭，1:1，表在 `DarkErosionReactionVesselBlockEntity.VANILLA_RAW_ORES`
  （用 `List<Map.Entry>` 而不是 `Map.of`，因为 EMI 按这个顺序排配方，需要稳定顺序）。EMI 的配方 id 直接取原版注册名
  （`spd:reaction_vessel/raw_iron`），所以以后加粗矿物只要往那张表里塞一行。粗矿物**块**不在此列。
- **历史不兼容（已随之消失）**：`particle_core` 性能模组曾与 Photon2 冲突（它读 vanilla 的
  `Particle.level`，而 Photon2 把 level 存在自己的 `realLevel` 里）。Photon2 移除后这条冲突不再存在。
- **音效**必须是 Ogg Vorbis（JOrbis 不认 MP3），放 `assets/spd/sounds/`，由 `assets/spd/sounds.json` 映射。
- **提交信息用中文**，围绕「为什么」写一句。
- `WIKI.md` 是面向玩家的完整内容百科（方块/物品/生物/群系/成就的注册 ID 与数值全都对过源码），
  查「某个 id 现在叫什么、数值是多少」先翻它。`PLAN.md` 是早期设计文档，**以源码为准**。
