# 科目一题源与授权核查

核查日期为 2026-12-22 至 23 日，范围为中国大陆初次申领 C1/C2、科目一、江苏南京和昆山。项目是公开 GitHub 仓库，Android、iOS、HarmonyOS 需要离线使用。以下为选源尽调，未注册、付费、下载题库、调用取题接口或联系供应商。具体合同和素材仍需逐项审查。

**目前没有找到一套能同时证明覆盖这两个考区、内容及时、逐题带解析、允许三端离线发行并允许公开入库的成品题库。** 能直接推进的是按可核验法规独立编题和讲解。商业源作为另行谈判的扩充渠道。题量、价格和日期均按各页面展示口径记录，未实测接口可用性、答案质量或实际题量。

## 1. 现成产品能用到哪一步

| 候选与证据 | 能核实的内容 | 缺口与处理 |
| --- | --- | --- |
| [极速数据 SQL 数据集](https://www.jisuapi.com/pack/driverexam/) | 页面列价 980 元，2026-11-22 发布，14,219 条含四类车型、科一和科四，样例有解析与条文 | 优先洽谈离线版。要求拆出 C1/C2 科一去重数、江苏清单和图片交付方式。发布日期无法证明内容修订日，标价不代表买断版权或持续更新费用 |
| [极速数据 API](https://www.jisuapi.com/api/driverexam/) | 可按 C1/C2、科目和章节分页，有题目、解析及图片字段。公开变更记录可见 2024-12-18 全国库更新 | 参数未见省市筛选。样例解析仍引用公安部令第 123 号，须按现行规定复核，不能由此推断付费库中的实际答案。图片链接有时效。按[用户协议](https://www.jisuapi.com/about/agreement.html)第 2.1、3.2–3.3 节，不能擅自批量采集或假设取得返回数据的再分发权。SQL 和 API 分开询证 |
| [聚合数据 API 183](https://www.juhe.cn/docs/api/id/183)与[开发文档](https://www.juhe.cn/docs/download/pdf/183) | 支持 c1/c2、科目 1、顺序或随机，含 id、explains、url。PDF 标注 2026-07-16，产品页称黑钻年度同步 | 文档日期和会员宣传不能证明题目更新日。未见考区参数。[通用条款](https://www.juhe.cn/legal)第 2.1(7)、6 节限制结果再分发等用途，特定场景及线下合同需单独确认。其[另一款下载包](https://www.juhe.cn/market/product/id/10017)标注 2021 年，剔除 |
| [羽山数据 LIF012](https://www.yushanshuju.com/product/LIF012) | 宣称有授权查询通道并返回答案和解析 | 要求出示可向本项目转授的权利链、题目版本及江苏样本。数据通道授权无法证明允许打包或再许可 |
| [MXNZP 驾考接口](https://www.mxnzp.com/doc/29) | 提供题目和答案解析接口 | 缺少足够的逐题基准日、两地清单和离线再分发证明，暂不引入 |
| [驾考宝典](https://apps.apple.com/cn/app/id491024740)、[驾校一点通](https://apps.apple.com/cn/app/id620262310)、[元贝驾考](https://hd.mnks.cn/doc/ybjk/laws_other_web.html) | 可用于识别学习需求，亦可作为合作线索 | 消费者会员或网页访问权不等于第三方产品集成授权。不得直接搬用题文、评论解析、图片及视频 |

目前不承诺哪个供应商是“最新全库”。特别注意区分 **商品发布日期、接口文档日期、实质题目修订日、法规生效日期和本项目复核日**。合格供应商应能给出对应版本差异及被改动的题号。

## 2. 公开代码及数据

| 线索 | 公开自述 | 不直接导入的原因 |
| --- | --- | --- |
| [wuyu2006/kemuyi-exam](https://github.com/wuyu2006/kemuyi-exam#readme) | 5,818 题，含 1,747 地方题、31 个省级地区，来源为商业产品 | 未见上游题文、解析及 1,509 张图的再分发许可，省级覆盖无法证明两个城市的有效清单 |
| [LiuMashiro](https://github.com/LiuMashiro/Exam-Question-Bank-for-Chinese-Driving-Test-Subject-1-Subject-4#readme) | 作者称 2026-07-28 有修正，约 4,378 题为科一和科四合计 | 以较早题库为基础，图片来自第三方链接。未能核验两地清单和授权 |
| [doupoa](https://github.com/doupoa/DrivingTestSubjectOne#readme)及其 [MIT 文件](https://github.com/doupoa/DrivingTestSubjectOne/blob/main/LICENSE) | 标注 2022-07-17，来源为第三方，声明学习用途 | 无法据此证明作者有权许可上游题目、讲解和图像。更新时点也不足 |
| [AgentMystia](https://github.com/AgentMystia/driving-test-subject1#readme) | 自述 2,115 道全国题，移除了地方题 | 两地题缺失，原始数据权属未解决 |
| [TonyAlbertWan](https://github.com/TonyAlbertWan/km1-exam-simulator#readme) | 原创演示题，带 [MIT 文件](https://github.com/TonyAlbertWan/km1-exam-simulator/blob/main/LICENSE) | 可参考项目结构，不能证明有足量、新近且覆盖两地的题目和解析 |

[GitHub 许可说明](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository)解释了公开仓库在没有许可证时的默认权利边界。审查数据时还需确认授权者有权处分各项内容。未发现可核实的官方完整公开题库许可。2013 年[交管部门转载的报道](https://jtgl.beijing.gov.cn/jgj/jgxx/94246/mtlj/163023/index.html)仅说明当时的公开情况。[苏州公开的区域科目资料](https://www.suzhou.gov.cn/szsrmzf/wycjsycyzgbl/wycjsycyzg.shtml?para=xxcx)针对出租汽车驾驶员从业资格，不能混入初领 C1/C2。

## 3. 独立编题所用的权威依据

| 层次 | 原始依据 | 编审动作 |
| --- | --- | --- |
| 全国考试蓝图 | [两部委考试大纲，交运发〔2022〕36号](https://xxgk.mot.gov.cn/2020/jigou/ysfws/202203/t20220325_3647756.html)、[GA 1026—2022 现行记录](https://std.samr.gov.cn/hb/search/stdHBDetailedCNF?id=E424B54CA6246DD7E05397BE0A0A5C54)、[正文副本第 4.1、5.1 节](https://anche.cn/Uploads/20230814052913_801355.pdf) | 大纲映射到具体考点，逐题标注题型及唯一主类。按小型汽车适用列复核配额，不能把其他车型或科三安全文明常识混入 |
| 全国规则 | [国家法律法规数据库](https://flk.npc.gov.cn/)、[申领和使用规定修订文本](https://app.mps.gov.cn/gdnps/files/c9904595/9904736.pdf)、[记分管理办法](https://www.beijing.gov.cn/zhengce/zhengcefagui/202204/t20220401_2645851.html)、[公安部规章入口](https://www.mps.gov.cn/) | 对照现行道路交通安全法、实施条例、申领规定、记分管理办法，记录具体条款、生效和失效日期。修订草案只加入观察清单 |
| 标志、标线 | [GB 5768.2—2022 第 1 号修改单](https://jtst.mot.gov.cn/gb/search/gbDetailed?id=736d5a7bb61c848d9aea5f5282fb3d8f)于 2026-01-01 实施。[GB 5768.3—2025](https://std.samr.gov.cn/gb/search/gbDetailed?id=40C4523A3FB81115E06397BE0A0AE2D3)于 2026-05-01 实施，替代 2009 版 | 对受影响的规则、选项、图形、图注和解析联动复核。元数据不能替代条文，图片须有独立使用依据。未核对新旧差异前不发布相关题 |
| 江苏全省 | [江苏省道路交通安全条例](https://www.jsrd.gov.cn/qwfb/sjfg/202308/t20230807_1221269.shtml)第 2、49–52、56 条等 | 编写进出道路、变更车道、停放等情境。同一题在两市复用，题号保持不变 |
| 江苏新增考点 | [南京市公安局](https://gaj.nanjing.gov.cn/jwdt/202508/t20250818_5630048.html)及[苏州市政府](https://www.suzhou.gov.cn/szsrmzf/mszx/202508/55ff37b9ad6545cab7c0d31cd33ea6d6.shtml)公布自 2025-09-01 纳入轻微事故视频快处和现场急救 | 区分新增考点与地方性法规类。涉及急救的具体做法另核实适用的权威专业指南与审校，不能从一条通知推演操作方法 |
| 南京 | [南京市道路交通安全条例](https://www.jsrd.gov.cn/qwfb/d_sjfg/201901/t20190122_1191491.shtml)第 2、39 条等 | 用待转区等场景验证道路条件和信号条件是否写全。编审时需核查后续修订、适用区域及例外 |
| 昆山 | [苏州市道路交通安全条例](https://www.jsrd.gov.cn/qwfb/d_sjfg/202208/t20220803_1191634.shtml)第 2、35 条等、[昆山市政府科目一说明](https://www.ks.gov.cn/kss/rdwd/202607/5e31cc0d548440b7bb35f57deea5c87e.shtml) | 优先核验明确覆盖苏州全市的规定。市区限定条文排除。仅有昆山本地有效来源才标昆山专属。政府问答不能代替具体条文 |

两地公告证明有省级新增考点，未证明南京、昆山各有独立命题库。地方规则适用与实际考试抽题是两个问题。南京和苏州均有待转区相关条文，宜对比触发条件和例外，避免仅替换城市名重复计数。

## 4. 授权与内容新旧的准入清单

依据[《著作权法》](https://www.ncac.gov.cn/xxfb/flfg/flfg_532/202103/t20210309_50530.html)第 5、10、15、24、26、29 条，法规等法定文件、独创表达和有独创性的编排须区分。个人学习的使用场景不能推导出公开发布权。[最高检报道的驾考讲解案例](https://www.spp.gov.cn/spp/dfjcdt/202204/t20220413_553890.shtml)涉及讲解音视频。项目采取以下内容准入规则，不断言每道事实型试题都单独受保护。

1. **逐件来源**。题干及选项、答案依据、解析、图、视频分别登记来源、权利人或创作记录、可用渠道、署名要求与到期时间。公开条文可以用于核对事实，网页排版、标准图样、新闻插画和第三方解释需另查。
2. **渠道分离**。区分个人查询、服务端缓存、终端离线存储、随安装包分发、更新包、公开 Git 和商业使用。仅允许应用内使用的资料留在私有授权环境，公开仓库、Actions、日志与测试快照不得带出。若授权要求召回且旧安装包无法召回，禁止放入永久离线包。
3. **供应商须交付的证据**。权利来源及转授范围、合同期限与终止措施、三端可用性、两市适用清单、按车型去重题量、缺图率与解析率、稳定 ID、每题复核日、最近两版增删改明细、纠错时限及年度成本。询证和采购均需另行授权。
4. **验新版**。要求以江苏 2025-09 新考点、2026 年标志和标线变更为样本，展示生效前后文案、媒体、答案依据和版本差异。再分层抽查至少 30 道授权样本，覆盖两车型、两考区、判断与单选、图题、处罚记分。一个错误答案、关键冲突或授权缺口即暂停该批次，修正后重检。小样本通过不代替全量审核。
5. **可追溯结论**。每次复核输出通过、隔离或退役以及原因。长期不可撤回的内容只接纳权利范围匹配的材料。没有授权文件时保持待核，不能把“已购买”“开放 API”“仅学习”当作可公开分发结论。
