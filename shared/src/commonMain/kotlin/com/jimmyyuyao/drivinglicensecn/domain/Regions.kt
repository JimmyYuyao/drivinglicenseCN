package com.jimmyyuyao.drivinglicensecn.domain

enum class ExamRegion(val label: String) {
    NANJING("南京"),
    KUNSHAN("昆山"),
}

enum class ContentScope(val label: String) {
    NATIONAL("全国"),
    JIANGSU("江苏全省"),
    NANJING("南京"),
    SUZHOU_CITYWIDE("苏州全市"),
    KUNSHAN("昆山"),
    UNKNOWN("未知");

    /** null 表示学员尚未选择考试地。苏州市区限定内容不能标为 SUZHOU_CITYWIDE。 */
    fun appliesTo(region: ExamRegion?): Boolean = when (this) {
        NATIONAL -> true
        JIANGSU -> region == ExamRegion.NANJING || region == ExamRegion.KUNSHAN
        NANJING -> region == ExamRegion.NANJING
        SUZHOU_CITYWIDE, KUNSHAN -> region == ExamRegion.KUNSHAN
        UNKNOWN -> false
    }
}
