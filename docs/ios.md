# 在 iPhone 模拟器上运行科目一

[宿主工程](../iosApp/iosApp.xcodeproj/project.pbxproj)通过 UIKit 打开 [StudyViewController](../iosApp/iosApp/StudyViewController.m)。它将页面名 `StudyHome` 和框架名 `shared` 交给 Kuikly。三端复用同一份 Kotlin 页面和[考区规则](regions.md)。iOS 的页面注册入口由 KSP 生成，宿主不保存考区选择。

## 环境

- 在 macOS 使用完整 Xcode 和一个可用的 iPhone 模拟器。按 [Kotlin 兼容表](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)，本项目的 Kotlin 2.1.21 建议搭配 Xcode 16.3。最低部署目标为 iOS 14.1。
- 安装 CocoaPods、JDK 17，用仓库的 Gradle Wrapper 构建。[共享模块](../shared/build.gradle.kts)同时包含 Android 目标，请让 Gradle 可找到含 API 34 的 Android SDK。可通过 `ANDROID_HOME` 指定，或在仓库根目录的 `local.properties` 配置 `sdk.dir`。
- 首次构建需要联网下载依赖。[Podfile](../iosApp/Podfile)锁定 [OpenKuiklyIOSRender 2.22.0](https://trunk.cocoapods.org/api/v1/pods/OpenKuiklyIOSRender/specs/2.22.0)，本地 `shared` Pod 会生成静态框架。宿主通过 `-ObjC` 保留由渲染器动态查找的 Objective-C 类。

## 构建和启动

在仓库根目录运行以下命令。先生成本地 Pod 的描述和占位框架，安装依赖后使用生成的 workspace。Xcode 构建阶段会调用 Gradle 为所选架构编译真正的共享框架。

```sh
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
xcodebuild -version
pod --version
./gradlew :shared:podspec :shared:generateDummyFramework
(cd iosApp && pod install --repo-update)
xcodebuild -workspace iosApp/iosApp.xcworkspace -scheme iosApp -showdestinations
```

在 Xcode 打开 `iosApp/iosApp.xcworkspace`，选择 `iosApp` Scheme 和 iPhone 模拟器，执行 Run。也可以在同一终端将下面的 `UDID` 改为上一步列出的可用 iPhone 模拟器 ID 后运行。

```sh
UDID="替换为模拟器 ID"
xcodebuild -workspace iosApp/iosApp.xcworkspace -scheme iosApp \
  -configuration Debug -destination "platform=iOS Simulator,id=$UDID" \
  -derivedDataPath "$PWD/iosApp/DerivedData" build
xcrun simctl bootstatus "$UDID" -b
open -a Simulator
xcrun simctl install "$UDID" iosApp/DerivedData/Build/Products/Debug-iphonesimulator/iosApp.app
xcrun simctl launch "$UDID" com.jimmyyuyao.drivinglicensecn
```

模拟器无需开发团队签名。真机需在 Xcode 的 Signing & Capabilities 中选择自己的开发团队，并确认应用标识可用。不要提交个人证书或签名文件。

## 跟随系统外观

宿主在 [`viewIsAppearing`](https://developer.apple.com/videos/play/wwdc2023/10057/) 中读取当前窗口的浅色或深色外观，首次创建共享页面时通过 `pageData` 传入布尔值 `isNightMode`。iOS 17 及以上监听 `UITraitUserInterfaceStyle`，iOS 14.1 至 16 使用 `traitCollectionDidChange`。外观有变化时，宿主向同一个 [Kuikly 页面](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core/src/commonMain/kotlin/com/tencent/kuikly/core/pager/Pager.kt)发送 `themeDidChanged` 事件，数据中包含更新后的 `isNightMode`。这样切换主题不会重建页面或重置考试地。

| 系统外观 | 状态栏背景 | 底部安全区 | 首页插画 |
| --- | --- | --- | --- |
| 浅色 | `#A9DFFF` | `#FFFFFF` | [jiangsu.png](../shared/src/commonMain/assets/home/jiangsu.png) |
| 深色 | `#081D48` | `#0A1832` | [jiangsu-night.png](../shared/src/commonMain/assets/home/jiangsu-night.png) |

共享 Pod 的 `resources` 包含 `src/commonMain/assets/home` 和 `src/commonMain/assets/bank` 两个目录。[Kuikly 图片组件](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ios/Extension/Components/KRImageView.m)会将 `assets://home/jiangsu.png` 和 `assets://home/jiangsu-night.png` 解析为 [应用资源根目录](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ios/Core/KuiklyContextParam.m)下的同名相对路径。图片随应用分发，运行时不依赖网络。安装后检查模拟器中的两个文件，确认没有丢失 `home` 目录。

```sh
APP="$(xcrun simctl get_app_container "$UDID" com.jimmyyuyao.drivinglicensecn app)"
test -s "$APP/home/jiangsu.png" && test -s "$APP/home/jiangsu-night.png" && echo "两张插画均已打包"
```

## 冒烟验证

1. 浅色外观下冷启动，确认“科目一”“C1/C2 初次申领”和“可看 200 道学习题”清晰可见，两个考试地均未选中。在小屏与带刘海或灵动岛的 iPhone 上检查插画、标题和选择区。
2. 选择南京，保持应用运行，执行 `xcrun simctl ui "$UDID" appearance dark`。确认插画、状态栏、底部安全区和正文同步切换，南京仍选中，适用范围未变。
3. 断网后切换到昆山，重复选择，再执行 `xcrun simctl ui "$UDID" appearance light`。核对[适用范围表](regions.md)，确认昆山仍选中，230 题中的属地分组变为苏州全市。
4. 在深色模式下结束应用进程并重新启动，确认首次显示夜景且考试地已重置。复测后台切换系统外观后返回应用。结束测试后恢复模拟器原有外观，记录 Xcode 版本、模拟器机型及系统、构建结果、截图与异常。

若找不到 `shared` Pod，先确认已生成 `shared/shared.podspec`，并按上面的顺序重新安装依赖。若 Xcode 提示脚本或 Gradle 无法访问文件，核对 JDK、Wrapper 可执行权限和构建设置中的 User Script Sandboxing，参见 [Kotlin CocoaPods 接入说明](https://kotlinlang.org/docs/multiplatform/multiplatform-cocoapods-xcode.html)。应用启动后若找不到 `SharedKuiklyCoreEntry`，检查所选架构的 KSP 任务、框架名和链接参数，参见 [Kuikly 2.22.0 渲染器入口](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ios/Handler/KuiklyRenderFrameworkContextHandler.m)。

## 验证边界

本轮在 Windows 上静态核对了 Xcode 工程引用、Scheme、Info.plist、启动入口、图标、主题事件和资源路径。未运行 CocoaPods、Xcode 编译、模拟器或真机，插画打包与系统切换效果仍需在 macOS 验证。首次安装依赖后还需检查 CocoaPods 生成的工程差异与 `Podfile.lock`。当前宿主按 iPhone 竖屏配置，未配置发布签名。

主屏幕图标沿用 [Android 矢量图标](../androidApp/src/main/res/drawable/ic_launcher.xml)的书本和道路图形。[AppIcon](../iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/Contents.json)使用一张 1024 × 1024 的不透明 PNG，由 [Xcode 资产目录](https://developer.apple.com/documentation/Xcode-Release-Notes/xcode-14-release-notes)生成各尺寸图标。

## 题库原生验收

在已安装的 App 内核对资源根目录下的 bank 子目录和发行清单中的 12 张 PNG，避免资源目录扁平化。宿主读取该目录的文件列表并传给共享页，缺少的题图会导致相应题被移出可用集合。断网打开 T001，轻点看大图，检查返回、展开解释、后台恢复和明暗切换。用小屏机型复核长题、分类筛选和滚动。Windows 已成功生成包含两个目录的 Pod 描述与占位框架，实际 CocoaPods 安装、编译和设备验证仍需 macOS。

## 离线练习的文件与回执

按 [Kuikly 2.22.0 原生扩展](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/docs/DevGuide/expand-native-api.md)约定，[KRPracticeModule.m](../iosApp/iosApp/KRPracticeModule.m) 中的 Objective-C 类名和方法名必须与共享模块一致。该文件加入 iosApp 目标的 Compile Sources，由运行时按类名找到。检查 `KRBaseModule` 头文件、`KR_PARAM_KEY`、`KR_CALLBACK_KEY` 和 `transact:`，不能只看项目导航器中的文件名。

应用在 `Library/Application Support/Practice/` 中保留 [practice-a 和 practice-b](practice/storage.md)。目录请求[排除备份](https://developer.apple.com/documentation/foundation/urlresourcekey/isexcludedfrombackupkey?language=objc)。进程内串行队列执行文件读写，检查 [NSData 原子写入](https://developer.apple.com/documentation/foundation/nsdata/writingoptions/atomic)的返回结果，再读取两份并核对，主线程向仍存在的模块回复。目录、属性、权限或读取失败应保留数据，禁用继续写入。

1. 在 macOS 构建并安装调试包，确认运行时可找到 `KRPracticeModule`。开一轮通行专项，提交并看到反馈，验证后台文件访问不阻塞主线程。
2. 在测试模拟器运行 `xcrun simctl terminate "$UDID" com.jimmyyuyao.drivinglicensecn` 再启动。确认首页未预选城市，主动继续后恢复原考区、题位、反馈与计数。切换系统主题和前后台，不能重复计数。
3. 在 Xcode 仅核对练习目录的备份排除属性、文件个数和长度，不采集用户答案。用独立测试容器和合成记录验证单份截断、权限错误和两份都损坏时的处理。

Windows 目前只完成源码、Xcode 引用和静态入口检查，尚未验证 Objective-C 编译、运行时注册、文件保护、备份属性、异步回执与重启恢复。

## 第八阶段升级专项

继续使用原串行存储桥，写前传递两份完整预期内容。请在 Mac 上用同签名隔离样本从旧版覆盖，验证 [DLCP3 迁移和恢复](progress-and-retry/storage.md)，包括应用被关闭时同时保留练习与自测、改选后进程重启、到时只交卷一次、终态镜像、空文件与未创建文件的区别。日夜及动态字号下检查集中重练、取消替换和原错题页码。Windows 本轮可验证范围见[第八阶段报告](progress-and-retry/verification.md)。

## 第九阶段换库

[20261225.1](bank-expansion/report.md) 含 500 道学习题和 76 张题图。Windows 核对入口与资源声明，podspec 任务通过，模拟器目标编译因主机限制跳过。未完成应用链接、打包、安装、启动、交互与原生读写恢复。需在 macOS 检查包内题图与摘要、离线日夜读图和放大，覆盖旧 360 题版后验证未交卷作废、练习结束、旧成绩与错题保留，再用新卷复测强退续考。

## 第十阶段同库升级

与第九阶段共用 20261225.1。已核对共享入口、资源声明与存储模块注册，podspec 任务通过。Windows 跳过 iOS 模拟器目标的共享编译，未做 Xcode 宿主编译、链接、打包、安装、启动、交互、文件读写和恢复。

在 macOS 为同一应用标识构建两版。用旧版本留下练习反馈、计时中的自测和两场同分历史，再保留容器安装新版。核对续考、原判定、取消替换、重启续练，以及学习和背诵两个入口的图卡定位、放大与遮答。用 VoiceOver、动态字体、日夜主题和窄屏检查题号与按钮。复测样例见[第十阶段验收](focused-study/verification.md)。

## 第十一阶段 · 离线查找与对照

沿用同库、资源和记录目录。页面初始化时传入动态字体大字偏好。Windows 上验证了入口和资源声明，生成 podspec 的任务正常，KSP 与 iOS 模拟器共享编译被跳过。未在 Xcode 编译、链接、打包、安装或启动。输入、交互、读写、强停恢复均待验证。

在 Mac 同签覆盖，准备反馈页与未交卷，确认截止时间、成绩和继续位置。用拼音输入“实习期”，在未提交的标记文本中切换主题，核对候选、光标、收键盘与安全区。进入搜索详情，返回原页，验证滑动返回和大图横向查看不会误退出。动态字体调到 Extra Large 后重开，对照检查两行快捷入口、纵向解析、单选试选与 VoiceOver 遮答。按[验收记录](study-atlas/verification.md)核对只读和到期写入。
