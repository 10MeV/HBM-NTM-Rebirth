# 所有机器的正确插件槽生效核查

日期：2026-12-13。

核查标准：将机器支持的插件放入正确插件槽，检查机器是否读取并使用它的等级/功能，以及叠加、更换、拆卸和存档重载是否留下错误状态。实际工作效果以对应配方、能源、流体等运行条件满足为前提。Shift 分配槽位和提示文字不作为本轮失效判据。

## 范围与证据

检索当前 `com.hbm.ntm` 的机器与炮塔实现，定位到 29 类机器方块实体和 Maxwell，共 **30 类实际读取槽位升级的实现**。表中包含共用这些实现的变种；没有升级接口的机器不因此获得通用插件支持。

“参数回归”表示在游戏测试环境中创建真实机器实例、写入实际插件槽，调用生产代码实际使用的时间/能耗/倍率计算并比较结果；它不等同于把所有配方生产到完成。“实际运行”表示测试执行了机器的服务端 tick、加工/挖掘/发电/物流等流程。所有行均另外核对了槽位读取结果进入具体效果的代码调用链。

| 实现／机器 | 本机支持的插件 | 本轮及已运行的验证内容 |
| --- | --- | --- |
| ArcFurnace，电弧炉 | SPEED | 实际加工、速度更换、已完成工量保存、重载 |
| ArcWelder，电弧焊机 | SPEED / POWER / OVERDRIVE | 实际加工、能耗与时间倍率、部分进度重载 |
| AssemblyMachine，装配机 | SPEED / POWER / OVERDRIVE | 每个升级槽、1–3 级参数、叠加上限、拆卸、原实例和新实例重载 |
| AssemblyFactory，装配工厂 | SPEED / POWER / OVERDRIVE | 同上，覆盖三个升级槽与工厂倍率 |
| ChemicalPlant，化工机 | SPEED / POWER / OVERDRIVE | 每个升级槽、1–3 级参数、叠加上限、拆卸、两类重载 |
| ChemicalFactory，化工厂 | SPEED / POWER / OVERDRIVE | 同上，覆盖三个升级槽与工厂倍率 |
| Compressor，普通／紧凑压缩机 | SPEED / POWER / OVERDRIVE | 实际压缩与能耗门槛，插件时间/耗电计算，保存重载 |
| CraneLogistics，提取器／抓取器／拆箱机 | STACK / EJECTOR，各自专用槽 | 三种变种各槽位的 1–3 级数量/间隔、移除与重载；另运行实际物流流程 |
| Cyclotron，回旋加速器 | SPEED / POWER / EFFECT | 实际多通道加工、能耗及冷却计算、升级门槛 |
| ElectricFurnace，电炉 | SPEED / POWER | 各级插件的实际服务端时间/能耗参数 |
| ElectricPress，电动压机 | SPEED | 各级插件改变真实服务端压头行程；拆卸、原实例和新实例重载 |
| Electrolyser，电解机 | SPEED / POWER / OVERDRIVE | 每个插件槽各级插件对真实水电解进度、时间、扣电的影响及重载；金属加工基础流程 |
| Excavator，挖掘机 | SPEED / POWER / EFFECT | 带范围和速度插件挖掘偏移的基岩矿床；节能公式与实际扣电调用链核查 |
| ExposureChamber，辐照室 | SPEED / POWER / OVERDRIVE | 每个升级槽、1–3 级时间/耗电参数、叠加上限、拆卸与两类重载 |
| ForceField，力场 | 专用 RADIUS / HEALTH 物品，按数量 | 实际半径/生命上限/耗电参数、部分及全部拆卸、旧存档纠正 |
| GasCent，气体离心机 | 专用 GAS_CENTRIFUGE | 实际高速加工门槛、速度、耗电及产物，不把普通 SPEED 当作专用插件 |
| GasFlare，燃气火炬 | SPEED / EFFECT | 实际燃烧量、发电及边界工况 |
| LegacyFurnace，铁熔炉分支 | SPEED | 正确插件槽内各级速度的处理时间；钢熔炉分支不套用铁熔炉升级 |
| LegacyGenericSelectorMachine，PRECASS／PUREX | SPEED / POWER / OVERDRIVE | 实际配方加工及耗电；新增每槽各级倍率、叠加、拆卸与两类重载 |
| Liquefactor，液化机 | SPEED / POWER | 两个正确插件槽内速度／节能 0–3 级组合的服务端时间/耗电参数 |
| MiningLaser，采矿激光 | SPEED / POWER / EFFECT / OVERDRIVE / FORTUNE；SMELTER / NULLIFIER / SHREDDER / CENTRIFUGE / CRYSTALLIZER；另识别 SCREM | 实际挖掘、加工优先级及相关资源消耗；逐项核对功能开关进入掉落/加工分支 |
| Mixer，混合机 | SPEED / POWER / OVERDRIVE | 实际加工与插件时间/能耗参数；两个插件槽共同参与计算 |
| OilDrill，油井／抽油机／压裂塔 | SPEED / POWER / OVERDRIVE / AFTERBURN | 三变种服务端速度／节能各级组合；超频倍率、后燃燃气转能量调用链 |
| OreSlopper，矿浆机 | SPEED / EFFECT | 各级速度能耗参数及效率影响产率的调用链；POWER 不在有效表中 |
| ProcessingMachine，离心机分支 | SPEED / POWER / OVERDRIVE | 实际加工、独立扣电、输出容量与升级公式 |
| ProcessingMachine，结晶机分支 | SPEED / EFFECT / OVERDRIVE | 实际结晶、循环数、生产效率、资源与输出边界；不支持 POWER |
| PyroOven，热解炉 | SPEED / POWER / OVERDRIVE | 实际加工、各类插件倍率与部分进度重载 |
| SolderingStation，焊接站 | SPEED / POWER / OVERDRIVE | 每个升级槽、1–3 级时间/耗电参数、叠加上限、拆卸与两类重载；源码确认额外进度增量 |
| Solidifier，凝固机 | SPEED / POWER | 两个正确插件槽内速度／节能 0–3 级组合的服务端时间/耗电参数 |
| Turbofan，涡扇 | AFTERBURN | 实际燃料量、发电与停止边界 |
| TurretMaxwell，Maxwell 炮塔 | SPEED / POWER / EFFECT / AFTERBURN / OVERDRIVE；另识别 SCREM | 实际射击与耗电；实时槽位变更、范围恢复、九槽叠加上限及重载 |

表中 ProcessingMachine 的两个分支共用同一个类，所以 31 行对应 30 类实现。

以下条件不会被误判为插件失效：

- 有效类型和累计等级上限由机器决定；能够放入物品槽不等于支持该类型，达到上限后继续加装也不会继续增强。
- 采矿激光的加工分支按结晶、离心、粉碎、熔炼的顺序选择，需要匹配配方；FORTUNE 用于普通掉落分支，不额外叠加到成功转换的加工结果上。
- 气体离心机的专用高速插件与普通 SPEED 是不同类型。
- 油钻 AFTERBURN 需要内部天然气；力场半径/生命插件按物品数量计数；SCREM 改变特定音效，不提供通用速度或产量增益。

## 新增覆盖

新增 `MachineUpgradeCoverageGameTests` 的五个方法，补足此前覆盖较少的机器：

- 装配机、化工机、装配工厂、化工厂、PRECASS、PUREX：每个升级槽、每种支持类型、1–3 级、1+1 等同 2 级、重复三级遵守上限、拆卸及原/新实例重载。
- 焊接站和辐照室：同类槽位生命周期检查，观察实际时间/耗电计算结果。
- 电动压机：观察各级速度插件改变实际压头行程，而非只读升级等级。
- 电解机：实际运行水电解，观察时间、每 tick 进度与扣电，含超频和重载。
- 三种物流机器：专用 STACK/EJECTOR 槽对实际使用的出料数量/间隔计算生效，含移除及重载。

## 本轮结果

全范围扩展运行已通过 **42/42 required GameTest**。服务端于 2026-12-13 17:02:00 报告 `All 42 required tests passed :)`，Gradle 报告 `BUILD SUCCESSFUL`。此次显式选择 38 个测试方法，另有环境自动注册的 4 项。

- 扩展运行日志：`.all-machine-upgrade-check.log`。
- 游戏测试日志：`run-all-machine-upgrades-20261213/logs/latest.log`。
- 使用独立构建输出：`build-codex-turret-upgrade-fix`。
- 完整清单与源码实际消费者集合已做自动比对：30 类均在清单中，没有漏项。
- 之后将电动压机测试的初始行程从超范围值改为其合法上限 `MAX_PRESS`，单独复验通过：2026-12-13 17:06:03 服务端报告 `All 5 required tests passed :)`（该项加环境自动注册的 4 项），Gradle 报告 `BUILD SUCCESSFUL`。日志：`.all-machine-upgrade-press-final.log`。

按本轮标准，目前没有新增确认“本机支持的插件位于正确插件槽，却没有进入效果计算/功能分支”的问题。本轮只新增测试和核查记录，没有改动机器业务逻辑或 Shift 转移路径。

没有进行逐个配方、所有组合、客户端画面的穷举测试；表中明确区分了参数回归、实际运行和源码调用链证据。
