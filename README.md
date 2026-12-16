# Phalanx CIWS — Minecraft 1.20.1 Forge 近程防御武器系统

版本：1.3.0  
作者：Lorenzo Oliver Ellis  
许可：[CC BY-NC-SA 4.0](LICENSE)  
modId：`phalanx`　方块 id：`phalanx:phalanx`

一个独立方块形态的全自动近防炮塔，外观参照美国海军 Mk 15 Phalanx 密集阵：
白色雷达罩转塔、六管 20 mm 炮束、侧置弹鼓、三脚底座。放置后自动索敌、自动开火，
无需玩家操控、无需弹药物品、不需要红石（可配置）。

![Phalanx CIWS 几何预览](docs/preview.png)

## 一、行为规格

| 项目 | 默认值 | 说明 |
| --- | --- | --- |
| 交战半径 | 128 格 | 8 区块球形范围，16–512 可调 |
| 射速 | 1200 发/分 | 每 tick 一发，恒速；无预热、无过热降速、无换弹间隔 |
| 单发伤害 | 40 点（20 心） | 直击伤害 |
| 爆炸半径 | 2.5 格 | 每发落点都产生范围伤害，衰减 60% |
| 破坏方块 | 否 | 默认关闭。20 发/秒的原版爆炸会拆掉自家地基并造成卡顿 |
| 音量 | 0.35 | 常规枪声的 35%，衰减距离同步缩短 |
| 供弹 | 无限 | 不消耗物品，不存在换弹窗口 |
| 视线检测 | 开启 | 隔墙目标不攻击；墙角命中容差 1.0 格，可配置 |
| 原版敌对 | 打 | `engage_vanilla_hostiles`，默认 true |

索敌流程：每 4 tick 扫描一次交战半径内最近的合法目标，并优先挑选有清晰射线的最近目标
（每次索敌最多检查最近的 10 个候选）；其余 tick 直接读取缓存并校验存活与距离。
因此不会每 tick 全范围检索实体。

瞄准：转塔水平转速 9°/tick，炮架俯仰 7°/tick，指向误差进入 2.5° 内即开火。
弹道为即时命中（hitscan），命中方块会被地形阻挡，不会隔墙打人。

## 二、目标判定

判定顺序如下：

1. 玩家永远不打；
2. `extra_blacklist` 中列出的完整实体 id（或以命名空间加冒号开头的前缀）永远不打；
3. 实体命名空间命中 `target_namespaces` 列表 → 视为敌对；
4. `engage_all_non_vanilla = true`（默认）时，所有非 `minecraft` 命名空间的模组实体均视为敌对；
5. `engage_vanilla_hostiles = true` 时，原版敌对生物（实现 `Enemy` 接口者：僵尸、骷髅、苦力怕、末影人、猪灵、凋灵等）同样视为敌对；
6. `require_line_of_sight = true`（默认）时，只攻击炮塔实际能看到的目标；如果最近的候选被墙或地形遮挡，会继续检查下一个候选；
7. `ignore_invulnerable = true` 时，若目标拒绝 `hurt()` 伤害，则直接击杀而不是放弃。

> 默认开启 `engage_all_non_vanilla` 后，模组添加的中立生物或 NPC 也会被覆盖；
> 如需放过特定实体，请把它们加入 `extra_blacklist`，或关闭该选项并手动维护 `target_namespaces`。

默认 `target_namespaces = ["the_wonderland"]`。整合包后续加入新的恐怖模组时，
只需在 `config/phalanx-common.toml` 里追加一个命名空间字符串，无需重新编译。

## 三、安装

1. 安装 Minecraft Forge 1.20.1（47.4.x 或更高）。
2. 从 [Releases](../../releases) 下载 `phalanx-1.3.0.jar` 并放入 `.minecraft/mods/`。
3. 启动游戏，首次运行会在 `config/` 下生成 `phalanx-common.toml`。
4. 创造模式物品栏新增「密集阵近防炮」页签；生存模式可用铁块 ×6、发射器、红石块合成。

## 四、配置项（`config/phalanx-common.toml`）

```toml
[general]
enabled = true            # 总开关
require_redstone = false  # 改为 true 则仅在收到红石信号时开火

[targeting]
engage_radius = 128       # 交战半径（格）
target_namespaces = ["the_wonderland"]
extra_blacklist = []      # 例：["the_wonderland:wanderer_gift"]
ignore_invulnerable = true         # hurt() 返回 false 时直接 kill
engage_vanilla_hostiles = true     # 同时打原版敌对（Enemy 接口）
engage_all_non_vanilla = true      # 攻击所有非 minecraft 命名空间的模组实体
require_line_of_sight = true       # 只打有清晰射线的目标

[weapon]
fire_rate_rpm = 1200
damage = 40.0
blast_radius = 2.5
blast_ratio = 0.6
destroy_blocks = false
sound_volume = 0.35
corner_tolerance = 1.0    # 墙角落命中容差（格），0 为严格射线顺序

[killfeed]
enabled = true            # 在聊天栏汇总炮塔击杀
interval_seconds = 3      # 汇总间隔（秒），0 为每次击杀立即提示
```

## 五、从源码构建

```bash
# 需要 JDK 17
./gradlew build          # 首次会下载 ForgeGradle、Minecraft 与 mappings，约需数百 MB
# 产物：build/libs/phalanx-1.3.0.jar
```

## 六、实现结构

```
dev.lorenzoellis.phalanx
├── PhalanxMod            模组入口，注册与配置挂载
├── config/PhalanxConfig  ForgeConfigSpec 全部可调参数
├── registry/             方块、物品、方块实体、音效、物品栏页签
├── block/
│   ├── PhalanxBlock      方块外观与 ticker 绑定
│   └── PhalanxBlockEntity 索敌、伺服瞄准、射击节奏、NBT 同步
├── combat/
│   ├── Targeting         命名空间判定、视线检测与最近目标检索
│   ├── Hitscan           即时射线检测（先方块后实体）
│   └── Warhead           直击伤害 + 高爆范围伤害
└── client/
    ├── PhalanxRenderer   自写 BlockEntityRenderer，四段动画
    └── ClientSetup       渲染器注册
```

渲染不使用 GeckoLib，也不依赖任何第三方模型库：几何体由代码直接构建，约 60 个箱体、
1560 顶点。八边柱零件用「两个相交方块、其中一个绕轴旋转 45°」近似，比真圆柱更廉价也更贴合像素风。
贴图为单张 64×64 图集，六个色区：雷达罩白、炮管枪灰、壳体钢灰、底座深灰、黄黑警示带、散热格栅。

细节件：分层收口的雷达罩、8 颗底座螺栓、罩顶天线与横杆、左右弹鼓（三段收口 + 两道箍 + 供弹肘）、
机匣两侧格栅、炮口防盾、六管束根部护套、双片交叉炮口焰（每发按余弹数轮换滚转）。

## 七、已知限制

- 弹道为即时命中，不是实体弹丸；因此没有可被拦截的飞行阶段，也没有曳光弹实体。
- 高射速下每 tick 触发一次方块同步包，单个炮塔开销可忽略，密集布置大量炮塔时需留意带宽。
- 尚未在各类整合包环境中完成完整实机验收，实际手感与性能需按运行反馈微调。

## 许可协议

本项目采用 [Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International](LICENSE)
（CC BY-NC-SA 4.0）许可协议发布。转载请注明作者 Lorenzo Oliver Ellis，禁止商业用途，
衍生作品需以相同协议共享。