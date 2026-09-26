# AGENTS.md

## 项目

**SPD** —— Minecraft 1.21.1 / NeoForge 21.1.244 的感染类模组。
核心视觉语言：黑色液态金属、暗红感染核心、神经/血管/触手/裂纹、少量白色高亮，压迫感与 Boss 级演出。

- 依赖：LDLib2 2.2.35、**Photon2 2.2.6**（GPU 粒子/特效引擎，客户端必需）、GeckoLib 4.9.2、TerraBlender 4.1.0.8。
- JDK：`D:\MC\jdk\jdk-21.0.2`（Java 21）。Gradle 用项目自带的 `gradlew.bat`。
- 构建：`JAVA_HOME=D:/MC/jdk/jdk-21.0.2 ./gradlew.bat build`
- 运行：`./gradlew.bat runClient` / `runServer` / `runData`

## 目录约定

| 路径 | 内容 |
|---|---|
| `src/main/java/com/example/spd` | 主体（方块/物品/实体/效果/世界生成…） |
| `src/main/java/com/example/spd/client` | **纯客户端**渲染与特效 |
| `src/main/java/com/example/spd/client/vfx` | 技能特效运行时（Photon2） |
| `src/main/java/com/example/spd/fx` | 客户端特效转发点（通用代码只允许引用这里） |
| `src/main/java/com/example/spd/network` | 网络包与广播 |
| `src/main/java/com/example/spd/vfx` | 技能 VFX 编排表（不引用 Photon2 类型） |
| `tools/fxgen` | `.fx` 资源离线生成器（Node） |
| `docs/VFX.md` | 技能特效系统说明（架构/资源生成/调试/性能） |

## 约定

- 改动前先阅读相关模块
- 保持与现有代码风格一致
- **通用代码里不允许出现 Photon2 / 客户端类**：专用服务器会加载这些类，一旦链接到只有客户端的类就会
  `NoClassDefFoundError`。需要触发客户端特效时走 `fx/*Dispatcher`（见 `SkillVfxDispatcher`、`EyeFxDispatcher`）。
- **Photon2 API 不许凭记忆写**：先看 `build/moddev/artifacts/neoforge-21.1.244-merged.jar` 与 Photon2 jar 的
  `javap` 输出，或 `docs/VFX.md` 里记录的已验证用法。
- `.fx` 资源不要手改二进制：改 `tools/fxgen/*.js` 后跑 `node tools/fxgen/gen.js`，
  再用 `./gradlew.bat runClient -PvalidateVfx` 校验。
- 提交信息用中文、围绕“为什么”写一句。

<!-- BEGIN dsh-global-system-prompt -->
<!--
  Managed by the dsh-global-system-prompt plugin. The rules below are synced from:
  C:\Users\Administrator\.dsh\global-prompt.md
  Edits inside this block are overwritten on the next sync; delete the block,
  markers included, to stop syncing.
-->

Global rules — follow these in every task in this project:

默认使用 Niubash（Bash on Windows，`niu -c`）执行任务。
每次任务结束将项目上传至github远程仓库，若无远程仓库则自己创建。
jdk在这里D:\MC\jdk

<!-- END dsh-global-system-prompt -->
