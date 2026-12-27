# AGENTS.md

## 项目

**SPD** —— Minecraft 1.21.1 / NeoForge 21.1.244 的感染类模组。
仅维护 1.21.1（`main` 与 `1.21.1`）；`1.20.1-forge` 保留历史，不再同步更新。
核心视觉语言：黑色液态金属、暗红感染核心、神经/血管/触手/裂纹、少量白色高亮，压迫感与 Boss 级演出。

- 依赖：LDLib2 2.2.43、GeckoLib 4.9.2、TerraBlender 4.1.0.8、Photon2 2.2.9（客户端特效与动态光源使用；服务端不加载Photon客户端类）。
- 可选依赖：**Ageratum**（手册框架，两端都装）—— 装了就能用 `spd:guidebook` 翻开《怨念纪要》，没装照常运行。
- JDK：`D:\MC\jdk\jdk-21.0.2`（Java 21）。Gradle 用项目自带的 `gradlew.bat`。
- 构建：`JAVA_HOME=D:/MC/jdk/jdk-21.0.2 ./gradlew.bat build`
- 每次构建新版本都将最终模组 JAR 放在项目根目录的 `build/libs/`，包括从隔离目录构建的版本。交付前核对该目录中的 JAR。
- 运行：`./gradlew.bat runClient` / `runServer` / `runData`

## 目录约定

| 路径 | 内容 |
|---|---|
| `src/main/java/com/example/spd` | 主体（方块/物品/实体/效果/世界生成…） |
| `src/main/java/com/example/spd/client` | **纯客户端**渲染（实体模型/渲染器/音效自检） |
| `src/main/java/com/example/spd/client/weather` | 血雨的客户端侧（**世界渲染已按需求移除**，只剩循环雨声与闷雷，全走原版 API） |
| `src/main/java/com/example/spd/weather` | 血雨天气（服务端状态、指令、感染地形疯长、自检） |
| `src/main/java/com/example/spd/sound` | 音效事件注册（1.21 里声音事件是注册表项，必须代码注册） |
| `src/main/java/com/example/spd/compat/ageratum` | Ageratum 可选兼容层（反射桥，不硬链接它的类） |
| `src/main/resources/assets/spd/ageratum` | 手册内容（Markdown，按语言分目录） |
| `tools/check-dist-safety.js` | 「通用代码不得引用客户端类」的守门人 |

## 约定

- 改动前先阅读相关模块
- 保持与现有代码风格一致
- **通用代码里不允许出现客户端类**：专用服务器会加载这些类，一旦链接到只有客户端的类就会
  `NoClassDefFoundError`。守门人是 `tools/check-dist-safety.js`（用 `javap` 扫 `build/classes/java/main`，跳过 `client/` 包）。
- **Photon2 只在客户端使用**：用于怨骸末影红眼以及嗜血钩镰的拖尾与动态光源。通用代码不得直接引用 Photon2 客户端类，效果由 `client/` 包管理并通过服务端安全的实体状态驱动。
  需要其它表现时仍优先用原版粒子与音效（`ServerLevel#sendParticles` / `playSound`）。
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
