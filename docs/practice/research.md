# 从看懂解析到独立作答

2026-12-23 · OpenSpec `add-offline-practice` · 基线 [cdd6ae8](https://github.com/JimmyYuyao/drivinglicenseCN/commit/cdd6ae8fbeff1f7e6bcb5917096d06b462fd6646)。本地与 GitHub main 一致。此处记录已有事实、研究发现与待验证项。方案取舍见[需求脑暴](brainstorm.md)。

## 学习反馈

| 资料 | 可以支持的选择 | 不能据此推断 |
| --- | --- | --- |
| [Roediger 与 Karpicke，2006](https://pubmed.ncbi.nlm.nih.gov/16507066/) | 在文段记忆实验中，尝试回忆有利于延迟测验表现。给学员一次先独立作答的机会，保留另行浏览入口 | 实验材料不同，不能推算科一提分幅度 |
| [Butler 与 Roediger，2008](https://pubmed.ncbi.nlm.nih.gov/18491500/) | 选择题实验中，给出反馈能减少干扰项对后来回忆的误导。可以先解释学员实际选错的那一项 | 即时、延时反馈均有作用。即时反馈、每轮 10 题和手动翻题均属于本项目建议，尚未做用户试验 |

这里的正确率只描述本轮已提交的练习。沿用[题库核查](../question-bank/sources.md)及[既有缺口](../question-bank/verification.md)，本轮不增加教材、考试规则、图片、官方命题承诺或模拟组卷。

## 本地复核

对照[现行发行清单](../../content/question-bank/releases/20261223.2.json)、[输入白名单](../../content/question-bank/release.json)、7 个输入 JSON 及[题图清单](../../content/question-bank/media.json)复算。题库为 238 个不同题号，两车型共用。判断 104、单选 134。233 题为修订 1，5 题为修订 2。每题恰有一个正确选项，其他 506 项有错因。12 张图的替代文字描述现场，需要与题干同样保留。

| 查询 | 可用数 | 应如何验证 |
| --- | ---: | --- |
| 未选地区 | 200 | 只含全国题。全国管理、通行、处罚、事故、基础依次 44、56、56、22、22 |
| 南京 | 230 | 全国 200、江苏 22、NJ001 至 NJ008 |
| 昆山 | 230 | 全国 200、江苏 22、SZ001 至 SZ008。按苏州全市适用标明 |
| 两地交集 | 222 | 对比题号集合。江苏视频快处 2 题主类为事故，全国事故专项仍为 22 |

已有 [StudyState](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/StudyState.kt) 和 [BankIndex](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/bank/Bank.kt) 可复用当前有效题和引用。目录每页 8 题，目录页码与练习题序含义不同。只读筛选为空时可以返回全部，练习不能擅自扩大考区或类别。`BankRef` 同时绑定版本、题号与修订。选项 ID 与屏幕行号分开。

[首页](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)已有明暗、恢复和跨日刷新。[详情](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/BankViews.kt)会展示考点标题和可展开的答案，图片就绪靠单个媒体路径。练习须去掉可能泄题的标题和解析节点，隔离旧图回调。以 JS022（题干 77 字符）、T044（最长选项 21 字符）、T007（正确理由 63 字符）及 T001（图题）做小屏检查。已查看[日间首页](../question-bank/nanjing-day.png)和[小屏图题](../question-bank/offline-figure.png)，选项超出首屏时必须可滚动。

## 记录怎样才算保存成功

用 JDK 17 的 `javap -p -c` 查看本机现有 Kuikly 2.22.0 的 `SharedPreferencesModule` 与 Android `KRSharedPreferencesModule`。前者 `setString` 返回 void，后者调用 `Editor.apply()`。[Android Editor 文档](https://developer.android.com/reference/android/content/SharedPreferences.Editor#apply())说明内存更新与异步落盘有区别。立即读回相同内容，不能证明进程退出后一定能恢复。这个结论来自 Android 的实际依赖，不能外推到另外两端。

进一步核对腾讯 2.22.0 的 [iOS 偏好实现](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ios/Extension/Modules/KRSharedPreferencesModule.m)与[鸿蒙偏好实现](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/core-render-ohos/src/main/cpp/libohos_render/expand/modules/preferences/KRPreferences.cpp)。前者没有把写入结果交回业务层，后者默认异步重写一个文件。同一偏好文件里的两个键不能充当两份独立备份。

[Kuikly 原生扩展](https://github.com/Tencent-TDS/KuiklyUI/blob/2.22.0/docs/DevGuide/expand-native-api.md)提供 Module 方向。下表列出候选 API，实际接口、线程、错误回执和进程重建需在批准后依项目锁定的版本验证。

| 平台 | 一手资料与可用能力 | 必须补证 |
| --- | --- | --- |
| Android | [AtomicFile](https://developer.android.com/reference/android/util/AtomicFile) 支持完整写入后替换，调用方负责并发互斥。项目最低 API 23 | 后台串行写入、读回一致、异常保留前版。用雷电杀进程后重读，验证回执丢失 |
| iOS | [Foundation NSData](https://developer.apple.com/documentation/foundation/nsdata?language=objc) 允许写临时文件并替换目标 | Application Support 下的私有路径、排除备份策略、错误返回、模块注册与回调时序需 Mac 实测 |
| HarmonyOS | [OpenHarmony 文件接口](https://github.com/openharmony/docs/blob/master/zh-cn/application-dev/reference/apis-core-file-kit/js-apis-file-fs.md)列出沙箱目录、写入长度、fsync 与 rename | 用项目目标 SDK 验证完整写、同目录替换与重启。接口存在不能证明异常时替换一定安全 |

[上轮验证报告](../question-bank/verification.md)记载 Windows 缺 Xcode 和完整 OHOS SDK，雷电断网时 ADB 会停滞。本轮仍须分别尝试构建并据实报告，Android 15 AVD 可单独补测断网。尚未对新流程做三端试验。

## 应用换版与内容换版

[Android 版本说明](https://developer.android.com/studio/publish/versioning)说明了构建号的升级含义。[应用配置](../../androidApp/build.gradle.kts)为 0.2.0、构建 3。[内容检查器](../../scripts/question_bank.py)同时保护历史清单和 `versionCode == androidCode`。若原样将应用升至构建 4，现行规则会拒绝。直接改清单会破坏冻结记录。建议保持题库 `20261223.2`，在 CI 区分沿用原题库和发布新题库，另测应用版本不能倒退。iOS 与鸿蒙现有宿主版本字段各异，0.3.0 仅指拟发布的 Android 调试版本。
