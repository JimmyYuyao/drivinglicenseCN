package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.*

/** 每次新建首页，从未选择考试地的状态开始。 */
data class StudyState(
    val region: ExamRegion? = null,
    val night: Boolean = false,
    private val bank: BankIndex = BankIndex.absent,
    private val day: String = "1970-01-01",
    private val missing: Set<String> = emptySet(),
    val directory: Boolean = false,
    val choosingCity: Boolean = false,
    val group: ContentScope? = null,
    val category: String? = null,
    val page: Int = 0,
    val selected: BankRef? = null,
    val expanded: Boolean = false,
    val enlarged: Boolean = false,
    val search: BankSearch? = null,
) {
    val title = "科目一"
    val license = "C1/C2 初次申领"
    val regionPrompt = "你在哪里考试？"
    val scopeText = ContentScope.entries
        .filter { it.appliesTo(region) }
        .joinToString("、") { it.label }
    val snapshot = bank.query(day, region, missing)
    val bankStatus = when (snapshot.status) {
        BankStatus.MISSING -> "题库尚未接入"
        BankStatus.UNAVAILABLE -> "题库不可用，请更新应用"
        BankStatus.EMPTY -> "当前范围暂无有效题目"
        BankStatus.AVAILABLE -> "可看 ${snapshot.items.size} 道学习题"
    }
    private val scoped = snapshot.groups[group].orEmpty()
    val categories = if (group == ContentScope.NATIONAL)
        listOf("管理", "通行", "处罚", "事故", "基础").filter { name -> scoped.any { it.category == name } }
    else emptyList()
    val searching get() = search != null
    val bankLanding get() = directory && !choosingCity && group == null && selected == null
    val groupItems = search?.items ?: if (category == null) scoped else scoped.filter { it.category == category }
    val pages = (groupItems.size + PAGE_SIZE - 1) / PAGE_SIZE
    val visibleItems = groupItems.drop(page * PAGE_SIZE).take(PAGE_SIZE)
    val detail = selected?.let(snapshot::find)?.takeIf { if (searching) it in groupItems else it.scope == group }
    val canGoBack get() = group != null || directory || choosingCity
    val cover = if (night) "assets://home/jiangsu-night.png" else "assets://home/jiangsu.png"

    fun snapshotFor(region: ExamRegion?) = snapshotOn(day, region)

    // A background test can expire before the day on which the app becomes visible again.
    fun snapshotOn(day: String, region: ExamRegion?) =
        if (day == this.day && region == this.region) snapshot else bank.query(day, region, missing)

    fun select(region: ExamRegion?): StudyState =
        if (region == this.region) copy(choosingCity = false) else home().copy(region = region, choosingCity = false)

    fun dashboard(directory: Boolean) = home().copy(directory = directory, choosingCity = false)

    fun chooseCity() = if (group == null && selected == null) copy(choosingCity = true) else this

    fun withAppearance(night: Boolean): StudyState = if (this.night == night) this else copy(night = night)

    fun openGroup(scope: ContentScope): StudyState =
        if (!searching && scope in snapshot.groups) home().copy(group = scope) else this

    fun findQuestions(input: String): StudyState {
        if (!directory || choosingCity || group != null || selected != null || input == search?.input) return this
        val result = BankSearch.query(snapshot, input)
        return if (result == null) clearSearch() else copy(search = result, page = 0)
    }

    fun clearSearch() = if (searching) home() else this

    fun goTo(index: Int): StudyState =
        if (index in 0 until pages && detail == null) copy(page = index) else this

    fun filter(name: String?): StudyState =
        if (!searching && detail == null && (name == null || name in categories)) copy(page = 0, category = name) else this

    fun open(ref: BankRef): StudyState =
        if (!choosingCity && selected == null && visibleItems.any { it.ref(snapshot.version) == ref })
            copy(selected = ref, expanded = false, enlarged = false)
        else this

    fun toggleAnswer(): StudyState =
        if (detail == null) this else copy(expanded = !expanded)

    fun showImage(): StudyState =
        if (detail?.media == null) this else copy(enlarged = true)

    fun back(): StudyState = when {
        choosingCity -> copy(choosingCity = false)
        enlarged -> copy(enlarged = false)
        selected != null -> closeDetail()
        group != null || searching -> home()
        else -> dashboard(false)
    }

    fun refresh(today: String): StudyState = if (day == today) this else copy(day = today).normalize()

    fun imageFailed(media: String): StudyState =
        if (snapshot.items.any { it.media == media }) copy(missing = missing + media).normalize() else this

    private fun closeDetail() = copy(selected = null, expanded = false, enlarged = false)
    private fun home() = closeDetail().copy(group = null, category = null, page = 0, search = null)

    private fun normalize(): StudyState {
        if (search != null) {
            val updated = copy(search = BankSearch.query(snapshot, search.input))
            val item = updated.detail
            return if (item == null) updated.closeDetail().copy(page = page.coerceAtMost((updated.pages - 1).coerceAtLeast(0)))
            else updated.copy(page = updated.groupItems.indexOf(item) / PAGE_SIZE)
        }
        if (group == null) return this
        if (scoped.isEmpty()) return home()
        if (groupItems.isEmpty()) return closeDetail().filter(null)
        if (detail == null) return closeDetail().copy(page = page.coerceAtMost(pages - 1))
        return copy(page = groupItems.indexOf(detail) / PAGE_SIZE)
    }

    companion object {
        const val PAGE_SIZE = 8
    }
}
