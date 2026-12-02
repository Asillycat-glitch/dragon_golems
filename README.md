# Dragon Golems — 1.21.1 / NeoForge

这是 `dragon_golems` 的 **1.21.1 分支**，和 1.20.1 分支分开维护。  
当前已按 **BeLoong 1.3.2-fix 整合包**（NeoForge 21.1.219 / MG 3.2.1 / L2Library 3.0.8）完成**整包移植**：
56 个 Java 文件全部搬完并通过离线编译，含实体、AI、渲染、网络、龙甲与装备界面。

## 版本基线

| 组件 | 版本 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | **21.1.250**（测试包 `1.21.1-NeoForge_21.1.250`；BeLoong 包是 21.1.219） |
| Modular Golems | **3.2.1** |
| L2Library | **3.0.10**（测试包；jarjar：l2core 3.0.9+1、l2serial 3.1.2、l2damagetracker 3.0.8+3、Registrate 1.3.0+67） |
| curios / JEI | 9.6.1 / 19.64.0.455（测试包） |
| Java | 21 |
| Gradle | 9.2.1 |
| ModDevGradle | 2.0.141 |
| Parchment | 1.21.1 / 2024.11.17 |

> 本地离线编译用 `neoforge-21.1.242-merged.jar`（official 名）作 MC/NeoForge 基线；
> 目标运行时是 21.1.250，向前兼容。

> MG 3.2.1 = 1.21.1 线上并入 2.7.6 那批改动的版本（`GolemInvManager`、`ChargeHelper`、
> `GolemPartConfig.templates`、五参 `addSlot` 都回来了），所以 1.20.1 的装备界面/龙甲可以原样恢复。

## 本地依赖

从整合包的 `mods/` 复制到 `libs/`（`libs/` 不进仓库）：

```
libs/modulargolems-3.2.1.jar
libs/l2library-3.0.8.jar
libs/l2core-3.0.8+15.jar          # 从 L2Library 的 META-INF/jarjar 拆出
libs/l2serial-3.1.1.jar           # 同上
libs/l2damagetracker-3.0.5.jar    # 从 MG 的 META-INF/jarjar 拆出
libs/mob_weapon_api-3.0.22.jar    # 同上（MG 的公开签名里用到 ItemWrapper）
libs/l2tabs-3.0.6+8.jar / l2itemselector-3.1.6.jar / l2menustacker-3.0.10.jar / l2modularblocks-3.0.0+4.jar
libs/Registrate-MC1.21-1.3.0+67.jar
```

`build.gradle` 用 `implementation fileTree(dir: 'libs', include: ['*.jar'])` 整目录接入。

## 构建

> 本机直连 `maven.neoforged.net` 会被重置（代理 127.0.0.1:7890 对 curl 也不通），
> 所以 Gradle 构建跑不起来；用下面的「离线出包」脚本代替，产物是可直接进游戏的 jar。

### 离线出包（当前使用）

```powershell
# 编译 + 打包，产物 build/libs/dragon_golems-0.6.0.jar
powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\build-jar.ps1

# 编译 + 打包 + 复制进测试包
powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\build-jar.ps1 -Deploy
```

测试包：`D:\我自己的包\.minecraft\versions\1.21.1-NeoForge_21.1.250`
（NeoForge 21.1.250 / MG 3.2.1 / L2Library 3.0.10 / curios 9.6.1 / JEI 19.64）。

原理：NeoForge 1.20.5+ 运行时使用 Mojang official 名（已核对 MG 3.2.1 的字节码，
没有任何 `m_XXXXX_` 引用），所以 `javac` 的产物 + 资源 + 展开后的 `neoforge.mods.toml`
就是一个合法 mod jar，不需要 Gradle 的 reobf 步骤。

### 真正的 Gradle 构建（等网络可用）

```powershell
$env:JAVA_HOME='D:\Java\zulu21.42.19-ca-jdk21.0.7-win_x64'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat compileJava
.\gradlew.bat jar
```

### 开发期编译闸门（离线、秒级）

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\dev\check-compile.ps1
```

它直接用 ModDevGradle 产出的 `neoforge-21.1.242-merged.jar`（MC + NeoForge，official 名）
加上 **测试包里的 MG 3.2.1 / L2 3.0.10 / JEI 19.64** 及其 jarjar 依赖编 `src/main/java`，不联网、不经过 Gradle。
依赖放在 `build/_inspect/deps/`（已 gitignore），来源与摆放见脚本头部注释。

## 移植进度（2026-11-29：整包移植完成）

> 逐文件的可移植性分级、上游 API 差异见 [`docs/PORT-SURVEY.md`](docs/PORT-SURVEY.md)。
> 该文档写于 MG 3.1.44 时代；3.2.1 把 `GolemInvManager` / `ChargeHelper` / `templates` / 五参 `addSlot`
> 都带回来了，所以"界面/龙甲暂缓"的结论已作废——这些文件这次已经全部搬完。

1. **56 / 56 个 Java 文件全部移植，`dev/check-compile.ps1` 全绿（16,185 行）**；
2. 生物部分：实体 4212 行、子碰撞箱、部件类型、`DragonGolemItems`（含 12 件龙甲）、7 个 goal、
   飞行/寻路/洞穴/水晶、龙弹、骑手按键与 HUD、`DragonAttributeFix`、三个 mixin；
3. 界面部分：`DragonGolemMenuControl`（七格：四甲 + 旗帜/皮肤/手册）、`DragonGolemScreenControl`、
   `DragonGolemOverlayControl`、`DragonArmorLayer` / `DragonArmorClient`、`DragonCapeLayer` 全部按 1.20.1 恢复；
4. 网络：`DragonNetwork` 走 l2serial `PacketHandler` + `StreamCodec`（Forge `SimpleChannel` 已不存在）；
5. 数据/资源：assets 全量、`recipe/`（21 条，result 改成 `{id,count}`）、`advancement/`、
   `curios/`、`modulargolems_config/`（含 `templates`）、`damage_type/`、`tags/item`、`tags/entity_type`、lang；
6. **待办**：真正的 Gradle 构建与进游戏验证（本机 `maven.neoforged.net` 不通，见"构建"一节）；
   `gradle.properties` 已把 `neo_version` 对齐到整合包的 **21.1.219**，离线闸门仍用 21.1.242 的 merged jar。

### 3.2.1 相对 3.1.44 的关键变化（这次据此恢复了哪些代码）

| 3.1.44（旧结论） | 3.2.1（现在） |
|---|---|
| `GolemInvManager` 整个包不存在 | 回来了：`View.getBannerSlot/getSkinSlot/getRouteSlot` → 披风/图标/巡逻手册恢复 |
| `GolemMenuControl.addSlot` 五参没有 | 回来了 → 七格装备界面原样恢复 |
| `ChargeHelper` 删除 | 回来了 → 俯冲重新接上冲锋族 modifier |
| `GolemPartConfig.templates` 没有 | 回来了 → `parts/dragon.json` 的胚料映射重新生效 |
| `PathConfig.getPath` 返回单个 `Pos` | **仍然是**单个 `Pos=(维度, 坐标表)` → 巡逻 goal 保持新版写法 |
| `GolemHolder` 收 `Val`、`GolemEquipmentItem` 收 `ItemAttributeModifiers.Builder` | 不变（这两处是 1.21 物品组件带来的，与版本无关） |

1.21.1 不是复制粘贴：`net.minecraftforge` → `net.neoforged`，`ForgeConfigSpec` → `ModConfigSpec`，
`ResourceLocation` 构造、物品组件、`data/<ns>/recipe` 单数目录、`neoforge.mods.toml` 都要改。

## 基线提醒

1.20.1 的 `main` 目前比 `v0.5` 分支多 40+ 个提交（瞄准、高度、寻路等）。  
1.21.1 的逻辑移植应等 1.20.1 `main` 定稿后，以 `main` 为源，而不是直接复制旧 `v0.5` 分支。
