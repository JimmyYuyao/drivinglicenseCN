# 考试地与内容适用范围

首页面向 C1/C2 初次申领的科目一学员。新建首页时会提示“你在哪里考试？”。点击南京或昆山后，页面立即更新当前选择和适用范围。再次点击同一地点会保留选择。切换地点无需定位或联网，选择仅在当前页面会话内有效，重新创建页面后需重新选择。

下表说明如何筛选已标明适用范围的内容。表中的“是”仅表示范围匹配，不代表已有对应题目或当地使用独立题库。当前仅接收科目一初次申领、同时适用于 C1 和 C2、有效且通过复核的学习题。全国共用题不按车型重复计数。

| 内容标明的范围 | 未选择考试地 | 选择南京 | 选择昆山 |
| --- | --- | --- | --- |
| 全国 | 是 | 是 | 是 |
| 江苏全省 | 否 | 是 | 是 |
| 南京 | 否 | 是 | 否 |
| 苏州全市 | 否 | 否 | 是 |
| 昆山 | 否 | 否 | 是 |
| 未知或无法识别 | 否 | 否 | 否 |

例如，从南京切换到昆山后，全国和江苏全省的内容继续适用，南京内容退出，昆山和明确覆盖苏州全市的内容加入。仅适用于苏州市区的内容不能标成“苏州全市”。如果只知道发布单位在苏州，无法确认文件的适用范围，按未知处理。

相关资料见[考区调研](research.md#地方题从哪里来)。[共享规则](../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/Regions.kt)决定匹配结果，[首页状态](../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/StudyState.kt)据此生成文案。调整范围时应同步更新本表、[18 项匹配测试](../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/RegionsTest.kt)及[会话测试](../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/StudyStateTest.kt)。

## 按范围查看学习题

当前版本的可用数按北京时间和本地资源实际状态重算。首页可查看适用范围、版本及核查基准日。点击有题的范围进入分页目录，再点题目查看详情。展开解析后可查到正确理由、逐项误区、规则出处和复核日。浏览不计分。考查地区与规则效力分别标记，地方考点不自动算作地方性法规。切换地区、恢复会话或跨日时不符合条件的详情应关闭，夜间模式变化保留原题及展开状态。详见[题库测试](../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/BankTest.kt)和[题库维护说明](../content/question-bank/README.md)。
