# AGENTS.md

## 项目

**SPD** —— Minecraft 1.20.1 / Forge 47.4.10 的感染类模组。
核心视觉语言：黑色液态金属、暗红感染核心、神经/血管/触手/裂纹、少量白色高亮，压迫感与 Boss 级演出。

- 依赖：GeckoLib Forge 1.20.1 4.7.1.3、TerraBlender Forge 1.20.1 3.0.1.10。反应釜已改用原版容器，移除 LDLib2 依赖。（Photon2 曾是技能特效引擎，现已整体移除，不再是依赖。）
- 可选依赖：**Ageratum**（手册框架，两端都装）—— 装了就能用 `spd:guidebook` 翻开《怨念纪要》，没装或入口不兼容时使用原生阅读界面，照常运行。
- JDK：`D:\MC\jdk\graalvm-community-openjdk-17.0.9+9.1`（Java 17）。Gradle 用项目自带的 `gradlew.bat`。
- 构建：`JAVA_HOME=D:/MC/jdk/graalvm-community-openjdk-17.0.9+9.1 ./gradlew.bat build`
- 运行：`./gradlew.bat runClient` / `runServer` / `runData`

## 目录约定

| 路径 | 内容 |
|---|---|
| `src/main/java/com/example/spd` | 主体（方块/物品/实体/效果/世界生成…） |
| `src/main/java/com/example/spd/client` | **纯客户端**渲染（实体模型/渲染器/音效自检） |
| `src/main/java/com/example/spd/client/weather` | 血雨的客户端侧（**世界渲染已按需求移除**，只剩循环雨声与闷雷，全走原版 API） |
| `src/main/java/com/example/spd/weather` | 血雨天气（服务端状态、指令、感染地形疯长、自检） |
| `src/main/java/com/example/spd/sound` | 音效事件注册（声音事件必须代码注册） |
| `src/main/java/com/example/spd/compat/ageratum` | Ageratum 可选兼容层（反射桥，不硬链接它的类） |
| `src/main/resources/assets/spd/ageratum` | 手册内容（Markdown，按语言分目录） |
| `tools/check-dist-safety.js` | 「通用代码不得引用客户端类」的守门人 |

## 约定

- 改动前先阅读相关模块
- 保持与现有代码风格一致
- **通用代码里不允许出现客户端类**：专用服务器会加载这些类，一旦链接到只有客户端的类就会
  `NoClassDefFoundError`。守门人是 `tools/check-dist-safety.js`（扫描 class 常量池： `build/classes/java/main`，跳过 `client/` 包）。
- **Photon2 特效已整体移除**（曾用于十个技能、红眼与血雨雨幕，相关的 `client/vfx`、`fx`、`vfx`、
  `network` 包与 `tools/fxgen`、53 份 `.fx` 都已删除）。不要再往通用代码里引入客户端特效库；
  需要"表现"时优先用原版粒子与音效（`ServerLevel#sendParticles` / `playSound`），血雨就是这么保留玩法的。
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
一般不要过度debug。构建无报错即可。
中文回答问题

<!-- END dsh-global-system-prompt -->
