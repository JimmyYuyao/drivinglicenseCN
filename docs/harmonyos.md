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
