# 科目一备考调研

适用于初次申领 C1/C2 的考生，首批考试地为江苏南京、江苏昆山。记录日期为 2026-12-22。启用题库和发布新版本前，需按当时有效的规范重新核查。

## 哪些规则会影响实现

| 项目 | 调研结论 | 设计影响 |
| --- | --- | --- |
| 考试 | 汽车科目一随机抽取 100 题，45 分钟，满分 100 分，90 分及以上合格 | 题量、时长、及格线随考试规则版本保存。练习记录与模拟成绩分开 |
| 题型 | 判断 40%，单项选择 60% | 不混入科目三安全文明驾驶常识的多选题 |
| 内容 | 证件和车辆管理、通行、违法处罚、事故处理、机动车基础、地方性法规依次为 20%、25%、25%、10%、10%、10% | 题型与内容是两套同时满足的配额。100 题中含 10 道地方性法规题 |
| 题材 | 有文字、图片和视频场景 | 媒体引用和使用许可需单独核验。纯文字样例不能证明题库覆盖 |

依据为[公安部标准条目 GA 1026—2022](https://ywtb.mps.gov.cn/gabzh/portal/stdDetail/309760)及[标准正文副本](https://anche.cn/Uploads/20230814052913_801355.pdf)第 4.1.2.1 节表 1 的小型汽车等车型列、第 4.1.3.1、4.1.4.1 和 5.1 节。[苏州市政府考试提示](https://www.suzhou.gov.cn/szsrmzf/mszx/202606/0775c0a0e68d477f87cad2fcfa941b54.shtml)和[交警对申领规定第三十八条的说明](https://szjj.sz.gov.cn/ZDYW/BHZ/BHZ_CJWT/content/post_12361958.html)可交叉核对题量、时长和分数。增驾、满分学习、摩托车考试另行处理。

## 地方题从哪里来

- [江苏省道路交通安全条例](https://www.jsrd.gov.cn/qwfb/sjfg/202308/t20230807_1221269.shtml)第二条说明省内适用范围，可据此编写江苏题并标明具体条文。
- [南京市公安局](https://gaj.nanjing.gov.cn/jwdt/202508/t20250818_5630048.html)和[苏州市政府](https://www.suzhou.gov.cn/szsrmzf/mszx/202508/55ff37b9ad6545cab7c0d31cd33ea6d6.shtml)均公告江苏自 2025 年 9 月起增加轻微事故视频快处、现场急救相关考点。公告能证明考点更新，不能证明这些题都计入地方性法规配额。
- 两地先共用全国和江苏内容。未查到能证明南京和昆山分别使用独立题库的资料。具体规定须核对适用范围，保留南京、苏州、昆山标签，昆山只继承明确适用于苏州全市的内容。切换考试地时保留历史，重新计算当前可用题目。
- 可根据[交通运输部与公安部考试大纲](https://xxgk.mot.gov.cn/jigou/ysfws/202203/P020220325521037894767.pdf#page=21)建考点索引。未取得可供本项目再分发的完整官方题库。题干、解析、图片、视频优先原创或逐项取得许可，分开记录规则出处与素材授权。参见[著作权法第五、十五条](https://ipc.court.gov.cn/zh-cn/news/view-6244.html)和[驾考讲解内容案例](https://www.spp.gov.cn/spp/dfjcdt/202204/t20220413_553890.shtml)。

## 学习流程观察

[驾考宝典](https://apps.apple.com/cn/app/id491024740)将模拟考试、易混知识对比和考点解析组合使用。[驾校一点通](https://apps.apple.com/cn/app/id620262310)区分全国及地方题库。[元贝驾考](https://apps.apple.com/cn/app/id1407674824)提供错题强化和速记卡。商店介绍可用来发现需求，无法验证题目覆盖率或学习效果。

对本项目最有用的问题是，学员能否从一次错误找到具体规则、重新练习，并在更新题库后继续复习。详见[需求讨论](brainstorm.md)。

## 工程条件

- [Kuikly 接入指南](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/QuickStart/common.md)要求共享层及各端渲染器对齐 Kuikly 版本。参考[源码构建说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/README-zh_CN.md)，Android 使用 JDK 17，iOS 需要 macOS、Xcode 与 CocoaPods，鸿蒙需单独核查 Kotlin/Native 工具链、DevEco 与 SDK 版本。
- 本机为 Windows，已找到 JDK 17、Android SDK 34、Gradle 和 Kotlin 缓存。未发现可直接调用的 DevEco 工具链。缓存仅是选型参考，成功构建和设备启动需要分别记录。
- [Android Gradle 插件 8.7 兼容表](https://developer.android.com/build/releases/past-releases/agp-8-7-0-release-notes)和[Kotlin 多平台兼容表](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html)支持将 JDK 17、Gradle 8.9、AGP 8.7.2 与 Kotlin 2.1.21 作为 Android 验证组合。鸿蒙单独构建。引入框架时保留[Kuikly 许可说明](https://github.com/Tencent-TDS/KuiklyUI/blob/main/LICENSE)。
- [OpenSpec 工作流](https://github.com/Fission-AI/OpenSpec/blob/main/docs/workflows.md)提供提案、规格、设计、任务及归档。仓库另按用户要求在实施前执行计划自审和人工审核。CLI 结构校验仅检查文档。
