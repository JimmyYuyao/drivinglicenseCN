# 科目一 · 江苏 C1/C2

面向初次申领 C1/C2 的学员，首批支持南京和昆山两个考试地。Android、iOS 和 HarmonyOS 使用同一份 Kuikly 页面与 Kotlin 考区规则。

**当前是基础设施版本。** 打开应用后可选择考试地并预览适用范围。选择仅对本次页面会话有效，不需要联网、定位或账号。题库尚未接入，暂时不能刷题、背诵或参加模考。

首页随系统切换晴日和夜景。两张插画均随安装包提供，切换主题时保持考区选择。[设计说明](docs/design/README.md)与[决策记录](docs/decisions.md)说明了选择依据。

| Android 浅色实测 · 昆山 | Android 深色实测 · 南京 |
| --- | --- |
| <img src="docs/design/day.png" width="250" alt="日间界面选择昆山"> | <img src="docs/design/night.png" width="250" alt="夜间界面选择南京"> |

## 快速验证

先安装 JDK 17 和 Python 3.10+。在仓库根目录运行以下命令，首次执行 Gradle 时需要联网下载依赖。Windows PowerShell 请把 `./gradlew` 换成 `.\gradlew.bat`，把 `python3` 换成 `python`。

```sh
./gradlew -p checks test
python3 -m unittest discover -s scripts
python3 scripts/check_entries.py
```

`checks` 是独立的 Gradle 构建，直接编译共享域模型和对应的单元测试，无需安装 Android、iOS 或鸿蒙 SDK。入口检查会读取四个文件，核对三端与共享页面的注册名。测试范围和实际运行结果见[验证记录](docs/verification.md)。

## 运行应用

| 平台 | 起点 | 本轮验收范围 |
| --- | --- | --- |
| Android | [JDK 17、Android SDK 34 和调试包](docs/android.md) | Windows 构建，Android 15 模拟器启动、切换考试地 |
| iOS | [macOS、Xcode 与 CocoaPods](docs/ios.md) | 宿主工程和入口静态核对，待 Mac 构建 |
| HarmonyOS | [Kotlin/Native、DevEco 与真机](docs/harmonyos.md) | 共享库构建与 HAP 验证分开记录 |

Android 命令为 `./gradlew :androidApp:assembleDebug`。产物位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。请勿将调试签名用于发版。

## 从哪里开始读

- [备考规则和来源](docs/research.md)、[需求脑暴](docs/brainstorm.md)、[地区匹配表](docs/regions.md)说明内容边界和后续开发顺序。
- [共享首页](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)使用 Kuikly 原生 DSL。三个宿主只负责平台接入。
- [变更流程](CONTRIBUTING.md)规定先调研和审核，后实施、自测、自审和提交。已归档的行为规格位于 [OpenSpec](openspec/specs/)。
- [KuiklyUI 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)适用于框架及所列第三方组件，发布时需检查依赖及素材声明。
