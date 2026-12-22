package com.jimmyyuyao.drivinglicensecn.domain

/** 每次新建首页，从未选择考试地的状态开始。 */
data class StudyState(val region: ExamRegion? = null, val night: Boolean = false) {
    val title = "科目一"
    val license = "C1/C2 初次申领"
    val regionPrompt = "你在哪里考试？"
    val scopeText = ContentScope.entries
        .filter { it.appliesTo(region) }
        .joinToString("、") { it.label }
    val bankStatus = "题库尚未接入"
    val cover = if (night) "assets://home/jiangsu-night.png" else "assets://home/jiangsu.png"

    fun select(region: ExamRegion): StudyState = copy(region = region)
    fun withAppearance(night: Boolean): StudyState = copy(night = night)
}
