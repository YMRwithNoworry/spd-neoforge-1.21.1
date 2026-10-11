# SPD — Forge 1.20.1

感染、怨念与黑色液态金属主题模组。本分支从 Minecraft 1.21.1 / NeoForge 迁移到 Minecraft 1.20.1 / Forge，保留感染生物、技能与状态效果、感染群系与结构、血雨、世界难度、反应釜、音效及进度系统。

## 环境与依赖

- Java 17；本机路径：`D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1`。
- Minecraft 1.20.1，Forge 47.4.10 或兼容的 47.4 后续版本。
- GeckoLib **Forge 1.20.1** 4.7.1.3。
- TerraBlender **Forge 1.20.1** 3.0.1.10。
- EMI 1.1.22+1.20.1 可选，仅客户端；支持反应釜配方、副产物概率展示和输入填充。
- Ageratum 可选，反射兼容层保留；未安装或入口不兼容时，《怨念纪要》自动使用内置阅读界面，支持中英文章节、导航、链接和滚动。

反应釜使用原版容器及 Forge 菜单同步，不再需要 LDLib2。手册也无需额外框架即可阅读。Photon2 已移除，不需要安装。

## 构建与运行

在 Niubash 中执行：

```bash
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat build
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runClient
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runServer
```

发布 Jar 位于 `build/libs/spd-1.1.0.jar`，经过 Forge 重映射。客户端和服务端均须安装 GeckoLib、TerraBlender 的对应 Forge 版本。

## 验证

```bash
node tools/check-dist-safety.js
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runGameTestServer
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runClient -PdifficultySelfTest
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runData
JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat runClient -PguideSelfTest
```

GameTest 在真实服务端验证反应釜加工、库存满时的保护、加工进度和燃料的 NBT 保存，全部实体/效果初始化、难度数据、精准采集掉落条件及进度谓词限制。客户端难度自检打开建世界界面、检查 SPD 按钮、切换选项并退出。

原有服务端自检参数保留：`-PdifficultySelfTest`、`-PcrawlerSelfTest`、`-PvineSelfTest`、`-PweatherSelfTest`。可使用 `-PserverPort=25566` 和 `-PspdWorld=<测试存档名>` 指定隔离的测试世界。

数据资源采用 1.20.1 的 `recipes`、`loot_tables`、`advancements`、`tags/blocks`、`tags/items` 和 `forge/biome_modifier` 目录。本分支不能直接读取 1.21.1 世界存档；请创建目标版本的新世界。

## 液态金属感染阶段

世界感染进度保存在世界数据中，分为六阶段且只会前进。用共鸣探针对感染地形、感染群系或共鸣节点调查；`/spd infection status` 会显示当前证据、区域活跃情况和下一阶段条件。

1. **静默沉积**：调查两个区域，并见证首次感染转化。
2. **铁锈耳语**：记录一次玩家与感染生物的冲突，并采集回声样本。
3. **怨潮共振**：激活至少两个共鸣节点；相连节点压力达到 70% 后记录迁徙。
4. **液态迁徙**：调查怨林与怨渊海，并建立三个活跃锚点。
5. **黑潮铸巢**：三锚网络建立后，封控一个节点，再将怨火核心放在副手并用探针对活跃节点调谐。
6. **逆相灾变**：终局阶段写入世界数据。

共鸣节点每 1200 tick 提升所在区域 1% 压力；区域压力越过 70% 会发出感染预警，未被节点维持的安静区域每 6000 tick 最多衰退 1%。区域生态分为残留痕迹、感染滋生、液态迁徙和黑潮巢网，由压力与节点数量决定；`/spd infection status` 还会显示玩家当前位置生态。

潜行空手使用节点可启停，净水药水可降低区域压力或封控节点。共鸣导流阀可以储存或释放最多 25% 区域压力，终局中释放压力会记录压力导流路线。终局结果可以记录为击败逆相灾变、用净水稳定节点，或用导流阀重分配压力；这些结果不会让世界阶段回退。实体暴露与近期冲突目标写入实体持久化数据并随时间衰减。

## 死干扰梦人

原怨骸末影已重做：只主动追杀生存/冒险玩家，约每 0.6 秒尝试背后瞬移、每 0.5 秒尝试近战；被玩家成功命中后立即闪避。普通与巨型个体共用新 AI，取消旧凝视、处决、拾骨、暴走、领域和变种能力。

每次真正受伤都会累积血红屏幕和电视故障横条，最多 8 层；最后一次受击 5 秒后逐渐恢复，死亡、换维度或退出清除。约每 8–16 秒随机搬运 1–3 只附近已加载区块内的感染生物支援，近场最多 6 只，同一玩家共用 10 秒召集间隔。援军不复制实体、不强制加载区块，临时追击 30 秒后恢复自己的 AI。

额外验证：`./gradlew.bat runClient -PdreamSelfTest` 渲染 1/4/8 层血红与横条并在 `run/screenshots` 保存截图；新增 GameTest 覆盖玩家目标、连续背刺、命中闪避、援军搬运、干扰累积及落点安全。
