# 枪包制作者指南（TACZ-Legacy 1.12.2）

> 面向自制 / 移植枪包的作者。本指南对应 **1.12.2 社区移植版（0.9.x）**；字段与目录以仓库内置默认枪包 `tacz_default_gun` 为最贴近的模板。
>
> ⚠️ 上游官方 TACZ 是 **1.20.1** 口径，新版的部分模型动画体系、粒子表达式在本移植版**不保证生效**（见 [§9 已知限制](#9-已知限制与未消费字段)）。从上游搬包前先读这一节。

---

## 1. 包放哪里

- 游戏目录下的 **`tacz/`** 文件夹：`.minecraft/tacz/`（专用服为服务端目录下的 `tacz/`）。
- 包可以是**目录**，也可以是打成一个 **`.zip`**，两种都能被扫描到。
- 包内顶层必须有 **`gunpack.meta.json`**，缺了整包不会被识别。
- 多人服：`data/` 数值/索引/脚本、`display/` 显示定义、`lang/` 名称文案会随包下发到客户端；**贴图 / 模型 / 音效等二进制资源由客户端本地包提供**，不随服务端同步。

> 想直接改默认枪包做调试：在 `tacz/` 配置里把 `DefaultPackDebug` 置为 `true`，否则每次启动默认包会被覆盖；被覆盖的旧包备份在 `tacz_backup/`。

### 1.1 服主：禁用 / 启用本地枪包（命令）

服主（权限等级 2）可在游戏内用 `/tacz pack` 管理本地枪包，无需手动改目录：

- `/tacz pack list`：列出磁盘上与已加载的枪包。每行含 key、展示名、版本、作者、来源（本地 / 远程）、启用/禁用状态，以及包内计数（枪 / 配件 / 弹药 / UGC）；重复目录/zip、本地被远程同名覆盖会打冲突标记。表头汇总总数、本地/远程数量与告警条数。
- `/tacz pack disable <name>`：把指定本地包加入禁用清单并重建快照。`<name>` 填目录名或 zip 名，大小写不敏感、可省略 `.zip`。
- `/tacz pack enable <name>`：移出禁用清单并重建快照。
- `/tacz pack reload`：按当前清单重新扫描所有枪包（等价于 `/tacz reload`），回显已加载包数与告警条数。
- `/tacz pack issues`：单独列出本次加载的全部告警 / 失败原因（坏包、缺依赖、悬空引用、版本校验失败等）。

要点：

- 禁用清单持久化在 `config/tacz/tacz-common.cfg` 的 `gunpack.DisabledPacks`，重启保留。
- **只对本地目录 / zip 包生效**；多人服务器由服务端下发的远程同步包不受本地清单影响，要禁用应在服务端不发送该包。
- 生效时机为快照重建（disable/enable 后自动重建）。禁用后**不会强制清除玩家手上已有的该包物品**，残留枪械 / 配件在旧物品上仍可出现，重新进入存档或清理背包后彻底不再加载。
- 当前为命令行管理（服务端权限等级 2），暂无游戏内 GUI；不支持单包即时热卸载，禁用后需走一次 reload。

## 2. 最小目录结构

```
<your_pack>/
├── gunpack.meta.json                 # 包元信息（必需）
├── assets/<namespace>/
│   ├── gunpack_info.json             # 包展示名 / 作者 / 图标
│   ├── display/
│   │   ├── guns/<id>.json
│   │   ├── attachments/<id>.json
│   │   ├── ammo/<id>.json
│   │   └── blocks/<id>.json
│   ├── geo_models/...                # 模型（bedrock geo json / OBJ / glTF）
│   ├── animations/...                # bedrock 动画文件
│   ├── textures/...                  # 贴图
│   ├── tacz_sounds/...               # 音效
│   ├── lang/<lang>.json | <lang>.lang
│   ├── player_animator/...           # 第三人称玩家动作
│   └── ads_presets/<name>.json
└── data/<namespace>/
    ├── index/  {guns|attachments|ammo|blocks|melee|throwable|consumable}/<id>.json
    ├── data/   {guns|attachments|blocks|attachment_variants|slot_adapters}/<id>.json
    ├── scripts/<id>.lua
    ├── recipes/<id>.json
    ├── recipe_filters/<id>.json
    ├── tacz_tags/attachments/...
    └── tacz_loot_injectors/<id>.json
```

`<namespace>` 是包的命名空间，所有 `ResourceLocation`（ID）都用它，例如 `mypack:ak47`。**无命名空间的键**（只写 `ak47`）会被解析成 `minecraft:ak47`，通常匹配不到任何东西，容易表现为"写了独占配件却完全没生效"。

## 3. 包元信息

### 3.1 `gunpack.meta.json`（包根，必需）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `namespace` | string | 包命名空间，**不能为空** |
| `dependencies` | object | 可选；`{ "modId": "版本区间" }`，不满足版本区间整包跳过 |

### 3.2 `assets/<ns>/gunpack_info.json`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `version` | string | 包版本，默认 `1.0.0` |
| `name` | string | 展示名（可用语言键，缺省走 `custom.tacz.error.no_name`） |
| `desc` | string | 包描述 |
| `license` | string | 授权声明，默认 `All Rights Reserved` |
| `authors` | string[] | 作者列表 |
| `date` | string | 日期 |
| `url` | string? | 作者链接（枪匠台手动确认后才跳转） |
| `logo` | string? | 创造栏侧栏包图标，`namespace:path` 或包内相对路径 |

## 4. 实体索引与数据段

路径约定（`<ns>` 为命名空间，`<id>` 为条目 ID）：

| 类型 | 索引（index） | 数据（data） |
| --- | --- | --- |
| 枪 | `data/<ns>/index/guns/<id>.json` | `data/<ns>/data/guns/<id>.json` |
| 配件 | `data/<ns>/index/attachments/<id>.json` | `data/<ns>/data/attachments/<id>.json` |
| 弹药 | `data/<ns>/index/ammo/<id>.json` | —（弹药数值在枪数据里引用） |
| 方块 | `data/<ns>/index/blocks/<id>.json` | `data/<ns>/data/blocks/<id>.json` |

> 索引文件负责"挂到创造栏 / 指向显示与数据"，数据文件负责"数值与配件属性"。两段分开是 TACZ 既有体系，照默认包拆即可。

### 4.1 枪索引字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | string | 名称（语言键或文本） |
| `tooltip` | string? | 额外提示 |
| `display` | string? | 显示定义 `ResourceLocation`，指向 `display/guns/` |
| `data` | string? | 数据 `ResourceLocation`，指向 `data/guns/` |
| `type` | string | 枪类型标识 |
| `item_type` | string | 物品类型，默认 `modern_kinetic` |
| `sort` | int | 创造栏排序，0–65536 |

### 4.2 枪数据字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `ammo` | string? | 所用弹药 `ResourceLocation` |
| `ammo_amount` | int | 弹匣容量 |
| `extended_mag_ammo_amount` | int[] | 扩容弹匣各档容量 |
| `rpm` | int | 射速（发/分） |
| `weight` | float | 重量 |
| `aim_time` | float | 开镜耗时 |
| `allow_attachment_types` | string[] | 允许安装的配件类型 |
| `exclusive_attachments` | object? | 独占配件：`{ 配件ID: 配件data }`，命中即整份替换该配件自身 data |
| `force_aim_exit_on_reload` | bool | 换弹进行中强制收镜并禁止进入瞄准，默认 `false` |
| `force_aim_exit_on_bolt` | bool | 拉栓进行中强制收镜并禁止进入瞄准，默认 `false` |
| `allow_ammo_unload` | bool | 是否允许玩家手动卸弹（默认按键 Alt+R），弹匣 + 膛内一发退回弹药箱 / 背包，默认 `false` |

### 4.3 配件索引 / 数据

**索引**：`name`、`tooltip`、`display`、`data`、`type`、`sort`、`hidden`（是否隐藏于创造栏）。

**数据**：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `weight` | float | 配件重量 |
| `extended_mag_level` | int | 扩容档位 |
| `modifiers` | object | 属性修饰，见 [§5](#5-配件-modifier-清单) |
| `melee` | object? | 近战段（刺刀等），解析失败只丢近战数据、不拖垮整条配件 |

### 4.4 弹药索引

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `name` | string | 名称 |
| `display` | string? | 显示定义 `ResourceLocation` |
| `stack_size` | int | 堆叠上限，默认 1 |
| `tooltip` | string? | 额外提示 |

## 5. 配件 modifier 清单

配件 `modifiers` 内可用的属性键。数值走修饰求值（基础值 + 配件叠加）；下表状态以本移植版实际消费点为准。

### 5.1 已接入消费（APPLIED）

| modifier 键 | 作用 |
| --- | --- |
| `ads` | 修正开镜时长（可配 `ads_addend` 附加项） |
| `ammo_speed` | 覆盖基础弹速 |
| `armor_ignore` | 穿甲比例 |
| `bullet_friction` | 子弹空气阻力 |
| `bullet_gravity` | 子弹重力 |
| `damage` | 逐距离段伤害 |
| `effective_range` | 距离衰减首段距离 |
| `explosion` | 爆炸属性聚合 |
| `head_shot` | 爆头倍率 |
| `ignite` | 点燃（`entity` / `block` 两档） |
| `inaccuracy` | 战斗精度（另支持 `inaccuracy_addend` 附加项） |
| `pierce` | 穿透次数 |
| `movement_speed` | 移速三分量 `base` / `aim` / `reload` |
| `recoil` | 后坐力（`pitch` / `yaw`） |
| `recoil_push` | 射击后坐力物理推进 |
| `rpm` | 射速间隔 |
| `silence` | 距离修饰 + 消音音效开关 |
| `weight_modifier` | 重量惩罚（可配 `weight` 字段） |

### 5.2 已注册但当前未消费

| modifier 键 | 说明 |
| --- | --- |
| `knockback` | 命中击退在本版整体移除，暂无消费点；写了不会生效 |

> 启动 / 重载时日志会打印 `[ModifierAudit]` 守门结果：`APPLIED`（已消费）、`GUI_ONLY`（仅界面）、`UNCONSUMED`（注册了没人读）。想确认某个键是否真的生效，先看这条日志。

## 6. 模型、动画、贴图与音效

### 6.1 模型格式

- **Bedrock geo JSON**：新旧 `format_version` 均可解析。
- **OBJ**：`assets/<ns>/geo_models/...`。
- **glTF**：`.gltf`；外部 `.bin` 按模型文件所在目录相对解析。
- 定位顺序：先 classpath 内置资源，再已打开的枪包目录 / zip。

**已支持**：glTF 节点静态平移 / 旋转 / 缩放，TRIANGLES / TRIANGLE_STRIP / TRIANGLE_FAN，sparse accessor，按材质分组成多贴图；OBJ 的面索引 / 材质组 / `map_Kd` 贴图提示。

**固定管线会丢弃的内容**（1.12.2 限制，不是 bug）：骨骼蒙皮、形变目标（morph target）、节点骨骼动画、切线 / 副切线、第二 UV 通道、材质透明 / 双面与贴图像素解码。依赖这些特性的上游模型，可能出现缺面、错位、发黑或动画不动。

### 6.2 动画

- 枪体动画走 **bedrock 动画文件**，放 `assets/<ns>/animations/`。
- 第三人称玩家动作：`assets/<ns>/player_animator/` 下的 `.player_animation.json`，由模组按枪械状态挑选 clip；枪包没自带动作时，按枪型借用默认包的通用姿势（步枪 / 手枪 / 加特林三套）。

### 6.3 贴图与音效

- 贴图：`assets/<ns>/textures/`（gun / attachment / ammo / block / shell / flash / crosshair 等）。
- 音效：`assets/<ns>/tacz_sounds/<gun_or_group>/`，按枪 ID 或配件组路由。

## 7. 脚本、配方、标签与战利品注入

| 段 | 路径 | 说明 |
| --- | --- | --- |
| Lua 脚本 | `data/<ns>/scripts/<id>.lua` | 枪包数据脚本；沙箱已移除 `os` / `io` / `luajava` / `load` 等高危入口 |
| 配方 | `data/<ns>/recipes/<id>.json` | 枪 / 配件 / 弹药 / 功能方块合成 |
| 配方过滤器 | `data/<ns>/recipe_filters/<id>.json` | `whitelist` / `blacklist`，支持正则；白名单为空即放行 |
| 配件标签 | `data/<ns>/tacz_tags/attachments/...` | 适配器、允许配件、内置标签分组 |
| 战利品注入 | `data/<ns>/tacz_loot_injectors/<id>.json` | 向目标战利品表追加 pools；`loot_tables`（数组）优先于 `loot_table`（单值） |

> 战利品注入只在服务端生效，不下发客户端。**顶层非空 `conditions` 在外 1.12.2 无法求值，整个注入器会被拒绝。**

## 8. 配件变体、槽位适配器、ADS 预设

| 段 | 索引 | 数据 | 显示 |
| --- | --- | --- | --- |
| 配件变体 | `data/<ns>/index/attachment_variants/<id>.json` | `data/<ns>/data/attachment_variants/<id>.json` | `assets/<ns>/display/attachment_variants/<id>.json` |
| 槽位适配器 | `data/<ns>/index/slot_adapters/<id>.json` | `data/<ns>/data/slot_adapters/<id>.json` | `assets/<ns>/display/slot_adapters/<id>.json` |
| ADS 预设 | — | — | `assets/<ns>/ads_presets/<name>.json`，被枪 display 的 `ads_preset` 引用 |

## 9. 已知限制与未消费字段

移植版仍在补齐中，以下内容**当前不生效或部分生效**，自制包时不要依赖：

- **UGC 资产边界（版权）**：本端仅移植 LesRaisins UGC 的类型层（接口契约 / 数据模型 / 骨架物品 / 行为链路 / 同步报文），**不搬运 LRT 的物品模型、贴图、音效等美术资产**；UGC 条目的外观、模型、贴图、音效由枪包自带资源提供，自制包需自行准备对应资源。
- **自定义粒子表达式**：`particle_definitions/` 目前只登记 ID，**不渲染**；枪口火光 / 烟雾这类自定义粒子可能不出现。
- **枪数据未接**：`charging`（蓄力开火：客户端蓄力进度状态机 + 服务端开火判定）尚未接入，写了不会生效。`allow_ammo_unload` 已接入手动卸弹；脚本 `unload_ammo` 钩子尚未注册，暂不支持脚本自定义卸弹逻辑。
- **UGC 爆炸参数**：`destroy_multiplier` 已接入（按倍率放大拆块初始范围，不影响伤害）；`trigger_on_explode` 已接入（被其他爆炸波及即在 3 tick 内链式自爆）；`screen_shake_time` / `screen_shake_amplitude` 已解析进数据模型，客户端震屏尚未接入。
- **UGC 近战**：鼠标左键=左段（attack_left）、右键=右段（attack_right）触发，服务端拦截原版挖方块 / 攻击实体 / 使用物品等交互；OBB 翻滚角 `roll` 已接入（绕前向轴旋转命中盒）；`movement.speed`（挥砍前冲量）已接入；左右攻击多段 combo 轮换已接入（按连击计数 `combo % 段数` 轮播左右各自序列）；攻击段 `delay`、`movement.delay`（冲量延迟）、`draw_time` / `put_away_time` 尚未接入；`enchantment_value` 受 1.12.2 物品 API 限制（附魔能力无 stack 入参，原版调用方拿不到物品数据），当前硬编码 14，与上游口径一致。
- **UGC 投掷物**：已接入副手拒绝、拉弓（BOW）使用姿态、准备时长门槛、温雷扣寿命、创造模式不消耗堆叠、共享冷却、遥控起爆交接雷管；实体直撞 `hit_damage` 已接入（命中非投掷者的生物按配置出投掷伤害，命中后反弹）；`put_away_time`；闪光 / 烟雾 / 粘性 / 区域云等实体类型分支留空，当前统一走爆炸手雷物理。
- **UGC 消耗品**：已接入副手拒绝、进入使用状态、DRINK 饮用姿态、toggle 模式读条到点自动结束、创造模式不消耗物品 / 耐久、共享冷却、治疗 / 移除效果 / 追加药水效果 / 恢复饥饿；`draw_time` / `put_away_time` 尚未接入（1.12.2 无切入 / 收起状态机）。效果 `show_icon` 字段无落点（1.12.2 药水效果构造无此参数），仅解析留存。
- **UGC 占位 ID 桥接**：旧 LesRaisins 包按 `lrtactical:melee / throwable / consumable / detonator` 引用占位物品，本端已在注册表登记同名替身，配方材料与成品按这些 ID 引用可命中；`lrtactical:flash_shield` 本端无骨架，未注册。桥接仅占物品位，LRT 专属实体 / 自定义类型 / 附魔 / 效果 / 粒子仍未接入（见上）；包内条目 ID 用包自身 namespace，与占位 ID 无关。
- **UGC 第三人称动作回放**：近战挥砍、投掷物松手抛出已在其他客户端回放原版主手挥臂姿态；投掷物捏雷 / 中断、消耗品饮用 / 进食动作的回放尚未接入，其他玩家暂看不到对应动作。分段动作 / 音效由枪包自带资源提供，本端不内置补全（见上文 UGC 资产边界）。
- **手臂肘部**：1.12.2 没有 ModelPart，手臂只能整体刚性旋转，**肘部不能弯曲**。
- **腰射镜片**：未开镜时镜片有透视错位，分划刻线暂未随镜显示，待渲染层重写。
- **模型动画特性**：骨骼蒙皮、形变目标、节点层级动画在固定管线下被丢弃（见 §6.1）。
- **第三人称动作**：枪包没自带动作时借用通用姿势，怪异手型（如火箭筒）可能略不贴合，可在 display 里写 `player_animator_3rd` 单独指定。

## 10. 排障速查

| 现象 | 先查什么 |
| --- | --- |
| 整包不加载 | 根目录有没有 `gunpack.meta.json`；`namespace` 是否为空；`dependencies` 版本区间是否匹配；日志里的包跳过原因 |
| 枪 / 配件在创造栏找不到 | 索引 `display` / `data` 指向的 ID 是否对得上；配件 `hidden` 是否为 true；日志 modifier 守门是否 UNCONSUMED |
| 单条目加载失败（其余正常） | 日志 `[GunPackRuntime] parse failed <包>:<文件>` 带异常类型与完整堆栈；按异常类型 / 堆栈定位 JSON 语法或数据类型问题 |
| 枪 / 配件卡片在，但模型 / 弹道异常 | 日志 `references missing display / ammo`：索引 `display`、枪数据 `ammo` 指向的条目缺失；核对对应 index / data / display 文件是否齐全、ID 是否拼写一致 |
| 物品名显示裸键（`item.xxx.name`） | `lang/` 下对应语言文件是否补了这个键；键名与索引 `name` 是否一致 |
| 模型 / 贴图 / 音效全不显示 | 包是否以**目录或 zip 的绝对路径**被定位；`sourceFile` 退化相对路径会导致整包资产跳过；核对 display 里引用的模型 / 贴图路径 |
| 数值改了没变化 | 对应 modifier 是否在 §5.1 清单内；是否被 `exclusive_attachments` 整份替换；看 `[ModifierAudit]` 日志 |

## 11. 参考

- 最贴近本版的模板：内置默认枪包 `assets/tacz/custom/tacz_default_gun/`。
- 字段体系与上游 TACZ（1.20.1）同源，但管线与已消费字段以本版为准；上游文档可作格式对照，差异处以上述 §9 为准。
- 反馈 / 排障：仓库 Discussions 讨论区；Bug 请附游戏日志、版本与复现步骤。
