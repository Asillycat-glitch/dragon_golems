# Dragon Golems — 1.21.1 / NeoForge

这是 `dragon_golems` 的 **1.21.1 分支**，和 1.20.1 分支分开维护。  
当前是**可启动骨架**，还没有搬实体/AI/物品；先保证工具链和依赖版本固定。

## 版本基线

| 组件 | 版本 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.242 |
| Modular Golems | 3.1.44 |
| L2Library | 3.0.9 |
| Java | 21 |
| Gradle | 9.2.1 |
| ModDevGradle | 2.0.141 |
| Parchment | 1.21.1 / 2024.11.17 |

ModDevGradle / NeoForge 21.1.242 是当前编译基线；运行测试如果遇到 21.1.226 的旧整合包，再开兼容测试，不直接降编译版本。

## 本地依赖

从整合包的 `mods/` 复制到 `libs/`（`libs/` 不进仓库）：

```
libs/modulargolems-3.1.44.jar
libs/l2library-3.0.9.jar
libs/l2damagetracker-3.0.5.jar   # 从 MG 的 META-INF/jarjar 拆出
libs/l2serial-3.1.2.jar          # 从 L2Library 的 META-INF/jarjar 拆出
```

`build.gradle` 的 `dependencies` 里已经留了打开 `compileOnly files(...)` 的注释；开始搬实体时取消注释。

## 构建

```powershell
$env:JAVA_HOME='D:\Java\zulu21.42.19-ca-jdk21.0.7-win_x64'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat compileJava --offline
.\gradlew.bat jar --offline
```

产物：`build/libs/dragon_golems-0.5.0.jar`

## 移植顺序

1. 空 mod 启动（本分支当前状态）；
2. `GolemType` / 注册 / 创造栏；
3. 龙实体、五个部件、模型/渲染、子碰撞箱；
4. 物品、配方、装配台/切石机数据；
5. 骑乘、UI、命令手杖；
6. 索敌、洞穴 AI、A*、龙息/龙弹；
7. 水晶治疗/护盾、配置、数据包。

1.21.1 不是复制粘贴：`net.minecraftforge` → `net.neoforged`，`ForgeConfigSpec` → `ModConfigSpec`，
`ResourceLocation` 构造、物品组件、`data/<ns>/recipe` 单数目录、`neoforge.mods.toml` 都要改。

## 基线提醒

1.20.1 的 `main` 目前比 `v0.5` 分支多 40+ 个提交（瞄准、高度、寻路等）。  
1.21.1 的逻辑移植应等 1.20.1 `main` 定稿后，以 `main` 为源，而不是直接复制旧 `v0.5` 分支。
