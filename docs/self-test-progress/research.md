# 第六阶段调研 · 一张卷如何只结算一次

2026-12-24 · `persist-self-test-progress` · 立项时工作区干净，本地和远端 main 同为 [0.5.0 · 3a778ed](https://github.com/JimmyYuyao/drivinglicenseCN/commit/3a778edf99d3451a63dd045ac535825f3be38459)，6 项现行规格，无在途变更。以下为资料核对和容量推算。尚未开发或验收 0.6.0。

## 学员真正需要恢复什么

| 场景 | 0.5.0 实际边界 | 第六阶段应解决的问题 |
| --- | --- | --- |
| 在第 73 题被系统回收 | [页面](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt)持有 `SelfTestSession`。上版[设备实测](../self-test/verification.md)确认同一进程重建页面也会丢卷 | 开卷、改选和转题应及时保存。只恢复已确认的内容和原截止时间 |
| 交卷后应用退出 | [结算器](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/selftest/SelfTestSession.kt)的结果只含统计和错选、漏答位置。题序与选项另存在会话里 | 只存分数或索引，重开后无法确定当时选了什么。需保存可核验的逐题引用和当时判定 |
| 正在看一道练习反馈，同题在自测中又做错 | [记录解析器](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeJournal.kt)要求未完轮已交答案与练习最近作答一致 | 把卷内结果逐题塞进练习记录会破坏校验。保留独立汇总，在读错题时合并 |
| 交卷写成但回执丢失 | [原生桥](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeModule.kt)的请求号只用于当前回调。[现有保存流程](../practice/storage.md)对两份旧内容做比较，单个写入在忙时不会接收新请求 | 需要持久卷号、单一写入入口、超时先读回和旧请求隔离。成绩、错题及移除草稿必须同步生效 |
| 原题撤回或适用期结束 | [题库查询](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/bank/Bank.kt)会按版本、范围、日期和缺图过滤。当前引用查找要求版本相同 | 续考须同内容版本。历史保留原分，回看另核当前题目身份，禁止仅按题号重判或展示另一考区题文 |

### 外部证据与边界

- [Kuikly 页面生命周期](https://kuikly.tds.qq.com/DevGuide/pager-lifecycle.html)说明在 `pageWillDestroy` 不能再经模块调用原生能力。[Android 保存状态](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate)也明确任务被移除、强停等情况会丢失依赖该任务的状态。因此用本机耐久记录承接续考，后台回调仅作增补。三端证据与待测项见[宿主核查](platform-research.md)。
- [Android AtomicFile](https://developer.android.com/reference/android/util/AtomicFile)只处理单文件替换，需要另外协调并发。两个独立提交可能分别成功。建议在一份完整快照内同时结束草稿、记分、归集错题，再使用原双副本机制读回核对。
- [SystemClock](https://developer.android.com/reference/android/os/SystemClock)区分可能跳变的日期时间和随设备启动计时的时钟。应用按固定绝对截止时间处理跨进程和重启。能检测已观测时间之前的回拨，不能证明离线期间设备没有被调时。进程死亡期间不承诺有后台线程或通知，到期后第一次成功读回时按原截止时间处理。
- [Butler 与 Roediger 的反馈实验](https://pubmed.ncbi.nlm.nih.gov/18491500/)在其选择题实验中观察到纠错反馈有助于减少错误选项干扰。支持提供所选项解释并让学员再次作答。这项研究未验证中国驾考通过率，也不能决定成绩保留场次。
- [GA 1026—2022 状态](https://std.samr.gov.cn/hb/search/stdHBDetailed?id=E424B54CA6246DD7E05397BE0A0A5C54)、[苏州公安提醒](https://www.suzhou.gov.cn/szsrmzf/mszx/202606/0775c0a0e68d477f87cad2fcfa941b54.shtml)、[昆山问答](https://www.ks.gov.cn/kss/rdwd/202607/5e31cc0d548440b7bb35f57deea5c87e.shtml)与[上一阶段配额核查](../self-test/research.md)一致。延续 100 题 45 分钟和 90 分参考线。短测、跨进程续考与错题合并均为学习产品设计。保留[南京公安公告](https://gaj.nanjing.gov.cn/jwdt/202508/t20250818_5630048.html)涉及的急救专业审核缺口。

## 为什么本次优先补四类题

重新读取现行 `release.json` 和 274 道审核记录。南京与昆山各有 266 道。下表用长卷某类题量除以该类可用总数，衡量做一张卷会用掉多少候选。不是实考命中率，也不是各题等概率出现的承诺。

| 主类 | 每张长卷 | 当前候选 | 单卷占比约 | 计划新增 | 目标候选 | 目标占比约 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 管理 | 20 | 44 | 45.5% | 6 | 50 | 40.0% |
| 通行 | 25 | 88 | 28.4% | 0 | 88 | 28.4% |
| 处罚 | 25 | 60 | 41.7% | 6 | 66 | 37.9% |
| 事故 | 10 | 24 | 41.7% | 8 | 32 | 31.3% |
| 基础 | 10 | 22 | 45.5% | 6 | 28 | 35.7% |
| 地方 | 10 | 28 | 35.7% | 0 | 28 | 35.7% |

事故包括 JS006、JS022。当前全国事故 22 题，计划增至 30 题。已对照四份旧清单，拟用的 26 个题号未出现。管理、处罚、事故、基础比上一批刚扩充的通行更容易反复遇到熟题。[考点候选与来源](content-research.md)另列范围。新题拟独立撰写，不抄商业题库，候选在批准、编写、遮答核验、审核冻结前不计入发行数量。

## 记录容量与未决风险

现行三宿主约束为每份 131,072 字节，写入请求要携带两份预期旧内容和一份新内容。上版 [JournalTest](../../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/JournalTest.kt) 实测 274 题合成样本为 29,338 字节。按同样字段和新增 26 行每行 106 字节估算约 32,094 字节。仅按每题 64 字节重复保存完整引用，20 张百题卷已占 128,000 字节，尚未计入练习和草稿。

下表是可行性预算，给后续原型定验证目标。按 300 个不同身份、一种题库下的 20 张百题卷和一份百题草稿估算。旧修订和留存题号会增加占用。

| 内容 | 设计预算（字节） | 依据 |
| --- | ---: | --- |
| 原练习区 | 64,249 | 旧版 250 题最宽样本 53,749 加 50 × 210，预留长字段，保留原轮和旧题记录 |
| 题目身份表 | 7,800 | 300 × 26，题号、修订、范围共用，版本提到每卷头部 |
| 自测逐题汇总 | 33,000 | 300 × 110，使用紧凑序号、版本和枚举，保存最近作答、最近错误与累计错次 |
| 卷头和统计 | 5,376 | 21 × 256 |
| 各卷题序和判定 | 10,500 | 21 × 100 × 5，索引、选择、当时判定和主类可编码 |
| 封装 | 1,024 | 代次、计数、长度及校验等 |
| 合计 | 121,949 | 距单份上限 9,123 字节 |

按[现行桥接公式](../practice/storage.md)估计该样本单次写请求约 487,867 字节。这部分按紧凑 ASCII 字段估算，若内部也做 Base64，须另计膨胀。再加 27 个同时有两类记录的旧身份，按每个约 346 字节估算会超出上限。没有证据证明三端能在每次点击中流畅读写这种体量。应先做真实编码、超限、桥接延时和并发故障试验，再接界面。不得在每秒倒计时时重写全表。超限时保护已存数据，不可偷偷缩短留存、删错题或提升原生限制。若达不到目标，提交拆分存储或调整留存的对比方案再次审核。
