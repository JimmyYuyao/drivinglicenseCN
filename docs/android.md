# Android 开发

使用 JDK 17、Android SDK Platform 34、Build Tools 34.0.0 和 Platform Tools。项目使用 Gradle Wrapper 8.9、Android Gradle Plugin 8.7.2、Kotlin 2.1.21、KSP 2.1.21-2.0.1、Kuikly 2.22.0。最低 API 23，调试目标 API 34。

## 构建与安装

应用 0.3.0 使用构建号 4，沿用首次随构建 3 分发的题库 `20261223.2`。检查脚本读取 Gradle 中唯一的 `versionCode` 正整数字面量。只改应用功能时保持题库首发号不变。更新内容时需递增两种版本，详见[版本检查与基线选择](../content/question-bank/README.md#应用升级和题库换版)。

在 Android Studio 打开仓库根目录，选择 JDK 17 作为 Gradle JVM 并等待同步。也可从 PowerShell 运行，以下示例按 Windows 默认 SDK 安装位置设置当前终端变量。

```powershell
$env:ANDROID_HOME = "$HOME\AppData\Local\Android\Sdk"
.\gradlew.bat :androidApp:assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

启动 Android 模拟器后，将下方序列号替换为上一步列出的目标模拟器。已有设备上的应用会被更新。

```powershell
$serial = "emulator-5554"
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb -s $serial install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
& $adb -s $serial shell am start -n com.jimmyyuyao.drivinglicensecn/.MainActivity
```

核对初始页没有选中地区，显示 200 道全国题。依次点击南京、昆山、昆山、南京，对照[适用表](regions.md)检查范围与选中状态。完全关闭后重新启动，应恢复未选择状态。

在专用模拟器中打开系统显示设置，切换深色模式。首页图、文字、背景、状态栏和选择区应同步更新，考试地保持不变。也可在该模拟器使用 `adb shell cmd uimode night yes` 和 `adb shell cmd uimode night no` 验证两种模式。分别在浅色与深色下重启应用，检查初始画面。图片从安装包的 assets/home 读取，首次加载异步解码期间显示同色天空背景。

## 常见问题

- 使用其他 SDK 路径时，调整当前终端的 ANDROID_HOME 或在不纳入版本控制的 local.properties 中设置 sdk.dir。
- Windows 中文路径会触发 AGP 的路径预检查。项目在 gradle.properties 中启用了 android.overridePathCheck，构建时有实验性选项提示。若本机工具不支持该路径，可在纯英文路径的工作副本复测。
- Windows 上 CocoaPods 插件会跳过依赖 macOS 的任务，iOS 单独按[开发说明](ios.md)验收。
- 依赖解析失败先检查 Google Maven、Maven Central 与腾讯 Maven 可访问性，保留版本和校验值。代理与凭据仅放在本机配置中。

## 题库验收

在项目专用的雷电实例或标准 AVD 中安装调试 APK。核对序列号，避免覆盖其他设备。依次做以下检查。

1. 未选考区时查看全国题库，点击通行，打开 T001 和大图，返回后展开解析。检查 T004 的修订号、题图原色、来源和每项错因。回到目录保留通行分类。
2. 南京和昆山分别有 230 道，江苏共用 22。南京显示南京 8 题，昆山显示苏州全市 8 题，核对 NJ 和 SZ 题号不会互串。
3. 升级前后核对应用构建号、题库版本和首次安装时间。分别测小屏、长屏、系统明暗切换、进后台后恢复，结束时恢复测试实例的分辨率、网络及外观。
4. 雷电关闭网络时可能丢失调试连接。断网补测使用独立的 Android 15 AVD，核对默认网络为空，强制停止后冷启动，并实际进入地方目录与展开解析。见[第二阶段实测](question-bank/verification.md)。

## 离线练习与设备文件测试

0.3.0 使用应用私有的 `noBackupFilesDir`。从旧调试版覆盖安装前，先核对测试实例名称、序列号、应用包名和签名。用同一调试密钥执行 `adb -s <serial> install -r`，保留原应用数据。测试包及执行命令见[本机存储与设备文件测试](practice/storage.md)。仪器测试会重新启动应用进程，使用专用实例。

1. 从 0.2.0 升级后，未选地区时先在查阅目录展开解析。退出目录核对已练仍为 0/200。练习全国通行 T001，先改选再提交，连续点击应只判一次。
2. 记下当前题号与步骤。将应用送到后台再切回，在已确认反馈、下一题及未提交时分别强停并重开。验证主动续练恢复题号、反馈及城市，未交选项清空。
3. 重练答对仅剩的一道错题后重开，仍能继续查看反馈。点击查看结果后再重开，不再显示继续。切换系统主题并检查最后一项可达。
4. 断网与写入异常使用独立 AVD。故障注入仅在更换应用 ID 的隔离副本执行。具体观察见[第三阶段实测](practice/verification.md)。
