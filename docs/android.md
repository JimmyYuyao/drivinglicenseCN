# Android 开发

使用 JDK 17、Android SDK Platform 34、Build Tools 34.0.0 和 Platform Tools。项目使用 Gradle Wrapper 8.9、Android Gradle Plugin 8.7.2、Kotlin 2.1.21、KSP 2.1.21-2.0.1、Kuikly 2.22.0。最低 API 23，调试目标 API 34。

## 构建与安装

应用 [0.6.0](../androidApp/build.gradle.kts) 使用构建号 7，首次搭载 [20261224.1](../content/question-bank/releases/20261224.1.json) 的 300 道学习题。0.5.0 构建 6 首次搭载 [20261223.4](../content/question-bank/releases/20261223.4.json) 的 274 题。0.4.0 构建 5 首次搭载 [20261223.3](../content/question-bank/releases/20261223.3.json) 的 250 题。0.3.0 构建 4 沿用首次随构建 3 分发的 `20261223.2`。检查脚本读取 Gradle 中唯一的 `versionCode` 正整数字面量。只改应用功能时保持题库首发号不变。更新内容时需递增两种版本，详见[版本检查与基线选择](../content/question-bank/README.md#应用升级和题库换版)。

在 Android Studio 打开仓库根目录，选择 JDK 17 作为 Gradle JVM 并等待同步。也可从 PowerShell 运行，以下示例按 Windows 默认 SDK 安装位置设置当前终端变量。

```powershell
$env:ANDROID_HOME = "$HOME\AppData\Local\Android\Sdk"
.\gradlew.bat :androidApp:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

启动 Android 模拟器后，将下方序列号替换为上一步列出的目标模拟器。已有设备上的同签名应用会被更新。**要验证从 0.5.0 覆盖升级，请先按下方步骤保留旧版样本。** 本次换库会结束原来的未完练习。旧版未保存自测成绩和未完卷。遇到签名不一致时，改用原签名构建或换空白测试实例，卸载或清空数据会丢失本机记录。

```powershell
$serial = "emulator-5554"
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb -s $serial install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
& $adb -s $serial shell am start -n com.jimmyyuyao.drivinglicensecn/.MainActivity
```

核对初始页没有选中地区，显示 262 道全国题。依次点击南京、昆山、昆山、南京，对照[适用表](regions.md)检查范围与选中状态。完全关闭后重新启动，应恢复未选择状态。有未完练习或未完自测时，主动选择继续才切回原考区。

在专用模拟器中打开系统显示设置，切换深色模式。首页图、文字、背景、状态栏和选择区应同步更新，考试地保持不变。也可在该模拟器使用 `& $adb -s $serial shell cmd uimode night yes` 和 `& $adb -s $serial shell cmd uimode night no` 验证两种模式。分别在浅色与深色下重启应用，检查初始画面。图片从安装包的 assets/home 读取，首次加载异步解码期间显示同色天空背景。

## 常见问题

- 使用其他 SDK 路径时，调整当前终端的 ANDROID_HOME 或在不纳入版本控制的 local.properties 中设置 sdk.dir。
- Windows 中文路径会触发 AGP 的路径预检查。项目在 gradle.properties 中启用了 android.overridePathCheck，构建时有实验性选项提示。若本机工具不支持该路径，可在纯英文路径的工作副本复测。
- Windows 上 CocoaPods 插件会跳过依赖 macOS 的任务，iOS 单独按[开发说明](ios.md)验收。
- 依赖解析失败先检查 Google Maven、Maven Central 与腾讯 Maven 可访问性，保留版本和校验值。代理与凭据仅放在本机配置中。

## 题库验收

从仓库根目录验证本轮冻结清单、APK 中 18 张题图的文件名和摘要、81 张精选卡片、题图解码及两地组卷条件。以下基线为 0.5.0 的提交，图像检查需要与 [CI](../.github/workflows/verify.yml) 一致的 Pillow 环境。

```powershell
$base = "3a778edf99d3451a63dd045ac535825f3be38459"
python scripts/question_bank.py check --base $base --apk androidApp/build/outputs/apk/debug/androidApp-debug.apk
python scripts/recall.py check
python scripts/self_test_bank.py
```

在项目专用的雷电实例或标准 AVD 中安装调试 APK。核对序列号，避免覆盖其他设备。依次做以下检查。

1. 未选考区时查看全国题库，点击通行，打开 T001 和大图，返回后展开解析。检查 T004 的修订号、题图原色、来源和每项错因。回到目录保留通行分类。
2. 南京和昆山各有 292 道，共享全国 262 道及江苏 22 道。南京显示南京 8 题，昆山显示苏州全市 8 题，核对 NJ 和 SZ 题号不会互串。在题库及按范围背诵中核对[新增 26 题](self-test-progress/content.md)和解析，特别是全国事故 30 题与另两道江苏事故题的区别。回看 T065–T088 及[上版六张图](self-test/figures.md)，精选专题仍为 6 个、共 81 张。
3. 升级前后核对应用构建号、题库版本和首次安装时间。分别测小屏、长屏、系统明暗切换、进后台后恢复，结束时恢复测试实例的分辨率、网络及外观。
4. 雷电关闭网络时可能丢失调试连接。断网补测使用独立的 Android 15 AVD，640 × 1280、320 dpi，对应 320 dp 宽。核对 `dumpsys connectivity` 中无默认网络，强制停止后冷启动，并实际进入地方目录、展开解析和翻看背诵卡。旧版结果见[第二阶段实测](question-bank/verification.md)。

## 从 0.5.0 覆盖升级

1. 仅在专用雷电实例 `DrivingCN-QA` 操作。用多开器和 `adb devices -l` 核对实例名称及序列号。对照两个 APK 的包名和 `apksigner verify --print-certs` 输出，确认使用相同的调试签名。保留旧版调试包，避免在已有新版数据的设备上降级。
2. 在 0.5.0 上准备合成样本。例如，从未练过的空白测试记录开始，在南京顺序练习全国通行题，提交 T001 的错误选项 B，停在反馈页。记录题号、最近错选、已练和待重练数量，强停重开核对仍可续练。升级前后分别执行以下命令，记录版本和首次安装时间。

```powershell
$pkg = "com.jimmyyuyao.drivinglicensecn"
& $adb -s $serial shell dumpsys package $pkg | Select-String "versionCode=|versionName=|firstInstallTime=|lastUpdateTime="
```

3. 用上面的 `install -r` 命令覆盖安装，保留应用数据。核对构建号从 6 变为 7、版本为 0.6.0、首次安装时间保持不变。启动后检查题库 `20261224.1`、换库提示和未选城市状态。旧轮应结束，原有已练数和错选在适用范围内仍然可查。用上例验证错题本能显示最近错选 B，重练时没有自动勾选。自测成绩和未交卷的自测应为空。
4. 单独验证同库覆盖安装。用 0.6.0 建立未完练习和另一城市的未完自测，待显示保存成功后，在原截止前覆盖安装相同版本。分别点继续，核对各自的城市、题序、题位、练习反馈及自测已选项。计时应包含覆盖安装所花时间。
5. 0.6.0 继续使用应用私有的 `noBackupFilesDir`，读取旧格式后按[迁移与回退说明](self-test-progress/storage.md)核对新记录。旧应用无法读取新格式，回退验证应使用隔离样本和升级前快照。设备文件测试会重启应用进程，请与下面的冷启动复测分开进行。过去的覆盖升级记录见[第五阶段报告](self-test/verification.md)及[第四阶段报告](review/verification.md)。

## 离线练习、错题本与背诵

1. 在独立的空记录样本中，未选地区时先在查阅目录展开解析。退出目录核对已练仍为 0/262。练习全国通行 T001，先改选再提交，连续点击应只判一次。
2. 记下当前题号与步骤。将应用送到后台再切回，在已确认反馈、下一题及未提交时分别强停并重开。验证主动续练恢复题号、反馈及城市，未交选项清空。
3. 重练答对仅剩的一道错题后重开，仍能继续查看反馈。点击查看结果后再重开，不再显示继续。切换系统主题并检查最后一项可达。
4. 按[地区示例](regions.md)验证南京、昆山、冷启动未选和再选南京时的错题数。验证「已纠正」仍能查看原错选。点「背这题」，核对正面和无障碍节点均无答案及历史选择，放大图片、揭晓、翻卡，再返回原详情和页码。
5. 保留一轮随机练习，背诵 T007 和 P020。题目有效性不变时检查进度及练习文件不变。再从待重练按范围开始，取消替换并回原列表。测试 JS022 长题、日夜模式、系统返回和末项可达性。完整预期见[练习与复习规则](practice/rules.md)。
6. 断网与写入异常使用独立 AVD。故障注入仅在更换应用 ID 的隔离副本执行。读取异常时普通背诵仍可用。0.2.0 升 0.3.0、全国 200 题及早期离线核对结果见[第三阶段实测](practice/verification.md)。

## 限时自测验收

下列步骤说明 0.6.0 的验收方法。设备、实际用时、结果和未测项以[第六阶段报告](self-test-progress/verification.md)为准。[第五阶段报告](self-test/verification.md)保留旧版只有内存自测时的结果。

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

3. 逐次记录尺寸、练习及自测状态、启动序号、进程号、前台活动、启动命令结果、首帧信息和首页可操作时间。核对未选城市、已练数和续练入口。待记录核实后打开「自测成绩」再返回。有未完卷时实际续考，再选「稍后继续」。无未完卷时点「限时自测」，看到选择考试地的提示再返回。启动命令返回成功仍需观察页面和点击结果。
4. 单列超时、白屏、崩溃或连接中断。先记录截图、时间、进程和相关的脱敏系统日志，再尝试恢复。无法取得首帧或节点时注明缺项，重试成功也保留原异常。未复现时仅说明本次样本结果。结束后恢复测试实例原有尺寸、密度、网络和外观。
