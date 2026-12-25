# 第十一阶段调研 · 找题和分辨相似情境

2026-12-25 · [基线 e5af09f](https://github.com/JimmyYuyao/drivinglicenseCN/commit/e5af09f) · 0.11.0 构建 12 · [核验通过](https://github.com/JimmyYuyao/drivinglicenseCN/actions/runs/51761545750)

本地与远端 main 一致，开始时无工作区改动。复跑三端入口、题库、组卷及图像、精选专题、首页资源和七项既有规格检查。以下是对已发布数据、代码和模拟器截图的复核，没有把原型当作设备测试或以学习研究预测通过率。

## 最值得先改的地方

| 发现 | 怎么核对 | 对设计的影响 |
| --- | --- | --- |
| [上版首页](../focused-study/screens/upgrade.png)的当前考区和任务考区可能不同 | 当前仅全国题，仍有南京自测和南京练习。旧屏同时有两份进度和全库统计 | 当前考区和任务来源分开，保留两种进度。自测先恢复，不能点错考区 |
| [原题库](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/BankViews.kt)按范围与分类逐页浏览 | 题号升序，每页 8 道。无图题 T162 为全国第 454、通行第 162。学习→题库→全国→通行→下页 20 次→打开，共 24 次。全国不选类需 59 次 | 优先精确题号和关键词。点按数来自代码推演，不含滚动、输入、收键盘或看解析，不是耗时实测 |
| 原有[六专题](../../content/recall/topics.json)覆盖 81 个题号 | 通行 32、处罚 30、管理 11、基础 8，只有 6 张图题。事故与地方均为 0。500 个考点名称各不相同 | 可以用直接引用覆盖事故和江苏，对照关系需要人工编排 |
| 「实习期」命中 12 道全国题 | 在考点或题干做子串查找，去重后管理 5、处罚 7。M059 只把「已过实习期」作为背景。「会车」全国 7 题，选区 8 题，其中 A027 命中「社会车辆」的中间两个字 | 精确题号优先，再按考点、题干排序，提示匹配处。检索结果不是专项或试卷，不一键开练 |
| 图卡能跳转，但相似题不相邻 | 76 张完整图集按题号每页 8 张，T108 和 T132 分在第 7、9 页。仅全国 72 张时分别为第 7、8 页 | 用两题对照处理同一场景的不同条件，保留图卡目录的原顺序 |

**复算方法。** 按[发行配置](../../content/question-bank/release.json)的 inputs 读取 questions，以[20261225.1 清单](../../content/question-bank/releases/20261225.1.json)的题号、scope 与 revision 为准，与 [media.json](../../content/question-bank/media.json) 按题号关联。计数按修订去重，选区包含 NATIONAL、JIANGSU、对应的 NANJING 或 SUZHOU_CITYWIDE。仅全国只取 NATIONAL。题目不跨字段拼接匹配。检查顺序单选时，以题号的字母前缀分组，组内按题号排序并只保留四选项题，比较相邻两题正确项下标。284 对中 12 对相同，处罚类 P 的 58 题有 57 对相邻题，均不同位。这个现象值得列入下批编审。现有数据不能证明学员利用了它，也不据此重排已审核选项。

## 独立的知识与设计依据

- [Brunmair 与 Richter 的元分析](https://pubmed.ncbi.nlm.nih.gov/31556629/)发现学习材料和类别相似性会影响交错学习的效果。直接比较两张图是待验证的设计假设，不能外推为提分保证。
- 用[国家标准信息页](https://openstd.samr.gov.cn/bzgk/std/newGbInfo?hcno=15B1FC09EE1AE92F1A9EC97BA3C9E451)和[北京交管局标志图解](https://jtgl.beijing.gov.cn/jgj/lszt/659722/10860935/index.html)交叉核对首组涉及的两个标志。沿用[原编审的版本和修改单边界](../bank-expansion/roads.md)。原型使用本项目 T108、T132 原文和自绘题图。其他候选须在实施前逐组复核，不能仅凭同一个关键词或相反答案立项。
- [Android 触控指引](https://developer.android.com/guide/topics/ui/accessibility/views/apps-views)和 [WCAG 对比度说明](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum)与[现行学习入口要求](../../openspec/specs/study-entry/spec.md)相符。保留 48×48 逻辑触控区和普通文字 4.5 比 1，比对实际背景。系统大字与日夜分别看原生截图。
- [Kuikly 的输入组件源代码](https://github.com/Tencent-TDS/KuiklyUI/blob/main/core/src/commonMain/kotlin/com/tencent/kuikly/core/views/InputView.kt)提供输入事件。Android 缓存依赖中可以找到 InputView。公开主分支与当前锁定版本不等同，能否在三端保住中文组合串、焦点和光标需要先做小样。没有证据支持宣称三端已经通过。

## 继续加题的窗口

[单槽测试](../../checks/src/test/kotlin/com/jimmyyuyao/drivinglicensecn/domain/JournalFixtureTest.kt)要求混合样本留 10 KiB，测试线是 131,072 − 10,240 = 120,832 字节。[已实测混合样本](../bank-expansion/report.md)从 360 题的 85,091 增至 500 题的 112,269，距测试线 8,563 字节。按这两个样本的差额估算，每题约 194 字节，偏差来自题号、修订和记录内容。

| 全库 | 混合样本字节 | 距 120,832 测试线 |
| --- | ---: | ---: |
| 500 实测 | 112269 | 8563 |
| 524 粗估 | 116928 | 3904 |
| 540 粗估 | 120034 | 798 |
| 560 粗估 | 123917 | −3085 |
| 600 粗估 | 131682 | −10850 |

这不是固定题量上限。后续优先调研 24 个独立考点，建议江苏共用且确属地方主类 6 个、南京与苏州全市各 3 个、全国图文情境 12 个。先比对来源和既有考点，缺证据宁缺勿补。每城地方主类目前 34 道，若新增的 6 道省题均属该主类则每城至少 40 道，市级新增 3 道也都属该主类时每城 43 道，随机多卷仍可能重复。初筛通过后再建立候选清单、双人或独立遮答复核、授权记录、真实题号满载试验和升级告知。若需扩容先变更存储，独立审查。不操作个人学习记录。

[既有基准脚本](../../checks/benchmark/run.py)固定 360→500，后续须新增 500→候选版本的独立入口，核实同规模夹具、分包及真题号身份，按 D035 在两机换序测每组 100 笔，P95 ≤ 500 ms 且不丢不重。换库会结束旧轮和未交卷，与本次同库界面改动分开发行。详见[维护说明](../../content/question-bank/README.md)。
