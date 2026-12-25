# 第十一阶段 · 两题对照编审

2026-12-25 · [编排清单](../../content/recall/comparisons.json) · [本次题库快照](../../content/question-bank/releases/20261225.1.json) · [校验器](../../scripts/comparisons.py) · [回归测试](../../scripts/test_comparisons.py)

本次只建立配对。题干、选项顺序、理由、错项说明、依据、核查日和原图仍来自 20261225.1。24 道不同的题组成 12 对，7 对均有两幅图，共 14 张。适用范围为全国的 11 对在未选区时也能看。最后一对沿用江苏全省范围，选南京、昆山均可见。JS004 为修订 2，其他 23 题为修订 1。不增计题库、图卡或六专题的数量。

## 逐组核对

按发布清单逐项核对 24 条题干、原选项、24 条正解、56 条错项说明、14 张原图和相应替代描述。下表记录编排理由和来源位置，仅供审阅。题目原文的出处、版本与链接见各数据文件的 `sources` 和 `article`。下列记录没有另行创设法律结论，也不代表重新发布题文或交通标志标准。

| 中性场景 | 原题与依据位置 | 编者核对的区别 |
| --- | --- | --- |
| 路边停车 | [T108](../../content/question-bank/roads-a.json)、[T132](../../content/question-bank/roads-b.json)，标志图 54、57 | 同为临时接送，分别核对红叉、单斜杠。两题的原错因互相指向另一图形 |
| 路口通行 | [T107](../../content/question-bank/roads-a.json)、[T131](../../content/question-bank/roads-b.json)，标志图 17、16 | 两题选项都出现「两者」，对象分别涉及骑车人和步行者。保留原题中的对象与圆牌中心图形 |
| 车道信号灯 | [T017](../../content/question-bank/a2.json)、[T113](../../content/question-bank/roads-a.json)，实施条例第四十条 | 两图均有两种灯形，橙车所在车道不同。核对灯与下方车道的位置 |
| 路面有障碍 | [T039](../../content/question-bank/c2.json)、[T077](../../content/question-bank/scenes.json)，实施条例第四十八条第二项 | 对照两车都在障碍区外与一车已驶入窄段的车位，核对两幅图中的车头朝向 |
| 窄坡会车 | [T040](../../content/question-bank/c2.json)、[T146](../../content/question-bank/roads-b.json)，实施条例第四十八条第三项 | 两个判断题结论相同。分别还原下坡车已在中途与双方均未进入的情境，避免暗示成对题应一正一误 |
| 故障警告标志 | [T084、T085](../../content/question-bank/scenes.json)，实施条例第六十条与道路交通安全法第六十八条 | 核对各自道路类型、故障与停车条件、警示方向和距离。保留单选与判断两种提问方式 |
| 校车上下客 | [T089、T090](../../content/question-bank/visuals.json)，校车安全管理条例第三十三条 | 两图都要看同向车道数，再看橙车、蓝车与校车的相对位置，不能只比较车身颜色 |
| 超速与记分 | [P058、P059](../../content/question-bank/speed.json)，记分管理办法原条项 | 原题两个算式所得比例相同。核对普通城市道路与高速公路的区别，保留车型和限速值 |
| 仪表警报 | [B038](../../content/question-bank/skills-a.json)、[B043](../../content/question-bank/skills-b.json)，原仪表提示资料 | 同为红色仪表符号，核对油壶和油滴、温度计和波浪。使用原色图，不叠加名称 |
| 交强险理赔 | [A030](../../content/question-bank/progress.json)、[A032](../../content/question-bank/cases.json)，交强险条例第二十七至二十九条 | 先分清收到赔偿申请与接到事故通知，核对两题询问的办理事项与时间起点 |
| 车辆变更 | [M034、M035](../../content/question-bank/a2.json)，机动车登记规定第十六条与第二十三条 | 对照整车改色与加装行李架，分别核对原题车辆条件、办理事项和期限 |
| 江苏窄路 | [JS004](../../content/question-bank/local.json)、[JS024](../../content/question-bank/skills-a.json)，江苏省条例第五十二条第一款 | 第一图有车已驶入，第二图仅一侧有可避让的空地。核对进入先后、空间和江苏适用范围 |

标志题继承[原编审关于修改单及图形的证据边界](../bank-expansion/roads.md)。教学图仅用于原题对应场景，保留原图比例、颜色和客观替代描述。原题授权取自[文字权利记录](../../content/question-bank/rights.json)与[图片登记](../../content/question-bank/media.json)。脚本复用题库核验，检查公开仓库、Android、iOS、鸿蒙、离线使用及更新六个渠道，撤回、过期、文件名错配或摘要不符时拒绝构建。

## 遮答与分歧记录

首次遮答测试发现，计划中的「障碍路段会车」与 T039 考点重名，「江苏窄路会车」也含 JS004 的完整考点。为避免目录和读屏提前展示原考点，目录改为「路面有障碍」「江苏窄路」。对应题号、修订、顺序及原题内容均未变更。修订后检查 24 条考点及配对依据均未进入生成文件。

独立遮答包用种子 11 打乱题序。逐题只提供题号、题干、原选项和必要原图，保留原选项顺序。核对时按题号匹配，不按顺序补答案。判断题 A 对应「正确」，B 对应「错误」。清单的 `accepted` 表示编者完成配对检查。提交前另须核对独立遮答结果，若存在分歧，逐条说明原因与处理。需要改原题或无法核实的组应暂停送审。

2026-12-25，独立模型复核者在单独的无上下文会话中只读乱序题包及 14 张原图，先独立作答，后核查公开规则。题包没有配对说明、考点、答案或解析。按题号与发布清单逐项对读，24/24 一致。未检测到一题多解，未更改原题。这是独立模型复核，未聘请真人编审。

| 乱序题号 | 选择 | 乱序题号 | 选择 | 乱序题号 | 选择 |
| --- | --- | --- | --- | --- | --- |
| T090 | C | A032 | C | M034 | A |
| T131 | D | JS004 | C | T040 | A |
| T108 | B | T085 | A | T017 | C |
| T077 | C | T132 | A | T107 | C |
| T089 | A | T146 | A | T084 | C |
| P059 | D | T113 | A | T039 | D |
| A030 | A | B038 | C | M035 | A |
| JS024 | A | B043 | D | P058 | B |

复核还建议后续改写解析时注意 M034 的工作日口径、T113 箭头与通行方向、B043 警报与故障诊断的区别。核查线索见[公安部机动车登记规定](https://app.mps.gov.cn/gdnps/files/c8282962/8300480.pdf)、[道路交通安全法实施条例](https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/bgt/art/2023/art_92d27a3736be4585af2357930349374c.html)和[汕头公安仪表说明](https://www.shantou.gov.cn/gaj/zwgk/gzdt/content/post_2271389.html)。三处均未改变本次选择，未向应用添加新结论。江苏组另对照[江苏省道路交通安全条例](https://www.jsrd.gov.cn/qwfb/sjfg/202308/t20230807_1221269.shtml)和原图。

## 维护与复算

1. 先按上表核对两题和原图。只有独立、可辨认且均在同一适用范围内的题才可配对。本次顺序和中性标题在脚本 `LAYOUT` 中单独约束，配对依据 `basis` 不向学员展示。
2. 每组摘要由 `review_digest(group, manifest)` 计算，绑定题库版本、组号、标题、范围、有序题号和修订、编排理由、编者状态与日期，以及两题的原始发布摘要。复核完成后才可在清单中填写相应值。更换题库、任一题变更或改动编排时需重新审核。构建命令不会自动批准新摘要。
3. `python scripts/comparisons.py check` 只读核对全库、冻结发行清单及生成内容。`python scripts/comparisons.py build` 通过全部核验后只更新 [PublishedComparisons.kt](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/PublishedComparisons.kt)。生成文件仅含组号、中性标题及两题的题号与修订。
4. 运行 `python -m unittest discover -s scripts -p test_comparisons.py` 复测身份、范围、图号、审核、日期、渠道、重复、缺项、重排和失败时保护旧产物。本轮 9 项通过。运行期间的地区、日期与题图可用性由应用另行检查，失效时整组退出，禁止代换其他题。
