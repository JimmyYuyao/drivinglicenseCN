# 科目一 · 江苏 C1/C2

面向初次申领 C1/C2 的学员，首批支持南京和昆山两个考试地。Android、iOS 和 HarmonyOS 使用同一份 Kuikly 页面与 Kotlin 考区规则。

**Android 0.3.0 支持离线练习、错题重练和中断续练。** 打开首页就能练全国 200 题。选择南京或昆山后，增加江苏共用 22 题和对应属地 8 题，两地各可练 230 题。昆山对应明确适用于苏州全市的规定。无需登录、定位或联网。

## 开始学习

1. 点击「开始练习」，选择顺序练新题、随机练习或错题重练。可限定到江苏、属地或全国五个专项之一，每轮最多 10 题。
2. 选好后点「提交答案」。提交前可以改选，保存成功后先看自己选错的原因，再看正确理由和依据。最后可回看本轮错题。
3. 已练统计做过多少道不同的题。最近一次答错的题进入待重练，答对就移出，再错还会回来。查阅题库、放大图片和浏览解析均不记作答。
4. 本机保留一轮未完练习。重开时不会预选城市，点「继续」恢复原考区、题序和已保存的反馈。未提交的选择会清除。更换设备或卸载应用可能丢失进度。

| 冷启动后继续南京练习 | 选中 B，尚未提交 |
| --- | --- |
| <img src="docs/practice/resume.png" width="250" alt="夜间首页显示已练、待重练和继续南京练习"> | <img src="docs/practice/choice.png" width="250" alt="通行题可在提交前改选"> |
| **先看选错的原因** | **重练答对后移出待重练** |
| <img src="docs/practice/mistake.png" width="250" alt="夜间反馈先解释 B 的误区，再说明正确选项 A"> | <img src="docs/practice/corrected.png" width="250" alt="最后一道错题答对后还可继续查看解析"> |

**适用范围**　沿用非官方原创学习题库 `20261223.2`，复核基准日为 2026-12-23。共 238 道题，含 104 道判断、134 道单选，配有 12 张题图。两道急救题待专业审校。当前题量不能代表完整考试题库，本版不提供正式模考、背诵卡片、完整答题流水或跨设备同步。

[练习和统计规则](docs/practice/rules.md) · [本机记录与恢复](docs/practice/storage.md) · [日夜界面设计](docs/design/README.md) · [决策记录](docs/decisions.md)

## 快速验证

先安装 JDK 17 和 Python 3.10+。在仓库根目录运行以下命令，首次执行 Gradle 时需要联网下载依赖。Windows PowerShell 请把 `./gradlew` 换成 `.\gradlew.bat`，把 `python3` 换成 `python`。

```sh
./gradlew -p checks test
python3 -m unittest discover -s scripts
python3 scripts/check_entries.py
python3 scripts/question_bank.py check
```

`checks` 是独立的 Gradle 构建，直接编译共享域模型和对应的单元测试，无需安装 Android、iOS 或鸿蒙 SDK。入口检查核对三端页面、练习模块注册和题图资源声明。题库检查离线复算审核摘要、版本清单和生成代码。测试范围和实际运行结果见[练习验收](docs/practice/verification.md)和[题库验收](docs/question-bank/verification.md)。

## 运行应用

| 平台 | 起点 | 本轮验收范围 |
| --- | --- | --- |
| Android | [JDK 17、Android SDK 34 和调试包](docs/android.md) | 雷电 Android 9 验证升级与续练，Android 15 AVD 验证断网与保存异常 |
| iOS | [macOS、Xcode 与 CocoaPods](docs/ios.md) | 宿主工程和入口静态核对，待 Mac 构建 |
| HarmonyOS | [Kotlin/Native、DevEco 与真机](docs/harmonyos.md) | 共享 Kotlin 编译与资源核对，待 OHOS SDK 链接及 HAP 验证 |

Android 命令为 `./gradlew :androidApp:assembleDebug`。产物位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。请勿将调试签名用于发版。

## 从哪里开始读

- [题源与权利核查](docs/question-bank/sources.md)、[需求取舍](docs/question-bank/brainstorm.md)、[题库维护与更新](content/question-bank/README.md)和[本版变更清单](content/question-bank/releases/20261223.2.json)。
- [备考规则和来源](docs/research.md)、[需求脑暴](docs/brainstorm.md)、[地区匹配表](docs/regions.md)说明内容边界和后续开发顺序。
- [共享首页](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)使用 Kuikly 原生 DSL。三个宿主只负责平台接入。
- [变更流程](CONTRIBUTING.md)规定先调研和审核，后实施、自测、自审和提交。已归档的行为规格位于 [OpenSpec](openspec/specs/)。
- [KuiklyUI 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)适用于框架及所列第三方组件，发布时需检查依赖及素材声明。

第二阶段的[题库计划和审核记录](openspec/changes/archive/2026-12-23-build-question-bank/plan.md)已归档。现行要求见[题库规格](openspec/specs/question-bank/spec.md)和[首页规格](openspec/specs/study-entry/spec.md)。

第三阶段的[实施计划和审核记录](openspec/changes/archive/2026-12-23-add-offline-practice/plan.md)对应[练习规格](openspec/specs/practice/spec.md)与[本机记录规格](openspec/specs/learning-records/spec.md)。
