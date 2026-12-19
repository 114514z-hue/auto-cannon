# Auto Cannon 1.4.1 · Minecraft 1.20.1 Forge

原模组 Auto Cannon（Phalanx）由 Lorenzo Oliver Ellis 制作，原版本 1.3.2，原许可 CC BY-NC-SA 4.0。本版重做了外观、客户端特效和开火时序。源码由已安装 JAR 用 Forge 1.20.1 官方映射恢复，因此个别未修改文件具有反编译后的变量命名。保留原注册名 `phalanx`，现有存档中的炮塔可以继续读取。

> We fixed the latest version once again — again, again, again! Shader issues are now fixed, at least in my testing with Photon (and it looks really good overall), and performance has been further optimized.

## 安装

退出游戏，将旧版 Auto Cannon 移出 mods 文件夹，再放入 auto-cannon-1.4.1.jar。多人游戏的服务端和客户端同步更新。无需 SBW 或其他前置模组。沿用 phalanx-common.toml。模型会伸出方块边缘，安装时请在四周和上方留出旋转空间。

## 1.4.1 更新

- 光晕贴图用透明度控制边缘覆盖，修正 Photon v1.3b 下炮口、曳光和命中处的黑色方块。
- 模型使用三档细节，近处保留六管和小零件，12 格外简化，默认 48 格外保留主要轮廓。圆柱端面合并重复三角形，渲染时整顶点提交。远处减少烟、火星、弹壳的生成和绘制。
- 索敌只维护最近十个候选，沿用原来的筛选范围和视线检查上限。
- 独立测试使用 Forge 47.4.23、Oculus 1.8.0、Embeddium 0.3.31、ImmediatelyFast、Photon v1.3b，分辨率 1280×768，Intel UHD 核显。九座炮同屏开火约 6 秒，旧版平均 16.2 FPS，新版 23.2 FPS。短测只反映该场景，未测完整整合包和独显。

## 既有功能

- 依据[美军奥凯恩号上的 Mk 15 Block 1B 实拍](https://commons.wikimedia.org/wiki/File:Phalanx_CIWS_Mk.15_Block_1B_mounted_on_ahead_of_USS_O%27Kane%28DDG-77%29_left_front_view_at_U.S._Fleet_Activities_Yokosuka_April_30%2C_2018.jpg)与海军录像重新设计白色雷达罩、六管炮组、镂空支架、侧置光电头和下部弹鼓。雷达罩和炮架作为整体俯仰，在两侧支座之间转动。几何与贴图由本项目代码生成，不含其他游戏或模组的模型。
- 炮塔对准目标中心后，两轴停稳 3 个游戏刻才允许开火。小角度跟踪时炮架保持不动，超出容差或切换目标后重新对准。快速移动目标可能导致更多短暂停火。保留原伤害、射速配置和射线判定起点，长炮管只改变可见炮口。命中点在可见炮口后方时省略反向曳光。
- 曳光具有亮芯、外晕和渐隐尾迹。命中亮光、火星与烟尘按视觉飞行时间延时，伤害仍即时计算。特效分两批提交，远处简化几何，火星只在近处生成，不添加弹丸实体。
- 提升开火低频、撕裂声和机械层的增益，伺服与锁定仍可听见。只保留“ci ws开火”这一条声音字幕。主音量沿用旧设置。
- 模型和粒子材质由 tools/Atlas.java 离线生成，成品已经打包。重新生成可在项目根目录运行 `java tools/Atlas.java src/main/resources/assets/phalanx/textures/entity`。

## 配置


| 分组 | 配置 | 默认 | 范围或用途 |
|---|---|---:|---|
| effects | tracers_enabled | true | 曳光弹总开关 |
| effects | tracer_bright_every | 3 | 0–10，0 全为淡弹 |
| effects | tracer_render_distance | 96.0 | 16–256 格 |
| effects | tracer_pool_size | 64 | 16–256 个槽 |
| effects | muzzle_flash_scale | 1.0 | 0.25–3.0 倍 |
| effects | muzzle_smoke | true | 炮口烟开关 |
| effects | smoke_puffs_per_second | 5.5 | 0–20 团/秒/座 |
| effects | shell_casings | true | 纯视觉抛壳 |
| effects | shell_casing_every | 2 | 0–8，0 不抛壳 |
| effects | impact_effects | true | 命中处光效 |
| performance | model_lod_distance | 48.0 | 16–160 格 |
| performance | visual_sync_interval | 4 | 1–20 tick，追踪时最多间隔 4 tick |
| sound | loop_fire | true | 持续开火声，false 静音 |
| sound | servo_sound | true | 转动时的伺服声 |
| sound | lock_on_sound | true | 新目标短提示音 |
| sound | max_instances | 4 | 1–16 座声音上限 |

原 `[weapon] sound_volume`（默认 0.35，0–2）调整所有炮塔声音的主音量。


## 音频素材


炮声及伺服取自真实美国海军公版影片 [US Navy CIWS System firing](https://commons.wikimedia.org/wiki/File:US_Navy_CIWS_System_firing.webm)（2012，USN）。使用同一实录的两个连续片段，经频率分离和交叉淡化制成 `rumble.ogg`、`shred.ogg`、`feed.ogg`；伺服使用影片中的非开火运动录音，制成 `servo.ogg`。均为单声道 44.1 kHz OGG Vorbis，前三段 1.930 秒，伺服 3.030 秒。录音中包含机械声，高频供弹层为频段分离，并非独立供弹通道录音。锁定使用原版《Minecraft》的短提示音。如以后升级素材，可提供独立机械/供弹录音和专用锁定提示音（OGG Vorbis，单声道、44.1 kHz，循环机械声 1–4 秒，提示音约 0.15–0.4 秒）。

The appearance of U.S. Department of Defense (DoD) visual information does not imply or constitute DoD endorsement.

## 构建

使用 Java 17、Forge 47.4.23、Gradle Wrapper 8.1.1。在源码目录运行 `./gradlew build`（Windows 为 `gradlew.bat build`）。JAR 位于 `build/libs/`。本地离线构建使用已缓存的 Forge 依赖。
