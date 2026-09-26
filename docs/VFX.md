# SPD 技能特效系统（Photon2）开发说明

这份文档讲清楚三件事：**特效怎么组织**、**资源怎么生成**、**怎么测**。

## 1. 总体架构

```
服务端（判定/冷却/伤害）
   └─ SpdVfxTriggers.cast(entity, "infection_burst", power)      ← 通用代码，不认识 Photon2
        └─ SkillVfxBroadcaster.broadcast(...)                    ← 通用代码，只发事实
             ├─ S2C SkillVfxPayload(技能id, 施法者, 原点, 方向, 目标, 威力, 随机种子)
             └─ 本机 SkillVfxDispatcher.play(...)                ← 单人模式直接播
                      ↓（客户端）
             SkillVfxClientHandler → SkillVfxDispatcher → VfxClientSetup.handleSkill
                      ├─ VfxClient     技能编排播放（预兆/蓄力/爆发/残留）
                      ├─ VfxRuntime    Photon2 运行时缓存 + 生命周期 + 限流
                      └─ VfxPostFx     屏幕边缘层（vignette / 暗红脉冲 / 黑闪）
```

**关键约束**：服务端只广播事实，不接触任何 Photon2 类型。通用代码里出现 Photon2 类会让专用服务器在
链接方法时抛 `NoClassDefFoundError`；因此所有 Photon2 引用都被隔离在：

- `com.example.spd.client.vfx.*` —— 客户端实现
- `com.example.spd.fx.SkillVfxDispatcher` —— 只有一个函数接口的转发点（与已有的 `EyeFxDispatcher` 同一模式）

> **不要**把本模组的类放进 `com.lowdragmc.*` 包。模组模块与 Photon2 模块会同时导出同一个包，
> ModLauncher 会直接以 `ResolutionException: Modules spd and photon export package ...` 启动失败。

## 2. 每个技能的统一节奏

所有技能都必须有 **预兆 → 蓄力 → 爆发 → 残留**，不允许从 0 秒直接爆炸。
编排表在 `com.example.spd.vfx.SpdVfxSkills`，每一条指令写清楚：

| 字段 | 含义 |
|---|---|
| `startTick` | 从技能开始算第几 tick 出现 |
| `phase` | OMEN / CHARGE / BURST / RESIDUE |
| `anchor` | CASTER（跟实体）/ CASTER_GROUND（脚下地面）/ ORIGIN（起点）/ TARGET（目标点）/ FIELD_CENTER |
| `fx` | 用哪份 `.fx` |
| `scale` | 缩放 |
| `layer` | 属于哪一层（见第 5 节），关掉该层即整体不播 |
| `lengthTicks` | 播多久；`<= 0` 表示常驻，由 stop 事件结束 |
| `followCasterRotation` | 是否跟随施法者朝向（方向型技能用） |

加技能 = 在 `SpdVfxSkills` 里加一段编排 + 在 `VfxEffects` 里登记资源 id + 在 `tools/fxgen/gen.js` 里加对应的
`.fx` 定义。播放代码不需要改。

## 3. 十个技能

| id | 名称 | 演出要点 | 现有触发点 |
|---|---|---|---|
| `infection_burst` | 感染爆发 | 体表渗雾 → 液滴碎片被吸向核心 → 核心变亮 → **静止 0.15～0.3 秒** → 爆发 + 地面冲击波 → 漂浮残雾 | 怨骸末影处决 |
| `hatred_field` | 恨意领域 | 涟漪展开 → 常驻核心/地面裂纹/悬浮微尘/边缘环；屏幕边缘压暗，越近越强 | 觉醒态怨恨领域 |
| `black_tide` | 黑潮 | 液体向口部汇聚 → 贴地高速爬行 → 抬升成浪墙 → 拍击 → 飞溅与小型触手 | 俯冲落地 |
| `infection_spears` | 感染之矛 | 背后触手展开 → 缓慢摆动 → 末端暗红高亮（telegraph）→ 同时拉直齐射 → 飞行拖尾 → 命中爆炸 | 觉醒态收割 |
| `flesh_reconstruction` | 血肉重构 | 创口 → 黑液渗出 → 细丝连接 → 骨骼 → 肉体生长 → 甲壳硬化收束 | 待接 |
| `mimic_burst` | 伪装爆裂 | 前 80% 只有几乎看不见的抖动与裂纹，最后 20% 整个身体打开 | 待接 |
| `infection_chain` | 感染传染 | 感染雾 → 黑红连接线（像神经而不是激光）→ 感染流 → 抵达扩散 | 待接 |
| `black_eclipse` | 黑色日蚀 | 环境压暗 → 巨大黑球扩张 → 暗红边缘环 → 地面阴影 → 巨大黑环扩散 | 待接 |
| `gaze` | 凝视 | 极少特效：眼睛逐渐变亮 + 屏幕极轻微变化 → 瞬间黑闪 → 瞬移 | 怨骸末影凝视开始/结束 |
| `neural_network` | 感染神经网络 | 神经线缓慢出现 → 红色脉冲流动 → 全体收缩 → 核心白红高亮 → 全场爆发 → 断裂碎片 | 待接 |

「待接」表示演出已经做好并能独立测试（`/spd vfx play <id>`），只差把它挂到具体的 AI 时机上。

## 4. 资源：`.fx` 是什么，怎么生成

Photon2 的 `.fx` 是**它自己的 gzip 压缩 NBT**，正常由它的编辑器导出。本项目的 `.fx` 是
**离线生成**的，生成器在 `tools/fxgen/`：

```bash
node tools/fxgen/gen.js                    # 默认写到 src/main/resources/assets/spd/fx/
```

- `tools/fxgen/nbt.js` —— 最小 NBT 写入器（只覆盖用到的标签类型）。
- `tools/fxgen/photonfx.js` —— Photon2 结构构造：`particle / trail / araTrail / beam / forceField`、
  材质、渐变、常量数值函数、形状。
- `tools/fxgen/layers.js` —— **感染视觉语言的图层库**：核心光、液滴、碎片、触手、冲击波、地面裂纹、烟、余烬、脉冲环。
  10 个技能共用这一套图层，所以风格统一。
- `tools/fxgen/gen.js` —— 每个特效由哪些图层组成。

### 结构从哪来（不要猜）

字段名与取值全部来自真实 Photon2 2.2.6 的结构 dump，而不是猜测：

```bash
./gradlew.bat runClient -PfxSchemaDump=D:/code/MC模组/spd/build/fxschema.txt
```

（`client/vfx/FxSchemaProbe`，只在传了属性时运行。`build/fxschema.txt` 是随仓库保留的参考快照。）

### 已踩过的坑（改生成器时务必留意）

1. **`type` 必须与 `data` 平级。** Photon2 用 `Codec.dispatch` 先读 `type` 再决定怎么解 `data`；
   把 `type` 放进 `data` 里会报 `Input does not contain a key [type]`，整份 `.fx` 解出 0 个对象。
2. **`cull` / `customMask` 是 `ToggleGroup`，必须是复合标签 `{_enable:0b}`。**
   如果被 `extra` 里的同名布尔覆盖成裸 BYTE，会 `ClassCastException: ByteTag cannot be cast to CompoundTag`。
   `photonfx.js` 的 `rendererSettings` 里对这两个键做了显式归一化。
3. **`EmissionSetting.Burst.count` 用的是 `RandomConstant`，字段名是 `a`/`b`**，不是 `min`/`max`。
4. **`physics` 的字段是 `gravity` / `friction`**，没有 `drag`。
5. **`velocityOverLifetime.orbital` 是 `NumberFunction3`**（三个分量的同构列表），不是标量。
6. **`Box` 形状本身只有 `emitFrom`**，尺寸靠 `ShapeSetting.scale` 控制。
7. **`AraPhysicsSetting` 的字段类型很不一样**：`gravity` 是 `Vector3f`（= 3 个 FLOAT 的列表），
   `damping` / `inertia` / `warmup` / `velocitySmoothing` 是裸 float。
   给 `gravity` 写一个 `constant` 会报 `Not a list: {data:{number:...},type:"constant"}`，整份 .fx 失效。
8. **`BeamConfig.color` 要的是 `Color` 复合标签**，直接写 ARGB 整数会报 `Not a map: -16251640`。
9. **`renderMode` 必须显式写出。** 缺了它 Photon2 会把字段留成 null，渲染时
   `TileParticleRenderer.computeBillboardQuaternion` 直接 NPE 崩客户端。合法值只有
   `None / Billboard / Horizontal / Vertical / VerticalBillboard / StretchedBillboard / Model`
   —— 注意没有 `HorizontalBillboard`。`photonfx.js` 里做了硬校验。
10. **`Trail` / `AraTrail` 只在会移动的源上才成立。** Photon2 的拖尾是沿根节点的运动轨迹生成带状的；
    根节点不动时轨迹退化成一个点，生成的四边形会变成**铺满屏幕的巨大半透明矩形**（真机实拍确认）。
    所以这两种对象只允许挂在技能编排里用 `cueFlying` 的指令上，并且用 `space: Local` 构建。
7. **`AraPhysicsSetting` 的字段类型很不一样**：`gravity` 是 `Vector3f`（= 3 个 FLOAT 的列表），
   `damping` / `inertia` / `warmup` / `velocitySmoothing` 是裸 float。
   给 `gravity` 写一个 `constant` 会报 `Not a list: {data:{number:...},type:"constant"}`。
8. **`BeamConfig.color` 要的是 `Color` 复合标签**，直接写 ARGB 整数会报 `Not a map: -16251640`。
9. **`Trail` / `AraTrail` 只在会移动的源上才成立。** Photon2 的拖尾是沿根节点的运动轨迹生成带状的；
   根节点不动时轨迹退化成一个点，生成的四边形会变成**铺满屏幕的巨大半透明矩形**（真机实拍确认）。
   所以这两种对象只允许挂在技能编排里用 `cueFlying` 的指令上，并且用 `space: Local` 构建。

### 校验（必做）

生成之后必须用 Photon2 **自己**的加载路径验证一遍：

```bash
./gradlew.bat runClient -PvalidateVfx
```

`client/vfx/VfxAssetValidator` 会把每个 `.fx` 走 `FXHelper.getFX` 读一遍，把「成功/失败」写进日志。
这是唯一能挡住“字段名写错 → 技能没特效但不报错”的手段。当前状态：**49 个可用 / 0 个失败**。

## 5. 分层与调试

装饰用命令 `/spd vfx ...`（需要 OP）：

| 命令 | 作用 |
|---|---|
| `/spd vfx list` | 列出全部技能、时长、四段是否齐全 |
| `/spd vfx play <skill> [power]` | 在自己身上放一次（走完整的服务端广播链路） |
| `/spd vfx playAt <skill> <x> <y> <z>` | 在指定坐标放一次 |
| `/spd vfx stop <skill>` | 结束常驻特效（领域/日蚀/凝视） |
| `/spd vfx layers [emitter,trail,beam,field,post]` | 查看/设置客户端特效层，用于分层排查 |
| `/spd vfx intensity <0～2>` | 全局强度倍率（低性能降级） |
| `/spd vfx debug <on\|off>` | 特效调试日志 |
| `/spd vfx broadcast <on\|off>` | 服务端是否广播技能事件 |

系统属性（开发用）：

| 属性 | 作用 |
|---|---|
| `-Dspd.vfx.debug=true` | 每次特效起止写日志（排查生命周期泄漏） |
| `-Dspd.vfx.layers=emitter,post` | 启动时就限定层 |
| `-Dspd.vfx.selfTest=<id,id,...>` | 进世界后自动依次演出指定技能 |
| `-Dspd.vfx.validateAssets=true` | 启动时校验全部 `.fx` |

Gradle 快捷方式：`-PvalidateVfx`、`-PvfxSelfTest=<ids>`、`-PvfxStress=<每几 tick 放一次>`、
`-PfxSchemaDump=<路径>`、`-PserverPort=<端口>`。

### 压力自检与已测结果

`./gradlew.bat runClient -PvfxStress=6 -PvfxSelfTestWorld=<世界名>` 会每 6 tick 换一个技能放一次、
从不主动停掉上一个，专门把运行时并发顶满。它对应验收清单里的
**技能重复触发 / 多实体同时释放 / 低性能环境** 三条。

最近一次结果：**连放 632 次、运行时常驻峰值恰好 96 个（= `VfxRuntime.MAX_TOTAL`）、0 崩溃**，
且活动数在 91～96 之间来回波动 —— 说明限流生效了**并且**旧运行时确实在被回收（不是只涨不落）。

### 专用服务器实测

`./gradlew.bat runServer -PserverPort=25577`（开发机上常驻着 25565，所以另起一个端口）：

```
Starting minecraft server version 1.21.1
Done (8.435s)! For help, type "help"
```

启动过程里唯一一条 dist 报错来自 LDLib2 自己的
`com/lowdragmc/lowdraglib2/gui/ui/ModularUI`，与本模组无关，也不影响服务器运行。
**没有任何一条来自 spd 的 `NoClassDefFoundError` / `ClassNotFoundException`** ——
「通用代码不引用 Photon2 客户端类」这条约束在真实服务器上成立。

### 跑自检时的两个坑（都会让它「静默不做事」）

1. **两次运行之间要留够间隔。** 上一个客户端还没释放存档的 `session.lock` 就启动下一个，
   会报 `Failed to read level <名字> data: 另一个程序已锁定文件的一部分`，
   客户端安静地停在主菜单、自检一次都不跑。等上 30～60 秒再启动即可。
2. **单人游戏在窗口失去焦点时会暂停整局**，粒子引擎跟着停；自动化运行时窗口从来不是前台。
   自检模式已经在代码里关掉 `pauseOnLostFocus`，但只在设置了 `spd.vfx.selfTest` 时生效。

另外，自检把特效放在**玩家正前方 6 格**、并且 `caster` 传 `null`。
如果传玩家自己，所有 `CASTER` 锚点的特效会被生在摄像机内部，截图只会是一整片糊在镜头上的面片。

## 6. 性能与生命周期

- **缓存**：`FXHelper` 本身有资源缓存；`VfxRuntime` 再加一层「加载失败即记住」，不会每 tick 重试不存在的资源。
- **生命周期**：所有运行时都登记在 `VfxRuntime.ACTIVE`，退出世界（`LevelEvent.Unload`）统一销毁；
  「播完自动退场」由 `VfxAnchorExecutor.setAutoRemoveOnFinish` 控制，常驻特效由技能编排的 stop 事件结束。
- **限流**：同一个 `.fx` 最多 6 个并发运行时，全局最多 96 个；超出的请求直接丢弃，
  高频技能或几十只生物同时放技能时是「表现退化」而不是「帧率崩掉」。
- **屏幕效果限流**：最多同时 3 条，权重累加后封顶 1.0。
- **粒子预算**：单个发射器 `maxParticles` 都写在生成器里，绝大多数在 40～700 之间；
  视觉复杂度主要靠「多个轻量发射器叠加 + 后处理」，而不是单个发射器堆几千粒子。
- **跟随**：`VfxClient.Run` 每 tick 把所有 `CASTER` 锚点的特效重新定位，所以生物移动、被击退、瞬移都不会把特效留在原地。

## 7. 屏幕效果的正确写法（重要）

`VfxPostFx` 只画**屏幕边缘**：中心 `CLEAR_RADIUS`（45% 半宽）之内完全不画任何东西，
边缘最深处不透明度上限 `MAX_EDGE_ALPHA`（0.26，两层叠加后约 0.35）。

第一版曾经在 `drawVignette` 的最外圈直接 `fill(0,0,w,h)` —— 结果**整个屏幕被染成暗红**。
现在只画「回」字形环带，结构上就不可能覆盖中心。改这里务必用自检命令实际看一眼。

唯一允许整屏着色的是凝视瞬移的那一次黑闪，且必须极短。

## 8. 已知兼容性问题

`particle_core` 这个性能模组与 Photon2 不兼容（它的 Particle mixin 直接读 vanilla 的
`Particle.level` 字段，而 Photon2 把 level 存在自己的 `realLevel` 里）。检测到它时
`VfxClientSetup` 会整体禁用技能特效并在日志里说明原因，与已有的红眼特效处理一致。
