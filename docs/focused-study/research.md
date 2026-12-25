# 第十阶段调研 · 做错后怎么再练，见过的图怎么找

2026-12-25 · [基线 53bf659](https://github.com/JimmyYuyao/drivinglicenseCN/commit/53bf659234c06732c296af0b4236c0574fa0ff45) · Android 0.10.0 构建 11 · [上轮实测](../bank-expansion/report.md)

## 证据与边界

远端 main 与本地相同，工作区起始干净，基线 [Verify](https://github.com/JimmyYuyao/drivinglicenseCN/actions/runs/51740004511) 通过。复跑题库历史、组卷与图片、精选卡片、三端入口及 7 项现行 OpenSpec 严格校验。以下按代码和上轮截图推演操作路径。尚无学员访谈、点击埋点或新界面的设备验证。

| 任务 | 基线行为及依据 | 直接影响 |
| --- | --- | --- |
| 再练本轮的一道错题 | [练习结果页](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeViews.kt#L510)列出本轮错误，按钮调用 setup(REVIEW)。[设置](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeFlow.kt#L166)恢复默认范围，[候选选择](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/Practice.kt#L124)取当前考区的待重练集合 | 本轮错 1 题，另有 9 道有效旧错，沿用默认设置会取 10 题。此前选择的专项也可能丢失 |
| 集中纠正一场自测 | [成绩页](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/SelfTestViews.kt#L403)先展示六类答对数，再分列错选与未答题位。[历史详情](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/TestProgress.kt#L43)可按历史身份重绑，当前错题本按来源跨场聚合 | 一张卷错 3 题，后来答对 1 题。要找到剩余 2 题，学员需要自行对照原卷与当前错题。未答不应因此计错 |
| 从看图速记找 T107 | [图集](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/Review.kt#L65)去重后按题号排序，入口从第一张开始。[底栏](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/ReviewViews.kt#L175)先揭晓再下一张 | 南京、昆山的 T107 均为[第 53 张](../bank-expansion/screens/sign.png)。从首张进入目标正面需 52 × 2 = 104 次点按，不含进图集与等图。仅全国第 49 张，需 96 次 |

### 现有资产

从[媒体登记](../../content/question-bank/media.json)取题号，与[发行清单](../../content/question-bank/releases/20261225.1.json)和题源交集核对。两城各 76 图，通行 52、基础 10、事故 4、处罚 4、地方 4、管理 2。排除 JS001、JS004、JS023、JS024 后仅全国 72 图。按每页 8 张，双城均为 10 页，末页 4 张，全国 9 页。全图有效时两城第 7 页为 T097–T110。范围标注只表示首末题号，中间可有跳号。

[题库 500 题](../regions.md)在两城各适用 490 题。上轮真实满载混合样本单槽余 18,803 字节。当前记录已包含练习队列和原卷判定，新增第二套学习日志或为每张图记录位置的收益尚未证明。同库升级可验证两个进行中任务连续性，换库会结束未完任务。

## 可参考的外部依据

- [Yang 等对课堂测验研究的综述](https://pubmed.ncbi.nlm.nih.gov/33683913/)总结了主动回忆的潜在学习价值，也指出反馈方式和重复次数会影响成效。[Butler 与 Roediger 的选择题实验](https://pubmed.ncbi.nlm.nih.gov/18491500/)支持答后提供纠正反馈。拟让学员先重新作答再读错因。两项研究都不能推导本应用的实际提分或通过率。
- [Android 无障碍设计指引](https://developer.android.com/guide/topics/ui/accessibility/apps)建议交互区至少 48 × 48 dp。目录缩略图整块可点，题号和位置可读，单靠颜色不能表达状态。此处按 Android 作为验收下限，iOS 和鸿蒙仍须分别验证。

## 未知项

原 104 次路径已由代码和历史截图确认。学员能否记住题号、是否更偏好按专题找图、每页八张在低内存设备的渲染耗时、入口在大字号下是否易见均待验证。预览仅能核对交互意图，效果以批准后的真实应用和模拟器复测为准。没有引入新法规、考试配额或新授权题源的假设。
