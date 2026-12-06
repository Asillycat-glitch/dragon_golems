# 交接：Dragon Golems（巨龙傀儡）0.6-1.20.1

> 生成日期：2026-12-06
> 仓库：`D:\编程文件\Asillycat's mod\1.20.1\dragon_golems`
> 分支：`main`（远端 `origin` = `https://github.com/Asillycat-glitch/dragon_golems.git`）
> 当前远端 HEAD：`e2d3631`
> 整合包：`D:\我自己的包\.minecraft\versions\1.20.1-Forge_47.4.20`

---

## 一、当前版本 / 构建

| 项 | 值 |
|---|---|
| mod 版本 | `0.6`（`gradle.properties` 的 `mod_version`） |
| 产物名 | `dragon_golems-0.6-1.20.1.jar` |
| MC / Forge | 1.20.1 / 47.4.20 |
| 傀儡装配 | **2.7.6**（`libs/modulargolems-2.7.6.jar`，`mods.toml` 要求 `[2.7.6,)`） |
| l2library | 2.5.3 |

构建：

```bat
set JAVA_HOME=C:\Users\24404\.gradle\jdks\eclipse_adoptium-17-amd64-windows\jdk-17.0.19+10
gradlew.bat --offline build
```

产物：

```
build/libs/dragon_golems-0.6-1.20.1.jar
```

装进整合包：

```bat
copy build\libs\dragon_golems-0.6-1.20.1.jar ^
  "D:\我自己的包\.minecraft\versions\1.20.1-Forge_47.4.20\mods\"
```

> `build.gradle` 里 `version = "${mod_version}-${minecraft_version}"`，所以产物名自动带 `-1.20.1`，用于和仓库的 `1.21.1` 分支区分；`mods.toml` 里 mod 版本仍是 `0.6`。
>
> 开发环境 `runClient` 起不来（上游 l2library 的 mixin），目前只做**编译 + 打包**验证，实机行为需要进整合包测。

---

## 二、最近做了什么（按提交）

```
e2d3631 穿胸甲时乘客整体抬高 3 像素（坐到背刺上方）
a208ef6 座位改成 2 列 × 3 排：驾驶座 + 6 个傀儡炮台位
a236fce 傀儡乘客上限严格 3 个（后来被 a208ef6 的 6 座方案取代）
c60d5b7 修复背上有傀儡时 STAND 模式被解锁移动
083381f 骑乘座位整体上调 0.15 格（RIDER_SINK 0.85 -> 0.70）
bcc3fb1 构建产物名加 MC 版本后缀（0.6-1.20.1）
06021cc 补龙傀儡 .named 名字（修复自动名字显示原始翻译键）
b5b0296 万能手杖骑龙切模式：Shift 不再触发下降
553c460 骑龙时手持万能手杖禁止 Shift 下车
dddfbc5 README 整体重写（0.6 / 2.7.6）
5f073e4 v0.6：龙铠四件套、七格装备栏、披风/巡逻、2.7.6
```

---

## 三、座位 / 乘员（`DragonGolemEntity`）

### 布局

- **驾驶座 1 个**（index 0，玩家优先；没有玩家时第一个傀儡坐这里）；
- **傀儡炮台 6 个**（index 1..6），**2 列 × 3 排**；
- 合计 7 个位置：`MAX_GOLEM_PASSENGERS = 6`。

`positionRider` 的映射：

```java
// index 0：驾驶座，居中
// index 1..6：seat = index - 1
int row = seat / 2;          // 0..2
int col = seat % 2;          // 0 / 1
forwardPx = RIDER_FORWARD_PX - (row + 1) * RIDER_SEAT_SPACING_PX;
sidePx = (col == 0 ? -1 : 1) * RIDER_SEAT_SIDE_PX;
```

世界坐标：

```java
rightX = cos(yaw); rightZ = sin(yaw);
side = sidePx * PX * bodyScale();
x += forwardX * upForward[1] + rightX * side;
z += forwardZ * upForward[1] + rightZ * side;
```

### 当前参数（都在 `DragonGolemEntity` 顶部座位常量区）

| 常量 | 当前值 | 作用 |
|---|---|---|
| `RIDER_SURFACE_UP_PX` | `4.0` | 背脊表面（模型像素） |
| `RIDER_FORWARD_PX` | `6.0` | 驾驶座前后位置 |
| `RIDER_SINK` | `0.70` | 脚底陷进背里的世界格（按体型等比、封顶 1 倍） |
| `RIDER_PASSENGER_UP_PX` | `3.0` | 傀儡乘客比驾驶座再抬高 |
| `RIDER_SEAT_SPACING_PX` | `12.0` | 排距（模型像素） |
| `RIDER_SEAT_SIDE_PX` | `8.0` | 左右列离中线距离（模型像素） |
| `RIDER_CHEST_ARMOR_LIFT_PX` | `3.0` | 穿 CHEST 龙铠时所有乘客再抬高 |
| `MAX_GOLEM_PASSENGERS` | `6` | 傀儡乘客上限 |

调法：

- 想再高：`RIDER_SINK` 调小（0 = 站背面上），或 `RIDER_SURFACE_UP_PX` 调小；
- 想再低：反向；
- 两排太挤：`RIDER_SEAT_SIDE_PX` / `RIDER_SEAT_SPACING_PX` 调大；
- 胸甲抬得不够/太高：改 `RIDER_CHEST_ARMOR_LIFT_PX`；
- 座位锚点 / 胸甲判定：`hasChestArmor()` 检查 `getWrapperOfHand(EquipmentSlot.CHEST)` 非空。

### 移动闸门（重要，别再改回去）

`isMovable()` 现在：

```java
if (getControllingPassenger() != null) return true; // 只有玩家驾驶无条件放开
return super.isMovable();                            // STAND = false
```

- **傀儡乘客不再解锁 STAND 的移动**（之前 `hasDriverSeatOccupied()` 把傀儡也算成驾驶，导致背炮台时龙自己乱飞）；
- 攻击 goal 用 `canUseAttackGoals()`：

```java
return this.isMovable() || this.hasGolemPassenger();
```

`DragonDiveGoal` / `DragonRangedGoal` / `DragonSonicGoal` 的 `canUse` 已改用它。移动类 `DragonIdleGoal` / `DragonPatrolGoal` / `DragonFollowTeleportGoal` 仍吃 `isMovable()`。

---

## 四、其它已完成状态

### 龙铠（0.6）

- 四件 × 三档 = 12 个物品：`dragon_armor_<head|body|limbs|tail>_<iron|diamond|netherite>`
- 显示名：罗马/风行/蛮荒龙傀 · 头盔/胸甲/护腿/靴子（蛮荒靴子用「镣铐」）；
- 数值对齐本家大型傀儡甲三档（8/10/6/4、11/14/8/6、14/18/10/10；韧性 4/6/8；蛮荒击退 0.2）；
- 渲染：`DragonArmorModel` + `GolemModelPath`，甲片独立图集、跟随本体姿势、骑乘透明；
- 配方：有序，照本家大型傀儡甲形状（头 5 头盔 / 身 6 胸甲 / 四肢 4 护腿 / 尾 2 靴子 + 宝石 + `metal_golem_template`）；
- 堆叠上限 1；
- 甲片微调：`client/DragonArmorModel.java` 的 `PLATE_OFFSETS`：
  - `head1` z=6；
  - `head2..head6` z=4；
  - `Tail_shield1..12` z=-6；
  - `body2/body3`（双翼肩甲）0；
  - 四肢 `body4..body11` 默认 0（`body4` 曾 z=-2，可继续调）。

### 装备界面 / 披风 / 巡逻

- 七格：头 / 身 / 四肢 / 尾 + 旗帜 / 皮肤 / 巡逻手册；
- 手杖浮窗 2×4；
- 旗帜 → `DragonCapeLayer` 布料披风；
- ROUTE + 巡逻手册 → `DragonPatrolGoal` 自己飞、不依赖本家落地推进。

### 万能手杖骑龙

- `PlayerStopRidingMixin`：骑龙且主/副手为 `omnipotent_wand_*` 时 `wantsToStopRiding()` 返回 false；
- `dragon_golems.refmap.json` 把 `wantsToStopRiding` 映射到 `m_36342_`（正式版 SRG）；
- `DragonRiderKeys.readFlags` 在同样条件下忽略 `input.shiftKeyDown`，所以 Shift+滚轮切模式时龙不会往下扎；
- 想下车：先把主/副手切到别的物品。

### 自动名字

`lang` 里补了：

```json
"golem_type.dragon_golems.dragon_golem.named": "%s龙傀儡"
```

（英文 `%s Dragon Golem`）。本家 `AbstractGolemEntity.getName()` 在没有自定义名时会用 `GolemType.describeByMaterial(materials)`，键就是 `.named`。

---

## 五、尾巴（未完成 / 你正在手动调）

当前值（你手动改过的，两边一致）：

```java
// client/DragonGolemModel.java  poseNeckAndTail()
float ty = 20.0F;   // 尾巴根模型 y
float tz = 60.0F;

// dragon/DragonGolemEntity.java
private static final double TAIL_UP_PX = 20.0D;
```

**两个数必须一起改**，否则视觉和判定箱错位。

- 按当前公式，`ty` / `TAIL_UP_PX` **调大 = 尾巴降低**（`rotateAndLift` 里是 `- upPx*PX`）；如果实机方向相反，就一起调小；
- 尾甲高度在 `DragonArmorModel.PLATE_OFFSETS` 的 `Tail_shield*`：`{x, y, z}`，父骨局部 **+y 向下**；`z=-6` 是沿尾巴方向，不要当高度；
- 尾巴长度/起点：`TAIL_START_PX=60`、`TAIL_SEGMENTS`、`NECK_STEP=10`。

---

## 六、已知问题 / 下一步

1. **尾巴高度**：当前 20/20，按实机再决定；要默认值可以改成 14/14 或 16/16（数值越大越低）。
2. **龙铠甲片位置**：`PLATE_OFFSETS` 仍需按实机微调，尤其四肢（默认 0）和不同体型。
3. **远程 `*AttackGoal` 族**：默认被 `stripNativeGoals` 摘掉（`skills.nativeSkillGoals=false`）；要真正接到龙息/龙弹上，需要按 `mouthPosition()` + 体型缩放 + `dealSkillDamage` 改写。
4. **`golem_replace_part` 5 条配方**还没补，换件只能拆解重装。
5. **`runClient` 起不来**（上游 l2library mixin），只能靠整合包实机验证；详见 `docs/DEV-RUN.md`。
6. **1.21.1 分支**：仓库另有 `1.21.1` 分支（NeoForge 21.1.242 / MG 3.1.44 / L2Library 3.0.9 骨架）；本仓库的 `main` 是 1.20.1 线，产物带 `-1.20.1` 后缀。
7. **TinkersGolem（工匠傀儡）**：与本仓库无关的另一个项目。2026-11-18 dev 分支有两笔更新（`05eb5ac` 修史莱姆傀儡头盔槽 + 把 MG 依赖升到 2.7.5+5；`bfaeb93` 语言文件），但版本号仍是 `1.0.2`，GitHub 无 tag/release，Modrinth 最新仍是 1.0.2（2026-07-21）；模型问题还没处理。要改它需要单独 fork/build（见之前对话）。

---

## 七、关键文件地图

| 文件 | 作用 |
|---|---|
| `dragon/DragonGolemEntity.java` | 实体、座位、AI 闸门、技能伤害、骑乘输入 |
| `dragon/DragonGolemItems.java` | 注册（实体 / 部件 / 龙铠 / 创造栏） |
| `dragon/DragonArmorItem.java` / `DragonArmorMaterial.java` | 龙铠物品 / 三档数值 |
| `dragon/DragonGolemMenuControl.java` / `client/DragonGolemScreenControl.java` | 七格装备界面 |
| `dragon/DragonPatrolGoal.java` | 飞行巡逻 |
| `client/DragonArmorModel.java` | 龙铠网格 / 路径 / `PLATE_OFFSETS` |
| `client/DragonArmorLayer.java` | 龙铠渲染层 |
| `client/DragonCapeLayer.java` | 旗帜披风 |
| `client/DragonGolemModel.java` | 本体模型 / 尾巴 `ty` / 装甲姿势 |
| `mixin/PlayerStopRidingMixin.java` | 万能手杖 Shift 不下车 |
| `resources/dragon_golems.refmap.json` | `wantsToStopRiding` → `m_36342_` |
| `resources/data/dragon_golems/recipes/armor/` | 12 条龙铠配方 |
| `docs/CONFIG.md` / `MOUNT.md` / `RENDERING.md` / `MODEL.md` | 配置 / 骑乘 / 渲染 / 模型细节 |

---

## 八、Git 状态

- 工作区干净，`main` 已推送 `e2d3631`；
- `libs/` 和 `build/` 被 `.gitignore` 忽略，2.7.6 的 jar 不会进仓库；
- 远端网络偶尔 `Connection reset`，推不上去时重试 `git push origin main`；
- 标签：`v0.6` 指在 `5f073e4`（v0.6 初始提交）；之后这些修订都在 `main` 上，没有另打 tag。
