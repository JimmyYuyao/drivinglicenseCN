# Android 开发

使用 JDK 17、Android SDK Platform 34、Build Tools 34.0.0 和 Platform Tools。项目使用 Gradle Wrapper 8.9、Android Gradle Plugin 8.7.2、Kotlin 2.1.21、KSP 2.1.21-2.0.1、Kuikly 2.22.0。最低 API 23，调试目标 API 34。

## 构建与安装

[0.12.0](../androidApp/build.gradle.kts) 构建 13 与 0.11.0 构建 12 沿用 0.10.0 构建 11 首次搭载的 [20261225.1](../content/question-bank/releases/20261225.1.json)，共 500 题。同签覆盖 0.10.0 或 0.11.0 时可以续练、续考。**从 0.8.0 或 0.9.0 跨版本升级前请先交卷并完成本轮练习，换库会结束未完成的任务。**

旧版 0.9.0 构建 10 沿用 0.8.0 构建 9 首次搭载的 [20261224.2](../content/question-bank/releases/20261224.2.json) 的 360 道题。0.7.0 构建 8 沿用原库，0.6.0 构建 7 首次搭载 [20261224.1](../content/question-bank/releases/20261224.1.json) 的 300 道学习题。0.5.0 构建 6 首次搭载 [20261223.4](../content/question-bank/releases/20261223.4.json) 的 274 题。0.4.0 构建 5 首次搭载 [20261223.3](../content/question-bank/releases/20261223.3.json) 的 250 题。0.3.0 构建 4 沿用首次随构建 3 分发的 `20261223.2`。检查脚本读取 Gradle 中唯一的 `versionCode` 正整数字面量。只改应用功能时保持题库首发号不变。更新内容时需递增两种版本，详见[版本检查与基线选择](../content/question-bank/README.md#应用升级和题库换版)。

在 Android Studio 打开仓库根目录，选择 JDK 17 作为 Gradle JVM 并等待同步。也可从 PowerShell 运行，以下示例按 Windows 默认 SDK 安装位置设置当前终端变量。

```powershell
$env:ANDROID_HOME = "$HOME\AppData\Local\Android\Sdk"
.\gradlew.bat :androidApp:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

启动 Android 模拟器后，将下方序列号替换为上一步列出的目标模拟器。已有设备上的同签名应用会被更新。**要验证从 0.6.0 或 0.7.0 覆盖升级，请先按下方步骤保留旧版样本。** 从这两个旧版直接换库会结束原来的未完练习。未交的自测作废，已交成绩和原题已记错次保留。遇到签名不一致时，改用原签名构建或换空白测试实例，卸载或清空数据会丢失本机记录。

```powershell
$serial = "emulator-5554"
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb -s $serial install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
& $adb -s $serial shell am start -n com.jimmyyuyao.drivinglicensecn/.MainActivity
```

核对初始页没有选中地区，显示 454 道全国题和 72 张图卡。依次点击南京、昆山、昆山、南京，对照[适用表](regions.md)检查范围与选中状态。完全关闭后重新启动，应恢复未选择状态。有未完练习或未完自测时，主动选择继续才切回原考区。

在专用模拟器中打开系统显示设置，切换深色模式。首页图、文字、背景、状态栏和选择区应同步更新，考试地保持不变。也可在该模拟器使用 `& $adb -s $serial shell cmd uimode night yes` 和 `& $adb -s $serial shell cmd uimode night no` 验证两种模式。分别在浅色与深色下重启应用，检查初始画面。图片从安装包的 assets/home 读取，首次加载异步解码期间显示同色天空背景。

## 常见问题

- 使用其他 SDK 路径时，调整当前终端的 ANDROID_HOME 或在不纳入版本控制的 local.properties 中设置 sdk.dir。
- Windows 中文路径会触发 AGP 的路径预检查。项目在 gradle.properties 中启用了 android.overridePathCheck，构建时有实验性选项提示。若本机工具不支持该路径，可在纯英文路径的工作副本复测。
- Windows 上 CocoaPods 插件会跳过依赖 macOS 的任务，iOS 单独按[开发说明](ios.md)验收。
- 依赖解析失败先检查 Google Maven、Maven Central 与腾讯 Maven 可访问性，保留版本和校验值。代理与凭据仅放在本机配置中。

## 题库验收

从仓库根目录验证本轮冻结清单、APK 中 76 张题图、24 张界面图片的文件名和摘要、81 张精选卡片、题图解码及两地组卷条件。以下基线为 0.9.0 的提交，图像检查需要与 [CI](../.github/workflows/verify.yml) 一致的 Pillow 环境。

```powershell
$base = "5a0a367e37fc9c29738e93aecc4c841cf4636885"
python scripts/question_bank.py check --base $base --apk androidApp/build/outputs/apk/debug/androidApp-debug.apk
python scripts/recall.py check
python scripts/comparisons.py check
python scripts/self_test_bank.py
python scripts/home_assets.py --apk androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

在项目专用的雷电实例或标准 AVD 中安装调试 APK。核对序列号，避免覆盖其他设备。依次做以下检查。

1. 未选考区时查看全国题库，点击通行，打开 T001 和大图，返回后展开解析。检查 T004 的修订号、题图原色、来源和每项错因。回到目录保留通行分类。
2. 南京和昆山各有 490 道，共享全国 454 道及江苏 26 道。南京显示南京 10 题，昆山显示苏州全市 10 题，核对 NJ 和 SZ 题号不会互串。在目录和背诵中查看[新增内容](bank-expansion/report.md)。事故主类含 54 道全国题及 JS006、JS022。两城各有 76 张图卡，含 JS023、JS024。核对 T107、T110、T135、A037、B037 的图意、放大与解析。精选专题保持 6 个、81 张。
3. 升级前后核对应用构建号、题库版本和首次安装时间。分别测小屏、长屏、系统明暗切换、进后台后恢复，结束时恢复测试实例的分辨率、网络及外观。
4. 雷电关闭网络时可能丢失调试连接。断网补测使用独立的 Android 15 AVD，640 × 1280、320 dpi，对应 320 dp 宽。核对 `dumpsys connectivity` 中无默认网络，强制停止后冷启动，并实际进入地方目录、展开解析和翻看背诵卡。旧版结果见[第二阶段实测](question-bank/verification.md)。

## 从 0.10.0 覆盖升级到 0.11.0

1. 在专用测试实例准备练习反馈、未交自测和同分历史。记下首次安装时间、提交数、当前题号和剩余时间。按上面的同签覆盖步骤安装，保留原记录。
2. 强停再打开，确认能恢复练习反馈和原自测题位，剩余时间按原截止时间减少。进入历史成绩，取消重练后原轮应仍在。确认替换并重启后，按所选题号续练，原卷判定保持不变。
3. 从学习和背诵进入看图速记，验证仅全国及两地的分页。检查大字号的第 100 题、主题、替换确认和触控区域。见[实测记录](focused-study/verification.md)。

## 从 0.8.0 或 0.9.0 升级到 0.10.0

1. 仅在专用测试实例准备已交成绩、两类错题和有反馈的未完练习。构建 9 选昆山短卷，选答后强停并等到期。构建 10 选南京长卷，选答后强停，未到期时升级。
2. 使用同签名 APK 执行上面的覆盖安装命令。保留应用数据和首次安装时间。换库后两类未完任务均结束，过期卷不补算。核对已交场次、原判定与未改题的错题记录，再新建自测并强停续考。
3. 两种旧格式、混合槽、升级中断与设备实测范围见[第九阶段报告](bank-expansion/report.md)。已有进度请勿卸载、清数据或强行降级。

## 历史验证 · 从 0.8.0 覆盖升级到 0.9.0

1. 使用项目专用模拟器和合成记录。保留构建 9 的调试包与独立快照，确认包名、签名相同，记录两份文件的格式和首次安装时间。保留已确认的练习反馈、自测草稿、错题和成绩。
2. 同签覆盖至 0.9.0 构建 10。题库不变，两种任务仍可主动继续，核对原选择、反馈和实际剩余时间。正常打开不升级记录。首笔改选后强停再启动，核对两代混合时的续考、下一笔确认及最终镜像。到时只结算一次。升级后的记录不可直接降级。详见[新格式与恢复](progress-and-retry/storage.md)。
3. 验证错题本在全部范围内提示同类重练。切换来源及考区、查看已纠正、翻页后返回、取消替换和确认替换。练习设置中重练范围的数量按当前来源的待重练题计算。
4. 测量存储时，按[隔离基准步骤](../checks/benchmark/README.md)使用两个独立应用 ID。勿向主应用写测试文件。记录新旧分位数和最慢样本，按[本次报告](progress-and-retry/verification.md)核对结果。

## 从 0.6.0 或 0.7.0 覆盖升级

以下保留 0.8.0 时的换库验收步骤，使用对应的历史安装包。

1. 仅在专用雷电实例 `DrivingCN-QA` 或隔离 AVD 操作。用多开器和 `adb devices -l` 核对实例名称及序列号。对照两个 APK 的包名和 `apksigner verify --print-certs` 输出，确认使用相同的调试签名。保留旧版调试包，避免在已有新版数据的设备上降级。
2. 在 0.6.0 上保留一轮已经提交过一题的练习、一场有选项的百题未交卷及既有成绩、错题。使用合成记录。等确认保存后强停重开并核对已练、待重练、考区、题位、最近错选和截止时间。升级前后分别记录包信息。

```powershell
$pkg = "com.jimmyyuyao.drivinglicensecn"
& $adb -s $serial shell dumpsys package $pkg | Select-String "versionCode=|versionName=|firstInstallTime=|lastUpdateTime="
```

3. 同库样本按 7 → 8 安装，首次安装时间不变，题库保持 `20261224.1`。先选异地再主动恢复，分别核对自测选择和练习反馈。计时包括安装和离开时间。
4. 换库样本分别按 7 → 9、8 → 9 安装。不要先卸载。首次安装时间不变，版本为 0.8.0 和 `20261224.2`。检查[换库提示](redesign/screens/upgrade.png)，未完练习结束，旧未交卷即使已过期也不补算。已练、已交成绩和旧错选应仍可查。旧版 0.5.0 升级步骤与实测见[第六阶段报告](self-test-progress/verification.md)。
5. 0.8.0 使用应用私有的 `noBackupFilesDir` 和 DLCP2，按[迁移与回退说明](self-test-progress/storage.md)核对记录。回退验证使用隔离样本及升级前快照。不要覆盖用户新版数据。设备文件测试会重启应用进程，请与冷启动复测分开。

## 离线练习、错题本与背诵

1. 在独立的空记录样本中，未选地区时先在查阅目录展开解析。退出目录核对已练仍为 0/322。练习全国通行 T001，先改选再提交，连续点击应只判一次。
2. 记下当前题号与步骤。将应用送到后台再切回，在已确认反馈、下一题及未提交时分别强停并重开。验证主动续练恢复题号、反馈及城市，未交选项清空。
3. 重练答对仅剩的一道错题后重开，仍能继续查看反馈。点击查看结果后再重开，不再显示继续。切换系统主题并检查最后一项可达。
4. 按[地区示例](regions.md)验证南京、昆山、冷启动未选和再选南京时的错题数。验证「已纠正」仍能查看原错选。点「背这题」，核对正面和无障碍节点均无答案及历史选择，放大图片、揭晓、翻卡，再返回原详情和页码。
5. 保留一轮随机练习，背诵 T007 和 P020。题目有效性不变时检查进度及练习文件不变。再从待重练按范围开始，取消替换并回原列表。测试 JS022 长题、日夜模式、系统返回和末项可达性。完整预期见[练习与复习规则](practice/rules.md)。
6. 断网与写入异常使用独立 AVD。故障注入仅在更换应用 ID 的隔离副本执行。读取异常时普通背诵仍可用。0.2.0 升 0.3.0、全国 200 题及早期离线核对结果见[第三阶段实测](practice/verification.md)。

## 限时自测验收

下列步骤用于回归限时自测。设备、实际用时、结果和未测项见[第十阶段报告](focused-study/verification.md)、[第九阶段报告](bank-expansion/report.md)、[第八阶段报告](progress-and-retry/verification.md)及[第七阶段报告](redesign/verification.md)。[第五阶段报告](self-test/verification.md)保留旧版只有内存自测时的结果。

1. **雷电交互。** 先保留南京的一轮未完练习。重启应用，等进度读取完成，记下题号、已交数、已练和待重练数。首页不选城市，点「限时自测」，在准备页点「昆山」。分别核对 20 题 9 分钟和 100 题 45 分钟，查看[计分与限制](practice/rules.md#限时自测)。
2. **答题与离开。** 开短测，改选、留空、看大图，切到后台再回来，核对剩余时间和题位。切换明暗、滚到长题末项，检查读屏节点没有答案或解析。按系统返回先收起大图或返回题页。从题页离开后分别测试「继续答题」「稍后继续」「放弃本卷」。取消放弃应保留选择，确认放弃后无成绩、不记错。
3. **跨进程续考。** 短测和长卷分别操作。等「进度已保存到本机」后记下进程号、已答数、题序、题位、最终选择与剩余时间。按下节命令强停重启，确认进程号变化。先选另一城市，再从首页续考。应回到原考区及已确认的题位，原选择仍在，剩余时间扣除离开时长。页面重建与进程重启分别记录。
4. **主动交卷。** 至少留一道已知错选和一道未答。通过答题卡跳转，点「首个未答」，取消一次交卷，再确认交卷。核对总分、用时、六类表现、错选原因和未答讲解。强停重开后同一卷只有一条成绩、每个错选仅记一次。未答不加错次。切回原练习城市，核对未完练习的题序、反馈和已练数不变。
5. **成绩与错题。** 在「自测成绩」按考区、卷长筛选。跨区查看先看原卷统计，切回后再复盘错选和未答题。打开错题本选「自测错过」，核对重复题合并、最近错选和来源。重练答对后核对状态与原卷分数。仅用可丢弃的测试记录验证清空操作，先取消，再确认。核对所有筛选外的成绩也被清空，错题汇总、日常练习与未完自测均保留。
6. **Android 15 断网小屏。** 在上文的 320 dp 独立 AVD 复核题图和长文。20 题短测分别验证换进程续考，以及应用已强停、过原截止再启动的到时交卷。后者须实际等待跨过 9 分钟时限，核对无补答、重开不重复计分。100 题卷用答题卡往返第 1 题和第 100 题，改选、强停再恢复后手动交卷。实际等待与 [SelfTestTest 模拟时钟](../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/SelfTestTest.kt)的截止、回拨和跨日测试分开记录。
7. **异常恢复。** 两类记录共用一对文件，自测操作会触发写入。仅用隔离样本验证写入中断、单份损坏和保存待核对。按提示重读，核实上一步的实际结果，再继续操作。避免在验收材料中保存真实作答明细。详见[记录边界与恢复规则](self-test-progress/storage.md)。

## 雷电冷启动与白屏复测

0.3.0 在 720 × 1600、练习结算后曾出现一次白屏，系统记录 `failed to attach`。当时没有取得应用异常栈，重启专用实例并还原尺寸后三次均能打开首页。根因尚未确定。0.4.0 在两种屏高下分别用未完轮次及已结算状态冷启动，每组 3 次，共 12 次，均能进入背诵目录，详见[第四阶段验证记录](review/verification.md)。

0.5.0 在 720 × 1280 和 720 × 1600、320 dpi 下各连续冷启动 3 次，每次打开「限时自测」。结果见[第五阶段验证记录](self-test/verification.md)。

1. 核对 `$adb`、`$serial` 和 `$pkg` 指向上述专用实例及包名。用 `shell wm size`、`shell wm density` 记录原始尺寸、覆盖值和密度。每次调整尺寸后核对实际值，记录练习状态。有未完轮次时记下已交数与城市。
2. 每次先强停，确认旧进程已退出，再启动主活动并记录新进程。总计 6 次，期间不清空应用数据。

```powershell
& $adb -s $serial shell am force-stop $pkg
& $adb -s $serial shell pidof $pkg
& $adb -s $serial shell am start -W -n "$pkg/.MainActivity"
& $adb -s $serial shell pidof $pkg
& $adb -s $serial shell dumpsys activity activities | Select-String "mResumedActivity|topResumedActivity"
```

3. 逐次记录尺寸、练习及自测状态、启动序号、进程号、前台活动、启动命令结果、首帧信息和首页可操作时间。核对未选城市、已练数和续练入口。待记录核实后打开底部「成绩」再返回。有未完卷时实际续考，再选「稍后继续」。无未完卷时点「限时自测」，看到选择考试地的提示再返回。启动命令返回成功仍需观察页面和点击结果。
4. 单列超时、白屏、崩溃或连接中断。先记录截图、时间、进程和相关的脱敏系统日志，再尝试恢复。无法取得首帧或节点时注明缺项，重试成功也保留原异常。未复现时仅说明本次样本结果。结束后恢复测试实例原有尺寸、密度、网络和外观。

## 0.12.0 的输入与恢复检查

使用专用测试实例，确保没有个人数据及即将到期的真实自测。原有设备文件检查可单独执行。加上 `-e search true` 可在同一次运行中检查中文合成、全角题号、连续改词、选区、零结果与清空。此项会启动应用。测试用例仅在当前测试活动中关闭系统软键盘自动弹出，以免系统与测试输入法同时修改组合区。

```powershell
.\gradlew.bat :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest
& $adb -s $serial install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
& $adb -s $serial install -r androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
& $adb -s $serial shell am instrument -w -e search true com.jimmyyuyao.drivinglicensecn.test/com.jimmyyuyao.drivinglicensecn.PracticeStorageChecks
```

另使用系统键盘输入题号，核对候选栏、收键盘、分页和系统返回。在 320 dp 上以 1.3 倍字体检查两个任务、长选项与底部操作条。大字偏好随 Activity 重建生效。已保存的学习任务可以续接，检索与试选只在当前页面保留。参见[第十一阶段验收](study-atlas/verification.md)。
