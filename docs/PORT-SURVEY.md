# 1.21.1 移植调查：原 mod 里哪些能直接搬、哪些不能

> **2026-11-29 更新（重要）**：目标整合包确定为 **BeLoong 1.3.2-fix**，其依赖是
> **MG 3.2.1 / L2Library 3.0.8 / NeoForge 21.1.219**，不是本文写作时的 3.1.44 / 3.0.9。
> 3.2.1 把 2.7.6 那批改动并回了 1.21.1 线（`GolemInvManager`、`ChargeHelper`、
> `GolemPartConfig.templates`、五参 `GolemMenuControl.addSlot` 全部存在），所以：
> - 本文 §4（C 档：装备界面/披风）与 §5.1 里"3.1.44 缺 xxx"的结论**对 3.2.1 不再成立**；
> - 已按 1.20.1 原样恢复 `DragonGolemMenuControl` / `DragonGolemOverlayControl` /
>   `DragonGolemScreenControl` / `DragonArmorItem` / `DragonArmorLayer` / `DragonCapeLayer` / JEI 插件；
> - 仍然成立的部分：1.21 物品组件（`ItemAttributeModifiers`）、`ResourceLocation` 工厂、
>   `PathType`、`PathConfig` 的单个 `Pos` 路线、`SimplePacketBase`/`PayloadContext`、数据目录单数化。
> 最近一次整包编译（56/56 文件）见 `README.md` 的"移植进度"。
>
> 调查对象：**1.20.1 分支 `v0.6`（HEAD `5f073e4`，已适配 MG 2.7.6）的 `src/main`**，共 **56 个 Java 文件 / 16,279 行**，
> 外加 85 个资源/数据文件。
> 本文写作时的目标基线：**1.21.1 / NeoForge 21.1.242 / Modular Golems 3.1.44 / l2library 3.0.9**。
>
> 方法：源码侧逐文件读 + 目标依赖 jar 的**字节码核对**（`javap`），不是靠版本公告猜。
> 目标 jar 已下载到 `build/_inspect/`（`build/` 已被 `.gitignore` 忽略）。
> 复现命令见文末附录。

---

## 0. 结论速览

**一句话**：这套代码是"**一个 MG 的 `GolemType` + 自己写的一整套飞行/战斗 AI + 一套自己的渲染**"，
其中 **AI 与几何（约 7.5k 行 / 46%）可以近乎原样搬**；**注册、实体、配置、物品（约 8.3k 行 / 51%）是机械改**；
**真正不能搬的只有 5 个文件（431 行 / 2.6%），但它们恰好是装备界面和网络——功能上最扎眼的两块**。

| 档 | 含义 | 文件 | 行数 | 占比 |
|---|---|---|---:|---:|
| **A** | 复制过去，至多改 import / 包名 | 24 | 7,525 | 46.2% |
| **B** | 逻辑 1:1，但每个文件要改几处到几十处 API（签名/类型/常量） | 27 | 8,323 | 51.1% |
| **C** | 接口或数据来源被上游换掉，**不能逐行搬**，要重新设计 | 5 | 431 | 2.6% |

**三个真正会挡路的点**（其余都是体力活）：

1. **装备界面/槽位模型**：MG 3.x 把 `GolemInvManager`（含 `View.getBannerSlot()` / `getSkinSlot()` / `getRouteSlot()`）
   **整个包删了**，槽位改由 `EquipmentsMenu` 内部管、 curios 管饰品；`addSlot(...)` 的五参重载也没了。
   → 七格界面（四甲 + 旗帜/皮肤/手册）要重设。
2. **网络通道**：Forge 的 `SimpleChannel` 整条不存在了；`SimplePacketBase.handle` 的签名从
   `Supplier<NetworkEvent.Context>` 变成 `IPayloadContext`，注册改成 `StreamCodec` + `PacketHandler`。
3. **物品属性**：1.21 物品 NBT 没了（数据组件），`AttributeModifier` 的 id 从 `UUID` 变 `ResourceLocation`，
   MG 的 `GolemEquipmentItem` 构造函数改成收 `Consumer<ItemAttributeModifiers.Builder>`。
   → 龙甲那 12 件要重写属性注册（约 20 行）。

**三个"白送"的好消息**：

1. **MG 的骨架没变**：`GolemType`、`IGolemPart`、`GolemSlot`、`GolemPart`、`GolemHolder`、
   `AbstractGolemEntity`、`SweepGolemEntity`、`AbstractGolemRenderer`、`IGolemModel`、`GolemModelPath`
   在 3.1.44 里**类都在、方法名基本一致**（逐条核对见 §5.1）。
2. **数据包那条链没变**：`ConfigTypeEntry` / `BaseConfig` / `ConfigCollect` / `CollectType` 原样存在
   （搬到 l2core），`data/<ns>/modulargolems_config/**` 目录名没变。
3. **1.21.1 的渲染还是旧 API**：`EntityRenderer`/`RenderLayer` 的
   `render(PoseStack, MultiBufferSource, int, T, float×6)` 签名没变（`EntityRenderState` 是 **1.21.2** 才换的），
   所以模型（1069 + 500 行）、渲染器、护甲层、披风层的几何部分可以整套搬。

### 0.1 可以直接搬的（按功能，不用重新设计）

- 整套飞行/寻路/战斗 AI：7 个 goal（其中 `DragonPatrolGoal` 的路线来源要小改）+ `DragonFlightAssist` + `DragonPathFollower` + `DragonCavePosition` + `DragonBreathAnimation`；
- 龙模型、护甲模型、渲染器、护甲层、火球渲染器（几何与绘制流程）；
- `GolemType` / `GolemPartType` / 五个部件物品 / 成品 / 创造栏的**形状**；
- 数据包身体主题表（`DragonBodyConfig` / `DragonBodyEntry`）与 `modulargolems_config/**` 目录；
- 三个 mixin（注入目标都还在）；
- 全部配置项的**内容与默认值**（只是 `ForgeConfigSpec` 换壳成 `ModConfigSpec`）。

### 0.2 不能直接搬的（必须重做/重新设计）

1. **七格装备界面**：槽位 API、存储模型、布局 comp 名与坐标全变（§4.1–4.3）。
2. **旗帜披风**：`GolemInvManager`（banner/skin/route 槽）整包删除，3.x 的旗帜改走头部装备槽（§4.4）。
3. **网络通道**：`SimpleChannel` 整套不存在（§4.5）。
4. **龙甲属性**：`ImmutableMultimap` → `ItemAttributeModifiers`，`UUID` → `ResourceLocation`（§3.2）。
5. **巡逻路线**：`getRouteSlot()` 删除，`PathRecordCard.Pos` 变成"维度 + 坐标表"（§3.7）。
6. **装配台胚料映射**：`GolemPartConfig.templates` 消失（§5.1）。
7. **属性上限修复**：`Attributes.MAX_HEALTH` 变 `Holder<Attribute>`，反射判据失效（§3.1）。
8. **全部数据文件**：`recipes→recipe`、`advancements→advancement`、`tags/items→tags/item`、
   配方 `result.item→result.id`（§6）。
9. **元数据**：`mods.toml`→`neoforge.mods.toml`、`mixinConfigs`→`[[mixins]]`、`pack_format` 15→34（§6）。

---

## 1. 版本与依赖对照

| | 1.20.1（源） | 1.21.1（目标） |
|---|---|---|
| 加载器 | Forge 47.4.20 | NeoForge 21.1.242 |
| Java | 17 | 21 |
| Modular Golems | 2.7.6（`mods.toml` 要求 `[2.7.6,)`） | 3.1.44 |
| l2library | 2.5.3 | 3.0.9（拆出 **l2core 3.0.9**） |
| l2serial | 1.2.2 | 3.1.2（由 l2library jarjar） |
| l2damagetracker | 0.3.7 | 3.0.5（由 MG jarjar） |
| Registrate | MC1.20-1.3.11 | MC1.21-1.3.0+67（由 l2library jarjar） |
| 其它 | l2tabs / l2screentracker / l2itemselector / l2modularblock / mob_weapon_api | l2tabs / l2menustacker / l2itemselector / l2modularblocks / mob_weapon_api 3.0.21 |
| JEI | 15.20.0.130（`compileOnly`） | 19.x（`compileOnly`） |

> 注意：1.21.1 分支的 `libs/` 目前是空的，README 说的四个 jar 一个都没放。
> 这次调查下载的 3.1.44 / 3.0.9 就在 `build/_inspect/`，可以直接复制进 `libs/`。

### 1.1 上游版本线：2.x = 1.20.1，3.x = 1.21.1（**1.21.1 当前落后一代**）

MG 是双线并行发布的，两条线各自维护，互不同步：

| 日期 | 1.20.1 线 | 1.21.1 线 |
|---|---|---|
| 2024-09-25 | — | **3.0.1+3**（1.21.1 首发） |
| 2026-08-21 | — | 3.1.43 |
| **2026-10-20** | **2.7.5** | **3.1.44**（同日成对发布） |
| **2026-11-19（今天）** | **2.7.6**（装备界面重做、简易工作台、坐骑技能激活…） | **还没有对应版本** |

也就是说：**3.1.44 = 2.7.5 那一代**，不是 2.7.6 那一代。
我们 1.20.1 源码（v0.6）已经踩在 2.7.6 上，但 1.21.1 目前能拿到的最高只有 3.1.44，
所以这次移植的目标 API 实际上是"**2.7.6 的源码 → 2.7.5 代的接口**"，方向是倒着对的。

> 影响：
> 1. 2.7.6 的"装备界面 overhaul / 简易工作台 / 兼容材料技能 overhaul"在 1.21.1 里**没有对应实现**，
>    这部分要么等 3.1.45（出来后要再适配一次），要么先不搬；
> 2. 龙用到的那些 2.7.x 接口（`GolemMenuControl.addSlot` 五参、`GolemInvManager.View.getBannerSlot`、
>    `GolemPartConfig.templates`、`updateAttributes(ArrayList<IUpgradeItem>, …)`）在 **2.7.5 和 2.7.6 里是同一套**，
>    所以"3.1.44 上没有"这个结论不受 2.7.5→2.7.6 影响；
> 3. 建议把"装备界面/披风/工作台"这三块**排到 3.1.45 之后**，或先按 3.1.44 的旧模型做一版可用的。

---

## 2. A 档：可以近乎原样搬（24 个文件 / 7,525 行）

这批文件的共同点：**只用"稳定的原版 API + 自己的数学"**，不碰 Forge 事件、不碰注册、不碰 MG 的槽位/菜单。

| 文件 | 行数 | 为什么能搬 | 搬过去要动的 |
|---|---:|---|---|
| `DragonFlightAssist` | 826 | 纯飞行控制/避障/脱困数学，只读世界方块与自身速度 | 无（最多 import） |
| `DragonRangedGoal` | 914 | 龙息锥/龙弹的判定与粒子，`Goal` + `Projectile` | 无 |
| `DragonDiveGoal` | 681 | 俯冲状态机 | 无 |
| `DragonPathFollower` | 631 | 自己驱动 `PathFinder`（`PathNavigationRegion` / `Node` / `Path`） | 编译确认 `Path`/`Node` 签名 |
| `DragonSonicGoal` | 426 | 音爆射线 + `MGDamageTypes` | 无（`MGDamageTypes` 还在） |
| `DragonIdleGoal` / `DragonRiderSkillGoal` / `DragonRiderControl` | 394 / 387 / 322 | 悬停、骑手技能、驾驶输入 | 无 |
| `DragonFollowTeleportGoal` | 221 | `PathConfig` + `GolemModes` | 无 |
| `DragonCavePosition` / `DragonBreathAnimation` | 193 / 130 | 洞穴空间采样 / 吐息动画 | 无 |
| `DragonGolemModel` / `DragonArmorModel` | 1069 / 500 | 纯几何（`EntityModel`/`ModelPart`/`LayerDefinition`） | 各 1 处 `new ResourceLocation` |
| `DragonGolemRenderer` / `DragonArmorLayer` / `DragonGolemFireballRenderer` | 75 / 116 / 75 | `AbstractGolemRenderer` 构造签名没变 | 1 处 RL |
| `DragonArmorMaterial` | 71 | 纯数值枚举 | 1 处 RL |
| `DragonGolemType` / `DragonGolemPartType` | 56 / 151 | `GolemType` / `IGolemPart` 方法签名逐条一致 | 无 |
| `DragonTargetSource` / `DragonDebug` | 46 / 44 | 自己的接口/开关 | 无 |
| 3 个 mixin（`GolemMaterialConfig` / `GolemCheckRide` / `RideUpgrade`） | 101 / 49 / 47 | **注入目标在 3.1.44 里都还在**（见 §5.1） | `mixins.json` 的 `JAVA_17`→`JAVA_21` |

> A 档里唯一需要当心的是 `DragonPathFollower` 与 `DragonFlyingNavigation`：
> 1.20.5 把 `BlockPathTypes` 改名 `PathType`，`PathNavigation` 的受保护字段也值得复核（见 §8）。

---

## 3. B 档：逻辑照搬，API 机械替换（27 个文件 / 8,323 行）

按"改什么"分组，方便按组批量处理。

### 3.1 入口 / 事件 / 配置（6 个文件）

| 文件 | 要改的点 |
|---|---|
| `Dragon_golems` | `FMLJavaModLoadingContext.get().getModEventBus()` → 构造函数注入 `(IEventBus, ModContainer)`；`ModLoadingContext` → `container.registerConfig(...)` |
| `DragonGolemConfig`（741 行） | `ForgeConfigSpec`→`ModConfigSpec`（53 处引用）；`ModConfig.Type.COMMON` 包名变；`configure()` 仍返回 `Pair` |
| `DragonAttributeFix` | `Attributes.MAX_HEALTH` 现在是 `Holder<Attribute>`，`instanceof RangedAttribute` **永远 false**，必须先 `.value()`；`ModConfigEvent`/`FMLCommonSetupEvent` 换包；`@Mod.EventBusSubscriber` 换注解 |
| `DragonGolemEquipHandler` / `DragonRideHandler` / `DragonCommandWandHandler` / `DragonRetrieveHandler` | `@Mod.EventBusSubscriber(bus=FORGE)` → `@EventBusSubscriber(bus=Bus.GAME)`；`PlayerInteractEvent` 换到 `net.neoforged.neoforge.event...` |
| `ModCreativeTabs` / `ModCreativeTabInjection` | `RegistryObject`→`DeferredHolder`；`BuildCreativeModeTabContentsEvent` 换包；5 处 `new ResourceLocation` |

### 3.2 注册 / 物品 / 装备（5 个文件）

| 文件 | 要改的点 |
|---|---|
| `DragonGolemItems`（207 行） | Registrate 1.3 的 `item/entity/generic` 调用形状没变；但 `GolemHolder` 构造参数变成 `Val<? extends GolemType>`，`TYPE` 要用 `Val.Registrate` 包一层；`generic(GolemTypes.TYPES, ...)` 现在传 `RegistryInstance`（字段类型变了，调用形状不变） |
| `DragonArmorItem` | `ImmutableMultimap.Builder<Attribute, AttributeModifier>` → `ItemAttributeModifiers.Builder`；`AttributeModifier(uuid,name,amount,op)` → `AttributeModifier(ResourceLocation, amount, op)`；`GolemEquipmentItem` 第 4 参改收 `Consumer<ItemAttributeModifiers.Builder>` |
| `DragonGolemPartEntity`（186 行） | `net.minecraftforge.entity.PartEntity` → `net.neoforged.neoforge.entity.PartEntity`；`defineSynchedData()` → `defineSynchedData(SynchedEntityData.Builder)` |
| `DragonGolemFireball` | `AbstractHurtingProjectile` 的 `xPower/yPower/zPower` 字段在 1.20.5+ 已换成 `acceleration`（Vec3）一族，**这一处要按 1.21.1 源码改写**（见 §8） |
| `DragonGolemsJeiPlugin` | JEI 19 的 `IRecipeRegistration.addItemStackInfo(...)` 仍在；1 处 RL |

### 3.3 实体（1 个文件，但占 1/4 代码量）

`DragonGolemEntity`（4,226 行）逻辑几乎全留，需要逐点替换：

| 位置 | 1.20.1 | 1.21.1 |
|---|---|---|
| 同步数据 | `defineSynchedData()` | `defineSynchedData(SynchedEntityData.Builder)` |
| 属性 | `ForgeMod.ENTITY_REACH.get()` | `NeoForgeMod.ENTITY_REACH`（已是 `Holder`，不要再 `.get()`） |
| 属性注册 | `.add(GolemTypes.GOLEM_SIZE.get(), 5.0)` | `SimpleEntry` 已实现 `Holder`，可直接传；`ForgeMod` 那条同理 |
| 属性遍历 | `ForgeRegistries.ATTRIBUTES` | `BuiltInRegistries.ATTRIBUTE` |
| 属性修改器 | `new AttributeModifier(UUID, name, amount, op)` + `getModifier(UUID)` | `new AttributeModifier(ResourceLocation, amount, op)` + `getModifier(ResourceLocation)`（水晶护盾 2 处） |
| 药水 | `BuiltInRegistries.MOB_EFFECT.get(id)` → `new MobEffectInstance(effect, ...)` | 需要 `Holder<MobEffect>`（`wrapAsHolder` / `getHolder`） |
| 子箱 | `PartEntity` 包名 | `net.neoforged.neoforge.entity.PartEntity` |
| 注册表取值 | `GolemTypes.MODIFIERS.get().getValue(id)`（1 处） | `.get(id)`（NeoForge 的 `IForgeRegistry` 没了，`Registry` 只有 `get`） |
| 资源位置 | 3 处 `new ResourceLocation` | `ResourceLocation.fromNamespaceAndPath` |
| MG 重算属性 | `updateAttributes(ArrayList<GolemMaterial>, ArrayList<IUpgradeItem>, UUID)` | `updateAttributes(ArrayList<GolemMaterial>, **GolemUpgrade**, UUID)`；要取升级列表用 `upgrade.upgradeItems()` |

> 这 4,226 行里唯一"要动脑"的是 `updateAttributes` 的第三个参数（`IUpgradeItem` 列表 → `GolemUpgrade`）
> 和菜单相关的几段（本文件里没有直接调 `getBannerSlot`，所以只是签名）。

### 3.4 客户端输入 / HUD / 渲染注册（5 个文件）

| 文件 | 要改的点 |
|---|---|
| `DragonRiderKeys`（359 行） | `RegisterKeyMappingsEvent` / `KeyConflictContext` 换包；`TickEvent.ClientTickEvent`（带 `phase`）→ NeoForge 21 的 `ClientTickEvent.Post` |
| `DragonRideManual` | `RenderGuiEvent.Post` 换包；`TickEvent` 同上；`@Mod.EventBusSubscriber` 换注解 |
| `DragonArmorClient` | `EntityRenderersEvent.RegisterLayerDefinitions` 换包；注解换 |
| `DragonRetrieveHandler` 的射线 | `RayTraceUtil` 在 3.0.9 里签名一致，直接用 |
| `DragonCrystalHeal` | 属性修改器 UUID→RL（同上）；`EndCrystal` 本身没变 |

### 3.5 网络（4 个文件，通道部分见 §4.5）

`DragonSkillPacket` / `DragonRideInputPacket` / `DragonFreeFlightPacket` 的**字段与读写逻辑全留**，
只改 `handle(...)` 签名和注册方式；`DragonNetwork` 属于 C 档（通道改写）。

### 3.6 数据包配置（2 个文件）

| 文件 | 要改的点 |
|---|---|
| `DragonBodyConfig` | `dev.xkmc.l2library.serial.config.*` → `dev.xkmc.l2core.serial.config.*`（4 个 import） |
| `DragonBodyEntry` | `@SerialClass` / `@SerialClass.SerialField` → `dev.xkmc.l2serial.serialization.marker.SerialClass` + **顶级** `SerialField`（6 处） |

### 3.7 巡逻（1 个文件）

`DragonPatrolGoal`（242 行）：`dragon.getRouteSlot()` **在 3.1.44 里不存在**（2.x 的 `GolemInvManager.View` 才有），
而且路线数据结构也换了：
- 2.x：`PathConfig.getPath(golem)` → `List<Pos>`，`Pos = (level, BlockPos)`（**一个点**）；
- 3.1.44：`PathConfig.getPath(golem)` → **单个 `Pos`**，`Pos = (level, ArrayList<BlockPos>)`（**整条路线**）。
→ 缓存与遍历逻辑要按新结构改写（约 30 行），其余飞行逻辑照旧。

---

## 4. C 档：不能逐行搬（5 个文件 / 431 行）

这 5 个文件行数不多，但都是"界面/联网"这种**牵一发动全身**的地方。

### 4.1 `DragonGolemMenuControl`（93 行）——装备界面

| 1.20.1 依赖 | 3.1.44 现状 |
|---|---|
| `SweepGolemMenuControl.addSlot(name, Supplier<ItemWrapper>, boolean, Predicate, int)` | **没有这个重载**。3.x 只有 `EquipmentsMenu.addSlot(String, Predicate)` / `addSlot(String, BiPredicate<Integer,ItemStack>)`，存储由菜单内部按布局名解析 |
| `golem.getBannerSlot() / getSkinSlot() / getRouteSlot()` | 定义在 2.x 的 `GolemInvManager.View`（default 方法）；3.1.44 **整个 `GolemInvManager` 类不存在** |
| 七格：`head/chest/legs/feet` + `left_shoulder/left_hand/arrow_1` | 布局文件从 `l2library_config/menu_layout/` 搬到 **`l2core/menu_layout/`**，坐标也变了（`head` 80→89，`arrow_1` → `arrow`） |
| `getSlotDefinition()` 返回 `EquipmentsMenu.DOG_SLOTS` | 仍存在但已废弃，3.x 的 Metal/Dog 实现都不再读它 |

**建议做法**：`fillMenu()` 改成 `super.fillMenu()` + 逐个 `menu.addSlot(名, 谓词)`；
四件龙甲继续占 `head/chest/legs/feet`；旗帜/皮肤/手册改成 **curios**（`curios:golem_skin` / `golem_route` 槽在
3.1.44 的数据里存在，见 `data/modulargolems/curios/slots/`），
用 `data/dragon_golems/curios/entities/dragon_golem.json` 声明这条龙支持这些槽，
界面另走 MG 的 curios 菜单或自己画——**这一步是设计决策，不是移植**。

### 4.2 `DragonGolemScreenControl`（63 行）——界面绘制

`MenuLayoutConfig.ScreenRenderer.draw(graphics, slot, tex, dx, dy)` 签名没变，
但 comp 名与坐标变了（`arrow_1` 不存在了），且 `menu.isSlotEmpty(slot)` 在 l2core 3.0.9 里查不到。
→ 跟 4.1 一起重画。

### 4.3 `DragonGolemOverlayControl`（61 行）——悬浮查看的装备图标

`GolemEquipmentTooltip.renderSlot(...)` 还在，但它读的是 `getBannerSlot()/getSkinSlot()/getRouteSlot()`。
→ 数据源换成 curios/新槽位后重写这 3 行。

### 4.4 `DragonCapeLayer`（150 行）——旗帜披风

1.20.1 从 `dragon.getBannerSlot()` 取旗帜；3.1.44 的 `GolemBannerLayer` **改成读头部装备槽**
（`getItemBySlot(EquipmentSlot.HEAD)`）并用 `ItemInHandRenderer` 画。
→ 龙的头部槽已经被头甲占用，**"旗帜当披风"这条数据链整个没了**。
要么给龙单独开一个 curios 槽放旗帜，要么放弃披风（或改成读 curios）。
渲染本身（`BannerRenderer.renderPatterns` + 模型锚点）可以留。

### 4.5 `DragonNetwork`（64 行）——网络通道

`NetworkRegistry.newSimpleChannel` + `messageBuilder` 在 NeoForge 21.1 里**不存在**。
两条路：
- **A（推荐，改动最小）**：继续用 l2serial 的 `PacketHandler`（3.1.2 版），
  每个包提供 `StreamCodec<RegistryFriendlyByteBuf, T>`，`handle(IPayloadContext)`；
- **B**：直接上 NeoForge 的 `PayloadRegistrar` + `CustomPacketPayload`（要自己写 `Type`/`StreamCodec`）。

三个包本身（字段、`write` 逻辑）几乎不用改，只改 `handle` 的壳。

---

## 5. 目标库 API 差异（"能不能搬"的根）

### 5.1 Modular Golems 2.x（源 2.7.6）→ 3.1.44（已用 javap 逐条核对）

**还在、签名没变**（这些决定了 A 档成立）：

`GolemType`（构造 `(EntityEntry, Supplier<P[]>, P, Supplier<ModelProvider>)`、`menuControl`、`overlayControl`、`getMenuIcon`、`getUpgradeSlots`）、
`IGolemPart`（4 个方法）、`GolemSlot`（5 个值）、`ModelProvider`、
`GolemMenuControl` / `GolemScreenControl` / `GolemOverlayControl` 的抽象方法、
`GolemPart(Properties, Supplier<GolemType>, P, int)`、`GolemPart.getMaterial/setMaterial`、
`GolemHolder.withUniformMaterial`、`GolemMaterialConfig.mayApply/getCraftIngredient/getAllMaterials`、
`AbstractGolemEntity`（`getMaterials/getModifiers/getModifiersExtended/canWandModify/hurt/aiStep/registerGoals/getWrapperOfHand`...）、
`SweepGolemEntity`（`performRangedDamage/performDamageTarget/canSweep`）、
`AbstractGolemRenderer`（构造 `(Context, M, float, Supplier<P[]>)`）、`IGolemModel`、`GolemModelPath`、
`GolemModes.ROUTE`、`PathConfig.getPath(golem)`、`MGTagGen.CURIO_SKIN/CURIO_PATH/SPECIAL_CRAFT/GOLEM_FRIENDLY`、
`ConfigTypeEntry`/`BaseConfig`（继承关系变了，方法没变）。

**变了（B 档的成因）**：

| 项 | 2.7.x | 3.1.44 |
|---|---|---|
| 属性重算 | `updateAttributes(..., ArrayList<IUpgradeItem>, UUID)` | `updateAttributes(..., GolemUpgrade, UUID)` |
| `GolemHolder` 构造 | `(Properties, RegistryEntry<GolemType>)` | `(Properties, Val<? extends GolemType>)` |
| 装备物品构造 | `(Properties, EquipmentSlot, Supplier<EntityType>, Consumer<ImmutableMultimap.Builder>)` | `(..., Consumer<ItemAttributeModifiers.Builder>)` |
| 菜单加槽 | `GolemMenuControl.addSlot(name, supplier, shift, predicate[, priority])` | **没有**；只有 `EquipmentsMenu.addSlot(name, predicate)` |
| 额外槽 | `GolemInvManager.View`（`getBannerSlot` / `getSkinSlot` / `getRouteSlot` / `registerExtraSlot` …） | **整个 `content.entity.impl` 包不存在**，改 curios + 布局内部槽位 |
| 布局目录 | `data/<ns>/l2library_config/menu_layout/` | `data/<ns>/l2core/menu_layout/` |
| 布局坐标 | `head(80,17)`、`arrow_1(98,53)` | `head(89,17)`、`arrow(107,53)` |
| 旗帜 | `getBannerSlot()` 独立槽 | 头部装备槽 + `GolemBannerLayer` |

**消失了（C 档的成因）**：

- `dev.xkmc.modulargolems.content.entity.impl.GolemInvManager` 及其 `View` 接口
  （2.7.5 / 2.7.6 都有；`getBannerSlot` / `getSkinSlot` / `getRouteSlot` 是它的 **default 方法**，
  所以不在 `AbstractGolemEntity` 的 javap 里——这也解释了为什么之前"看类签名以为没有"）；
- `GolemPartConfig.templates` / `getTemplate`（1.20.1 的 `parts/dragon.json` 里有这一段，3.1.44 只认 `filters`/`magnifiers`）；
- `content.modifier.special.ChargeHelper`（龙直接 import 了它）。

> `ChargeHelper`：龙在 `DragonDiveGoal` 里用到冲锋辅助。3.1.44 里同包还有 `EarthquakeHelper`、
> `SonicAttackGoal`、`BaseRangedAttackGoal`，但 `ChargeHelper` 没了——要么改用 `EarthquakeHelper`，
> 要么把那段冲锋数学搬进龙自己的类（它本来也不复杂）。

### 5.2 l2library 2.5.3 → 3.0.9 + l2core（包整体搬家）

| 1.20.1 | 1.21.1 |
|---|---|
| `dev.xkmc.l2library.base.L2Registrate` | `dev.xkmc.l2core.init.reg.registrate.L2Registrate` |
| `dev.xkmc.l2library.base.menu.base.MenuLayoutConfig` | `dev.xkmc.l2core.base.menu.base.MenuLayoutConfig` |
| `dev.xkmc.l2library.serial.config.{ConfigTypeEntry, BaseConfig, ConfigCollect, CollectType}` | `dev.xkmc.l2core.serial.config.*` |
| `dev.xkmc.l2serial.serialization.SerialClass` | `dev.xkmc.l2serial.serialization.marker.SerialClass` |
| `@SerialClass.SerialField` | 顶级注解 `dev.xkmc.l2serial.serialization.marker.SerialField` |
| `SimplePacketBase.handle(Supplier<NetworkEvent.Context>)` | `handle(IPayloadContext)` |
| `SimpleChannel` | `dev.xkmc.l2serial.network.PacketHandler`（`StreamCodec` 注册） |
| `dev.xkmc.l2library.util.raytrace.RayTraceUtil` | **不变**（还在原地） |
| `dev.xkmc.l2damagetracker.contents.attack.*` | **不变**（包名/签名一致，`createSource(ServerLevel, ...)` 仍可用） |

### 5.3 NeoForge 21.1（除包名外的实质变化）

| 主题 | 1.20.1 | 1.21.1 |
|---|---|---|
| 入口 | `FMLJavaModLoadingContext.get().getModEventBus()` | `@Mod` 构造函数注入 `IEventBus` + `ModContainer` |
| 事件订阅注解 | `@Mod.EventBusSubscriber(bus = Bus.FORGE/MOD)` | `@EventBusSubscriber(bus = Bus.GAME/MOD)` |
| 配置 | `ForgeConfigSpec` + `ModLoadingContext.registerConfig` | `ModConfigSpec` + `container.registerConfig` |
| 注册表 | `ForgeRegistries` / `IForgeRegistry.getValue` | `BuiltInRegistries` / `Registry.get` |
| 网络 | `SimpleChannel` | `PayloadRegistrar` 或 l2 的 `PacketHandler` |
| 多方块 | `net.minecraftforge.entity.PartEntity` | `net.neoforged.neoforge.entity.PartEntity` |
| Tick 事件 | `TickEvent.ClientTickEvent`（`phase`） | `ClientTickEvent.Pre/Post` |
| 近战/交互事件 | `net.minecraftforge.event.*` | `net.neoforged.neoforge.event.*` |
| 客户端注解 | `net.minecraftforge.api.distmarker.*` | `net.neoforged.api.distmarker.*` |

### 5.4 Minecraft 1.20.1 → 1.21.1（会咬人的那些）

| 主题 | 变化 | 影响本仓库 |
|---|---|---|
| `ResourceLocation` | 构造函数私有化，改 `fromNamespaceAndPath` / `parse` | 19 处（集中创造栏 5、龙甲 4、实体 3） |
| 物品 NBT | 删除，改 **数据组件** | 龙甲属性、旗帜图案、成品数据（MG 内部已处理） |
| `AttributeModifier` | id `UUID` → `ResourceLocation` | 龙甲 + 水晶护盾 |
| 属性注册 | `Attribute` 常量变 `Holder<Attribute>` | `createAttributes`、`ForgeMod.ENTITY_REACH` |
| `SynchedEntityData` | `defineSynchedData(Builder)` | 实体 + 子箱 |
| 药水 | `MobEffectInstance(Holder<MobEffect>, ...)` | 龙息附带效果 |
| `BlockPathTypes` | 改名 `PathType` | 飞行寻路 2 个文件 |
| 数据目录 | `recipes→recipe`、`advancements→advancement`、`tags/items→tags/item` 等 | 全部数据文件 |
| 配方结果 | `{"item": ...}` → `{"id": ..., "count": ...}` | 21 条配方（其中 5 条切石）全部要改 |
| `pack_format` | 15 → 34（资源包；数据包 48） | `pack.mcmeta` |

---

## 6. 资源与数据包改动清单（不需要改代码就能做）

| 1.20.1 路径 | 1.21.1 |
|---|---|
| `data/dragon_golems/recipes/**`（21 个） | `data/dragon_golems/recipe/**` |
| `data/dragon_golems/advancements/**`（2 个） | `data/dragon_golems/advancement/**` |
| `data/modulargolems/tags/items/**`（4 个） | `tags/item/**` |
| `data/modulargolems/tags/entity_types/**` | `tags/entity_type/**` |
| `data/minecraft/tags/damage_type/**` | 不变 |
| `data/dragon_golems/curios/entities/dragon_golem.json` | 路径不变；但槽位语义改为 curios（见 4.1） |
| `data/dragon_golems/modulargolems_config/**` | 不变；但 `parts/dragon.json` 的 `"templates"` 段在 3.1.44 里不再被读取 |
| 所有 `result: {"item": ...}` | `result: {"id": ..., "count": n}` |
| 切石 `result: {"item": ...}` | `result: {"id": ..., "count": 1}` |
| `pack.mcmeta` `pack_format: 15` | `34`（1.21.1 的资源包格式；数据包格式是 48，NeoForge 对 mod 自带 pack 不严格校验） |
| `META-INF/mods.toml` + `mixinConfigs=` | `META-INF/neoforge.mods.toml` + `[[mixins]] config="..."` |
| `dragon_golems.mixins.json` `compatibilityLevel: JAVA_17` | `JAVA_21` |

> 资源侧（模型 JSON、贴图、lang）**基本零改动**：物品模型仍是 `parent/textures`（`item_model` 是 1.21.4 的事），
> lang 键（`golem_part.dragon_golem.*`、`itemGroup.dragon_golems`）也没变。

---

## 7. 建议的移植顺序（对 README 那 7 步的修订）

README 的顺序大方向对，但有几处会因为上面的 C 档卡住，建议改成：

0. **依赖与垫片**：把 4 个 jar 放进 `libs/`、打开 `build.gradle` 的 `compileOnly`、
   `neoforge.mods.toml` 声明 MG/L2 依赖与 mixin；先写一个 `DragonIds`/`Compat` 小工具
   （`id()`、`rl()` 包装）——所有文件都要用。
1. **骨架能启动**（现在这步已具备）。
2. **A 档先搬一批"零依赖"的**：`DragonFlightAssist`、`DragonCavePosition`、`DragonBreathAnimation`、
   三个 mixin。这批可以脱离实体单独编译通过，用来验证工具链。
3. **注册与物品**（B）：`DragonGolemType`/`DragonGolemPartType` → `DragonGolemItems` →
   `ModCreativeTabs`/`ModCreativeTabInjection`。此时能拿到物品、能进创造栏。
4. **实体 + 子箱 + 渲染**（B+A）：`DragonGolemEntity` → `DragonGolemPartEntity` →
   `DragonGolemModel`/`Renderer`/`ArmorModel`/`ArmorLayer`。此时能放出来、能看见、能打。
5. **AI**（A）：7 个 goal + `DragonPathFollower`/`DragonFlyingNavigation`/`DragonFlyNodeEvaluator`。
6. **骑乘与网络**（B+C）：`DragonRiderKeys`/`DragonRideManual`/`RiderControl` +
   三个包 + `DragonNetwork`（先选 l2 `PacketHandler` 路线）。
7. **装备界面与龙甲**（C）：`DragonGolemMenuControl`/`ScreenControl`/`OverlayControl`/`CapeLayer` +
   `DragonArmorItem` + curios 数据。**这块单独排期**，别和实体混在一起。
8. **数据包/配方/成就/JEI/配置**：最后收尾，因为配方格式与目录名要一次性扫。

> 一句话：**先搬"不依赖 MG 槽位"的一切**（A 档 + 实体/渲染），
> 把 C 档（界面/联网/披风）当成三个独立的小项目，不要指望"顺手搬过去"。

---

## 8. 待编译/进游戏确认的 6 个点（我无法在当前离线环境验证）

1. `AbstractHurtingProjectile` 在 1.21.1 的字段名（`xPower` 是否已变 `acceleration`）——
   影响 `DragonGolemFireball` 的 4 行。
2. `PathNavigation` 的受保护字段 `timeLastRecompute` / `hasDelayedRecomputation` / `maxDistanceToWaypoint`
   在 1.21.1 是否同名——影响 `DragonFlyingNavigation.recomputePath()`。
3. `Path` / `Node` 的 `getNextNode` / `getNode` / `getNodeCount` 是否仍返回同名——
   影响 `DragonPathFollower`（631 行）。
4. `BannerRenderer.renderPatterns` 与 `BannerBlockEntity.getItemPatterns` 在 1.21.1 的签名
   （数据组件化后可能改成收 `ItemStack` 的 `DataComponents.BANNER_PATTERNS`）。
5. `GolemPartConfig.templates` 消失后，3.1.44 的装配台"胚料槽"从哪儿取——
   如果它改成读配方，`parts/dragon.json` 的那段可以直接删；否则要补注册。
6. `EquipmentsMenu` 在 3.1.44 里如何给"布局名 → 存储"配对（决定 4.1 的改法）。

---

## 9. 附录：证据与复现

```powershell
# 1) 目标依赖（本次已下载到 build/_inspect/）
$env:JAVA_HOME='D:\Java\zulu21.42.19-ca-jdk21.0.7-win_x64'
cd 'D:\编程文件\Asillycat's mod\1.21.1\dragon_golems\build\_inspect'
#    modulargolems-3.1.44.jar / l2library-3.0.9.jar（Modrinth）
#    jarjar 内：l2core-3.0.9+1.jar / l2serial-3.1.2.jar / l2damagetracker-3.0.5.jar / Registrate-MC1.21-1.3.0+67.jar

# 2) 逐类核对签名
& "$env:JAVA_HOME\bin\javap.exe" -p -classpath modulargolems-3.1.44.jar `
  dev.xkmc.modulargolems.content.core.GolemType `
  dev.xkmc.modulargolems.content.entity.common.AbstractGolemEntity `
  dev.xkmc.modulargolems.content.item.golem.GolemPart

# 3) 核对 l2 包搬家
& "$env:JAVA_HOME\bin\jar.exe" tf META-INF/jarjar/l2core-3.0.9+1.jar | Select-String "serial/config|menu/base|registrate"

# 4) 核对数据目录是否单数化
& "$env:JAVA_HOME\bin\jar.exe" tf modulargolems-3.1.44.jar | Select-String "^data/modulargolems/(recipe|advancement|l2core)/"
```

已核对的项目（摘要）：

| 检查 | 结果 |
|---|---|
| MG 3.1.44 里 1.20.1 代码 import 的 48 个 MG 类 | 47 个存在；**`ChargeHelper` 缺失** |
| 三个 mixin 的注入目标 | `GolemMaterialConfig.mayApply` / `MetalGolemEntity.checkRide` / `HumanoidGolemEntity.checkRide` / `RideUpgrade.fitsOn` **全部还在** |
| `GolemType` / `IGolemPart` / `GolemSlot` 方法签名 | 完全一致 |
| `updateAttributes` / `GolemHolder` 构造 / `GolemEquipmentItem` 构造 | **已变**（见 §5.1） |
| `getBannerSlot` / `getSkinSlot` / `getRouteSlot` | 2.x 定义在 `GolemInvManager.View`（default 方法）；3.1.44 **整个 `GolemInvManager` 不存在** |
| `GolemPartConfig` 字段 | 只有 `filters` / `magnifiers`，**无 `templates`** |
| l2core 里 `ConfigTypeEntry` / `BaseConfig` / `MenuLayoutConfig` / `L2Registrate` | 全部存在（换包） |
| l2serial 的 `SimplePacketBase.handle` | 参数已变 `IPayloadContext` |
| `PathRecordCard.Pos` | 变成 `(level, ArrayList<BlockPos>)` 记录 |
| MG 数据目录 | `recipe/`、`advancement/`、`l2core/menu_layout/`、`modulargolems_config/` 均为 1.21.1 形态 |
