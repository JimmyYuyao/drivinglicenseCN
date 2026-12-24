# 第八阶段调研 · 保存一题的成本

2026-12-24 · 只读核查本地与远端 [da6b5e6](https://github.com/JimmyYuyao/drivinglicenseCN/commit/da6b5e6885b877c066e6a1d7feb3de02892fcc87)，两者一致。Android 0.8.0 构建 9，题库 20261224.2，首次分发号 9。基线 [Verify](https://github.com/JimmyYuyao/drivinglicenseCN/actions/runs/51537947631) 已通过。开始调研时工作区干净，7 项现行规格，无活动变更。

## 1　为什么先看进度

[上期模拟器测量](../redesign/verification.md)中，Android 15 满载改选从接收到读回确认，中位数 319.5 毫秒，P95 为 495 毫秒，最大 559 毫秒。满载单份加百题草稿为 111,478 字节，另有 100 个旧身份时为 113,978 字节。单槽上限 131,072 字节，剩 17,094 字节。当前 360 题可以运行。若后续扩题，先遇到的约束可能是老学员无法为整卷结算留足空间。

本轮读取上期隔离的合成样本，按 UTF-8 含 LF 计算，无个人作答。可按[生成步骤](../self-test-progress/storage.md)使用 [JournalFixtureTest](../../checks/src/test/kotlin/com/jimmyyuyao/drivinglicensecn/domain/JournalFixtureTest.kt) 在基线版本复现。时间和校验值可能使长度略有变化。下表两列分别对应 full-draft.txt 和 mixed.txt。

| 区域 | 360 题满载带草稿 | 同时含 100 个旧身份 |
| --- | ---: | ---: |
| 文件头、控制行、练习元信息 | 88 | 88 |
| 360 行练习汇总 | 49,808 | 49,808 |
| 十题练习与反馈 | 621 | 621 |
| 自测元信息 | 33 | 33 |
| 身份字典 | 5,824 | 8,324 |
| 360 行自测汇总 | 42,480 | 42,480 |
| 20 场长卷与当前百题草稿 | 12,624 | 12,624 |
| 合计 | 111,478 | 113,978 |

两类逐题汇总共 92,288 字节，占满载带草稿的 82.8%。从 360 增至 500，若按原平均身份与汇总行长估算，`113978 + 140 × (49808 + 42480 + 5824) / 360 ≈ 152133`，比上限多 21,061 字节。即使移除上表最后一行的所有内容也不够。500 是为了测储存能力选择的合成规模，不能计入现有题库。

## 2　候选格式预算

现行 [PracticeJournal](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeJournal.kt) 验证同一题最近作答与最近错选的题号、修订和地区一致，允许版本与序号不同。[LedgerCodec](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/LedgerCodec.kt) 为每个自测判定重复存储带空格的题库版本和定宽序号。可以只存一份共同身份并压缩版本，保持两次作答各自的版本、选项、判定和顺序。

按方案 A 估算。版本的日期与批次分别用固定 6 位 36 进制，36 的 6 次方为 2,176,782,336。正长整型最多 13 位 36 进制。练习计数和序号用变长字段，估算时取最宽。最近错误与最新作答即使内容不同也给足两份空间。含分隔符和换行，四字符题号与一位修订对应的练习汇总至多 91 字节，自测汇总 100 字节，身份行 9 字节。按上表原有固定内容 13,366 字节、38 个五字符题号、100 个十位旧修订中 10 个为五字符题号计算。

| 用于比较的合成样本 | 预算算式 | 预计单槽 | 距上限 |
| --- | --- | ---: | ---: |
| 现行 360 题与旧身份 | 13,366 + 200 × 360 + 76 + 1,810 | 87,252 | 43,820 |
| 另加 140 个四字符一位修订的全国题身份 | 13,366 + 200 × 500 + 76 + 1,810 | 115,252 | 15,820 |

**仅是预算。** 长题号、更多修订、退役数据、最宽时间和序号等会改变大小。现有全错样本恰好最近作答等于最近错误。实施需另测改对但保留不同旧错、换版、漏答、近上限短记录，以及整卷结算后的真实字节数。不得用样本预算替代运行时检查。

## 3　耗时从何而来

[共享保存入口](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeFlow.kt) 已复用同卷的预留结果，但改选仍经过全量编码、校验和[桥接](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeModule.kt)。Android 已支持上次回执的一次性引用，仍须写前读两份、比较、落盘、读回并回传两份。iOS 和鸿蒙使用完整预期值。上期 Android 满载请求为 148,730 字符。磁盘字节数、请求体积、确认耗时必须分开测。仅靠总耗时找不到哪一步最慢。

- [Android 性能基准指南](https://developer.android.com/topic/performance/benchmarking/benchmarking-overview)说明交互级测量与环境控制。[系统跟踪说明](https://developer.android.com/topic/performance/tracing)用于定位调度和 I/O 等耗时。计划保持旧口径，另记录共享构造、桥接及宿主阶段的各自计时。两端时钟不直接相减。
- [Kotlin 数值进制转换](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.text/to-string.html)与现有 36 进制实现支持沿用共享语言工具。具体的非规范输入、上界和选项字母必须单测。
- [SQLite 原子提交机制](https://www.sqlite.org/atomiccommit.html)提供另一条事务路径，仍需处理持久化、写入中断和旧文件迁移。本轮没有多表查询或并发编辑需求，先比较沿用本机双文件的方案。
- [三端原有验证边界](../self-test-progress/platform-research.md)不变。Windows 可做 Android 模拟器和鸿蒙共享层检查，iOS 和鸿蒙目标验证取决于实际可用工具链。

## 4　学员侧机会

[错题本截图](../redesign/screens/mistakes.png)已有全部重练、来源筛选和范围选择。[目录实现](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/ReviewViews.kt)要先开范围选择、比较题量、选中范围，再点击开始重练。当前有可复用的 [ReviewCatalog](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/Review.kt) 和重练设置。将积压较多的一组直接带入设置，可在有合适分组时将三次点击减为一次。用户是否愿意经常采用该入口仍是待验证假设。

全国通行 106 题、基础 36 题。自测汇总缺少逐题全部作答次数，无法从待重练数量推出掌握率。建议如实显示本组剩余题数，不做预测。下一步见[需求脑暴](brainstorm.md)。
