# 科目一 · 江苏 C1/C2

面向在南京、昆山初次申领 C1/C2 的学员。Android、iOS 和 HarmonyOS 共用 Kuikly 界面和 Kotlin 学习规则。应用跟随系统切换晴日与夜景，无需登录、定位或联网。

**Android 0.12.0（构建 13）** 收录 500 道原创学习题，含 76 道图题。未选考区时能练全国 454 题。选择南京或昆山后，增加江苏共用 26 题和对应属地 10 题，**每地可练 490 题**。昆山的属地题均适用于苏州全市。详见[地区匹配表](docs/regions.md)。

> **从 0.10.0 或 0.11.0 同签覆盖升级，已保存的练习和自测可以继续，倒计时照常走。** 从 0.8.0 或 0.9.0 跨版本升级会更换题库，请先完成练习并交卷。换库后未完成的练习结束，未交卷作废，旧成绩保留。请勿卸载、清数据或强制降级。详见[升级步骤](docs/android.md#构建与安装)与[双机验收](docs/study-atlas/verification.md)。

## 查题、对照和续练

- 首页优先显示剩余时间和原考区。若还有一轮练习，可直接续练。日常题选中后先核对字母，提交确认后再看本次错因、正确理由和原题依据。
- 从「题库」输入 `T162` 或「实习期」，点结果查看原题，再按需点「查看解析」。结果限当前考区。返回保留页码和滚动位置，换区和离开题库会清空查询。
- 在「学习」或「题库」进入「易混对照」。可以只想一想，也可以分别试选。读完两题后点「一起揭晓」，比较两题的图、条件和理由。共 12 组，未选考区时 11 组。只引用原库题目，不增加题量，不记分或记错。

| 当前练习 | 离线查找 | 试选遮答 | 一起揭晓 |
| --- | --- | --- | --- |
| <img src="docs/study-atlas/screens/home.png" width="191" alt="南京练习已答四题"> | <img src="docs/study-atlas/screens/search.png" width="191" alt="搜索实习期找到十二题"> | <img src="docs/study-atlas/screens/trial.png" width="170" alt="夜间试选路边停车题"> | <img src="docs/study-atlas/screens/answers.png" width="191" alt="两道题的标志与理由并列"> |

## 只重练这次错的题

- **练完一轮**，点「重练本轮错题」。如果本轮只错 1 题，即使错题本里还有其他题，也只练这一题。
- **刚交卷或打开历史成绩**，点「重练本卷错题」。例如原卷错选 3 题、未答 1 题，后来改对了 1 题，待重练的就只剩 2 题。原卷仍是 80 分，未答题可单独看解析。
- **超过 10 题**，可按原题号直接选后面的组。确认时若提示已有练习，取消可保留原轮。点「替换并开始」会保留已提交记录，结束旧轮未完成的部分。重练计入日常练习。

| 本轮只错 1 题 | 原卷还剩 2 题 | 核对原题号和旧轮 | 全部纠正后 |
| --- | --- | --- | --- |
| <img src="docs/focused-study/screens/daily.png" width="190" alt="昆山练习结果仅重练一题"> | <img src="docs/focused-study/screens/score.png" width="190" alt="原卷 80 分，已纠正一题"> | <img src="docs/focused-study/screens/confirm.png" width="190" alt="重练第 3、16 题前提示还有 6 题未完成"> | <img src="docs/focused-study/screens/corrected.png" width="190" alt="已纠正三题，原卷仍为 80 分"> |

## 按图找题

从「学习」或「背诵卡」进入「看图速记」。在南京或昆山的完整图集中，从首张正面依次点 **目录 → 选页 → 第 7 页 → T107**，就能打开第 53 张。答案仍然隐藏，可以先放大看图。目录每页最多八张，未选区时按全国图集重新分页。

| 南京 · 长屏 | 昆山 · 夜间 | T107 正面 |
| --- | --- | --- |
| <img src="docs/focused-study/screens/tall.png" width="205" alt="日间双列图卡目录，第七页八张卡"> | <img src="docs/focused-study/screens/grid.png" width="205" alt="夜间按题号范围选页"> | <img src="docs/focused-study/screens/target.png" width="205" alt="第 53 张 T107 的遮答正面"> |

## 集中重练

在「错题本」选择「待重练」和「全部范围」。至少有两个非空分组且最多的一组有两道以上错题时，筛选下方会出现该组的建议。点「重练这组」直接进入设置，超过十题显示「先练 10 题」。进入设置不影响手上正在做的题。仍可点顶部「开始重练」按当前完整筛选练习。

以下为 0.9.0 的重练示例。

| 事故类待重练 6 题 | 通行类待重练 2 题 | 确认范围和实际题数 |
| --- | --- | --- |
| <img src="docs/progress-and-retry/screens/day.png" width="210" alt="日间错题本显示全国事故建议"> | <img src="docs/progress-and-retry/screens/night.png" width="210" alt="夜间错题本显示全国通行建议"> | <img src="docs/progress-and-retry/screens/setup.png" width="210" alt="进入通行类错题重练设置"> |

## 做一次限时自测

点首页「限时自测」，选好考试地与卷长，点「开始自测」才计时。遇到不确定的题可以先跳过，在答题卡上点题号改选，或点「首个未答」补题。勾号代表已答。打开答题卡，点「交卷」并确认后才显示答案。到时自动交卷。

| 规格 | 判断 / 单选 | 每题分值 | 地方性法规题 |
| --- | --- | --- | --- |
| 20 题 · 9 分钟 | 8 / 12 | 5 分 | 2 题 |
| 100 题 · 45 分钟 | 40 / 60 | 1 分 | 10 题 |

两种卷均为**非官方学习自测**。未答计零分，90 分仅作训练参考。每卷内不重复，跨卷可能遇到熟题。详见[组卷与计分说明](docs/practice/rules.md#限时自测)。

## 续考、成绩和错题

1. **中途离开。** 等到显示「进度已保存到本机」，点「离开自测」再选「稍后继续」。本机只保留一张未完卷。切到后台或关闭应用仍计时，重开后从首页继续原考区的自测，恢复原题序、题位和已保存的选择。题库版本未变且已到时，按原截止时间结算。确认放弃则不计分、不计错。
2. **看成绩。** 底部「成绩」合计保留两地、两种卷长最近 20 场，可按考试地和卷长筛选。点进一场看用时、六类表现、错选和未答。跨地区复盘时按提示切回原考区。即使筛选了某个考区，「清空全部成绩」仍会删除全部场次和明细，保留错题汇总、日常练习及未交卷的自测。
3. **只练自测错题。** 在「错题本」选择「自测错过」和「待重练」。未答题只在成绩里复盘，不增加错次。自测不增加日常练习的已练数，也不会替换未完成的练习。重练答对后，题目移到「已纠正」，原卷分数不变。

看到「进度待核对」时，先点「重新读取进度」，核对上一步是否保存，计时仍会继续。详见[本机存储和恢复](docs/progress-and-retry/storage.md)。

<details>
<summary>查看 0.5.0 的自测截图（旧版 274 题，当时无法续考或保存成绩）</summary>

| 选择卷长 | 阅读情境题 | 返回当前题 | 交卷后复盘 |
| --- | --- | --- | --- |
| <img src="docs/self-test/setup.png" width="200" alt="南京长卷准备页"> | <img src="docs/self-test/figure.png" width="200" alt="窄屏夜间模式下的障碍会车题"> | <img src="docs/self-test/sheet.png" width="200" alt="答题卡定位到已答的第 100 题"> | <img src="docs/self-test/mistake.png" width="200" alt="选项 B 的错误原因与正确答案 C 的解释"> |

</details>

## 练习、错题本和背诵

1. **练一轮。** 点「开始练习」，选择顺序练新题、随机练习或错题重练，每轮最多 10 题。提交前可以改选，保存成功后可看所选项的错因、正确理由和依据。已练数按题去重。
2. **找回上次错选。** 打开「错题本」，可按「练习错过」「自测错过」筛选。同一题在两个来源都错过时，「全部」只列一次。最近一次有效作答决定它在「待重练」还是「已纠正」。选好范围和来源后，点「开始重练」，取最近答错的最多 10 题。
3. **先回忆，再揭晓。** 从错题详情点「背这题」，或从首页点「背诵卡」按范围和专题选题。看完题图、题干和选项，再点「揭晓答案」。翻卡会重新遮住答案。翻卡和查阅题库都不计作答。
4. **看图速记。** 未选考区时有 72 张图卡，选区后增加 4 张江苏图卡，共 76 张。每次翻到下一张都要重新揭晓，不会改写练习或自测记录。
5. **下次继续。** 同一题库版本下，本机保留一轮未完练习。重开时不预选城市，点「继续」恢复原考区、题序和已保存的反馈。未提交的选择会清除。背诵位置只保留在当前会话。更换设备或卸载应用可能丢失进度。

<details>
<summary>查看 0.4.0 的错题本与背诵截图（旧版 250 题）</summary>

| 错题本 · 待重练和已纠正各 1 题 | 背诵目录 · 南京适用 242 题 |
| --- | --- |
| <img src="docs/review/book.png" width="250" alt="日间错题本，待重练一题、已纠正一题，可按范围重练"> | <img src="docs/review/topics.png" width="250" alt="夜间背诵目录，可按南京适用范围或精选专题背诵"> |
| **T001 · 先看路口情境** | **T001 · 揭晓后对照理由** |
| <img src="docs/review/front.png" width="250" alt="日间背诵卡正面展示路口题图、题干和选项，尚未揭晓"> | <img src="docs/review/answer.png" width="250" alt="夜间背诵卡已揭晓，正确选项和理由下方保留原色题图"> |

</details>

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

[题库 20261225.1](content/question-bank/releases/20261225.1.json) 核查于 2026-12-25。南京与昆山共用 480 题，两地合并去重后共 500 题。全库含 208 道判断、292 道单选、500 条正解和 1,084 条错项解释。

本次两批共新增 **140 题，含 40 张新绘教学图**。新增全国题涵盖管理 22 道、通行 56 道、处罚 20 道、事故 18 道和基础 16 道。新增地方题包括江苏 4 道、南京 2 道和苏州全市 2 道。原 360 题和 36 张题图保留。可查看[标志、标线与通行情境](docs/bank-expansion/roads.md)、[管理、处罚与事故](docs/bank-expansion/rules.md)和[地方规则与车辆基础](docs/bank-expansion/skills.md)的逐题依据。

这些是非官方原创学习题，覆盖部分考点。两道现场急救题仍待专业审校。暂缺交警手势辨认题和视频，无法据此推断实考通过率。日常练习只保留逐题汇总和当前轮次，暂不支持完整作答流水或跨设备同步。

## 快速验证

先安装 JDK 17 和 Python 3.10+。在仓库根目录运行以下命令，首次执行 Gradle 时需要联网下载依赖。Windows PowerShell 请把 `./gradlew` 换成 `.\gradlew.bat`，把 `python3` 换成 `python`。

```sh
./gradlew -p checks test
python3 -m pip install Pillow==13.0.0
python3 -m unittest discover -s scripts
python3 scripts/check_entries.py
python3 scripts/question_bank.py check
python3 scripts/recall.py check
python3 scripts/self_test_bank.py
python3 scripts/home_assets.py
```

`checks` 是独立的 Gradle 构建，直接编译共享域模型和对应的单元测试，无需安装 Android、iOS 或鸿蒙 SDK。入口检查核对三端页面、练习模块注册和题图资源声明。题库检查离线复算审核摘要、版本清单和生成代码。专题检查核对[六组题号和修订](content/recall/topics.json)及其生成的 Kotlin 索引。自测校验按相邻清单分别核对 274、300、360 和 500 题版，复算两地配额，并用 Pillow 解码全部 76 张题图。资源检查另核对两幅日夜原稿及 22 张图标。CI 还会核对 APK 内的文件及摘要。

实测范围与限制见[第十阶段验收](docs/focused-study/verification.md)。旧版结果见[第九阶段报告](docs/bank-expansion/report.md)、[第八阶段验证记录](docs/progress-and-retry/verification.md)、[第七阶段验证记录](docs/redesign/verification.md)、[第六阶段验证记录](docs/self-test-progress/verification.md)、[第五阶段验证记录](docs/self-test/verification.md)、[错题与背诵验收](docs/review/verification.md)、[练习验收](docs/practice/verification.md)和[题库验收](docs/question-bank/verification.md)。

## 运行应用

| 平台 | 起点 | 验证重点 |
| --- | --- | --- |
| Android | [JDK 17、Android SDK 34 和调试包](docs/android.md) | 雷电 Android 9 同签覆盖升级、不同屏高冷启、跨进程续考和错题重练，Android 15 AVD 补测窄屏、断网与到时交卷 |
| iOS | [macOS、Xcode 与 CocoaPods](docs/ios.md) | 在 Mac 构建并验证日夜切换、返回路径、读屏和本机记录 |
| HarmonyOS | [Kotlin/Native、DevEco 与真机](docs/harmonyos.md) | 使用 OHOS SDK 链接并验证 HAP、原生模块、系统返回与读屏 |

Android 命令为 `./gradlew :androidApp:assembleDebug`。产物位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。按[安装与升级步骤](docs/android.md#构建与安装)核对设备和签名后覆盖安装。卸载会丢失本机进度，请勿将调试签名用于发版。

## 从哪里开始读

- [第十阶段调研](docs/focused-study/research.md)、[方案与交互稿](docs/focused-study/brainstorm.md)、[自审与修复](docs/focused-study/review.md)、[三端验证](docs/focused-study/verification.md)。

- [第九阶段调研](docs/bank-expansion/research.md)、[地区与图题编排](docs/bank-expansion/brainstorm.md)、[编审与验收](docs/bank-expansion/report.md)和[题库维护](content/question-bank/README.md)。
- [第八阶段调研](docs/progress-and-retry/research.md)、[方案讨论](docs/progress-and-retry/brainstorm.md)、[进度格式与恢复](docs/progress-and-retry/storage.md)、[隔离基准复跑](checks/benchmark/README.md)和[实测记录](docs/progress-and-retry/verification.md)。
- [第七阶段调研](docs/redesign/research.md)、[设计取舍](docs/redesign/brainstorm.md)、[可点击原型](docs/redesign/index.html)、[素材来源](docs/redesign/art/README.md)、[60 题编审记录](docs/redesign/content-review.md)和[两版验收](docs/redesign/verification.md)。
- [第六阶段调研](docs/self-test-progress/research.md)、[成绩和错题方案取舍](docs/self-test-progress/brainstorm.md)、[跨进程恢复与回退](docs/self-test-progress/storage.md)和[题库编审](docs/self-test-progress/content.md)。
- [限时自测调研](docs/self-test/research.md)、[需求脑暴](docs/self-test/brainstorm.md)、[组卷与计时逻辑](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/selftest/)和[答题界面](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/SelfTestViews.kt)。
- [错题与背诵调研](docs/review/research.md)、[需求脑暴](docs/review/brainstorm.md)、[日夜界面设计](docs/design/README.md)和[决策记录](docs/decisions.md)。
- [题源与权利核查](docs/question-bank/sources.md)、[需求取舍](docs/question-bank/brainstorm.md)和[题库维护与更新](content/question-bank/README.md)。
- [备考规则和来源](docs/research.md)、[需求脑暴](docs/brainstorm.md)、[地区匹配表](docs/regions.md)说明内容边界和后续开发顺序。
- [共享首页](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)和[复习界面](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/ReviewViews.kt)使用 Kuikly 原生 DSL。[复习逻辑](shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/Review.kt)按当前题库和练习记录组织内容。
- 按[协作规范](AGENTS.md)和[变更流程](CONTRIBUTING.md)分阶段提交计划、实施、自审修复和最终交付。计划须经人工批准后再实施。已归档的行为规格位于 [OpenSpec](openspec/specs/)。
- [KuiklyUI 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)适用于框架及所列第三方组件，发布时需检查依赖及素材声明。

第二阶段的[题库计划和审核记录](openspec/changes/archive/2026-12-23-build-question-bank/plan.md)已归档。现行要求见[题库规格](openspec/specs/question-bank/spec.md)和[首页规格](openspec/specs/study-entry/spec.md)。

第三阶段的[实施计划和审核记录](openspec/changes/archive/2026-12-23-add-offline-practice/plan.md)对应[练习规格](openspec/specs/practice/spec.md)与[本机记录规格](openspec/specs/learning-records/spec.md)。

第四阶段的[计划与人工审核](openspec/changes/archive/2026-12-23-add-mistake-book-and-recall/plan.md)采用方案 A，扩充至 250 题。错题本与背诵的行为见[学习记录规格](openspec/specs/learning-records/spec.md)和[背诵规格](openspec/specs/recall/spec.md)。

第五阶段的[计划与人工审核](openspec/changes/archive/2026-12-23-add-timed-self-tests/plan.md)采用方案 A。查看[限时自测规格](openspec/specs/timed-self-test/spec.md)和[设备实测记录](docs/self-test/verification.md)。

第六阶段的[续考及历史实施计划](openspec/changes/archive/2026-12-24-persist-self-test-progress/plan.md)对应[自测历史规格](openspec/specs/self-test-history/spec.md)。

第七阶段的[计划与人工审核](openspec/changes/archive/2026-12-24-redesign-study-and-expand-visual-bank/plan.md)分两次验收。[首页](openspec/specs/study-entry/spec.md)、[看图速记](openspec/specs/recall/spec.md)与[图文题库](openspec/specs/question-bank/spec.md)的现行要求已更新。

第八阶段的[计划与人工审核](openspec/changes/archive/2026-12-24-compact-learning-records-and-focus-retry/plan.md)采用 A+B，更新了[学习记录规格](openspec/specs/learning-records/spec.md)。查看[升级与恢复](docs/progress-and-retry/storage.md)和[设备实测与自审](docs/progress-and-retry/verification.md)。

第九阶段的[计划与人工审核](openspec/changes/archive/2026-12-25-expand-regional-and-visual-bank/plan.md)采用 A+B，分两批编审，一次换库。现行要求见[题库规格](openspec/specs/question-bank/spec.md)。查看[题库更新与升级验收](docs/bank-expansion/report.md)。

第十阶段的[计划与人工审核](openspec/changes/archive/2026-12-25-focus-retry-and-browse-figures/plan.md)采用 A+B，更新了[当次重练](openspec/specs/practice/spec.md)、[自测成绩](openspec/specs/self-test-history/spec.md)及[图卡目录](openspec/specs/recall/spec.md)规格。

第十一阶段的[计划与人工审核](openspec/changes/archive/2026-12-25-redesign-study-and-connect-questions/plan.md)采用 A+B。详见[对照编排](docs/study-atlas/editorial.md)、[对照规格](openspec/specs/question-comparison/spec.md)和[设备验收](docs/study-atlas/verification.md)。
