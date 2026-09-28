# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概览

**SPD** 是 Minecraft 1.21.1 / NeoForge 21.1.244 的感染类模组（Mod ID `spd`，Java 21，包名 `com.example.spd`）。
视觉语言：黑色液态金属、暗红感染核心、神经/血管/触手/裂纹、少量白色高亮。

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
| `runClient -PvalidateVfx` | 用 Photon2 真实加载路径校验全部 `.fx`，结果写日志。**改过 `.fx` 必跑** |
| `runClient -PvfxSelfTest=<id,id>` | 进世界后自动依次演出指定技能 |
| `runClient -PvfxStress=<每几 tick>` | 每 N tick 换技能放一次，把运行时并发顶满 |
| `runClient -PfxSchemaDump=<路径>` | dump Photon2 FX 结构（改生成器前用来确认真实字段名） |
| `runClient -PdifficultySelfTest` | 难度自检。客户端侧自动打开一次建世界界面，检查「SPD 难度」按钮在不在、点击后交接棒有没有跟着变，然后自己退出 |
| `runServer -PdifficultySelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 难度自检。服务端侧预置一个非默认档再启动（**只有全新存档才能验证「建世界选的档位生效」这一条**，所以配 `-PspdWorld` 让它去开 `run/<存档名>`，不必删掉开发用的那个世界），然后逐条打印：难度读回、改档、怪物属性缩放、自然生成率的两个方向，最后强制落盘 |
| `runServer -PcrawlerSelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 爬噬者行为自检（`entity/CrawlerSelfTest`）。真的让实体 tick 出来跑四段：不主动攻击 + 躲避模组外生物、只躲模组外的、一阶 + 二阶融合成三阶且体型变大、融合满次数后随机进化。约 3 分钟 |
| `runClient -PbloodRainShot -PvfxSelfTestWorld=<存档名>` | 血雨视觉自检。进世界后本地打开血雨，第 100/200/320 tick 各截一张图（`run/screenshots/blood-rain-t*.png`）并打印每个发射器真实粒子数，然后自己退出。同一次运行还会从后台线程打一发技能（跨线程播放的回归测试） |
| `runClient -PmusicSelfTest -PvfxSelfTestWorld=<存档名>` | 怨林环境音乐自检（`client/SpdMusicSelfTest`）。验群系 `effects.music` 接对没有、用游戏自己的 JOrbis 把整个 .ogg 解一遍、再真的播一次看引擎里有没有它 |
| `runServer -PweatherSelfTest -PserverPort=<端口> -PspdWorld=<存档名>` | 血雨天气自检（`weather/BloodRainSelfTest`）。自己在测试点铺一块感染地种一根怨缠藤，先干等 20 秒确认不长，再开一场血雨确认疯长；同时验对照点（非感染地形）不疯长、`/spd weather` 开关生效 |
| `runServer -PserverPort=<端口>` | 在别的端口起干净专用服务器（开发机上 25565 常被占用） |

没有单元测试。验证手段是上面这些开发期自检 + 实际进游戏看。CI 只跑 `./gradlew build`（`.github/workflows/build.yml`）。

**写服务端自检必看的一条坑**：无人服务器上，出生点附近的区块可能只「加载」而没有「**实体刻**」——
实体照样能被 `getEntitiesOfClass` 查到、`isAlive` 也是 true，但 `tickCount` 会停在某个数字不动
（实测卡在 19），于是**依赖 tick 的规则全都测不出来，而且断言会假通过**（"没融合"、"没逃跑"看起来都像
"规则生效"）。做法是自检开始时对判定点周围区块 `ServerLevel#setChunkForced(true)`（= `/forceload` 的 API 版），
结束时解除；另外再放一个看门狗，每 40 tick 核对受测实体的 `tickCount` 有没有涨够（见 `entity/CrawlerSelfTest`）。


**另外三条踩过的坑（都会静默失败或直接崩）**：

- **网络包的处理函数必须极薄。** `RegisterPayloadHandlersEvent` 分发时会解析方法引用，于是被引用的类在
  **专用服务器**上也会被加载校验：处理函数所在类只要有 `VfxRuntime.Handle[]` 这类字段或 `Minecraft` 相关签名，
  就会顺着链到 Photon2 / `ClientLevel`，服务器直接 `Attempted to load class net/minecraft/client/... for invalid
  dist DEDICATED_SERVER` 起不来。做法见 `client/vfx/BloodRainClientHandler`：一个方法、零字段，真正的逻辑塞进
  lambda —— lambda 的目标方法句柄要等包里真正到达客户端才解析。
- **1.21 的声音事件是注册表项**，不是只写 `sounds.json` 就存在。群系 JSON 的 `effects.music.sound` 会在服务端
  加载数据包时解析，漏注册会让**整个群系解析失败、世界都进不去**（报 `Failed to get element
  ResourceKey[minecraft:sound_event / ...]`）。必须像 `sound/SpdSounds` 那样用 `DeferredRegister<SoundEvent>`
  注册，`sounds.json` 只负责把事件映射到 .ogg 文件。
- **单人模式里的「本机直接播」是跨线程的**：`SkillVfxBroadcaster#localOnly` 在集成服务端线程上直接调客户端播放，
  而演出列表只有渲染线程在推进 → `ConcurrentModificationException`（真实存档里被怪放技能打崩过）。
  `VfxClientSetup#handleSkill` 现在把非主线程的调用转到客户端主线程，集合也换成了并发安全实现。

## 最重要的架构约束：通用代码不得接触客户端

专用服务器会加载 `com.example.spd` 下的通用类。一旦这些类的常量池里出现 Photon2 或 MC 客户端类，服务器链接方法时就
`NoClassDefFoundError`。因此所有 Photon2 引用被隔离在：

- `client/vfx/*` —— 真正引用 Photon2 的客户端实现
- `fx/*Dispatcher` —— 只有一个函数接口的转发点（`SkillVfxDispatcher`、`EyeFxDispatcher`）。
  客户端在 `FMLClientSetupEvent` 里 `setHandler(...)` 注册实现；未安装（服务器/未初始化）时静默 no-op。

**`tools/check-dist-safety.js` 就是这条约束的守门人**：用 `javap` 扫 `build/classes/java/main`，跳过 `client/` 包，
发现 `com/lowdragmc/photon`、`net/minecraft/client/`、`com/lowdragmc/ldlib2/client` 任何一处引用即 fail。

```bash
JAVAP=D:/MC/jdk/jdk-21.0.2/bin/javap.exe node tools/check-dist-safety.js
```

另一条硬性约束：**不要把本模组的类放进 `com.lowdragmc.*` 包**——模组模块与 Photon2 模块会同时导出该包，
ModLauncher 直接以 `ResolutionException: Modules spd and photon export package ...` 启动失败。

## 技能 VFX 系统（项目最复杂的部分，先读 `docs/VFX.md`）

链路是单向的，服务端只广播事实：

```
服务端 SpdVfxTriggers.cast(...) → SkillVfxBroadcaster.broadcast(...)
   ├─ S2C SkillVfxPayload（技能id/施法者/原点/方向/目标/威力/随机种子）
   └─ 单人模式本机 SkillVfxDispatcher.play(...)
        ↓ 客户端
   SkillVfxClientHandler → SkillVfxDispatcher → VfxClientSetup.handleSkill
        ├─ VfxClient       技能编排播放（预兆/蓄力/爆发/残留）
        ├─ VfxRuntime      Photon2 运行时缓存 + 生命周期 + 限流
        └─ VfxPostFx       屏幕边缘层（vignette / 暗红脉冲 / 黑闪）
```

加一个技能要动三处，播放代码不用改：
1. `vfx/SpdVfxSkills` 加一段编排（这个类**不引用 Photon2 类型**，服务端命令也安全地按 id 查它）
2. `client/vfx/VfxEffects` 登记资源 id
3. `tools/fxgen/gen.js` 加对应 `.fx` 定义

`.fx` 是 Photon2 自己的 gzip 压缩 NBT，**不要手改二进制**：

```bash
node tools/fxgen/gen.js
```

改完必须 `./gradlew.bat runClient -PvalidateVfx` 校验——这是唯一能挡住「字段名写错 → 技能没特效但不报错」的手段。
`docs/VFX.md` 第 4 节记了 10 条已踩过的 Photon2 结构坑（`type` 必须与 `data` 平级、`renderMode` 必须显式写出否则
NPE 崩客户端、`Trail`/`AraTrail` 只能挂在移动的根节点上否则生成铺满屏幕的巨型面片……），改生成器前先看那里。
`build/fxschema.txt` 是随仓库保留的结构快照。

运行时限流：同一个 `.fx` 最多 6 个并发运行时，全局最多 96 个（`VfxRuntime.MAX_TOTAL`），超出直接丢弃。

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
融合满若干次（次数与融合概率按难度变化）后进化成随机「比较高级」的感染生物。

`entity/GrudgeConversionEvents` 在 `LivingDeathEvent` 里让模组生物击杀非模组生物时额外长出一只一阶爬噬者。
**不取消事件**——该事件在原版 `die()` 最开头触发、早于 `dropAllDeathLoot`，取消它连掉落都会没有。
尸体周围 32 格内已有若干只爬噬者时停止转化（上限按难度取，超简单档为 0 = 关掉），避免刷怪场无限叠加。

## 怨骸末影的「对视」机制

`entity/GrievewraithEntity`（1334 行，项目最大的类）核心是「它不因为看见玩家就敌视玩家」：先把玩家挪到自己视线
正前方逼其观看，玩家真看住它并持续一段时间才动手（普通档 5 秒，时长与侵蚀节奏按难度变化）。对视期间逐级累积 `effect/GrudgeGazeEffect`（屏幕血红扭曲 + 掉血）
并同步 `DATA_GAZING`（客户端红眼点燃）。`AwakenedGrievewraithEntity` 是觉醒态（怨恨领域 + 收割）。

## SPD 难度系统（模组自己的难度，与 MC 原版难度无关）

`difficulty/SpdDifficulty` 是五档枚举（超简单 / 有点简单 / 普通 / 有点难 / 这他妈是给人玩的吗），九个数值全写在这一个
枚举里，是唯一真相来源；**普通档刻意等于加难度之前的源码数值**，所以老存档与既有平衡不受影响。难度按世界存，
写在主世界 `data/spd_difficulty.dat`（`difficulty/SpdDifficultyState`，读侧走一个 volatile 静态缓存）。

- 消费点：`difficulty/SpdDifficultyEvents`（怪物生命/攻击缩放、自然生成率、建世界接管档位）、`entity/GrudgeConversionEvents`
  （转化上限）、`entity/GrudgeRemainsCrawlerEntity`（融合概率与进化次数）、`entity/GrievewraithEntity`（对视时长与侵蚀节奏）。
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
- **客户端表现**：单独一条 S2C 链路 `BloodRainPayload(active, intensity)` → `fx/BloodRainFxDispatcher` →
  `client/vfx/BloodRainClient`。**刻意不走技能广播**：技能是"谁在哪里放了一次"，血雨是"这个世界现在的天气"，
  每个客户端只在自己身边铺雨幕；走技能链路的话 128 格内每个玩家的施法都会发给所有人，同一个客户端会把雨叠 N 份。
  雨滴是 Photon2 的世界空间粒子（`.fx` 由 `tools/fxgen` 生成：`blood_rain_omen/drops/mist/splash`），
  雨幕每 tick 跟着本地玩家平移，已在半空的雨滴留在原地。
- **疯长**：`weather/BloodRainGrowth` 在血雨期间每秒在玩家周围采样，命中**感染地形**上的模组植物才催一次。
  藤蔓直接调 `GrudgeEntanglingVineBlock.growOne(...)`（爬完最上面那一节再长一格）；感染草调它自己的 `randomTick`
  加速蔓延；其它植物按概率往旁边扩散一株。**不要**用 `level.scheduleTick(pos, vine, 1)` 去"催"藤蔓：原版的方块刻
  调度对同一格会去重，实测排 6 次只长 1 格。
- **感染地形的判定**：脚下是 `spd:infected_terrain` 里的方块，**或者**身处两座感染群系之一。用方块而不只看群系，
  是让玩家自己铺的感染地（与怨渊海床）同样算数，也让自检能随便找块地搭场景验证。
- **藤蔓的野外生成率**：`grudge_grove_vines`（configured + placed feature，用 `would_survive` 谓词只落在能活的格子上）
  已挂进怨林的地表装饰。可攀附的方块由 `spd:infected_terrain` 描述 —— 它**刻意与 `spd:infectious_blocks` 分开**：
  后者还兼作模组生物的生成判据，一并扩大会顺带改掉刷怪平衡。

## 怨林群系环境音乐

`spd:music.grudge_grove`（`assets/spd/sounds/music/grudge_grove.ogg`，约 176 秒）挂在怨林群系的 `effects.music` 上，
`min_delay` / `max_delay` 都是 0 —— 原版 `MusicManager` 在上一首失效的那一 tick 就会重开，所以听感上是无缝循环；
`replace_current_music: true` 保证进怨林时原版的森林音乐会让位。

**别只加 `sounds.json`**：1.21 的声音事件是注册表项，群系 JSON 在服务端也要解析它，漏注册会让群系整个加载失败
（见上文三条坑）。事件登记在 `sound/SpdSounds`，`sounds.json` 里的 `stream: true` 让它按流式解码而不是整段读进内存。

## 其他约定

- **世界生成**：两座群系（怨林 `spd:grudge_grove`、怨渊海 `spd:abyssal_grudge_sea`）通过 TerraBlender
  `Regions.register` 注入主世界，注册在 `Spd.commonSetup` 的 `enqueueWork` 里（必须在方块注册完成后）。
  地表与岩石替换由 `SpdSurfaceRules` 的命名空间规则完成（TerraBlender 让命名空间规则先于原版求值，仅在返回
  `null` 时回退原版，所以深板岩分层与基岩曲线都用原版随机名复刻以保证边界逐块一致）。
- **数据包为主**：绝大多数内容（配方、战利品表、成就、群系、特征）是 `src/main/resources/data/spd/` 下的 JSON，
  **没有 datagen 输出**（`src/generated/` 不存在）。改内容优先改 JSON。
- **配方查看器只适配反应釜**：`DarkErosionReactionVesselBlockEntity` 的加工表是硬编码的、没有原版 `RecipeType`，
  所以由 `compat/emi` 下的 `@EmiEntrypoint` 插件手动登记类别。EMI 是 `compileOnly` + 开发期 `localRuntime`，
  不会成为发布产物依赖。硬塞的掉落（如剪刀修剪抱有恨意的草方块掉怨绒）需要补 `data/spd/direct_drops/` 的 spoof 表；
  「确实不掉落物品」的生物补**空**战利品表才能在 EMI Loot 里显示。
- **已知不兼容**：`particle_core` 性能模组与 Photon2 冲突（它的 Particle mixin 读 vanilla 的 `Particle.level`
  字段，而 Photon2 把 level 存在自己的 `realLevel` 里，vanilla 字段恒为 null → NPE）。检测到它时
  `VfxClientSetup` 与 `GrievewraithEyeFx` 会整体禁用特效并写明原因，而不是把客户端崩掉。
- **音效**必须是 Ogg Vorbis（JOrbis 不认 MP3），放 `assets/spd/sounds/`，由 `assets/spd/sounds.json` 映射。
- **提交信息用中文**，围绕「为什么」写一句。
- `WIKI.md` 是面向玩家的完整内容百科（方块/物品/生物/群系/成就的注册 ID 与数值全都对过源码），
  查「某个 id 现在叫什么、数值是多少」先翻它。`PLAN.md` 是早期设计文档，**以源码为准**。
