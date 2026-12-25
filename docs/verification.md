# 分阶段验证与实现自审

下表按版本列出验证范围。各阶段题量、测试数与设备结果均保留当时口径。

| 版本 | 记录与验证范围 |
| --- | --- |
| 0.12.0 | [第十一阶段报告](study-atlas/verification.md) · 学习页、查找、对照、同库覆盖、双机输入与到期交卷 |
| 0.11.0 | [第十阶段报告](focused-study/verification.md) · 本次错题重练、六类明细、图卡目录、同库升级与双机回归 |
| 0.10.0 | [第九阶段报告](bank-expansion/report.md) · 500 题、76 幅图、两版换库、真实题号满载和双机交叉计时 |
| 0.9.0 | [第八阶段报告](progress-and-retry/verification.md) · 同库升级、DLCP3、集中重练、实际 360 题及 500 题合成压力验证 |
| 0.7.0 与 0.8.0 | [第七阶段报告](redesign/verification.md) · 江南路书、两种主题、图卡、300 题同库升级及 360 题换库、三条升级路径和两台模拟器的确认耗时 |
| 0.6.0 | [第六阶段报告](self-test-progress/verification.md) · 300 道题、同签覆盖升级、跨进程续考、到时结算、最近 20 场成绩与错题归集。设备实测、时钟测试及未验证项以报告为准 |
| 0.5.0 | [第五阶段报告](self-test/verification.md) · 274 道题、18 张题图、两种限时自测、换库与练习隔离。区分设备真实计时与注入时钟测试 |
| 0.4.0 | [第四阶段报告](review/verification.md) · 错题本、背诵、换库、雷电 12 次冷启动及 Android 15 隔离包测试 |
| 0.3.0 | [第三阶段报告](practice/verification.md) · 离线练习、断网升级、存储异常及分平台验证 |
| 0.2.0 | [第二阶段报告](question-bank/verification.md) · 题库编写、三端接入及设备复测 |
| 第一阶段 | 下文保留初始基础设施、首页与日夜主题的验证记录 |

重新验证当前版本可参阅 [Android 操作步骤](android.md)、[本机记录、迁移与恢复](progress-and-retry/storage.md)、[原练习存储](practice/storage.md)、[组卷与计分规则](practice/rules.md#限时自测)、[新增 60 题编审](redesign/content-review.md)、[iOS](ios.md) 及 [HarmonyOS](harmonyos.md) 开发说明。

## 第一阶段 · 基础设施

变更 `bootstrap-study-app` 在 2026-12-22 使用 Windows、JDK 17、Gradle 8.9、Python 3.11、OpenSpec 2.2.0 验证。运行条件见 [README](../README.md)。

### 自动检查

| 检查 | 实际结果 |
| --- | --- |
| `./gradlew -p checks test` | 24 项 Kotlin 测试通过，零失败、零跳过。18 项地区组合和 6 项会话与主题测试。独立测试进程未设置 Android SDK 环境变量 |
| `python -m unittest discover -s scripts -v` | 4 项检查器测试通过。包含任一宿主改名、重复注册、注释和字符串伪入口 |
| `python scripts/check_entries.py` | 三个宿主与共享页均为 StudyHome。另核对 Android 和鸿蒙 KSP 注册 |
| `./gradlew :androidApp:assembleDebug` | 调试 APK 构建成功。ZIP 完整，两张图均已打包，aapt 识别启动 Activity，apksigner 验证 v1 和 v2 签名通过。清单未请求联网或定位权限 |
| OpenSpec 与持续集成配置 | 严格校验已通过，工作流 YAML 可解析，仅授予 contents 读取权限。工作流按提交触发，实际远端结论见 GitHub Actions |

### Android 15 实测

用独立 x86_64 模拟器安装 APK。检查 640 × 1280、320 dpi 和 1080 × 2220、440 dpi 两档显示。小屏下完成夜间冷启动、选南京、改昆山、切回浅色、重复选择、切回南京、再切深色。进程未重建，选中地区和适用范围在切换外观时保持一致。冷启动恢复未选择状态，只展示全国范围。检查了插画、原生标题、勾选、适用范围和题库提示，未发现裁切或重叠。

实测截图见[日间昆山](design/day.png)和[夜间南京](design/night.png)。[夜景概念稿](design/alternative.png)不参与打包。模拟器首次打开时，图片异步解码前可短暂看到纯色背景，标题和操作区可独立显示。未做真实手机性能或无障碍读屏器专项测试。

### 平台验证边界

- [iOS](ios.md) 静态核对工程对象、Scheme、Info.plist、图标、依赖、入口和系统配色事件。当前环境无 Xcode、CocoaPods 与 iPhone 模拟器，实际打包、资源读取、运行及主题变化仍需在 Mac 验证。
- [HarmonyOS](harmonyos.md) 完成 KSP、OHOS ARM64 共享代码编译、KLIB 检查、资源暂存和哈希核对。KSP 提示编译器版本兼容性警告。原生链接报 `OHOS SDK is not found`，未得到 libshared.so。ArkTS 和 C++ 集成、HAP、签名、主题切换和设备启动仍需完整工具链。

### 实现自审

1. 对照规格确认没有默认考区，没有虚构题量和分数，没有提供未实现的答题入口。两套主题共享逻辑与布局。
2. Windows 中文目录触发 Android Gradle Plugin 预检查，改用仓库级路径选项后在原目录复测成功。Gradle Wrapper 的 JAR 及发行包校验值按 [Gradle 发布清单](https://gradle.org/release-checksums/)核对。
3. 对照截图缩短小屏提示语，并核对主题切换后选中标识、文字与范围相符。首页素材为无字图，交互不依赖图片识别。
4. 逐项核对 [D001 至 D004](decisions.md) 与实现和未验证项。正式题库及练习、错题、背诵、模考另开变更。未通过原生包验证的平台不作发布承诺。
5. [首次 GitHub Actions](https://github.com/JimmyYuyao/drivinglicenseCN/actions/runs/51099213725) 通过共享测试后，Android 步骤立即以命令找不到的退出码 127 结束。该步骤首条命令依赖 PATH 上的 sdkmanager。改用 [Ubuntu 24.04 镜像](https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md)的预装组件，缺失时从 ANDROID_HOME 显式调用工具，分开报告 SDK 检查与 APK 构建。
