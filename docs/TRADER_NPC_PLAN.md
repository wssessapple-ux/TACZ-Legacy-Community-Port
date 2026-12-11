# 军需官高阶交易商 NPC 落地拆分方案

> 状态：**M1（实体注册+召唤）/ M2（交易链路）/ M3（清单数据化）已落地**，路线 A 起步；编译通过、全量测试 432 例 0 失败，**尚未提交推送**。摸底日期 2026-12-11。
> 定位：独立的被动人形交易商，作为**高阶装备交易入口**；不卖图纸（图纸解锁体系已取消）。
> 对照口径：本地仓 `E:\vip\TACZ-Legacy`；参考 fork `E:\cpu\TACZ-Legacy-Next-master`（仅对照，非上游）。真上游 `MCModderAnchor/TACZ`。
> 实体定名：**军需官**（内部实体 ID `quartermaster`）；落地类名 `EntityQuartermaster` / `QuartermasterSpawnEggItem`。

---

## 一、目标与边界

### 要做什么
- 新增一个可右键交互的人形 NPC，打开交易界面。
- 交易分两档：**基础档**收食物 / 铁料 / 皮革 / 药品等物资，卖出基础枪 / 弹药 / 配件；**高阶档**收绿宝石，卖出热成像等高阶装备。
- 价格写死，不随人气 / 交易次数浮动。
- 独立实体，**不改造**现有枪手怪（`EntityGunMob`）。

### 明确不做（本期边界）
- 不卖图纸、不做图纸解锁前置（图纸体系已整体取消）。
- 不做量产工业链、电力体系、强制剧情。
- MVP 不做据点自然生成、不做对话树、不做任务链。
- 高阶装备（热成像等）若本身尚未实装，交易清单先挂当前可售物，预留接入位。

---

## 二、现状与可复用基建（已核对本地代码）

### 现状
- 全仓搜 `Trader / Merchant / Negotiator / 交易商 / 交涉 / Villager`：**无交易商实体、交易容器、交易 GUI、交易配方**。
- 现有实体：子弹、靶车、民用/军用无人机、FPV 无人机、榴弹、枪手怪；**没有一个可交互人形 NPC**。

### 可直接复用的链路

| 环节 | 现有实现 | 路径 | 新 NPC 接入点 |
| --- | --- | --- | --- |
| 实体注册总线 | `EntityRegisterer`（`RegistryEvent.Register<EntityEntry>`） | `common/registry/EntityRegisterer.kt` | 无需改，新 Entry 进 `LegacyEntities.registerAll` |
| 实体 Entry 定义 | `LegacyEntities`，EntityEntryBuilder，当前 id 0–5 | `common/entity/LegacyEntities.kt` | 新实体占 **id 6** |
| 实体样例 | `EntityGunMob : EntityMob` | `common/entity/EntityGunMob.kt` | 基类与 NBT / 出生流程参考 |
| 刷怪蛋样例 | `GunMobSpawnEggItem`（不继承 `ItemMonsterPlacer`，`onItemUse` 构造实体 + `spawnEntity`） | `common/item/GunMobSpawnEggItem.kt` | 直接仿写 |
| 物品注册 | `LegacyItems`，`.named(id, CreativeTab)` + `allItems` 列表 | `common/item/LegacyItems.kt` | 加刷怪蛋条目 |
| 实体渲染注册 | `ClientProxy` 中 `RenderingRegistry.registerEntityRenderingHandler` | `client/ClientProxy.kt:112-133` | 加新实体渲染器 |
| 实体渲染样例 | `RenderGunMob` | `client/renderer/entity/RenderGunMob.kt` | 路线 B 自研人形时参考 |
| 服务端 GUI 分发 | `LegacyGuiHandler`（`IGuiHandler`） | `common/gui/LegacyGuiHandler.kt` | 路线 B 才接入；路线 A 走原版交易链路 |
| GUI id 分配 | `LegacyGuiIds` 0–3 | `common/gui/LegacyGuiIds.kt` | 路线 B 加 `TRADER = 4` |
| 容器样例 | `GunSmithTableContainer`（隐藏玩家背包 + 距离判定） | `common/inventory/GunSmithTableContainer.kt` | 路线 B 参考 |
| 客户端屏幕分发 | `ClientProxy.createClientGuiElement` 按 id 分发 | `client/ClientProxy.kt:211-219` | 路线 B 加分支 |
| 语言键风格 | `entity.tacz.<id>` / `entity.tacz.<id>.name`；刷怪蛋 `item.tacz.<id>_spawn_egg.name` | `resources/assets/tacz/lang/*.lang` | 新实体照此命名 |

### 注意：实体型 GUI 的引用传递
现有四个 GUI 都是方块，`createClientGuiElement` 只传 `BlockPos`。交易商是实体，路线 B 自研界面时，服务端 Container 需持有实体引用，或按坐标 + 世界在客户端找回实体；不能照搬方块 pos 直取 TileEntity 的写法。

---

## 三、技术路线对比

### 路线 A（推荐 MVP）：继承原版村民，复用原版交易链路
- 实体继承 `EntityVillager`（实现 `IMerchant`），交易列表用原版 `MerchantRecipeList` / `MerchantRecipe`。
- 右键交互、交易界面（`ContainerMerchant` / `GuiMerchant`）、槽位、货币扣减、配方校验全部复用原版。
- 渲染复用原版 `RenderVillager` + `ModelVillager`，皮肤可换村民材质。
- **要清掉的原版行为**：职业升级 / 补货涨价、村民繁殖、村民声音、村民 Ai 闲逛、交易后人气补价。

| 优点 | 缺点 |
| --- | --- |
| 交易界面、槽位、校验、扣货币现成，工作量最小 | 外观是村民模型，不是定制人形 |
| 不写自研 Container / Screen / 额外报文 | 原版村民行为残留需逐项关闭 |
| 可快速跑通「右键 → 选交易 → 扣货币 → 发装备」闭环 | 交易界面布局/文案受原版限制 |

### 路线 B（后续）：自研实体 + 自研界面
- 实体继承 `EntityCreature` / `EntityMob`；自研 Container + Screen（参照枪匠台）+ 自研渲染器（参照 `RenderGunMob`）。
- 交易清单、分页、tooltip、按钮全自控，外观与布局自由。

| 优点 | 缺点 |
| --- | --- |
| 外观 / 界面 / 交互完全可控 | 要自己写交易校验、扣货币、发装备、分页、tooltip、实体 GUI 引用传递 |
| 不受原版村民行为与界面限制 | 工作量明显更大，且需额外回归 |

**建议：M1–M2 走路线 A 先把闭环跑通；外观与界面打磨留到后续，确有必要再评估迁到路线 B。**

---

## 四、分阶段拆分

### M1 实体注册 + 召唤（不涉及交易）—— 已落地
1. 新建 `common/entity/EntityQuartermaster.kt`：实体类（路线 A 继承 `EntityVillager`）。
   - 被动、中立、不攻击；关闭繁殖 / 升级 / 闲逛 Ai。
   - NBT：预留交易清单 / 已购次数字段（MVP 可只存空壳）。
2. `LegacyEntities.kt` 加 `QUARTERMASTER` Entry（id 6，tracker 64 / 3 / true）。
3. 新建 `common/item/QuartermasterSpawnEggItem.kt`：仿写 `GunMobSpawnEggItem`，构造 `EntityQuartermaster` 并 `spawnEntity`。
4. `LegacyItems.kt` 注册刷怪蛋条目并加入 `allItems`。
5. `ClientProxy` 注册渲染器（路线 A 复用 `RenderVillager`；路线 B 用 `RenderTrader`）。
6. lang：实体名 + 刷怪蛋名（zh_cn / zh_tw / en_us / ja_jp / ko_kr 五语，对齐现有键数口径）。
7. 验收：刷怪蛋能召唤出实体，实体站立、不攻击、不繁殖，命名正确。

### M2 交易链路打通（路线 A）—— 已落地（内联占位配方）
1. 实体实现 `getRecipes()` 返回 `MerchantRecipeList`；构造若干占位 `MerchantRecipe`（买入物 / 卖出物 / 数量）。
2. 关闭原版交易补价 / 人气浮动：价格写死，配方不随交易次数变化。
3. 右键走原版村民交易界面打开；确认服务端 / 客户端交易一致性、关闭界面后实体不残留 customer 引用。
4. 验收：右键打开界面；买入物足够时可成交并拿到卖出物；货币不足时配方置灰；重复购买不涨价。

### M3 交易清单数据化 —— 已落地（解析器 + 实体接线 + 默认模板）
1. 新增交易清单读取器 `common/config/QuartermasterTradeRead.kt`：清单文件 `config/tacz/quartermaster_trades.json`；首次启动 / 缺失 / 损坏时回退内建默认清单并写回默认模板。
2. 清单结构：档位（`tier`，basic / premium，仅分组标记，原版界面不分区）、买入物（最多两类，对齐 `MerchantRecipe` buyItem / buyItem2）、卖出物、数量、`max_uses`（0 / 缺省=不限购，映射 9999）。
3. 卖出物按运行时注册表解析：`item` / `gun` / `ammo` / `attachment`；枪栈回填 fireMode / 弹药数 / 膛内弹；解析不到的条目跳过并 warn，不影响其余交易。买入物 MVP 仅支持 `item`，非物品类型的买入条目跳过并 warn。
4. 预留高阶装备接入位；未实装的高阶物因快照解析为空而自动不出现在清单。
5. 验收：改清单配置即可调整可售物与价格，不需要改实体代码；只在首次读取时加载一次，不做 reload 命令 / 热重载。

### M4 行为与外观打磨
1. 行为：固定站位 / 面向玩家、受击与击杀规则、掉落规则（待拍板）、是否可被推门 / 撞开。
2. 外观：路线 A 换村民皮肤；若决定做定制人形，评估路线 B 的模型 / 动画 / 渲染接入。
3. 音效：交易成交 / 拒绝反馈（可选，复用 `LegacySoundEvents`）。

### M5 生成方式（后期）
- MVP：仅刷怪蛋 + 命令召唤。
- 后续：据点常驻生成（按世界生成事件或据点结构）、自然刷新规则。

---

## 五、文件改动清单（路线 A 基线）

### 新建
| 文件 | 职责 |
| --- | --- |
| `common/entity/EntityQuartermaster.kt` | 交易商实体类，清原版村民行为，提供交易列表（路线 A 继承 `EntityVillager`） |
| `common/item/QuartermasterSpawnEggItem.kt` | 刷怪蛋，召唤实体 |
| `client/renderer/entity/RenderTrader.kt` | 仅路线 B 需要；路线 A 复用原版 `RenderVillager` |
| `common/config/QuartermasterTradeRead.kt` | M3 数据化清单解析（JSON 读取 / 注册表解析 / 默认模板写回） |

### 修改
| 文件 | 改动 |
| --- | --- |
| `common/entity/LegacyEntities.kt` | 加 `QUARTERMASTER` Entry（id 6）并注册 |
| `common/item/LegacyItems.kt` | 加刷怪蛋条目 + `allItems` |
| `client/ClientProxy.kt` | 注册实体渲染器（复用 `RenderVillager`） |
| `common/gui/LegacyGuiIds.kt` | 仅路线 B 加 `TRADER = 4` |
| `common/gui/LegacyGuiHandler.kt` | 仅路线 B 加服务端 Container 分支 |
| `resources/assets/tacz/lang/*.lang` | 实体名 / 刷怪蛋名 / 界面文案 |

---

## 六、交易模型

### 档位
- **基础档**：买入食物 / 铁料 / 皮革 / 药品等物资；卖出基础枪、弹药、常规配件。
- **高阶档**：买入绿宝石；卖出热成像等高阶装备。

### 配方结构（对齐原版 `MerchantRecipe` 能力）
- 买入物：最多两种（主货币 + 可选副材料）。
- 卖出物：单个物品栈（枪 / 弹药 / 配件 / 装备）。
- 价格写死；不限购或限购次数在清单配置里标。
- 卖出物 ID 经运行时注册表解析，避免硬编码 `ItemStack`。

### 禁用项
- 不卖图纸、不挂图纸解锁前置。
- 不做「击杀掉图纸 → 交易必得」这类旧口径链路。

---

## 七、已拍板口径（2026-12-11）

1. **技术路线**：✅ 同意 M1–M2 走路线 A（继承 `EntityVillager`，复用原版村民交易链路）；外观与界面打磨留后续，确有必要再评估迁路线 B。
2. **实体显示名**：✅ 定名「**军需官**」（zh_cn）/「軍需官」（zh_tw）；旧世界观头衔（前代军伍 / 哨兵 / 旧世遗民 / 旧时守军）已废弃，不再使用。
3. **交易清单**：✅ MVP 占位 4 条，不限购（`maxTradeUses=9999`），基础档收生存物资、高阶档收绿宝石：
   - 32 小麦 → 16 箭；
   - 8 铁锭 + 4 皮革 → 防弹背心；
   - 6 绿宝石 → 破片手雷；
   - 12 绿宝石 → 防弹背心。
   - 枪 / 模组弹药 / 配件待 M3 清单数据化后走运行时注册表解析，MVP 不挂需 NBT 的卖出物。
4. **生成方式**：✅ MVP 仅刷怪蛋 + 命令召唤；据点自然生成留后期（M5）。
5. **战斗属性**：✅ 做成**全伤害免疫**（override `isEntityInvulnerable` 返回 true，含枪击 / 近战 / 爆炸），交易商不会被打死；成年、不可繁殖（`createChild` 返回 null、关闭繁殖意愿）。
   - 注：当前实现为全伤害免疫，与最初「只免子弹」的口径有偏差；若后续要改成仅免子弹、允许近战击杀，需另做伤害源识别。
6. **外观**：✅ MVP 先用原版村民模型皮肤（复用 `RenderVillager`），本期不做定制人形。

---

## 八、风险与注意点

- **路线 A 行为残留**：村民繁殖、职业升级、补货涨价、村民声音、闲逛 Ai 若没关干净，会出现 NPC 乱跑、涨价、繁殖村民等穿帮；需逐项 override 并实测。
- **实体 GUI 引用**：路线 B 自研界面时，客户端按 pos 找回实体要处理实体卸载 / 跨维度 / 距离过远的兜底。
- **高阶装备依赖**：热成像等高阶物若未实装，清单接入位先留空，避免交易界面出现空卖出物。
- **多语言键数**：新增 lang 键要同步 zh_cn / zh_tw / en_us 等，避免其他语种出现裸键。
- **回归基线**：落地后跑 `compileKotlin compileJava` + 全量 `test`；打包交付用 `reobfJar` 成品包，不交 `-dev` / `-shadow-dev` 包。

---

## 九、验收清单

- [x] 刷怪蛋召唤实体，命名正确，实体被动不攻击、不繁殖、不闲逛。
- [x] 右键打开交易界面，交易闭环（扣货币 → 发卖出物）正常。
- [x] 货币不足配方置灰；成交后不涨价、不补价（MVP 内联写死配方，不限购）。
- [x] 清单可配置化调整可售物与价格（M3，`config/tacz/quartermaster_trades.json`）。
- [ ] 关闭界面后实体无 customer 残留；实体跨区块 / 卸载无崩溃（待真机实测）。
- [x] 编译通过；全量测试 0 失败（432 例）。
- [ ] 成品 reobf 包可在真实 MC / Cleanroom 加载（待真机实测）。
