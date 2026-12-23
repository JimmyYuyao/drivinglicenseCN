# 第四阶段调研 · 错题答对以后，还能复习什么

2026-12-23 · `add-mistake-book-and-recall`。已核对本地和 GitHub main 均为 [d13696f](https://github.com/JimmyYuyao/drivinglicenseCN/commit/d13696fd576177908b64a2ff7316f9c17c7a2dc3)，调研开始时工作区干净，OpenSpec 无在途变更。本文是立项复核，不代表新题已编审或新功能已经实测。

## 现有记录能回答哪些问题

| 观察 | 依据 | 影响 |
| --- | --- | --- |
| 纠正最后一道题后，首页不再提供错题重练。已经结算的结果页不能从首页重开 | [入口与结果](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeViews.kt)、[上次实测](../practice/verification.md) | 希望重新看某道题的学员只能回目录翻找。需要能跨轮次浏览的错题本 |
| 现有历史含累计错次、最后一次作答和最后一次错误，各自有序号、修订、版本和选项标识 | [Practice 与 History](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/Practice.kt)、[文件格式](../practice/storage.md) | 能按最近错答排序，能回看最后错因。没有错误发生的日历日期和每次选项，无法提供「昨天错题」或逐日曲线 |
| 题目引用含库版本，当前详情还受目录页码约束 | [BankSnapshot.find](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/bank/Bank.kt)、[StudyState.open](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/StudyState.kt) | 换库后先匹配当前题与原汇总，再以当前引用打开。错题本独立导航，避免伪造目录页码 |
| 目前重练设置会复位筛选，回看仅限本轮，错误反馈固定写为已加入待重练 | [PracticeFlow](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeFlow.kt)、[反馈与设置](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeViews.kt) | 要显式传递错题本的筛选。历史错误文案需与当前待练状态分开。普通背诵不能依赖练习读写成功 |

## 实际内容与缺口

读取[发行配置](../../content/question-bank/release.json)列出的 7 份 JSON，按题号与[审核表](../../content/question-bank/reviews.json)交叉检查，并核对[冻结清单](../../content/question-bank/releases/20261223.2.json)。当前 238 题均有复核记录，238 个考点名称互不相同。以考点名称精确查关联题，每组只有一题。现有 104 道判断题中 60 道应选「错误」，另有 134 道单选。共 506 个错项说明，12 张题图。T007 的提问必须结合选项，T001 要看图，P020 题干含错误陈述。背诵材料要保留条件，单独摘抄题干或记住答案字母很容易误导。

未选全国 200，南京与昆山各 230，共同 222。全国事故类 22，江苏另有 JS006、JS022 两题归事故类。JS022 的题干 77 字，T007 的正确理由 63 字，适合作为小屏走查样本。当前仪表题 B002–B009 主要靠文字描述。另创仪表图需核准图形、车型差异和权利，建议另批编审。

## 如何帮助回忆

- [Karpicke 与 Roediger 的词汇学习实验](https://pubmed.ncbi.nlm.nih.gov/18276894/)比较答对后继续学习与再次提取对延迟回忆的影响。支持给答对过的题保留再次回忆的机会。该实验不能证明本产品能提升考试通过率。
- [Butler 与 Roediger 的选择题反馈实验](https://pubmed.ncbi.nlm.nih.gov/18491500/)观察到反馈有助于减少干扰项对后续回忆的误导。建议让学员先尝试回忆，主动揭晓后一起看到正确理由和选错时漏掉的条件。翻面不等于一次正确作答。
- [上版的续练截图](../practice/resume.png)显示，在 360 宽度下，进度、继续练习及原有次操作已接近首屏下沿。参考 [Android 触控建议](https://developer.android.com/guide/topics/ui/accessibility/apps)保留至少 48 × 48 的可操作区域。新入口应复用已有行，长题允许滚动。
- [Android 启动测量说明](https://developer.android.com/topic/performance/issues/launch-time)区分首帧和可交互时点。雷电曾在 720 × 1600 结算后一次启动出现白屏和 `failed to attach`，重启并还原尺寸后未复现。缺乏根因证据。复测同时记录进程、首帧信息及首页可操作节点，不用单次启动返回值判定已修复。

## 扩充候选的原文核对

[市场监管总局公布的实施条例](https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/bgt/art/2023/art_92d27a3736be4585af2357930349374c.html)第四十五、四十六、七十八、八十、八十一条，以及[北京交管公布的记分管理办法](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/gabgz/11186803/index.html)第八、十、十一、十二条提供了可以对照考查的条件。以下为拟编题方向。尚未形成题干、答案或审核记录，正式编写时仍需复查现行版本、地方例外和适用范围。

| 候选号 | 与已收录题的差异 | 编审时容易遗漏的限定 |
| --- | --- | --- |
| T057、T058 | T008 已有同向单车道普通公路，T004 已有窄桥。新增无中心线普通公路、冰雪泥泞道路两种情境 | 限速标志标线、特殊条件、既有更低限制、当地规定 |
| T059、T060 | T010 已问三车道最左侧。补两车道左侧及另设车道限速标志的判断 | 同向车道数、所在车道、标志与一般要求的优先关系 |
| T061、T062 | T028 讲普通公路上的跟车判断。补高速公路同车道两个速度区间 | 车速分取明显高于、低于每小时 100 公里的合规示例，避开恰等于的文字边界，核对天气与车道 |
| T063、T064 | T011 已问能见度 40 米的情境。补能见度 150 米、80 米下的行车条件组合 | 高速公路、数值所在区间、车距、速度和灯光，避免把法定上限写成推荐车速 |
| P057–P059 | P001 已有高速超速 20%。补普通道路两个超速档与高速达到另一档的对照 | 家用小客车、道路类型、规定车速、百分比边界，单独核算记分，避免混入罚款 |
| P060 | P012 已有高速倒车，P020 对比的是逆行。补普通道路违规倒车 | 明确排除高速和城市快速路，区分倒车、逆行与合法操作 |

上述 12 个编号与现行题库无交集，发行时还须核对所有历史退役记录。来源和授权依[题库手册](../../content/question-bank/README.md)逐题处理。禁止用第三方题库、未核实插图或急救题填数。
