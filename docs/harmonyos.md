# HarmonyOS NEXT 调试

鸿蒙宿主使用 ArkTS 和 N-API，首页来自 `shared/src/commonMain/kotlin`。启动时 `EntryAbility` 加载 `pages/Index`，Kuikly 原生模式打开 `StudyHome`。共享代码经 KSP 生成 `initKuikly()` 并注册页面，无需再写一份鸿蒙首页。

## 环境

- JDK 17、仓库 Gradle Wrapper 8.9。鸿蒙使用独立的 `settings.ohos.gradle.kts`，避免与 Android 和 iOS 的 Kotlin 插件混用。
- Kotlin 2.0.21-KBA-010、KSP 2.0.21-1.0.27 和 Kuikly 2.22.0 的 `2.0.21-ohos` 变体。KSP 对 KBA 版本后缀会发出版本警告，需核实处理器实际生成了页面注册代码。
- [Kuikly 源码构建说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/README-zh_CN.md)建议使用 DevEco Studio 5.1 或更高版本及 API 18 或更高版本的 SDK。应用最低兼容 HarmonyOS 5.0.0（API 12）。[渲染器 2.22.0](https://ohpm.openharmony.cn/ohpm/@kuikly-open/render) 只提供 arm64-v8a 原生库，运行时选用对应设备。
- 首次构建需要下载 Kotlin/Native、LLVM 和平台依赖。请预留数 GB 空间。构建前在当前终端设置 `DEVECO_STUDIO_HOME` 为实际 IDE 安装目录，或将 `OHOS_SDK_HOME` 指向包含 `native/sysroot` 的 OpenHarmony SDK 目录。以下是 Windows 示例。

```powershell
$env:DEVECO_STUDIO_HOME = 'C:\Program Files\Huawei\DevEco Studio'
$env:OHOS_SDK_HOME = Join-Path $env:DEVECO_STUDIO_HOME 'sdk\default\openharmony'
Test-Path (Join-Path $env:OHOS_SDK_HOME 'native\sysroot')
```

## 编译和运行

在仓库根目录执行。第一条命令只编译共享 Kotlin 代码，第二条完成原生链接并复制供宿主使用的库和头文件。共享代码改动后须重新执行第二条，构建失败时不要使用上次留下的产物。

```powershell
.\gradlew.bat -c settings.ohos.gradle.kts :shared:compileKotlinOhosArm64
.\gradlew.bat -c settings.ohos.gradle.kts :shared:stageOhosDebug
```

| 检查内容 | 成功时的产物 |
| --- | --- |
| 共享代码编译 | `shared/build/ohos/classes/kotlin/ohosArm64/main/klib/shared.klib` |
| 日间与夜间首页图片 | `ohosApp/entry/src/main/resources/resfile/home/` 下的 `jiangsu.png` 和 `jiangsu-night.png` |
| 原生动态库 | `ohosApp/entry/libs/arm64-v8a/libshared.so` |
| N-API 使用的头文件 | `ohosApp/entry/generated/kuikly/libshared_api.h` |

鸿蒙的原生库不包含图片。`stageOhosDebug` 会执行 `stageOhosAssets`，按 [Kuikly 静态资源说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/DevGuide/assets-resource.md) 将 `shared/src/commonMain/assets` 下的资源按原目录结构复制到 `resfile`。图片使用 `assets://home/` 前缀。只更新图片时可执行 `.\gradlew.bat -c settings.ohos.gradle.kts :shared:stageOhosAssets` 并重新打包 HAP。只维护共享源文件，生成的副本不进 Git。

1. 用 DevEco Studio 打开 `ohosApp` 并同步，或在该目录用 DevEco 终端执行 `ohpm install --all`。检查 `entry/oh_modules/@kuikly-open/render/libs/arm64-v8a/libkuikly.so`。版本需与根目录 `kuiklyVersion` 一致。
2. 选择默认产品和 `entry` 的 Debug 构建，执行 Build Hap(s)。CMake 会检查 N-API 所需文件。若存在缺失，按上表核对原生链接和依赖安装结果。确认 `entry/build/default/outputs/default/` 下有新的 HAP。
3. 在本机的 Project Structure → Signing Configs 配置调试签名后，用 Run 启动 `entry`。不要提交证书、密码、调试签名配置和本机路径。仓库中不含签名材料。
4. 断网后冷启动，核对科目一、C1/C2 初次申领、考试地和题库状态。依次选择南京、昆山，再回到南京，检查高亮和范围同步变化、底部可滚动、状态栏未遮挡。销毁页面后重建，确认恢复未选择状态。

## 深浅色切换

宿主跟随[系统颜色模式](https://developer.huawei.com/consumer/en/doc/harmonyos-guides/ui-dark-light-color-adaptation)。启动时 `Index` 将布尔值 `isNightMode` 放入首页参数。`StudyDelegate` 复用 [Kuikly 2.22.0 的系统配置监听](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ohos/src/main/ets/KRNativeRenderController.ets)，调用父类逻辑后将 `themeDidChanged` 事件送给已有页面。系统栏由 `EntryAbility` 更新，启动页背景使用 `base` 和 `dark` 资源。

真机验收时分别在浅色、深色下冷启动，核对顶部插图、背景和系统栏。选择昆山后切换系统模式再切回，检查图片、前景和背景随系统更新，全程保持昆山选中。还需验证应用退到后台时切换系统模式，回到前台后颜色与系统一致。

## 核验记录

在 Windows 上已核对 [Kuikly 鸿蒙接口说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/QuickStart/harmony.md)、[脚手架 0.2.11](https://www.npmjs.com/package/@kuikly-ai/create-kuikly-app/v/0.2.11) 的版本组合以及已发布渲染器的类型定义。

- JSON 和 JSON5 配置、图标 SVG 均可解析。N-API 调用、ArkTS 页面名与 KSP 生成的初始化函数和页面注册一致。
- `:shared:stageOhosAssets` 通过，生成的两张首页图片与各自源文件的 SHA-256 一致。
- `:shared:compileKotlinOhosArm64` 通过。已核对 `shared.klib` 清单中的目标 `ohos_arm64` 和编译器版本 `2.0.21-KBA-010`。
- `:shared:stageOhosDebug` 在 `:shared:linkDebugSharedOhosArm64` 阶段报告 `OHOS SDK is not found`。中间头文件含有 `libshared_symbols()->kotlin.root.initKuikly`，但链接未生成 `libshared.so`，宿主所需的一对文件未复制。本机缺少完整 DevEco Studio 和 HarmonyOS SDK，ArkTS、C++、HAP 构建、签名和设备启动仍需在具备 SDK 的环境中验证。

## 题库原生验收

`:shared:stageOhosAssets` 同步整个共享资源目录，包含 resfile/bank 的 12 张题图。该输出目录仅存生成资源，手工维护的图片应放回共享源目录。核对文件清单与摘要，再打 HAP 并在设备上检查 resourceDir/bank 可枚举。进入全国通行题 T001，断网查看大图，展开解析并切换明暗。通过手势依次返回题目、目录、首页。核对昆山分组与江苏共用内容。Windows 上共享编译和资源校验通过，因缺少 OHOS SDK 未生成 libshared.so 或 HAP。

## 离线练习的文件与回执

[Index.ets](../ohosApp/entry/src/main/ets/pages/Index.ets) 从当前 Ability 上下文取得应用沙箱 `filesDir`，由 [StudyRuntime.ets](../ohosApp/entry/src/main/ets/kuikly/StudyRuntime.ets) 在自定义模块表注册 [KRPracticeModule](../ohosApp/entry/src/main/ets/kuikly/KRPracticeModule.ets)。固定的 practice-a、practice-b 文件与包内题库资源分开，不能由页面参数指定路径。应用不主动传输学习数据，系统备份和设备迁移行为需在目标系统单独验证。

按 [Kuikly 2.22.0 模块约定](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/docs/DevGuide/expand-native-api.md)，异步模块从 UI 线程接收调用，实例共用串行 Promise 队列。使用 [fileIo](https://github.com/openharmony/docs/blob/master/zh-cn/application-dev/reference/apis-core-file-kit/js-apis-file-fs.md) 的异步接口。仅文件明确不存在时解释为缺失。写前核对两个文件的全部字节，截断并写入非活跃的那份，核对完整写入长度，执行 fsync 并关闭文件，然后重新读取两份。短写和异常时不得报告成功。桥接字节使用 [Base64Helper](https://github.com/openharmony/docs/blob/master/zh-cn/application-dev/reference/apis-arkts/js-apis-util.md)。

1. 在完整 SDK 中构建并验证 ArkTS 类型、原生模式注册和首次无文件回执。确认页面不会在文件 I/O 时失去响应。
2. 断网建立一轮练习，先在待作答阶段退出，再从反馈页结束进程后进入，核对题位、选项与已练数。切换页面及前后台，验证销毁后旧回执不更新新页。
3. 在隔离应用及合成记录中模拟写入中断、目录不可访问和过新格式，核对[回退与阻止写入规则](practice/storage.md)。只记录步骤、结果与耗时，不打印文件内容。

当前已对照 2.22.0 公开接口并执行静态绑定检查。缺少完整鸿蒙 SDK，尚未验证 ArkTS 编译、HAP、回执顺序、实际文件及进程重启。

## 第八阶段升级专项

鸿蒙沿用 filesDir 中的双份记录和完整预期内容。目标端应使用同签名隔离样本验证 [DLCP3 升级](progress-and-retry/storage.md)、延迟回执、写前冲突、首份终态中断和两种任务同时恢复。验证系统返回、日夜和大字号下的集中重练、筛选及取消替换。在 DevEco 环境另记录原生链接、HAP、安装、启动、操作和满载确认延迟。Windows 本轮实际完成项见[第八阶段报告](progress-and-retry/verification.md)。

## 第九阶段换库

[20261225.1](bank-expansion/report.md) 的共享 OHOS Arm64 编译和资源暂存已通过，resfile 中 76 张题图文件名和摘要与登记一致。本机缺少 OpenHarmony SDK，调试动态库链接失败。未完成 ArkTS 编译、HAP、安装、启动、交互、读写及恢复。目标设备需验证离线放大、日夜及字号，覆盖旧 360 题版后核对未交卷作废、练习结束、旧成绩与错题保留，再用新卷复测进程重启。

## 第十阶段同库升级

与第九阶段共用 20261225.1。共享 OHOS Arm64 编译、入口与资源暂存通过，resfile 的 76 张题图和 24 张界面图与共享目录逐文件一致。缺 OpenHarmony SDK，调试动态库链接失败。未完成 ArkTS 编译、HAP 打包、安装、启动、交互、文件读写和恢复。

在完整 SDK 下执行前文构建步骤，同签覆盖保留应用沙箱，验证练习反馈与自测草稿同时恢复、跨区历史切回、取消和替换、分批重练及进程重启。离线打开图卡目录，快速切页、点 T107 并放大，核对大字号、日夜主题、屏幕朗读与返回层级。预期见[第十阶段验收](focused-study/verification.md)。

## 第十一阶段 · 离线查找与对照

宿主沿用页面参数，初始化时增加大字标记。Windows 验证共享 OHOS Arm64 编译和资源暂存，核对 76 张题图、24 张界面图的文件名及摘要。当前缺 OpenHarmony SDK，调试动态库链接失败。未完成 ArkTS 宿主编译、HAP 打包、安装、启动、输入、交互、文件读写或恢复。

在 DevEco 下先核实系统大字设置传给页面，再同签覆盖。输入“实习期”，检查中文候选、键盘遮挡、返回优先级、翻页位置及按考区过滤。用原图验证加载完成前无法揭晓、放大返回、切主题、屏幕朗读、重看后遮答。按[验收记录](study-atlas/verification.md)对比浏览前后记录及未交卷到期结算，强停后核对旧轮与成绩。
