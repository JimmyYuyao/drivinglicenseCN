package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankItem
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankStatus
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

private typealias Container = ViewContainer<*, *>

/** The list and its active detail have separate return positions, never shared across scopes. */
internal class BankOffsets {
    var listY = 0f
    var detailY = 0f
    var landingY = 0f
    var landingGeneration = 0L

    fun navigate(old: StudyState, next: StudyState): Boolean {
        if (old.directory != next.directory || old.region != next.region ||
            old.search?.input != next.search?.input || (old.searching && old.page != next.page)) landingY = 0f
        val newList = old.region != next.region || old.group != next.group ||
            old.category != next.category || old.page != next.page || old.search?.input != next.search?.input
        if (newList) listY = 0f
        if (newList || old.selected != next.selected) detailY = 0f
        return newList || old.selected != next.selected || old.enlarged != next.enlarged
    }
}

private val ContentScope.displayName: String
    get() = if (this == ContentScope.SUZHOU_CITYWIDE) "苏州全市（含昆山）" else label

internal fun Container.caption(page: StudyHomePage, value: String, gap: Float = 0f) {
    Text {
        attr {
            text(value)
            accessibility(value)
            fontSize(14f)
            lineHeight(21f)
            marginTop(gap)
            color(page.colors.muted)
        }
    }
}

internal fun Container.divider(page: StudyHomePage) {
    View { attr { height(1f); backgroundColor(page.colors.edge) } }
}

private fun Container.message(page: StudyHomePage) {
    val missing = page.state.snapshot.missingCount
    if (missing > 0) caption(page, "有 $missing 道题的图片无法显示，已暂时移除。请更新应用。", 10f)
}

internal fun Container.bankDirectory(page: StudyHomePage, current: () -> Boolean = { page.onBankLanding && !page.state.searching }) {
    vbind({ page.state.snapshot to page.state.region }) {
        val state = page.state
        val snapshot = state.snapshot
        View {
            attr { marginTop(16f); marginBottom(14f) }
            Text {
                attr {
                    val label = if (snapshot.status == BankStatus.AVAILABLE) "按范围浏览" else state.bankStatus
                    text(label)
                    accessibility(label)
                    fontSize(20f)
                    fontWeightBold()
                    color(page.colors.ink)
                }
            }
            if (snapshot.status == BankStatus.AVAILABLE) {
                val hint = if (state.region == null) "选择考试地后可查看地方题。" else "查阅不计入练习。"
                caption(page, "非官方学习题。$hint", 5f)
                View { attr { height(12f) } }
                ContentScope.entries.forEach { scope ->
                    val count = snapshot.groups[scope]?.size ?: return@forEach
                    divider(page)
                    View {
                        attr {
                            minHeight(56f)
                            flexDirectionRow()
                            alignItemsCenter()
                            accessibilityRole(AccessibilityRole.BUTTON)
                            accessibility("查看${scope.displayName}学习题，共 $count 题")
                        }
                        event { click { if (current()) page.update { openGroup(scope) } } }
                        View {
                            attr {
                                size(11f, 11f)
                                borderRadius(6f)
                                border(Border(2.5f, BorderStyle.SOLID, page.colors.rim))
                            }
                        }
                        Text {
                            attr {
                                flex(1f)
                                marginLeft(12f)
                                text(scope.displayName)
                                color(page.colors.ink)
                                fontWeightSemiBold()
                                fontSize(17f)
                            }
                        }
                        Text { attr { text("$count 题"); color(page.colors.muted); fontSize(16f) } }
                        Text { attr { text("›"); marginLeft(14f); fontSize(25f); color(page.colors.rim) } }
                    }
                }
                divider(page)
            } else {
                caption(page, "适用范围　" + state.scopeText, 8f)
            }
            message(page)
            if (snapshot.version.isNotEmpty()) {
                caption(page, "题库 ${snapshot.version}　核查于 ${snapshot.asOf}", 14f)
                if (snapshot.status == BankStatus.AVAILABLE) {
                    caption(page, "本版仅覆盖部分考点，暂缺现场急救题。", 4f)
                }
            }
        }
    }
}

internal fun Container.bankScreen(page: StudyHomePage, width: Float, inset: Float) {
    val state = page.state
    val item = state.detail
    val scope = state.group ?: item?.scope ?: return
    // Even a render of the same page (for example, a resize) owns a fresh set of callbacks.
    val epoch = ++page.bankImageEpoch
    val back = when {
        state.enlarged -> "返回题目"
        state.searching -> "返回搜索"
        item != null -> "返回目录"
        state.directory -> "返回题库"
        else -> "返回首页"
    }
    View {
        attr { backgroundColor(page.colors.sky); alignItemsCenter() }
        View {
            attr {
                width(width)
                paddingLeft(inset)
                paddingRight(inset)
                flexDirectionRow()
                alignItemsCenter()
                justifyContentSpaceBetween()
            }
            View {
                attr {
                    height(54f)
                    paddingRight(16f)
                    flexDirectionRow()
                    alignItemsCenter()
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility(back)
                }
                event { click { if (epoch == page.bankImageEpoch) page.update { back() } } }
                Text { attr { text("‹"); fontSize(29f); color(page.colors.ink) } }
                Text {
                    attr { text(back); fontSize(16f); fontWeightMedium(); marginLeft(8f); color(page.colors.ink) }
                }
            }
            Text {
                attr {
                    text(if (item == null) "学习题" else "题号 " + item.id)
                    color(page.colors.ink)
                    fontSize(15f)
                    fontWeightMedium()
                }
            }
        }
    }
    if (state.enlarged && item?.media != null) {
        enlargedFigure(page, item, width, epoch)
        return
    }
    Scroller {
        attr { flex(1f) }
        val list = this
        val positions = page.bankOffsets
        val saved = if (item == null) positions.listY else positions.detailY
        var restore = saved > 0f
        event {
            scroll {
                if (epoch == page.bankImageEpoch && !restore) {
                    val y = it.offsetY.coerceAtLeast(0f)
                    if (item == null) positions.listY = y else positions.detailY = y
                }
            }
            if (restore) contentSizeChanged { _, height ->
                // The first layout of a picture detail contains only its placeholder.
                if (restore && (item?.media == null || page.loaded == epoch)) {
                    setTimeout(16) {
                        if (restore && epoch == page.bankImageEpoch) {
                            restore = false
                            list.setContentOffset(0f, minOf(saved, (height - list.frame.height).coerceAtLeast(0f)), false)
                        }
                    }
                }
            }
        }
        View {
            attr { width(width); alignSelfCenter(); padding(inset); paddingBottom(40f) }
            if (item != null) detail(page, item, width - inset * 2, epoch)
            else vbind({ page.state.groupItems to page.state.snapshot.missingCount }) {
                catalog(page, scope, width - inset * 2)
            }
        }
    }
}

private fun Container.catalog(page: StudyHomePage, scope: ContentScope, contentWidth: Float) {
    val state = page.state
    Text {
        attr {
            text(if (scope == ContentScope.SUZHOU_CITYWIDE) scope.displayName else scope.displayName + "学习题")
            color(page.colors.ink)
            fontWeightBold()
            fontSize(25f)
        }
    }
    caption(page, "共 ${state.groupItems.size} 题，第 ${state.page + 1} / ${state.pages} 页", 5f)
    if (state.categories.size > 1) {
        val filters = listOf<String?>(null) + state.categories
        val columns = if (contentWidth >= 48f * filters.size) filters.size else (filters.size + 1) / 2
        for (row in filters.chunked(columns)) View {
            attr { flexDirectionRow(); marginTop(12f) }
            row.forEach { name ->
                val active = name == state.category
                val label = name ?: "全部"
                View {
                    attr {
                        flex(1f)
                        height(48f)
                        allCenter()
                        accessibilityRole(AccessibilityRole.BUTTON)
                        accessibility(label + if (active) "，已选中" else "，筛选学习题")
                    }
                    event { click { page.update { filter(name) } } }
                    Text {
                        attr {
                            text(label)
                            color(if (active) page.colors.rim else page.colors.muted)
                            fontSize(15f)
                            if (active) fontWeightBold()
                        }
                    }
                    if (active) View {
                        attr {
                            absolutePosition(bottom = 0f)
                            size(26f, 3f)
                            borderRadius(2f)
                            backgroundColor(page.colors.rim)
                        }
                    }
                }
            }
        }
    }
    message(page)
    View { attr { height(14f) } }
    state.visibleItems.forEachIndexed { index, item ->
        val ref = item.ref(state.snapshot.version)
        val number = state.page * StudyState.PAGE_SIZE + index + 1
        val label = listOfNotNull(item.id, item.kind, if (item.media != null) "有图" else null, item.topic)
            .filter(String::isNotBlank).joinToString("　")
        divider(page)
        View {
            attr {
                flexDirectionRow()
                alignItemsCenter()
                paddingTop(15f)
                paddingBottom(16f)
                accessibilityRole(AccessibilityRole.BUTTON)
                accessibility("第 $number 题，$label，${item.stem}")
            }
            event { click { page.update { open(ref) } } }
            View {
                attr { flex(1f) }
                Text {
                    attr {
                        text(label)
                        fontSize(14f)
                        lines(1)
                        fontWeightMedium()
                        color(page.colors.rim)
                    }
                }
                Text {
                    attr {
                        marginTop(6f)
                        text(item.stem)
                        fontSize(17f)
                        lineHeight(25f)
                        lines(2)
                        color(page.colors.ink)
                    }
                }
            }
            Text { attr { text("›"); fontSize(24f); marginLeft(13f); color(page.colors.muted) } }
        }
    }
    divider(page)
    if (state.pages > 1) {
        View {
            attr { flexDirectionRow(); justifyContentSpaceBetween(); alignItemsCenter(); marginTop(20f) }
            pageButton(page, "上一页", state.page - 1)
            caption(page, "${state.page + 1} / ${state.pages}")
            pageButton(page, "下一页", state.page + 1)
        }
    }
}

internal fun Container.pageButton(page: StudyHomePage, label: String, index: Int, current: (() -> Boolean)? = null) {
    val epoch = page.bankImageEpoch
    if (index !in 0 until page.state.pages) {
        View { attr { width(85f) } }
        return
    }
    View {
        attr {
            size(85f, 48f)
            borderRadius(12f)
            backgroundColor(page.colors.tile)
            allCenter()
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(label)
        }
        event { click { if (current?.invoke() ?: (epoch == page.bankImageEpoch)) page.update { goTo(index) } } }
        Text { attr { text(label); fontSize(16f); fontWeightMedium(); color(page.colors.rim) } }
    }
}

private fun Container.detail(page: StudyHomePage, item: BankItem, contentWidth: Float, epoch: Long) {
    caption(page, "${item.scope.displayName}　${item.kind}　${item.category}")
    if (item.media != null) {
        View {
            attr {
                marginTop(14f)
                backgroundColor(Color.WHITE)
                borderRadius(12f)
                accessibilityRole(AccessibilityRole.BUTTON)
                accessibility("查看大图，" + item.alt.orEmpty())
            }
            event { click { if (epoch == page.bankImageEpoch && page.loaded == epoch) page.update { showImage() } } }
            figure(page, item, contentWidth, contentWidth * 0.64f, epoch)
        }
        vif({ page.loaded != epoch }) { caption(page, "正在加载题图…", 5f) }
        vif({ page.loaded == epoch }) { caption(page, "轻触图片查看大图", 5f) }
    }
    vif({ item.media == null || page.loaded == epoch }) {
        Text {
            attr {
                text(item.stem)
                accessibility(item.stem)
                marginTop(16f)
                fontSize(21f)
                lineHeight(32f)
                fontWeightBold()
                color(page.colors.ink)
            }
        }
        View { attr { height(16f) } }
        item.options.forEach { option ->
            divider(page)
            View {
                attr { flexDirectionRow(); paddingTop(14f); paddingBottom(14f) }
                Text {
                    attr {
                        text(option.id.uppercase())
                        width(30f)
                        fontSize(17f)
                        fontWeightBold()
                        lineHeight(25f)
                        color(page.colors.muted)
                    }
                }
                Text {
                    attr {
                        flex(1f)
                        text(option.text)
                        accessibility(option.text)
                        fontSize(17f)
                        lineHeight(25f)
                        color(page.colors.ink)
                    }
                }
            }
        }
        divider(page)
        View {
            attr {
                height(52f)
                marginTop(22f)
                borderRadius(14f)
                backgroundColor(if (page.state.expanded) page.colors.tile else page.colors.accent)
                allCenter()
                accessibilityRole(AccessibilityRole.BUTTON)
                accessibility(if (page.state.expanded) "收起解析" else "查看解析")
            }
            event { click { if (epoch == page.bankImageEpoch) page.update { toggleAnswer() } } }
            Text {
                attr {
                    text(if (page.state.expanded) "收起解析" else "查看解析")
                    fontWeightSemiBold()
                    fontSize(17f)
                    color(if (page.state.expanded) page.colors.rim else page.colors.onAccent)
                }
            }
        }
        vif({ page.state.expanded }) { explanation(page, item) }
    }
}

private fun Container.explanation(page: StudyHomePage, item: BankItem) {
    View {
        attr {
            marginTop(16f)
            backgroundColor(page.colors.answerPaper)
            borderRadius(14f)
            padding(16f)
        }
        Text {
            attr {
                val result = "答案 ${item.correct.uppercase()}　${item.answer.text}"
                text(result)
                accessibility(result)
                fontSize(18f)
                fontWeightBold()
                lineHeight(27f)
                color(page.colors.success)
            }
        }
        paragraph(page, item.reason)
    }
    Text {
        attr { text("其他选项错在哪？"); fontWeightBold(); fontSize(18f); marginTop(24f); color(page.colors.ink) }
    }
    item.options.filterNot { it.id == item.correct }.forEach { option ->
        paragraph(page, option.mistake.orEmpty(), option.id.uppercase())
    }
    View { attr { height(22f) } }
    divider(page)
    referenceInfo(page, item)
}

internal fun Container.referenceInfo(page: StudyHomePage, item: BankItem) {
    caption(page, "考点　" + item.topic, 16f)
    caption(page, "考查范围　" + item.scope.label, 4f)
    item.jurisdiction?.let { caption(page, "规则适用　$it", 4f) }
    caption(page, "依据　" + item.reference, 4f)
    caption(page, "复核于 ${item.reviewed}　修订 ${item.revision}", 4f)
}

internal fun Container.paragraph(page: StudyHomePage, value: String, option: String? = null) {
    View {
        attr { marginTop(10f); flexDirectionRow() }
        if (option != null) {
            Text {
                attr {
                    text(option)
                    width(30f)
                    fontWeightBold()
                    fontSize(16f)
                    lineHeight(26f)
                    color(page.colors.muted)
                }
            }
        }
        Text {
            attr {
                flex(1f)
                text(value)
                accessibility(if (option == null) value else "$option　$value")
                fontSize(16f)
                lineHeight(26f)
                color(page.colors.ink)
            }
        }
    }
}

private fun Container.figure(page: StudyHomePage, item: BankItem, w: Float, h: Float, epoch: Long) {
    val media = item.media ?: return
    val ref = item.ref(page.state.snapshot.version)
    val zoom = page.state.enlarged
    fun current() = page.bankImageEpoch == epoch && page.state.enlarged == zoom &&
        page.state.selected == ref && page.state.detail?.media == media
    Image {
        attr {
            size(w, h)
            src(media)
            accessibility(item.alt.orEmpty())
            resizeContain()
        }
        event {
            loadSuccess { if (current()) page.loaded = epoch }
            loadFailure { if (current()) page.update { imageFailed(media) } }
        }
    }
}

private fun Container.enlargedFigure(page: StudyHomePage, item: BankItem, width: Float, epoch: Long) {
    val zoomWidth = width * 2f
    Scroller {
        attr { flex(1f) }
        View {
            attr { padding(20f) }
            caption(page, "左右滑动查看题图")
        }
        Scroller {
            attr { flexDirectionRow(); height(zoomWidth * 0.7f); backgroundColor(Color.WHITE) }
            figure(page, item, zoomWidth, zoomWidth * 0.7f, epoch)
        }
        View {
            attr { padding(20f) }
            caption(page, item.alt.orEmpty())
        }
    }
}
