# 科目一 · 江苏 C1/C2

面向初次申领 C1/C2 的学员，首批支持南京和昆山两个考试地。Android、iOS 和 HarmonyOS 使用同一份 Kuikly 页面与 Kotlin 考区规则。

**0.2.0 支持离线浏览 238 道原创学习题。** 初次打开可看全国共用 200 题。选择南京或昆山后，可看江苏共用 22 题和对应属地 8 题，合计各 230 题。选择仅对本次会话有效，无需账号、定位或联网。全国题可按五个主类筛选。打开题目后轻触图片放大，展开解析查看正确理由、每个错项的误区和具体依据。

题库版本为 `20261223.2`，复核基准日为 2026-12-23。包含 104 道判断、134 道单选、12 张题图。昆山对应的是明确适用于苏州全市的规定。此版本提供非官方学习材料，不承诺覆盖全部考试题目。两道急救题待专业审校。暂不记录作答、不计分，练习、错题集、背诵及模考后续开发。

首页随系统切换晴日和夜景。两张插画均随安装包提供，切换主题时保持考区选择。[设计说明](docs/design/README.md)与[决策记录](docs/decisions.md)说明了选择依据。

| Android 浅色实测 · 南京 | Android 深色实测 · 昆山 |
| --- | --- |
| <img src="docs/question-bank/nanjing-day.png" width="250" alt="日间界面选择南京"> | <img src="docs/question-bank/kunshan-night.png" width="250" alt="夜间界面选择昆山"> |
| <img src="docs/question-bank/figure.png" width="250" alt="全国通行图题"> | <img src="docs/question-bank/explanation.png" width="250" alt="夜间答案、错因和依据"> |

## 快速验证

先安装 JDK 17 和 Python 3.10+。在仓库根目录运行以下命令，首次执行 Gradle 时需要联网下载依赖。Windows PowerShell 请把 `./gradlew` 换成 `.\gradlew.bat`，把 `python3` 换成 `python`。

```sh
./gradlew -p checks test
python3 -m unittest discover -s scripts
python3 scripts/check_entries.py
python3 scripts/question_bank.py check
```

`checks` 是独立的 Gradle 构建，直接编译共享域模型和对应的单元测试，无需安装 Android、iOS 或鸿蒙 SDK。入口检查核对三端页面注册和题图资源声明。题库检查离线复算审核摘要、版本清单和生成代码。测试范围和实际运行结果见[验证记录](docs/question-bank/verification.md)。

## 运行应用

| 平台 | 起点 | 本轮验收范围 |
| --- | --- | --- |
| Android | [JDK 17、Android SDK 34 和调试包](docs/android.md) | 雷电 Android 9 测升级与图文交互，Android 15 AVD 补测试点与扩容版断网 |
| iOS | [macOS、Xcode 与 CocoaPods](docs/ios.md) | 宿主工程和入口静态核对，待 Mac 构建 |
| HarmonyOS | [Kotlin/Native、DevEco 与真机](docs/harmonyos.md) | 共享库构建与 HAP 验证分开记录 |

Android 命令为 `./gradlew :androidApp:assembleDebug`。产物位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。请勿将调试签名用于发版。

## 从哪里开始读

- [题源与权利核查](docs/question-bank/sources.md)、[需求取舍](docs/question-bank/brainstorm.md)、[题库维护与更新](content/question-bank/README.md)和[本版变更清单](content/question-bank/releases/20261223.2.json)。
- [备考规则和来源](docs/research.md)、[需求脑暴](docs/brainstorm.md)、[地区匹配表](docs/regions.md)说明内容边界和后续开发顺序。
- [共享首页](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)使用 Kuikly 原生 DSL。三个宿主只负责平台接入。
- [变更流程](CONTRIBUTING.md)规定先调研和审核，后实施、自测、自审和提交。已归档的行为规格位于 [OpenSpec](openspec/specs/)。
- [KuiklyUI 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)适用于框架及所列第三方组件，发布时需检查依赖及素材声明。

第二阶段的[实施计划和审核记录](openspec/changes/archive/2026-12-23-build-question-bank/plan.md)已归档。现行要求见[题库规格](openspec/specs/question-bank/spec.md)和[首页规格](openspec/specs/study-entry/spec.md)。
