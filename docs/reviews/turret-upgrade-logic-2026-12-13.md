# 炮塔与机器升级插件逻辑检查

后续状态：本文记录的四项问题已修复，另补齐相关插件提示和 Maxwell 缓存失效。最终验证 27/27 通过，详见[修复记录](turret-upgrade-fixes-2026-12-13.md)。以下内容保留为修复前的检查记录。

日期：2026-12-13。范围：13 种炮塔、机器升级插件的菜单安装、等级计算、运行时读取、拆卸和存档恢复。此次为检查，不修改业务代码。

## 发现的问题

以下问题由代码调用链确认；现有回归测试的结果另列，不能把既有测试通过视为这些边界问题已排除。

### 1. 炮塔锁定后不再验证类别开关和白名单（高优先级）

- 位置：`src/main/java/com/hbm/ntm/turret/TurretBlockEntityBase.java:384`、`:715`、`:759`。
- 搜索新目标时调用 `entityAcceptableTarget`，检查白名单和目标类别；保留旧目标时只调用 `canKeepCurrentTarget`，默认只检查距离、视线和俯仰范围。
- 触发：炮塔已经锁定玩家/生物，随后关闭对应类别，或把该目标加入白名单，目标继续留在射界内。
- 结果：仍然追踪、射击旧目标，直到其死亡、离开射界或炮塔关闭。GUI 和 ROR 修改都存在这个问题，直接更换白名单芯片也不能使旧目标立即失效。
- 建议：保留实体目标前重新检查 `entityAcceptableTarget`；保留各炮塔自己的距离/视线检查与损坏炮塔规则。

### 2. Arty/HIMARS 切到手动模式后可能继续攻击自动目标（中优先级）

- 位置：`turret/TurretArtyBlockEntity.java:363`、`turret/TurretHimarsBlockEntity.java:324`、`turret/ArtilleryTargetQueue.java:41`（以上均在 `src/main/java/com/hbm/ntm/` 下）。
- 切换模式只执行 `clearTargetPosition()`，没有清除 `target` 实体引用；手动模式的 `canKeepCurrentTarget` 又无条件返回 `true`。
- 触发：自动模式已经锁定实体，再切到手动模式并下发坐标。
- 结果：下一 tick 从旧实体重新生成 `targetPos`；手动队列仅在 `getTarget() == null` 时设置坐标，因此继续攻击旧实体、忽略手动坐标，甚至绕过原自动模式的距离/视线失效条件。
- 建议：切换模式时清除整个目标状态，再让相应模式获取目标。

### 3. 力场拆除生命插件后，当前护盾可超过新上限（中优先级）

- 位置：`src/main/java/com/hbm/ntm/blockentity/ForceFieldBlockEntity.java:140`、`:164`。
- `recalculateUpgrades()` 会降低 `maxHealth` 和耗电，但不限制当前 `health`；`tickShield()` 仅在 `health < maxHealth` 的回血分支内限制溢出。
- 触发示例：装入 16 个生命插件并回满，护盾为 900；取出插件后上限变成 100。
- 结果：当前护盾仍为 900，且按移除插件后的低耗电运行；这部分超额护盾会一直保留到被消耗。存档路径也没有纠正这个状态。
- 建议：重新计算上限时将当前护盾限制到合法范围。

### 4. 电炉和挖掘机的升级效果提示没有接入菜单（低优先级）

- 位置：`src/main/java/com/hbm/ntm/client/ClientMachineUpgradeTooltip.java:30`。
- 提示分发只识别实现 `LegacyUpgradeInfoProvider` 的菜单，以及 Maxwell 所用的 `TurretMenu` 特例。
- `ElectricFurnaceBlockEntity`、`ExcavatorBlockEntity` 都实现了接口和 `provideInfo`，但各自菜单没有实现/转发该接口，分发器也不读取它们的方块实体。
- 结果：插件实际计算可以工作，但在这些界面悬停时，看不到已经编写的机器专属效果说明。
- 另：`OilDrillBlockEntity` 仅声明接口和有效升级列表，没有覆盖默认的空 `provideInfo`，不能仅补菜单转发就获得说明。

## 已核对的共用行为

- `LegacyMachineUpgradeManager` 将各槽插件的 tier 相加，再按机器有效类型和上限截断；不是取最高单个 tier。普通机器多数类型上限为 3，Maxwell 为 27，采矿激光等有自己的上限。
- `ItemMachineUpgrade` 限制堆叠为 1；力场半径/生命插件是独立物品，按堆叠数量计算，不能套用普通插件规则。
- 通用 `SlotCache` 在失效后重算，并比较槽位快照；装配机、化工机、工厂、选择式处理机另外缓存处理倍率，其槽位变更和 load 路径会使倍率失效。未发现这些正常安装/拆卸路径产生永久倍率残留。
- Maxwell 从 1–9 号槽读取速度、节能、效果、后燃、超频插件，以及独立识别的 SCREM；每 20 tick 刷新，安装/拆卸最多约 1 秒后反映。其余炮塔不读取普通机器升级插件。
- 多数旧式升级槽只限制物品属于升级插件，未限制本机支持的类型；例如把后燃插件放进只支持速度/节能的机器，可以占槽但不会产生效果。部分槽允许普通物品。这是现有容器策略，不能把“能放入”当成“支持该升级”。
- 压缩机有意从电池槽至两个升级槽的三个槽累计升级，超频上限为 9；这是当前明确实现的特殊规则。
- 气体离心机只识别专用 `GAS_CENTRIFUGE` 插件，普通 SPEED 插件不生效；涡扇只读取 AFTERBURN；起重物流使用独立 STACK/EJECTOR 槽位和计算。

## 运行验证

本次隔离 GameTest 已完成：**20/20 required tests 通过**。服务器日志于 2026-12-13 16:12:45 报告 `All 20 required tests passed :)`。

选定测试覆盖 13 种炮塔的单次射击/控制/存档/菜单、普通炮塔物品输入、压缩机安装、炉类、流体处理器、油钻、采矿激光、混合机、回旋加速器、离心/结晶、气体离心机、起重物流、选择式处理机、火炬和涡扇升级。运行配置选择了 16 个测试方法，包含环境额外注册项在内实际执行 20 项。

- 任务：`gradlew.bat runGameTestServer --offline --console=plain`，使用 `-PgameTestNames` 选择相关方法。
- 隔离运行目录：`run-turret-upgrade-review-20261213`。
- 完整构建/运行日志：`.turret-upgrade-review-gradle-offline.log`；游戏日志：`run-turret-upgrade-review-20261213/logs/latest.log`。
- 首次在线解析 Parchment 插件失败；使用可用的本地代理端口及本地依赖缓存后成功编译并运行。
- 环境记录：启动时有旧 `precass` 配方引用 `broken_item` / `circuit_silicon` 的加载报错。检查到相关 JSON 位于 `build/resources/main`，当前 `src` 中没有这些同名配方，因此没有把它们计为当前安装/生效源码的缺陷；本次运行也不能证明构建输出中的全部配方都干净。

这些既有测试未覆盖上述目标切换、白名单更新和力场拆除生命插件后的上限变化。未进行交互式客户端操作验证。

## 有效升级类型检查索引

数字为累计等级上限；同类机器的多个方块变种共享下列实现。此表反映计算支持范围，不代表菜单一定拒绝其他物品。

| 实现 | 有效类型及上限 |
| --- | --- |
| ArcFurnace | SPEED 3 |
| ArcWelder | SPEED 3, POWER 3, OVERDRIVE 3 |
| AssemblyFactory | SPEED 3, POWER 3, OVERDRIVE 3 |
| AssemblyMachine | SPEED 3, POWER 3, OVERDRIVE 3 |
| ChemicalFactory | SPEED 3, POWER 3, OVERDRIVE 3 |
| ChemicalPlant | SPEED 3, POWER 3, OVERDRIVE 3 |
| Cyclotron | SPEED 3, POWER 3, EFFECT 3 |
| ElectricFurnace | SPEED 3, POWER 3 |
| ElectricPress | SPEED 3 |
| Electrolyser | SPEED 3, POWER 3, OVERDRIVE 3 |
| Excavator | SPEED 3, POWER 3, EFFECT 3 |
| ExposureChamber | SPEED 3, POWER 3, OVERDRIVE 3 |
| GasFlare | SPEED 3, EFFECT 3 |
| LegacyFurnace | SPEED 3 |
| LegacyGenericSelectorMachine | SPEED 3, POWER 3, OVERDRIVE 3 |
| Liquefactor | SPEED 3, POWER 3 |
| MiningLaser | SPEED 12, POWER 12, EFFECT 12, OVERDRIVE 9, FORTUNE 3, SMELTER 1, NULLIFIER 1, SHREDDER 1, CENTRIFUGE 1, CRYSTALLIZER 1 |
| Mixer | SPEED 3, POWER 3, OVERDRIVE 6 |
| OilDrill | SPEED 3, POWER 3, AFTERBURN 3, OVERDRIVE 3 |
| OreSlopper | SPEED 3, EFFECT 3 |
| ProcessingMachine / CENTRIFUGE_UPGRADES | SPEED 3, POWER 3, OVERDRIVE 3 |
| ProcessingMachine / CRYSTALLIZER_UPGRADES | SPEED 3, EFFECT 3, OVERDRIVE 3 |
| PyroOven | SPEED 3, POWER 3, OVERDRIVE 3 |
| SolderingStation | SPEED 3, POWER 3, OVERDRIVE 3 |
| Solidifier | SPEED 3, POWER 3 |
| Turbofan | AFTERBURN 3 |
| Compressor | SPEED 3, POWER 3, OVERDRIVE 9 |
| GasCent | GAS_CENTRIFUGE 专用插件，按是否安装判断 |
| CraneLogistics | STACK / EJECTOR 各自专用槽，1–3 级 |
| ForceField | RADIUS / HEALTH 独立物品，按数量计算 |
| TurretMaxwell | SPEED / POWER / EFFECT / AFTERBURN / OVERDRIVE 各 27；另识别 SCREM |
