# 枪包兼容矩阵

> 本表记录第三方 / 自制枪包在 **TACZ-Legacy 1.12.2 社区移植版**上的实测兼容情况。
> 所有结论以真机实测为准；**未验证的包不预设好坏**。当前为骨架阶段，第三方包逐包补充中，请勿据本表未列出的包判断兼容性。

## 状态分类

| 状态 | 含义 | 判定标准 |
| --- | --- | --- |
| ✅ 完全支持 | 可正常加载游玩 | 模型、贴图、音效、配件、弹道、第三人称等关键链路无阻塞问题，无已知异常 |
| 🟡 接近支持 | 可加载游玩，存在不阻塞的问题 | 个别枪械 / 配件 / 显示 / 音效异常，或仅边缘场景出问题，附已知问题说明 |
| 🔴 不支持 | 无法正常使用 | 加载失败、崩溃，或核心功能（开火 / 换弹 / 模型显示）不可用，附原因 |
| ⚪ 未验证 | 尚未在目标环境实测 | 仅记录待测，不代表兼容或不兼容 |

**结论分两类，备注中必须标明：**

- **真机实测**：在目标环境实际启动游戏、逐类检查后得出，附 `logs/latest.log` 片段、截图与 Issue 链接。
- **形态 / 版本判定（暂定）**：未真机复测，仅凭包自身形态（目录 / zip / mod JAR）、标注的目标 MC/Forge 版本、模型动画链路等可判定事实得出；备注须写明判定依据与缺失的环境信息，状态在真机复测前保持暂定。

## 验证环境

- 目标环境：Minecraft 1.12.2 · Forge `14.23.5.2847` · Java 8。
- 每行必须记录：模组版本、验证日期、测试人、包来源（链接或仓库内路径），以及证据（日志片段 / 截图 / Issue 链接）。
- 模组版本以实测所用 JAR 为准，与 [Releases](https://github.com/wssessapple-ux/TACZ-Legacy-Community-Port/releases) 或 CI 出包对应。
- **基线参照**：内置基线包 `tacz_default_gun` 是判断"问题出自包还是环境"的对照组，其实测记录见下方基线包表；未验证的包（含基线）不得作为其他包兼容与否的判断依据。基线包的结论只代表内置包在该环境的加载可跑性，不代表第三方包的兼容水平。

## 基线包

| 状态 | 枪包 | 作者 | 包版本 | 来源 | 内容类型 | 已知问题 / 备注 | 模组版本 | 验证日期 | 测试人 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 🟡 | `tacz_default_gun` | 内置（随模组发布） | 随模组 | 仓库内置 | 枪械 / 配件 / 弹药 / 展示块 | **真机实测（禁用 OptiFine，启动加载核对）**：模组启动后基线包随模组加载，贴图图集与模型烘焙无致命错误（日志：连同已装第三方包共 2 packs，95 gun / 203 attachment / 38 ammo / 5 block；346 displays、813 textures、91 animations）。**已知缺口**：① OptiFine HD U G5 下第一人称持枪隐形，待复测；② 上游占位动画音效缺失（见[已知限制](#已知限制)）。逐类把玩（开火 / 换弹 / 第三人称）待干净环境复测。仅作加载基线参照，**不代表第三方包的兼容水平**。 | 0.9.1-Beta | 2026-12-26 | wssessapple-ux |

## 第三方 / 自制枪包

| 状态 | 枪包 | 作者 | 包版本 | 来源 | 内容类型 | 已知问题 / 备注 | 模组版本 | 验证日期 | 测试人 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 🔴 | [TACZ Addons] Daffa's Arsenal | dafafatan | 4.0.0（1.20.1 Forge） | [CF 项目 1254350](https://www.curseforge.com/minecraft/mc-mods/tacz-addons-daffas-arsenal) | 枪械 / 配件 | **形态 / 版本判定（暂定，未真机复测）**。证据为 CF 评论转述（反馈人 Minuso01，2026-12-26）；Minuso01 仅答复 MC 版本 1.12.2，**Forge 版本、模组版本、`logs/latest.log`、截图、Issue 链接均未提供**，待补充环境信息后复测确认。判定依据：包仅支持 **1.20.1 / 1.21.1**、无 1.12.2 构建；为独立 Forge/NeoForge **mod JAR**（放 `mods/` 内嵌注册），本端只扫描 `tacz/` 下目录或 `.zip`，不加载 mods 内 jar；模型 / 动画 / 脚本为新版 TACZ 链路，1.12.2 本端无法加载。 | — | 2026-12-26 | Minuso01（转述，未真机复测） |

> 内容类型可选：枪械、配件、弹药、近战、投掷物、消耗品、展示块。

## 待测清单（⚪ 未验证）

> 以下条目均为 **未实测**，不代表兼容或不兼容。下载页标注的游戏版本 / 形态（zip / 目录 / jar）以下载文件为准；实测后按 [记录规范](#记录规范) 更新状态、版本、日期与日志片段。

### A. Zip / 目录枪包（本端可扫描，主力兼容测试）

| 状态 | 枪包 | 作者 | 包版本 | 来源 | 内容类型 | 已知问题 / 备注 | 模组版本 | 验证日期 | 测试人 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 🟡 | EMX-Arms Gunpack | — | 1.1.5（`[Tacz1.1.5+]EMX-Arms GunsPack ver1.1.5.zip.zip`） | [CF](https://www.curseforge.com/minecraft/customization/tacz-emx-arms-gunpack) | 科幻电磁枪械 | **真机实测**：禁用 OptiFine 后模型 / 贴图 / 动画正常。**已知缺口**：① 装 OptiFine HD U G5 时第一人称整枪隐形（见[已知限制](#已知限制)）；② 部分材料引用 1.12.2 不存在物品（netherite/amethyst/copper 等），对应枪 / 配件 / 弹药配方被禁用；③ 部分动作音效缺失（包内文件缺 + OpenAL 编码不兼容 + 脚本音效 namespace 丢失）；④ 耗弹是否正常待复测确认。历史复测：付丧神类瞄具镜片（#514）。 | 0.9.1-Beta | 2026-12-27 | wssessapple-ux |
| ⚪ | [TACZ] Perseus Gun Pack | aaanjuinami | — | [CF](https://www.curseforge.com/minecraft/mc-addons/tacz-perseus-gun-pack) | 游戏改编枪械 | 多枪型模型/贴图/配件挂载；创造栏侧栏包名是否解析（#516） | — | — | — |
| ⚪ | Suffuse GunSmoke | — | — | [CF](https://www.curseforge.com/minecraft/customization/suffuse-gunsmoke) | 现实经典枪械 | 基础步枪/手枪全链路；卡壳/换弹脚本是否生效 | — | — | — |
| ⚪ | The Division Gunpack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-the-division-gunpack) | 现代战术枪械 | 配件槽位/变体/适配器；瞄具倍率切换 | — | — | — |
| ⚪ | Modern Warfare Gun Pack | TheWindowsGuy | — | [CF](https://www.curseforge.com/minecraft/mc-addons/mw-gun-pack-for-tacz) | CoD 现代战争枪械 | glTF/OBJ 模型分组贴图；第三人称动作贴合度 | — | — | — |
| ⚪ | Cold War Guns | — | — | [CF](https://www.curseforge.com/minecraft/customization/coldwarguns) | 冷战枪械 | 栓动/半自动弹道与命中；配件兼容 | — | — | — |
| ⚪ | Enlisted Gunpack WW2 | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-enlisted-gunpack) | 二战枪械 | 泵动/栓动 shell-by-shell 脚本；缺依赖 Endless Ammo 时的降级表现 | — | — | — |
| ⚪ | ARIPS Content Expansion | astrallin | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-arips-pack-by-astrallin) | 原创枪械 / 配件 | 索引/显示 ID 对齐；独占配件替换（exclusive_attachments） | — | — | — |
| ⚪ | World War 2 Gunpack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-world-war-2-gunpack) | 二战枪械 | — | — | — | — |
| ⚪ | Gunpowder Revolution: Great War | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-gunpowder-revolution-great-war-gunpack) | 一战枪械 | — | — | — | — |
| ⚪ | Chronicles of the Trenches | — | — | [CF](https://www.curseforge.com/minecraft/customization/the-chronicles-of-the-trenches-gunpack) | 一战枪械 | — | — | — | — |
| ⚪ | Fel's WW1 Gun Pack | — | — | [CF](https://www.curseforge.com/minecraft/mc-addons/fels-ww1-gun-pack) | 一战枪械 | — | — | — | — |
| ⚪ | Classics Reborn | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-classics-reborn) | 经典重制枪械 | 部分功能需 TaCZ:Arcana | — | — | — |
| ⚪ | Halo Gun Pack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-halo-gun-pack) | 科幻枪械 | — | — | — | — |
| ⚪ | Halo Weapon Pack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-halo-weapon-pack-for-tacz) | 科幻枪械 | — | — | — | — |
| ⚪ | Apocalypse Gun Pack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-apocalypse-gun-pack) | BF1/V 枪械 / 近战 | 近战锤依赖 LesRaisins | — | — | — |
| ⚪ | Charge into Battle: Reboot | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-charge-into-battle-reboot-pack) | 现代/虚构枪械 / 近战 | 近战武器依赖 LesRaisins | — | — | — |
| ⚪ | CoD Warzone Gunpack | — | — | [CF](https://www.curseforge.com/minecraft/customization/tacz-call-of-duty-warzone-gunpack) | 战区枪械 | 依赖 TaCZ:Arcana | — | — | — |

### B. Jar 型对照组（独立 mod JAR，预期形态不兼容）

> 这类包为独立 mod JAR、放 `mods/` 内嵌注册；本端只扫描 `tacz/` 下目录或 `.zip`，与已登记的 Daffa's Arsenal 同类。实测只需确认是否整包跳过、是否进 `mods/`。

| 状态 | 枪包 | 作者 | 包版本 | 来源 | 内容类型 | 已知问题 / 备注 | 模组版本 | 验证日期 | 测试人 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ⚪ | Maxstuff | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/maxstuff) | 混合枪械 | 需 Endless Ammo | — | — | — |
| ⚪ | Weapons and Tactics | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/tacz-weapons-and-tactics-mod) | 警用 / SWAT 枪械 | — | — | — | — |
| ⚪ | Elite X Quality Guns | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/elite-x-quality-guns) | 现代军用枪械 | 需 Tacz Mesh Loader | — | — | — |
| ⚪ | Expanded Arsenal | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/tacz-expanded-gun-mod) | 一战至今枪械 | 需 Endless Ammo | — | — | — |
| ⚪ | Fallout Gunpack | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/tacz-fallout-gunpack) | 辐射 4 枪械 | — | — | — | — |
| ⚪ | Fibers' Guns Pack | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/fibers-guns-pack-for-tacz) | CoD 枪械 | — | — | — | — |
| ⚪ | LesRaisins Append Pack（绿葡萄） | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-guns-lesraisins-append-pack) | 现代混合枪械 / 近战 | 已停更 | — | — | — |
| ⚪ | Gucci & Vuitton Attachments | — | — | [CF](https://www.curseforge.com/minecraft/mc-mods/tacz-gucci-vuitton-attachments) | 纯配件 | — | — | — | — |

### C. 1.12.2 移植生态对照

| 状态 | 项目 | 作者 | 包版本 | 来源 | 内容类型 | 已知问题 / 备注 | 模组版本 | 验证日期 | 测试人 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ⚪ | Timeless and Classics Zero Legacy | Noxus | tacz-2.2.4 | [CF](https://www.curseforge.com/minecraft/mc-mods/timeless-and-classics-zero-legacy) | 1.12.2 移植（内嵌枪包） | 对照 1.12.2 移植基线可跑性；形态为 mod JAR | — | — | — |
| ⚪ | TACZ-Legacy-Next | zsjs | 0.1.4.1 | [CF](https://www.curseforge.com/minecraft/mc-mods/tacz-legacy-next) | 1.12.2 移植对照 | 另一款 1.12.2 移植，作格式对照 | — | — | — |

## 记录规范

新增一行或更新状态前，按以下步骤实测并留痕：

1. 把包放入游戏目录 `tacz/`（目录或 `.zip` 均可），启动游戏后用 `/tacz pack list` 确认是否被扫描加载。
2. 逐类检查：模型 / 贴图 / 音效 / 配件挂载 / 弹道与命中 / 第三人称动作 / 展示块。
3. 每条真机实测结论附 `logs/latest.log` 相关片段、问题现象截图，以及对应 Issue 链接；并填全模组版本、验证日期、测试人、包来源。
4. **证据不足不得填格**：缺少 Forge 版本、模组版本、日志、截图或 Issue 时，状态保持 ⚪ 或备注"暂定"，不得仅凭转述/下载页标注填 🔴/🟡/✅。转述他人反馈须在测试人列注明"转述，未真机复测"。
5. 形态 / 版本判定类结论（未真机复测）须在备注写明判定依据（包形态、目标 MC/Forge 版本、模型动画链路）与缺失的环境信息，真机复测后再升级状态。
6. 问题修复后需**重新实测**再更新状态；不要仅凭代码改动推断兼容结果。

## 已知限制

- **OptiFine 环境冲突（高优先，待兼容修复）**：在 OptiFine HD U G5 下，第一人称枪械模型可能**整枪不显示**（模型 / 贴图 / 动画均已加载、渲染链路也已执行）。1.12.2 老整合包与老玩家 OptiFine 装机率压倒性，此问题表现为"一装 OptiFine 就看不见枪"，影响面是全部启用 OptiFine 的用户；相比之下，个别包配方材料缺失仅影响该包少数合成。故兼容修复**排在配方材料映射补齐、音频编码收尾之前**。技术上优先排查第一人称手持链路固定管线 GL client state 开合是否配对（如法线数组 `GL_NORMAL_ARRAY`、光照 / 材质状态开关），属状态管理问题，排查成本未必高，不先预设为 OptiFine 内部机制冲突。临时规避为禁用 OptiFine。
- 上游 1.20+ 格式中本端尚未消费的字段、模型 / 动画体系，见 [枪包制作者指南 §9 已知限制与未消费字段](./GUNPACK_AUTHORING.md#9-已知限制与未消费字段)。
- 1.12.2 不存在的物品（1.16+ netherite/amethyst、1.17+ copper 等）无法作为配方材料；引用这类物品的枪 / 配件 / 弹药配方会被整条禁用，需枪包作者改用 1.12.2 可用材料。
- 本矩阵只记录**加载与运行兼容**，不评价枪包内容本身的平衡性、美术质量或玩法设计。

## 反馈与补充

- 枪包兼容问题：用 [Bug 反馈模板](../.github/ISSUE_TEMPLATE/bug_report.md) 提交，附上包来源、环境与日志。
- 安装、配置、使用类求助：请到 Discussions 讨论区。
- 希望某个包进入本表：在 Discussions 提供包来源链接与实测环境信息，复测通过后收录。
