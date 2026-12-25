# HBM 模型与动画无损压缩操作指南

适用于 Forge 1.20.1 工程。**只想缩小正式 JAR 时，做第 1、2、5、6 节即可。** 保留原模型、动作和贴图，无需安装 Blender 或改渲染代码。

| 遇到的情况 | 先做什么 | 验收依据 |
| --- | --- | --- |
| OBJ 或动画 JSON 在包里很大 | 第 2 节，登记独立资源 | 解包后与当前源文件逐字节一致，正式包有净收益 |
| 动画有重复轴轨或大量线性键 | 第 3 节，复用光刻系列的轨道编码 | 展开后的关键帧与原轨一致，生产采样逐位相同 |
| 刚性物品动作多，多把同时显示 | 第 4 节，共用绑定姿势和关节矩阵 | 回展面角一致，动作和热栏数量不造成整模重复上传 |
| 机器有逐帧变形，或大量贴图只有局部变化 | 第 4 节和附录 B，分别选 HMF3、图集或 UV 帧。旧 HMF2 可直接用附录 C | 各状态的几何、取样像素、时序和透明顺序一致 |

首次试用可从第 1 节跳到第 6 节的 **M2 历史对照示例**。它只读取已有交付包，无需先改资源或构建。

## 1. 留一份能复现的基线

在工程根目录打开 PowerShell。以下各段沿用同一个窗口的变量。准备 JDK 21、Gradle Wrapper 和 Python 3.10 以上。发布目标仍为 Java 17。只有改变或检查动画编码时才需要本地的 `tools/blender/hbm_meshframes.py` 和 NumPy。下方 `$py` 指向已带 NumPy 的 Blender Python。只做 JAR 存储时可以跳过这两个 Blender 变量。

```powershell
Set-Location -LiteralPath 'E:\hbmqy\hbm_high\HBM-NTM-Rebirth'
$ErrorActionPreference = 'Stop'
$id = [guid]::NewGuid().ToString('N').Substring(0, 8)
$work = "build-codex-lossless-$id"
$common = @('--offline', '--no-daemon', '--max-workers=1', '--console=plain',
    '--project-cache-dir', ".gradle-codex-lossless-$id", "-PhbmBuildDir=$work", '-Plwjgl_version=3.3.1')
$assets = 'src/main/resources/assets/hbm_ntm_rebirth'
$model = 'assets/hbm_ntm_rebirth/models/weapons/m2_200.obj'
$motion = 'assets/hbm_ntm_rebirth/models/weapons/animations/m2_200.json'
$scene = 'assets/hbm_ntm_rebirth/models/weapons/m2_200.scene.json'
$compare = 'tools/verification/compare_model_jars.py'
$prepare = 'tools/verification/prepare_model_candidate.py'
$blender = 'D:/Blender/blender-5.3.1-windows-x64'
$py = "$blender/5.3/python/bin/python.exe"
git status --short
```

- 在改动前选好旧正式包，例如 `$before = (Resolve-Path -LiteralPath 'build/release/hbm_ntm_rebirth-0.6.6.2beta.jar').Path`，执行 `Get-FileHash -LiteralPath $before -Algorithm SHA256`。若没有旧包，先在未改资源时执行第 5 节，保存 `$before = $after`，重跑本节创建新的输出目录。确认旧包和候选包来自同一批输入，只改变待测部分。
- 留存源文件、场景清单、动画、几何、贴图及对应导出器版本。既有导出结果是压缩对照。Blender 转游戏坐标、采样和首次烘焙的误差单独检查。不要借压缩改采样率、删键、降分辨率、改 UV 采样或改变动作、音频、挂点时钟。
- 替换 `$model`、`$motion`、`$scene` 即可测试其他资产。只处理一个文件时只传该文件。先看上一版的 ZIP 条目实际大小，优先处理占比高的资源。已有 PNG、OGG、HMF3 通常无需再套 XZ。

## 2. 用现有构建流程压缩正式包

1. 找到读取该文件的代码，确认走客户端 Minecraft `ResourceManager`。直接读取 classpath、文件或 JAR 内路径的消费者拿不到虚拟资源。核对 [资源清单](../src/main/resource-aliases.json) 的 `groups` 和 [OBJ 视图](../src/main/obj-model-views.json) 的 `views`。源、别名和视图目标都不能兼作独立压缩项。
2. 在原清单根级 `packed` 数组追加小写、正斜杠、从 `assets/` 开始的**物理文件路径**。原文件保留在 `src/main/resources/`。不写命名空间冒号、通配符或 `.xz` 后缀。保留已有条目、版本和分组。下面是已经登记的 M2 片段，避免重复添加或用片段覆盖整份清单。

```json
[
  "assets/hbm_ntm_rebirth/models/weapons/m2_200.obj",
  "assets/hbm_ntm_rebirth/models/weapons/animations/m2_200.json"
]
```

3. 只做包体压缩可直接去第 5 节。[packReleaseModels](../gradle/resource-aliases.gradle) 调用 [PackModelResources](../src/main/java/com/hbm/ntm/development/PackModelResources.java)，用项目私有 XZ 和 512 KiB 字典编码，按 1 MiB 解码内存上限回读，校验全部字节和流尾。正式包仅留 `META-INF/hbm-models/<原路径>.xz` 和清单登记。开发资源与外部资源包仍用原路径。[ResourceAliasPack](../src/main/java/com/hbm/ntm/resources/ResourceAliasPack.java) 在打开资源时返回独立流。

常规新增无需改 Gradle、Java、加载器或引入另一份 XZ 依赖。`deduplicate`、`detach` 会改源树，登记 `packed` 不需要它们。

## 3. 只对支持共享轨道的动画做可逆编码

先看 [ObjAnimatedScene](../src/main/java/com/hbm/ntm/client/obj/ObjAnimatedScene.java) 的 `load` 和 `expandSharedTracks`。该路径会在重载时展开 `anim.Cycle`，再交给 `LegacyBusAnimationLoader.load(timeline, 1)`。直接调用普通动画加载器的文件先保持原格式，可单独做第 2 节。

### 有现成的 Cycle JSON

[候选生成工具](../tools/verification/prepare_model_candidate.py) 先展开输入，再用原导出库重编码并核对所有键。它只写本次工作目录，若字节已经相同则不生成文件。项目忽略了 `tools/blender/` 和 `assets-source/`，若只有 Git 检出的工程，先确认本地工具和所需素材归档齐全。只处理现成 JSON 时无需源模型。

```powershell
$candidate = "$work/candidate.json"
& $py -B $prepare cycle "src/main/resources/$motion" $candidate
if ($LASTEXITCODE -ne 0) { throw 'Cycle conversion failed' }
```

检查候选结果。若输入已压缩且没有收益，继续用原文件。确认无其他人修改目标后才把候选放到原路径，保留原件供回退。重复试验时更换 `$candidate`，脚本会拒绝覆盖已有文件。长期维护时把相同调用放到模型自己的导出器末端，参考 [M2 导出器](../tools/export_m2.py) 的 `export()`，避免下次导出覆盖优化。

- `compact_animation` 按完整键序列共享轨道。至少 3 个键、全为 `LINEAR/AUTO`，且每个值乘 10⁸ 取整后绝对值不超过 2⁵³、除回时 double 原始位相同，才用 `ms` 和 `delta_1e8`。任一值不满足就保留整轨原键。二元键补的是加载器已有默认值。
- 保留负零、零时长跳变、同毫秒的键顺序、非线性插值和附加参数。回读实际序列化输出，按 double 原始位比较数值，让 `1` 与 `1.0` 等价，同时能发现 `0.0` 和 `-0.0` 的区别。再跑第 6 节的新旧包对比。

## 4. 按模型类型控制显存

包内 XZ 只改变存储。顶点、索引、实例缓冲和贴图在 GPU 上各有独立开销。继续走 [ObjAnimatedScenes](../src/main/java/com/hbm/ntm/client/obj/ObjAnimatedScenes.java) 的重载和预加载、[LegacyWavefrontModel](../src/main/java/com/hbm/ntm/client/obj/LegacyWavefrontModel.java) 的共享渲染路径。新场景要接入场景登记及实际绘制入口，参与距离剔除的模型保持 512 格。

**刚性手持物品，例如 M2**

1. 每组只存一次绑定姿势。部件都有有效总线与父链、恒可见、单帧不透明且非自发光材质、默认 UV、无动态几何或 UV 帧，才在场景启用 `rigid_item`，通过 `renderPose` 传入各关节时钟。相同材质的连续部件成批，实例和帧共享网格。枪口、抛壳等挂点使用相同父链和时间。
2. 沿用 `uploadRigidItem` 和 `IndexedInstancedGeometry.compact`。当前刚性路径按完整 36 B 的 `NEW_ENTITY` 记录比较，含关节号、法线、UV 和确定的填充字节。同位置不同属性不能合并。刚性三角形每批唯一顶点 ≤ 65,535 时可用 16 位索引，保留 0xffff，超过时用 32 位。GUI 和 MDI 继续走各自路径。
3. 索引不能节省空间、着色器读取 `gl_VertexID` 或无法安全判断时，保留原顺序 GPU 路径。不能在渲染循环里解压或逐帧用 CPU 重建整模。其他不满足刚性条件的场景使用库原有的匹配路径。

**变形网格与动画贴图，例如光刻系列**

- 提拉、切割、划片等真实变形用 `.meshframes`。HMF3 共享 float32 原始位相同的属性轨道，保留状态 ID、`geometry_frames` 时间及面角顺序。文件已有 CRC32 校验的 XZ 流，[MeshFrames](../src/main/java/com/hbm/ntm/client/obj/MeshFrames.java) 的解码上限为 10 MiB。已有 HMF2 可按附录 C 直接转换。
- 机器图集取所有状态实际用到的 RGBA 像素和重复采样边界，完全相同的区域可以共享。静态部件烘焙 UV，动态不透明材质用 `atlas_uv`。透明部件保留排序。EUV 晶圆专用的 `.uvframes` 以 32 像素分块并留 1 像素边，逐块核对采样、裁切覆盖和绕序。混合动态网格与多张动画贴图、动态透明 UV 等不支持的组合应保留原方案。改成图集前先检查旧资源包单图覆盖约定。

## 5. 隔离构建并核对发布资源

先运行维护测试和开发资源校验。以下命令使用本次独立目录，不替换常用的 `build/release`。Gradle 缓存缺件时先看缺少的依赖，再按项目网络设置去掉 `--offline` 补齐。保留开发用的 `gradle.properties` 和版本号。

```powershell
python -B tools/verification/test_resource_aliases.py
if ($LASTEXITCODE -ne 0) { throw 'Alias regression failed' }
python -B tools/verification/test_obj_model_views.py
if ($LASTEXITCODE -ne 0) { throw 'OBJ view regression failed' }
.\gradlew.bat @common packReleaseModels processResources
if ($LASTEXITCODE -ne 0) { throw 'Resource build failed' }
python -B tools/resource_aliases.py verify --output "$work/resources/main"
if ($LASTEXITCODE -ne 0) { throw 'Development resources differ' }
```

正式验证用发布参数和重混淆完成后的 `release` 目录。检查 `packReleaseModels`、别名、OBJ 视图及私有 XZ 发布校验。若编译期间输入发生变化，等输入稳定后重跑。

```powershell
.\gradlew.bat @common build '-PguiAuditRequireStableSourceSnapshot=true'
if ($LASTEXITCODE -ne 0) { throw 'Release build failed' }
$jars = @(Get-ChildItem -LiteralPath "$work/release" -Filter '*.jar' -File)
if ($jars.Count -ne 1) { throw 'Expected one release JAR' }
$after = $jars[0].FullName
python -B tools/resource_aliases.py verify --jar $after
if ($LASTEXITCODE -ne 0) { throw 'Release resources differ' }
Get-FileHash -LiteralPath $after -Algorithm SHA256
```

[资源校验工具](../tools/resource_aliases.py) 的 `--output` 检查开发路径集合，`--jar` 按当前源树还原别名、OBJ 视图和 XZ，再核对资源长度和 SHA-256。模板 `META-INF/mods.toml` 跳过内容比较。两条命令分开运行。`--baseline` 接受逻辑资源映射 JSON，旧 JAR 用下一节比较。

## 6. 对照新旧包并验收

**仅改变包内存储**时，两个包的逻辑文件必须逐字节相同。给 [只读对比脚本](../tools/verification/compare_model_jars.py) 传原资源路径。两边都可以是原文件或已登记的 XZ。只比较选中的独立文件。

```powershell
python -B $compare $before $after $model $motion
if ($LASTEXITCODE -ne 0) { throw 'Decoded resource mismatch' }
```

**还改变了轨道表示**时，改用下面的命令。普通路径仍逐字节比较，`--cycle` 后跟需要展开的动作路径，可重复传入。额外的场景清单和未动的贴图也能放在 `--cycle` 前一起核对。

```powershell
& $py -B $compare $before $after $model --cycle $motion
if ($LASTEXITCODE -ne 0) { throw 'Model or timeline mismatch' }
```

脚本按 ZIP 的 `compress_size` 统计每项，整包按实际文件长度统计。两者之差还受清单、代码和 ZIP 结构影响。结果为负表示变大。仅传入可信的本地构建产物。生产采样、资源包优先级和显存分别验证。

**生产采样复核**适用于带有非空 `Cycle` 的动画场景。`$scene` 传场景清单路径，工具从中获取动画 ID 和时长。用第 1 节的默认变量复核 M2 历史交付时，先运行下方的“M2 历史对照示例”，再令 `$before = $oldM2`、`$after = $newM2`。

```powershell
.\gradlew.bat @common --init-script tools/verification/compare_animation.init.gradle compareModelAnimation `
    "-PbeforeJar=$before" "-PafterJar=$after" "-PscenePath=$scene"
if ($LASTEXITCODE -ne 0) { throw 'Production animation samples differ' }
```

这条命令临时加载[验证任务](../tools/verification/compare_animation.init.gradle)，把[对比器](../tools/verification/CompareModelAnimation.java)编译到本次工作目录。它用**当前源码**的资源读取、轨道展开和采样器处理两包数据，不会运行旧包里的代码，也不启动客户端。若同时修改过采样算法，需另用旧实现生成基准结果。不要用该检查替代实机验证。

| 改动 | 在同一环境做的检查 | 通过条件 |
| --- | --- | --- |
| 资源存储 | 正式包按原路径直接打开、枚举、重复或并行读、查询资源栈。外部包只覆盖其中一个文件，重载，再移除重载 | 无重复项和缺失，覆盖只作用于目标。开发环境能读原件，正式包能读还原内容 |
| 轨道表示 | 两份 JSON 分别走生产的 `expandSharedTracks`、`LegacyBusAnimationLoader.load(..., 1)`、`LegacyBusAnimationSampler.sampleInto`。每条总线从 0 到 `duration_ms` 含两端逐毫秒比较所有分量，另查零时长键、循环边界前后 1 ms。暂停续播需在游戏内确认 | `Double.doubleToRawLongBits` 一致。动作状态、机械音、挂点与事件不漂移。Python 只验证键和元数据 |
| 网格与贴图 | 固定机位、姿态、光照和渲染配置对照截图。读回 VBO 和索引，按原绘制顺序展开每个面角。图集则核对所有状态的目标采样和透明排序 | 刚性索引回展后全部面角字节相同。没有接缝、错贴或透明错序。检查依赖顶点序号的兼容路径 |
| 显存和复用 | 空场景 → 单实例 → 多实例同相与错相 → 重复播放 → 移除实例并重载 → 再显示。记录上传次数、CPU 回退来源和每阶段的活动 GL 对象 | 静态资源按代次共享，实例和动态缓存增长有界。重载后旧资源释放，重新使用只创建必要批次 |

在渲染线程用 `GL_BUFFER_SIZE` 查询每个活动 VBO、索引和实例缓冲，去重后求和。有条件时用 `glGetNamedBufferSubData` 或绑定后读回。逐纹理查询各 mip 层尺寸、内部格式及通道位宽，普通 RGBA8 每层为宽 × 高 × 4 B。共享池、驱动保留和进程峰值单列。`gpuBufferBytes` 含累计上传，不能用它推算当前专有显存。记录实际测试的客户端、光影配置及未覆盖项。

### M2 历史对照示例

用第 1 节的默认变量即可复核 2026-12-21 的两份 `0.6.6.1beta` 交付包，无需执行导出或构建。路径只属于此示例。新任务沿用本次自己的基线。

```powershell
$file = 'hbm_ntm_rebirth-0.6.6.1beta.jar'
$oldM2 = "../outputs/m2-heavy-20261221/$file"
$newM2 = "../outputs/m2-lossless-20261221/$file"
& $py -B $compare $oldM2 $newM2 $model --cycle $motion
if ($LASTEXITCODE -ne 0) { throw 'M2 example failed' }
```

| M2 指标 | 旧版 | 压缩版 | 减少 |
| --- | ---: | ---: | ---: |
| 包内动画 | 83,140 B | 36,103 B | 56.58% |
| 包内 OBJ 和动画合计 | 852,962 B | 514,281 B | 39.71% |
| 整个 JAR | 80,021,261 B | 79,685,450 B | 335,811 B |
| 两批静态网格含索引 | 3,239,568 B | 2,071,524 B | 36.06% |
| 静态网格加两张原尺寸贴图 | 4,353,680 B | 3,185,636 B | 26.83% |

本例 44 条总线、126 条轴轨、28,396 个键，含 218 个零时长键。历史生产采样共核对 11,792,880 个 double 分量。显存行来自当时的 GL 读回，未计弹壳和全局共享池。动作回归包含满箱连射、余弹停火续播、弹链离箱前后换弹和空枪。其他模型按自身基线判断。

### 常见失败与恢复

| 现象 | 处理 |
| --- | --- |
| `Packed models must be independent physical resources` | 查文件是否存在，确认没有与别名、视图或其源重叠。仅移除本次冲突的登记 |
| 开发环境能读，正式包丢模型 | 核对原路径、发布清单、唯一载荷和实际读取方式。若仍依赖 classpath，撤回该项 `packed`，重新构建 |
| 键数相同但姿态在边界跳动 | 定位首个总线、轴、键或毫秒差异，查负零、同毫秒顺序、插值及计时倍率。保留问题轨的原键并复测 |
| 包变小，显存或上传次数仍增大 | 分别查纹理和缓冲的活动数量、缓存键、帧几何、透明排序及光影兼容回退。观察预热后是否稳定 |
| 贴图接缝、错误绕序或不支持的动态材质 | 回到同一批原始素材与场景，检查 V 翻转、重复边、采样和透明路径。未通过前保留原资源组合 |

回退时只恢复本次替换的文件及对应登记，重跑第 5、6 节。记录基线和候选的哈希、改动路径、包内字节、整包长度、等价检查、显存口径、实测环境和未测范围。构建和验证产物留在忽略目录。

## 附录 A　需要从 M2 源文件重新导出时

`tools/export_m2.py` 根据脚本自身位置写资源，直接运行会覆盖现有资源。先复制脚本到独立目录，按原相对结构创建目标目录。保留源文件不动。

```powershell
$stage = "$work/m2-export"
$dest = "$stage/$assets"
New-Item -ItemType Directory -Path "$stage/tools/blender", "$dest/models/weapons", "$dest/textures/models/weapons" | Out-Null
Copy-Item -LiteralPath 'tools/export_m2.py' -Destination "$stage/tools/"
Copy-Item -LiteralPath 'tools/blender/hbm_meshframes.py' -Destination "$stage/tools/blender/"
& "$blender/blender.exe" --background --factory-startup --disable-autoexec assets-source/blender/m2_200.blend `
    --python-exit-code 1 --python "$stage/tools/export_m2.py"
if ($LASTEXITCODE -ne 0) { throw 'M2 export failed' }
Get-ChildItem -LiteralPath $dest -File -Recurse | Get-FileHash -Algorithm SHA256
```

核对 OBJ、场景、动画和两张贴图，确认导出器预期的双场景、骨架、60 fps 及材质对应。此导出器绑定 M2 的动作与骨骼约定。其他模型只复用合适的库函数。

## 附录 B　机器从 Blender 导出到图集

下例使用本地归档的 EUV。改用 `wafer_saw` 可验证动态几何分支。每台机器分开导出，图集输入应为带原始烘焙 PNG 的新目录。

```powershell
$name = 'euv_lithography'
$source = (Resolve-Path -LiteralPath "assets-source/blender/$name.blend").Path
$stage = "$work/$name"
$opts = @('--background', '--factory-startup', '--disable-autoexec', '--python-exit-code', '1')
& "$blender/blender.exe" @opts --python tools/blender/export_hbm_animation.py -- $source --name $name --output "$stage/raw"
if ($LASTEXITCODE -ne 0) { throw 'Machine export failed' }
& "$blender/blender.exe" @opts --python tools/blender/verify_hbm_animation.py -- $source "$stage/raw" --name $name
if ($LASTEXITCODE -ne 0) { throw 'Machine verification failed' }
& $py -B tools/blender/hbm_atlas.py "$stage/raw" "$stage/atlas" --name $name
if ($LASTEXITCODE -ne 0) { throw 'Atlas verification failed' }
```

- `ultrapure_water_machine` 在导出命令末尾另加 `--exclude Preview_Ground`。导出器仅在存在动态几何状态时自动调用 `compact_animation`。纯 EUV 不需要额外生成 HMF3。
- 核对 `raw/animation-verification.json` 的帧范围、顶点数和误差。`--sample-frames` 是抽查，`--transforms-only` 跳过独立求值几何。源动画转换允许的 0.004 格误差不适用于无损编码的字节核对。
- 重新导出的 EUV 可能改变总线排列，或比旧场景多一个 `"geometry": null`。只优化存储时保留原有动画和场景。确需重导时单独核对导出差异，再用同一份导出结果验证压缩。
- 将验收后的同一批 `atlas/` 中 OBJ、场景、动画及实际生成的 `.meshframes`、`.uvframes` 配套放入 `$assets/models/machines/`，配套 `textures/atlas.png` 放入 `$assets/textures/models/machines/<名称>/`。核对引用后再替换旧资源。

## 附录 C　已有 HMF2 时直接换成 HMF3

只需第 1 节的变量。将 `$inputDir` 指向存有旧场景和网格的目录，按文件名调整 `$name`。当前工程的提拉、切割、划片机已是 HMF3，会直接跳过。脚本把候选文件写到新目录，保持原状态编号和时序。

```powershell
$inputDir = "$assets/models/machines"
$name = 'wafer_saw'
& $py -B $prepare hmf2 "$inputDir/$name.scene.json" "$work/hmf3-$name"
if ($LASTEXITCODE -ne 0) { throw 'HMF conversion failed' }
```

工具调用 `hbm_meshframes.repack_v2`，再用 `decode` 按状态逐字节比较面角数、位置、法线和 UV。场景与网格应同名同目录，`geometry.resource` 要指向该网格。工具只替换场景的 `geometry.format` 标记。将两项一起发布，原动画和材质保持不变。

## 本地记录

以下材料位于 `工程记录/`。

- `武器爆炸物移植/firearms-system/2026-12-21-m2-blender-200.md`
- `机器移植/2026-12-11-semiconductor-machines.md`
- `渲染优化/2026-12-13-semiconductor-instance-memory.md`
- `维护优化/2026-12-13-xz-private-package.md`
