# Dragon Golems（巨龙傀儡）

给「傀儡装配」（Modular Golems）加的一条**龙形傀儡**：一个傀儡种类、五个部件、一个成品、一个胚料、
五个装材料的部位配置，外加自己的创造栏、七格装备界面、JEI 说明页与图标预览。
从 `golems_arsenal`（傀儡军械库）里拆出来单独维护 —— 武器 / 科技 / 铁魔法那些留在那边，这边一概没有。

> 注册 id 是 `dragon_golems`，显示名是 **Dragon Golems**。
> 早期这个 id 误拼成了 `dragom_golems`（漏了 `n`），现已修正；
> 旧存档与旧配置里引用 `dragom_golems:...` 的实体、配方与标签都会失效。

## 0.7 速览

- **傀儡炮击**（新升级 `dragon_golems:golem_cannon_upgrade`）：龙可以把背上的傀儡**丢出去当炮弹**，
  落点按发射高度 + 傀儡自己的攻击 / 血量 / 体型结算范围伤害；
  **代价是乘坐期间傀儡不再攻击**（乘员 = 弹药，不再是炮台）；
- 龙铠四件、七格装备界面、旗帜披风、飞行巡逻、技能升级挂载见下方 0.6 条目；
- **目标本家版本 2.7.6**（`mods.toml` 要求 ≥ 2.7.6）。

## 0.6 速览

- **龙铠四件**：罗马 / 风行 / 蛮荒龙傀 · 头盔 / 胸甲 / 护腿 / 尾甲（镣铐），
  数值对齐本家大型傀儡甲三档，四件可混材质；
- **七格装备界面**：头 / 身 / 四肢 / 尾 + 旗帜（披风）/ 皮肤 / 巡逻手册，手杖浮窗 2×4；
- **旗帜披风**：`BannerItem` 直接渲染成背脊上的布料披风，不再是"一根杆挑着一块板"；
- **飞行巡逻**：装上巡逻手册后，ROUTE 模式由 `DragonPatrolGoal` 接管，不再依赖本家的落地推进；
- **技能升级挂载**：伤害事件族、地震/跳劈族、**冲锋族**都接到俯冲/龙息/龙弹上，音波 goal 修复；
- **目标本家版本 2.7.6**（`mods.toml` 要求 ≥ 2.7.6）。

## 这条龙会干什么

**通常攻击行为：锥形龙息**（无冷却，一般都是使用龙息攻击）

- 判定是从嘴部往前的一条锥体，长度随体型放大（基准 24 格，泰坦体型约 45 格）。
- **同一次喷息里对同一个目标递减**：一轮 60 tick、每 10 tick 跳一次，越打越轻
  （默认第二跳 75%、第三跳 50%…下限 25%），所以单体总量从约 2.1 倍攻击力降到约 1.05 倍；
  龙弹 / 俯冲 / 音爆不受影响。开关与步长在 `config/l2_configs/dragon_golems-common.toml`。
- 粒子、伤害类型与附带效果由**身体部件**的材料决定：

| 身体材料 | 龙息表现 | 附带效果 |
|---|---|---|
| 普通（铁 / 金 / 铜 …） | 火焰 | 着火 3 秒 |
| 下界合金 | 灵魂火 | 着火 5 秒 + 凋零 |
| 幽匿 | 音波（原版 `sonic_boom` 伤害：穿护甲与附魔，但吃抗性药水） | 黑暗 + 虚弱 |

**其它攻击行为**（按可用性加权随机挑，不是固定循环）

- **俯冲**：拉升后俯冲掠过，接触盒随体型往下铺；独立 30 秒冷却。
- **龙弹**：吐一颗带残留云的火球；与音爆**共享 15 秒冷却**（谁先满足条件谁放）。
- **音爆**：线状穿透，沿途目标全中。**只有幽匿身体的龙有这一招** ——
  所以幽匿龙 = 音波龙，其它材料回到「俯冲 / 龙息 / 龙弹」三招。

**所有几何都跟着体型走**：判定箱、悬停高度、转向速率、漫游与归位距离、俯冲的起止高度与接触盒、
音爆光束长度、环绕半径、龙息锥长。极端情况如「泰坦升级」（+300% 体型）会导致龙模型不可见和
龙傀儡向后喷龙息/龙弹（MC 不渲染背后生物的那一块），可以使用渲染修复 mod。

**载客**：玩家用骑乘手杖上龙、驾驶它飞（空格上升 / 左 Ctrl 下降 / WASD / 鼠标定机头与俯仰，
R 冲锋 / G 龙息 / V 龙弹·音爆），背上另外还能驮最多 6 个傀儡当炮台（2 列 × 3 排）。
本家的「坐骑升级」现在**能装到龙身上**（装上 = 转成被动坐骑：AI 不索敌、不被 mob 盯，驾驶与骑手指令照常）。
乘客坐在**模型背脊表面**上（下沉量按体型等比、封顶在 1 倍那一档），泰坦体型也不会被埋进龙身体里。
细节见 [`docs/MOUNT.md`](docs/MOUNT.md) 与 [`docs/CONFIG.md`](docs/CONFIG.md)。

**和本家的接口**

- 和大型/犬型/人形傀儡一样，可以自由组合龙傀儡部件和安装升级；
  所有渲染类升级出问题都是特性（认真）。
- 本来设想是在「傀儡装配 - 傀儡」页补上「五个部件 × 每种材料」与「每种材料一条纯部件龙」，
  但会有其它未注册材料也拥有龙（无贴图、无法放置），因此作罢，全部放到了龙傀儡的创造栏。
- 置换/分解台与装备界面里那条悬浮 3D 预览会自动缩放，不会糊满界面（只是会显得有些小）。
- JEI 里有胚料、部件、成品与龙铠的说明页。

## 龙铠（0.6 新增）

四件，按**龙的身体部位**分，登记在本家的普通装备槽里（头 / 身 / 四肢 / 尾）：

| 龙铠 | 罗马（铁档） | 风行（钻石档） | 蛮荒（下界合金档） |
|---|---|---|---|
| 头盔（头） | 8 | 11 | 14 |
| 胸甲（身） | 10 | 14 | 18 |
| 护腿（四肢） | 6 | 8 | 10 |
| 靴子 / 镣铐（尾） | 4 | 6 | 10 |
| 韧性 | 4 | 6 | 8 |
| 击退抗性 | — | — | 0.2 |

- **数值**直接对齐本家大型傀儡甲的三档（roman_guard / wind_spirit / barbaric_vanguard）。
- **名称**跟着本家叫：罗马龙傀 / 风行龙傀 / 蛮荒龙傀；四件是 头盔 / 胸甲 / 护腿 / 靴子
  （蛮荒的靴子沿用本家译名「镣铐」）。注册名仍是 `dragon_armor_<部位>_<档位>`。
- **可混材质**：四件各算各的，不要求同一档；每件单独 512×512 图集，互不串图。
- **堆叠上限 1**（和本家大型傀儡甲一致）。

**配方**（有序，形状照本家大型傀儡甲的四种）：
龙头 5 个原版头盔、龙身 6 个原版胸甲、四肢 4 个原版护腿、龙尾 2 个原版靴子；
再加对应宝石（罗马红石 / 风行青金石 / 蛮荒石英）与本家的 `metal_golem_template`。
合计每套 17 件原版护甲 + 7 个宝石 + 4 个模板。

**渲染**：独立护甲层（`GolemModelPath` + `DragonArmorModel`），甲片叠在本体上、跟随头部/颈部/
尾巴/四肢/双翼的每帧姿势；本地玩家骑乘时甲片转为 0.15 透明度（本家防遮挡逻辑）。
模型带 `PLATE_OFFSETS` 微调表，头/颈/尾/四肢/双翼甲片可逐片调位置。

## 装备界面

七格，和本家装备页同一套布局：

```
头（头盔）        旗帜（披风）
身（胸甲）        皮肤
四肢（护腿）      巡逻手册
尾（靴子）
```

- 手杖右键打开的浮窗是 2 列 × 4 行（左列护甲、右列旗帜/皮肤/手册）；
- **旗帜**物品渲染成背脊上的布料披风（`DragonCapeLayer`），本地玩家骑乘或第一人称时自动隐藏；
- **巡逻手册**放进 `arrow_1` 并把模式切到 ROUTE，`DragonPatrolGoal` 会按路线飞，落地/入水不再是前提；
- 皮肤走本家的 `modulargolems:curio/skin` 标签，和大型/犬型一致。

## 依赖

| 依赖 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.20.1 | |
| Forge | 47.x（开发用 47.4.20） | |
| 傀儡装配 Modular Golems | ≥ 2.7.6 | **必装**，龙是它的一个 `GolemType` |
| l2library | ≥ 2.5.3 | `L2Registrate` 来自这里 |
| Registrate | MC1.20-1.3.11 | 编译期依赖，运行时由本家提供 |

## 安装

1. **Modular Golems ≥ 2.7.6** 和 **l2library ≥ 2.5.3**。
2. 把 `dragon_golems-<mod_version>-<MC版本>.jar`（如 `dragon_golems-0.7-1.20.1.jar`）丢进 `mods/`。
3. **不要和 `golems_arsenal` 一起装**：两边都注册了龙类型，会撞注册；
   0.6 起只维护本仓库这一条龙，旧整合包请只留一边。
4. 进一次游戏后会生成 `config/l2_configs/dragon_golems-common.toml`（和傀儡装配的配置同目录）：
   龙息递减、坐骑升级能否装龙、准星拾取半径、技能升级挂载点、属性上限修复都在这里，见下文「配置」。

## 构建

```
./gradlew build
```

产物在 `build/libs/dragon_golems-<mod_version>-<MC版本>.jar`
（如 `dragon_golems-0.7-1.20.1.jar`；仓库里的 1.21.1 分支用同名 mod 版本 + 自己的 MC 后缀）。

## 代码结构

```
src/main/java/a_silly_cat/dragon_golems/
  Dragon_golems.java              主类（@Mod）：MODID / id() / 初始化注册 / 配置注册
  init/ModCreativeTabs.java       自己的创造栏；另外往本家的傀儡页补物品
  compat/jei/                     JEI 说明页（JEI 不在也能正常玩）
  dragon/                         服务端与两端共用：实体 / 种类 / 部件枚举 / 装备栏 / AI / 全部注册
  dragon/DragonArmorItem.java     龙铠物品（数值、模型路径、贴图）
  dragon/DragonArmorMaterial.java 龙铠三档材料表（罗马/风行/蛮荒）
  dragon/DragonPatrolGoal.java    飞行巡逻
  dragon/DragonRetrieveHandler    回收手杖的"认子箱"瞄准辅助（Forge 事件，不改本家代码）
  content/config/                 TOML 配置（DragonGolemConfig）、内置属性修复（DragonAttributeFix）、
                                  数据包身体主题表（DragonBodyConfig）
  mixin/                          往本家类里补三个口子：材料表过滤 / 傀儡上龙 / 坐骑升级可装龙
  client/                         仅客户端：模型 / 渲染器 / 装备界面底图 / 悬浮图标 / 预览摆位
  client/DragonArmorModel.java    龙铠网格（导出的甲片 + 姿势同步 + PLATE_OFFSETS）
  client/DragonArmorLayer.java    龙铠渲染层（每件独立模型/贴图、骑乘透明）
  client/DragonCapeLayer.java     旗帜披风

src/main/resources/
  assets/dragon_golems/           物品模型、lang、龙的贴图、龙铠的三套 512 图集
  data/dragon_golems/             材料与部件配置、21 条配方
                                  （6 基础 + 12 龙铠 + 2 扩槽 + 1 装配）
  data/modulargolems/tags/        往本家的标签里追加（命名空间保持 modulargolems 不动）

docs/
  CONFIG.md                       ★ 配置项 + 龙息递减/坐骑升级/泰坦压乘客/选定与回收/属性上限/技能挂载点
  DEPENDENCIES.md                 依赖与各文件用到了什么
  JEI.md                          JEI 里哪些页是本家白送的、我们补了什么
  MODEL.md                        模型组 / 坐标换算 / 装甲渲染挂点 / PLATE_OFFSETS 调法
  MOUNT.md                        升级/坐骑/载客的反查结果：哪条升级被挡、龙最多载几个、怎么落地
  RENDERING.md                    界面与渲染代码地图：哪块画面归哪个文件管
  UNCLEAR.md                      当前代码事实下仍然模糊/可疑的边界
  DEV-RUN.md                      开发环境为什么跑不起来、run/mods 里那三个 jar 是干嘛的
```

## 配置

```
config/l2_configs/dragon_golems-common.toml
```

和傀儡装配、l2library 的配置**同一个目录**（本家就是这么放的）。可调项：

- 每个龙部件在铁砧/装配台上的材料消耗（默认 64，可设 9~64）；
- 龙息对同一目标的递减开关与步长；
- 坐骑升级能否装到龙上；
- 准星拾取半径；
- **技能升级挂载点**：
  - `skills.diveTriggersMelee`（默认开）：俯冲撞击触发本家「近战族」升级 ——
    地震/跳劈（`EarthquakeHelper`）与冲锋（`ChargeHelper`，静默只结算伤害和命中效果）；
  - `skills.nativeSkillGoals`（默认关）：是否保留本家/compat 的 `*AttackGoal` 远程技能；
- 属性超上限日志、以及**内置属性修复**（等价于 AttributeFix，只放宽最大生命，默认开 ——
  幽匿龙裸装 1000 血已经是原版 1024 上限的 97.7%）。

每一条的来龙去脉（含"为什么只放宽最大生命"）见 [`docs/CONFIG.md`](docs/CONFIG.md)。

## 尺寸与预览：几个旋钮各管一段

别混着调，细节都在 `docs/RENDERING.md`：

- **世界里的碰撞箱** → `dragon/DragonGolemItems` 的 `ENTITY`，现在 `.sized(2.6F, 2.2F)`。
- **看起来多大** → `client/DragonGolemModel` 的 `MODEL_SCALE`（现在 1.7），抬高量 `MODEL_LIFT`（1.36）
  按 0.8 的比例跟着改，就只是等比缩放、站位不变。
- **尺寸档位** → `dragon/DragonGolemEntity.createAttributes` 的 `GOLEM_SIZE`，现在 **5.0**。
  本家的 `getScale()` 是"当前值 / 默认值"的**倍率**，所以默认值本身不改变大小；
  基准取 5 只是让本家 `size_up` 的每级 +0.5 从"放大 50%"变成"放大 10%"。
  这条属性还会影响判定箱、台阶高度、重铸缩放，以及载客上限的计算（见 `docs/MOUNT.md`）。
- **各种图标与预览** → `client/DragonGolemModel` 顶部的 `PREVIEW_TARGET_PX`（五个部件的背包图标，
  按部件分档）、`HOLDER_TARGET_PX`（成品图标）、`GUI_PREVIEW_TARGET_BLOCKS`（本家界面里那条悬浮预览）。
- **乘客坐哪儿** → `dragon/DragonGolemEntity` 的三个常量：
  `RIDER_SURFACE_UP_PX`（背脊表面 = 躯干方块顶面，模型像素 4）、`RIDER_SINK`（陷进背里多深，
  **世界格**，按体型等比放大但**封顶在 1 倍体型那一档**）、`RIDER_FORWARD_PX`（沿机体前后，
  模型像素）。换算式与"为什么不能整段乘体型"见 [CONFIG.md](docs/CONFIG.md) 第四节。

## 更新日志

### 0.7（当前版本，2026-12-06）

- **傀儡炮击**（升级 `dragon_golems:golem_cannon_upgrade`，描述："傀儡可以将骑乘的傀儡丢出去炮击敌人"）：
  - 龙装上之后，按冷却（默认 4 秒）把背上一名傀儡**朝目标丢出去**；傀儡落地 / 砸到目标时
    炸一次范围伤害，伤害随**发射高度 + 傀儡自己的攻击 / 血量 / 体型**上涨；
  - **代价**：装上之后，乘坐期间的傀儡**不再攻击**（`GolemPassengerNoAttackMixin` +
    每 tick 清目标；这是刻意的取舍，不是 bug）；
  - 弹道用的是和原版 `v ← v×0.98 − 0.08` 同一套解，飞行中每 tick 写回速度，AI 抢不走；
  - 伤害走 `dealSkillDamage`，所以本家"靠伤害事件生效"的升级（药水 / 加成 / 穿甲 / 吸血…）照样吃；
  - 不误伤玩家 / 龙背上的其它乘客 / 同主人傀儡；
  - 配方：无序（空升级 + TNT + 铁块）；配置在 `[cannon]` 段（开关 / 冷却 / 射程 / 速度 / 提前量 / 倍率 / 是否缴械）。
  - ⚠ **未实机验证**：开发环境 `runClient` / `runServer` 都起不来（上游 l2library mixin），
    进整合包后请按 `docs/HANDOVER.md` 第七节逐条调。

### 0.6（2026-11-19）

- **龙铠**：四件（罗马 / 风行 / 蛮荒龙傀 · 头盔 / 胸甲 / 护腿 / 尾甲），数值对齐本家大型傀儡甲；
  独立护甲层（`GolemModelPath` + 每帧姿势同步 + 骑乘透明），四件混材质各显示各的；
  有序配方照本家大型傀儡甲的四种形状；`PLATE_OFFSETS` 可逐片调位置；堆叠上限 1。
- **装备界面七格**：头 / 身 / 四肢 / 尾 + 旗帜（披风）/ 皮肤 / 巡逻手册；手杖浮窗 2×4。
- **旗帜披风**、**飞行巡逻**（`DragonPatrolGoal`）。
- **技能升级挂载**：伤害事件族走 `dealSkillDamage`；俯冲触发地震/跳劈族；
  **俯冲也触发冲锋族**（静默：不播冲锋动作，只结算伤害与命中效果）；
  幽匿音波 goal 修复（不再被 20 tick 的 goal 清理误摘）。
- 死亡/受伤音效补上（兼容 ArcaneVortex 等对 `getDeathSound()` 做非空断言的模组）。
- **骑龙时手持万能手杖不会被 Shift 甩下**（`PlayerStopRidingMixin`）：这样在龙背上按
  Shift + 滚轮切 `omnipotent_wand_*` 模式时不会先下车；换到别的物品即可正常下车。
- **傀儡自动名字**补上 `golem_type.dragon_golems.dragon_golem.named`（`%s龙傀儡`），
  不再显示原始翻译键 / 缺材料前缀。
- **背上有傀儡不再解锁 STAND 的移动**：`isMovable()` 只看玩家驾驶；龙背炮台要开火走
  `canUseAttackGoals()`，所以"停止"模式下不会再自己乱飞。
- **目标本家版本 2.7.6**（`mods.toml` 要求 ≥ 2.7.6；`libs/` 已换成 2.7.6 的 jar）。

### 0.5（历史）

洞穴 / 水晶收尾版：洞穴幽灵流体免疫、边打边退、A* 预算、索敌过滤、龙息逐目标遮挡、
命令手杖右键锁定（创造模式交还本家）、水晶治疗光束与护盾、粒子 id 解析。

### 0.4（历史）

坐骑升级可装龙（`RideUpgradeMixin`）、座椅锚在背脊表面、拾取半径与回收瞄准辅助、
内置属性上限修复、技能伤害走真实伤害源、龙息递减、配置统一进 `l2_configs`。

## 还没做的

1. **换部件的 5 条 `golem_replace_part` 配方还没补**。目前换件只能拆解重装；
   金属/类人/犬型都有 `replace_body` 之类的配方，龙还没有。
2. **靠 goal 出手的远程技能默认还是摘掉的**（炽焰喷射 / 死光 / 音波炮…）：它们按"站在地上的
   傀儡"写（身体中心出手、固定射界、会顶掉无敌帧），想放回来开 `skills.nativeSkillGoals`；
   要真正接到龙息/龙弹上得逐个改造出手点。
3. **龙铠甲片位置还要按实机微调**：`PLATE_OFFSETS` 里头部/颈部/尾巴已有偏移，四肢默认 0；
   不同体型下可能需要再调。
4. **龙铠的数值/价格还会按实机调**：现在是"和大型傀儡甲同数值 + 17 件原版护甲/套"；
   飞行速度的平衡（要不要给穿甲减速）还没做。
5. **子碰撞箱与模型在竖直方向上未必完全对齐**（旧文里记的"整体偏高"）。没有可靠的理论值，
   只能开 F3 + B 实测；现在由拾取半径与回收手杖瞄准辅助兜住"点不中"的体感。
6. **本版本只做到编译 + 打包验证**：开发环境的 `runClient` 起不来（上游 l2library 的 mixin，
   见 [DEV-RUN.md](docs/DEV-RUN.md)），所以实机表现（尤其泰坦体型下的乘坐与交互）需要真机确认。

## 移植说明

从 `golems_arsenal` 拆出来时只做了命名空间替换，游戏逻辑一行没动：

| 原（golems_arsenal） | 现（dragon_golems） |
|---|---|
| 包名 `a_silly_cat.golems_arsenal` | `a_silly_cat.dragon_golems` |
| `Golems_arsenal.MODID` / `.id(...)` | `Dragon_golems.MODID` / `.id(...)` |
| `assets/golems_arsenal/...`、`data/golems_arsenal/...` | `assets/dragon_golems/...`、`data/dragon_golems/...` |
| json 里的 `golems_arsenal:xxx` | `dragon_golems:xxx` |
| `data/modulargolems/tags/...` 的命名空间 | **不变**，只换里面的物品/实体 id |
| 创造栏挂在 `golems_arsenal` 的标签页里 | 新建独立标签页 `itemGroup.dragon_golems` |

物品的注册名（`dragon_golem_head` 等）、材料 id（`iron` / `gold` / …）和贴图文件名都保持原样，
所以材料/配方/贴图那套对应关系不需要重新推一遍。

## 许可

MIT，见 [`LICENSE`](LICENSE)。
