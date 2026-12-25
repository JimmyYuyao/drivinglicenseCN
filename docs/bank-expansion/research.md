# 第九阶段调研 · 还缺哪些值得练的题

2026-12-25 · [main 基线 5a0a367](https://github.com/JimmyYuyao/drivinglicenseCN/commit/5a0a367e37fc9c29738e93aecc4c841cf4636885) · Android 0.9.0 构建 10 · [题库 20261224.2](../../content/question-bank/releases/20261224.2.json) 首发构建 9

## 现在能练什么

按 [12 份编辑源](../../content/question-bank/release.json)逐题统计，用[题图索引](../../content/question-bank/media.json)、[组卷检查](../../scripts/self_test_bank.py)及[专题检查](../../scripts/recall.py)交叉核对。历史检查、36 张题图完整解码、两地两种卷长和 7 项现行规格严格校验通过。核查的是已发行版本，没有生成新版题目。

| 全库主类 | 判断 | 单选 | 图题 | 六专题中的引用 | 观察 |
| --- | ---: | ---: | ---: | ---: | --- |
| 管理 | 26 | 38 | 0 | 11 | 可增加车辆登记、车身和号牌状态的实际判断 |
| 通行 | 43 | 63 | 28 | 32 | 已有较多常规路口、牵引、会车，缺少系统的标志标线辨认 |
| 处罚 | 34 | 46 | 2 | 30 | 记分规则较密，应先排除相同前提重复发问 |
| 事故 | 16 | 22 | 0 | 0 | 含 JS006、JS022。可区分现场留证、撤离条件及处理程序 |
| 基础 | 15 | 21 | 4 | 8 | 仪表专题八题均无图。避免给同一段文字加图再收一次 |
| 地方 | 18 | 18 | 2 | 0 | 含两城各 8 题。仅 JS001、JS004 有图 |
| 合计 | 152 | 208 | 36 | 81 | 360 条正解、776 条错因。图题与专题重叠 6 题 |

全国 322、江苏全省 22、南京 8、苏州全市 8。南京和昆山各可练 352 题，交集 344。每地适用的 30 道地方范围题中有 2 道计入事故主类，所以百题卷的地方配额在 28 题中选 10 题。仅扩全国题不能缓解地方组跨卷重复。

按 [inspect](../../scripts/question_bank.py) 的来源标题和条号归组，63 个多题组涉及 206 题。这是人工比对清单，不能直接判重。记分办法第十一条已有 11 题，实施条例第五十一条已有 7 题。邻近题可能出自不同条文，需另查同一场景下谁在行动、适用前提、被考动作与决策是否相同。

## 依据与使用边界

| 来源 | 能支持的决定 | 尚待逐题核实 |
| --- | --- | --- |
| [公安部令第 172 号修订文本](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/gabgz/543498902/index.html)第三十二条、[GA 1026—2022 题录](https://std.samr.gov.cn/hb/search/stdHBDetailed?id=E424B54CA6246DD7E05397BE0A0A5C54) | 按初领 C1/C2 共同适用的科一范围编写，维持项目原自测规则 | 不推断官方题量、地方抽题权重或实考命中率。车辆基础知识核对[考试大纲](https://www.gov.cn/zhengce/zhengceku/2022-03/25/5681411/files/8487d1d0751a4bbd950916cabd7f4827.pdf)，排除车型单独要求和科三专属内容 |
| [道路交通安全法](https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/bgt/art/2023/art_79dc72ea621f4a9b8adec327abf5d0e1.html)、[实施条例](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/xzfg/119781/index.html)第三十八至四十三、五十一至五十三条等 | 按灯种、控制对象、视角、路口控制条件判断车道准入和通行顺序 | [司法部平台 2026 年 8 月初审消息](https://legalinfo.moj.gov.cn/pub/sfbzhfx/zhfxfzzx/fzzxyw/202608/t20260825_538857.html)只能证明草案进展。冻结前复查公布文本、适用日和新旧题受影响范围 |
| [机动车登记规定](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/gabgz/11186809/index.html)、[记分办法](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/gabgz/11186803/index.html)、[事故处理程序规定](https://jtgl.beijing.gov.cn/jgj/jgxx/flfg/gabgz/123886/index.html) | 登记与变更、记分和处罚程序、财损留证及复核 | 区分所有人、驾驶人和其他当事人，特别核实道路类型、车辆性质、行为后果与例外 |
| [仪表安全提示](https://www.shantou.gov.cn/gaj/zwgk/gzdt/content/post_2271389.html)、[行车习惯](https://jtgl.beijing.gov.cn/jgj/94220/aqcs/127540/index.html) | 车辆状态、观察和出发检查的选题线索 | 对应的科一考点、通用符号与车型差异要补证。不许按某品牌自检时长、维修诊断或单张照片推定法律结论 |

### 先查版本，再画图

| 项目 | 本次核实的实施日 | 编审要求 |
| --- | --- | --- |
| [GB 5768.1—2025 总则](https://openstd.samr.gov.cn/bzgk/std/newGbInfo?hcno=828F680285AA50A4AA8AEC0CE9C6D0D9) | 2025-11-01 | 查适用道路、对象和总则。不能沿用旧图直接推断 |
| [GB 5768.2—2022 标志](https://openstd.samr.gov.cn/bzgk/std/newGbInfo?hcno=15B1FC09EE1AE92F1A9EC97BA3C9E451)与[第 1 号修改单](https://jtst.mot.gov.cn/gb/search/gbDetailed?id=736d5a7bb61c848d9aea5f5282fb3d8f) | 主标准 2022-10-01，修改单 2026-01-01 | 记录具体条、表或图号，以及修改单是否影响候选 |
| [GB 5768.3—2025 标线](https://jtst.mot.gov.cn/gb/search/gbDetailed?id=faf4d4b4e593009af51c04bfdf306296) | 2026-05-01，替代 2009 版 | 依据[市场监管总局说明](https://www.samr.gov.cn/xw/sj/art/2025/art_4d9cbb4359e547d59122b95352d5fd47.html)优先复核边缘线、专用车道线、停靠站和换道线。区分边缘线、同向分界线和对向分隔线 |

题录与解读只用于选版和定位变化。需要以当前条款验证图形的考点，必须先能读到适用条款并记录定位。[JTG D82—2009](https://jtst.mot.gov.cn/hb/search/stdHBDetailed?id=2ed079789331b512f61c5932abfde078)仍列现行，[设置规范](https://xxgk.mot.gov.cn/2020/jigou/glj/202006/P020240611383749761265.pdf)第 2.1.1 条指向现行 GB 5768。发行前回查 T002、T021、T022、T071、T072 和已有道路图，不能据标准年份直接断言旧题错误。

[交警手势资料](https://jtgl.beijing.gov.cn/jgj/jgxx/94246/95332/121629/index.html)可定位八类信号。当前材料不足以逐动作核准左右臂、掌向、视线、面向来车和先后阶段。T013 仅考现场指挥优先。建议暂不纳入手势辨认题，另列待核清单。

### 地方题逐项查证路径

以下只给出可查的选题线索。每题仍需核实当天有效性、上位法、适用对象及与邻近题的差别。地方规则不能当作全国普遍规则，办事网点或发文地点不能证明地域范围。

| 候选 | 可审查的独立条件 | 需要排除的旧题重叠 |
| --- | --- | --- |
| [江苏省条例](https://www.jsrd.gov.cn/qwfb/sjfg/202308/t20230807_1221269.shtml) JS023–026 | 第五十六条跨泊位停放、第五十二条狭路仅一方有让行条件，两题拟用图。第三十一条年龄与身高对应的约束措施、第五十二条夜间交汇对象另作文字候选 | JS015–016 已问方向与时长，JS004 比进入先后，JS007–008 涉及副驾与低龄儿童，JS005 涉及同向跟车。避免把倡导事项写成强制义务 |
| [南京市条例](https://www.jsrd.gov.cn/qwfb/d_sjfg/201901/t20190122_1191491.shtml) NJ009–010 | 第三十八条配合检查、第三十九条第七项照明良好的城市道路用灯 | 区分 T013 指挥优先、JS005 同向跟车、T078 会车距离 |
| [苏州市条例](https://www.jsrd.gov.cn/qwfb/d_sjfg/202208/t20220803_1191634.shtml) SZ009–010 | 第二十六条车窗膜、第三十三条快速路无法移动且妨碍通行时驾驶人的处置。仅采用全市适用条款 | T050 视线遮挡、SZ002 拖曳主体、SZ007 上下客。昆山沿用苏州全市范围，不引入市区限定或虚构 KS 题 |

### 权利与更新

复查[极速数据下载页](https://www.jisuapi.com/pack/driverexam/)显示 2026-11-24，14,219 条合并了不同车型与科目。[接口页面](https://www.jisuapi.com/api/driverexam/)含解析和有时效的图片地址。[用户协议](https://www.jisuapi.com/about/agreement.html)未提供足以证明本项目可以整库公开再分发的材料。不能据此确认南京、昆山可用规模或各题最近核查日期。沿用[题源尽调](../question-bank/sources.md)的授权清单，本次没有联系供应商、下载题库或调用收费服务。

[著作权法](https://wb.flk.npc.gov.cn/flfg/PDF/3d00c03d87cf4863878081a3e1b54638.pdf)第三、五、十、十五、二十四条与[国家标准管理办法](https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/fgs/art/2023/art_49eccc4e3ee4480a970d239500fae513.html)第十条应分别核对。对公开 Git 和三端离线包，不从公开可读推断可复制许可。仅使用经核实的规则事实独立设计题文、解析和几何场景。涉及必须复刻的图样且未能确认许可，或只有宣传图、图库截图、网课素材的候选留在发行范围外。原创绘制也需逐图检查权利。

按[维护规则](../../content/question-bank/README.md)持续跟踪修订和勘误。冻结日按北京时间复查全部旧题与新题，尤其是视频快处服务边界。遇到旧题需要修订、撤回或新增授权渠道时，暂停本次纯新增发行，按影响范围重审。既有六份清单仍保留用于追溯。
