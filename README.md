# 科目一 · 江苏 C1/C2

面向在南京、昆山初次申领 C1/C2 的学员。Android、iOS 和 HarmonyOS 共用 Kuikly 界面和 Kotlin 学习规则。应用跟随系统切换晴日与夜景，无需登录、定位或联网。

**Android 0.4.0 新增错题本、按范围背诵和六个精选专题。** 打开首页就能练全国 212 题。选南京或昆山后，增加江苏共用 22 题和对应属地 8 题，**每个城市可练 242 题**。昆山的 8 道属地题均明确适用于苏州全市。详见[地区匹配表](docs/regions.md)。

> **从 0.3.0 升级前，建议先完成手上的一轮。** 本次题库从 238 题扩至 250 题。换库会结束未完成的练习并提示更新，原 238 题的已练记录、累计错次和最近错选保留。

## 开始学习

1. **练一轮。** 点「开始练习」，选择顺序练新题、随机练习或错题重练，每轮最多 10 题。提交前可以改选，保存成功后可看所选项的错因、正确理由和依据。已练数按题去重。
2. **找回上次错选。** 打开「错题本」，在「待重练」和「已纠正」之间切换。答对后仍可回看原来的错因。选好范围，点「重练本范围」，从整个范围取最近答错的最多 10 题。
3. **先回忆，再揭晓。** 从错题详情点「背这题」，或从首页点「背诵」按范围和专题选题。看完题图、题干和选项，再点「查看答案与理由」。翻卡会重新遮住答案。翻卡和查阅题库都不计作答。
4. **下次继续。** 本机保留一轮未完练习。重开时不预选城市，点「继续」恢复原考区、题序和已保存的反馈。未提交的选择会清除。背诵位置只保留在当前会话。更换设备或卸载应用可能丢失进度。

| 错题本 · 待重练和已纠正各 1 题 | 背诵目录 · 南京适用 242 题 |
| --- | --- |
| <img src="docs/review/book.png" width="250" alt="日间错题本，待重练一题、已纠正一题，可按范围重练"> | <img src="docs/review/topics.png" width="250" alt="夜间背诵目录，可按南京适用范围或精选专题背诵"> |
| **T001 · 先看路口情境** | **T001 · 揭晓后对照理由** |
| <img src="docs/review/front.png" width="250" alt="日间背诵卡正面展示路口题图、题干和选项，尚未揭晓"> | <img src="docs/review/answer.png" width="250" alt="夜间背诵卡已揭晓，正确选项和理由下方保留原色题图"> |

六个专题共选取已有全国题 **81 道**，包括记分易混、酒驾责任、车速与距离、信号与让行、仪表提示、证件与期限。按范围背诵还可选江苏和对应属地。详见[练习、错题与背诵规则](docs/practice/rules.md)及[本机记录与恢复](docs/practice/storage.md)。

<details>
<summary>查看 0.3.0 的续练、改选、错因和重练截图（旧版 238 题）</summary>

| 冷启动后继续南京练习 | 选中 B，尚未提交 |
| --- | --- |
| <img src="docs/practice/resume.png" width="250" alt="夜间首页显示已练、待重练和继续南京练习"> | <img src="docs/practice/choice.png" width="250" alt="通行题可在提交前改选"> |
| **先看选错的原因** | **重练答对后移出待重练** |
| <img src="docs/practice/mistake.png" width="250" alt="夜间反馈先解释 B 的误区，再说明正确选项 A"> | <img src="docs/practice/corrected.png" width="250" alt="最后一道错题答对后还可继续查看解析"> |

旧版使用[题库 20261223.2](content/question-bank/releases/20261223.2.json)，全国 200 题，两地各适用 230 题。详见[第三阶段验收](docs/practice/verification.md)。

</details>

## 题库与适用范围

随应用发布的[题库 20261223.3](content/question-bank/releases/20261223.3.json)核查于 2026-12-23。两地共用 234 题，合并去重后共 250 题，含 108 道判断、142 道单选，配有 12 张题图。本版增加 8 道全国通行题和 4 道全国处罚题，详见[车速、距离与记分对照题编审记录](docs/review/content.md)。

这些是非官方原创学习题，覆盖部分考点。两道现场急救题仍待专业审校。本版暂不提供完整模考、逐次答题历史或跨设备同步。

## 快速验证

先安装 JDK 17 和 Python 3.10+。在仓库根目录运行以下命令，首次执行 Gradle 时需要联网下载依赖。Windows PowerShell 请把 `./gradlew` 换成 `.\gradlew.bat`，把 `python3` 换成 `python`。

```sh
./gradlew -p checks test
python3 -m unittest discover -s scripts
python3 scripts/check_entries.py
python3 scripts/question_bank.py check
python3 scripts/recall.py check
```

`checks` 是独立的 Gradle 构建，直接编译共享域模型和对应的单元测试，无需安装 Android、iOS 或鸿蒙 SDK。入口检查核对三端页面、练习模块注册和题图资源声明。题库检查离线复算审核摘要、版本清单和生成代码。专题检查核对[六组题号和修订](content/recall/topics.json)及其生成的 Kotlin 索引。实测范围与限制见[第四阶段验证记录](docs/review/verification.md)。历史记录见[练习验收](docs/practice/verification.md)和[题库验收](docs/question-bank/verification.md)。

## 运行应用

| 平台 | 起点 | 验证重点 |
| --- | --- | --- |
| Android | [JDK 17、Android SDK 34 和调试包](docs/android.md) | 雷电 Android 9 覆盖升级、不同屏高冷启动和错题重练，Android 15 AVD 补测窄屏与断网 |
| iOS | [macOS、Xcode 与 CocoaPods](docs/ios.md) | 在 Mac 构建并验证日夜切换、返回路径、读屏和本机记录 |
| HarmonyOS | [Kotlin/Native、DevEco 与真机](docs/harmonyos.md) | 使用 OHOS SDK 链接并验证 HAP、原生模块、系统返回与读屏 |

Android 命令为 `./gradlew :androidApp:assembleDebug`。产物位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。请勿将调试签名用于发版。

## 从哪里开始读

- [错题与背诵调研](docs/review/research.md)、[需求脑暴](docs/review/brainstorm.md)、[日夜界面设计](docs/design/README.md)和[决策记录](docs/decisions.md)。
- [题源与权利核查](docs/question-bank/sources.md)、[需求取舍](docs/question-bank/brainstorm.md)和[题库维护与更新](content/question-bank/README.md)。
- [备考规则和来源](docs/research.md)、[需求脑暴](docs/brainstorm.md)、[地区匹配表](docs/regions.md)说明内容边界和后续开发顺序。
- [共享首页](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)和[复习界面](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/ReviewViews.kt)使用 Kuikly 原生 DSL。[复习逻辑](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/Review.kt)按当前题库和练习记录组织内容。
- [变更流程](CONTRIBUTING.md)规定先调研和审核，后实施、自测、自审和提交。已归档的行为规格位于 [OpenSpec](openspec/specs/)。
- [KuiklyUI 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)适用于框架及所列第三方组件，发布时需检查依赖及素材声明。

第二阶段的[题库计划和审核记录](openspec/changes/archive/2026-12-23-build-question-bank/plan.md)已归档。现行要求见[题库规格](openspec/specs/question-bank/spec.md)和[首页规格](openspec/specs/study-entry/spec.md)。

第三阶段的[实施计划和审核记录](openspec/changes/archive/2026-12-23-add-offline-practice/plan.md)对应[练习规格](openspec/specs/practice/spec.md)与[本机记录规格](openspec/specs/learning-records/spec.md)。

第四阶段的[计划与人工审核](openspec/changes/archive/2026-12-23-add-mistake-book-and-recall/plan.md)采用方案 A，扩充至 250 题。错题本与背诵的行为见[学习记录规格](openspec/specs/learning-records/spec.md)和[背诵规格](openspec/specs/recall/spec.md)。
