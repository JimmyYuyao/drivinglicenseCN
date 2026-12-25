package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankItem
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

private typealias Change = ReviewSession.(ReviewCatalog) -> ReviewSession

/** A directory survives card, picker and detail visits. A filter, tab or page change starts at the top. */
internal class ReviewOffsets {
    var directoryId = -1L
    var y = 0f
}

private fun Panel.button(
    p: StudyHomePage, label: String, primary: Boolean = false, enabled: Boolean = true,
    pill: Boolean = false, perform: Change,
) {
    val token = p.review.epoch
    View {
        attr {
            minHeight(if (pill) 48f else 52f); borderRadius(if (pill) 26f else 14f); allCenter()
            backgroundColor(if (enabled && primary) p.colors.accent else p.colors.tile)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(label + if (enabled) "" else "，暂不可用")
        }
        event { click { if (enabled) p.reviewAction(token, perform) } }
        Text {
            attr {
                text(label + if (pill) "  →" else ""); fontSize(if (pill) 15f else 16f); fontWeightSemiBold()
                color(when {
                    !enabled -> p.colors.muted
                    primary -> p.colors.onAccent
                    else -> p.colors.ink
                })
            }
        }
    }
}

private fun Panel.pair(first: Panel.() -> Unit, second: Panel.() -> Unit) {
    View {
        attr { flexDirectionRow(); marginTop(12f) }
        View { attr { flex(1f) }; first() }
        View { attr { flex(1f); marginLeft(10f) }; second() }
    }
}

private fun Panel.link(
    p: StudyHomePage, title: String, note: String, subtitle: String? = null, perform: Change,
) {
    val token = p.review.epoch
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); minHeight(52f); paddingTop(12f); paddingBottom(12f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(listOfNotNull(title, subtitle, note).joinToString("，"))
        }
        event { click { p.reviewAction(token, perform) } }
        View {
            attr { flex(1f); marginRight(10f) }
            Text { attr { text(title); fontSize(16f); lineHeight(23f); color(p.colors.ink); fontWeightSemiBold() } }
            if (subtitle != null) caption(p, subtitle, 3f)
        }
        Text { attr { text(note); color(p.colors.rim); fontSize(15f); fontWeightMedium() } }
        Text { attr { text("›"); color(p.colors.rim); fontSize(24f); marginLeft(10f) } }
    }
    divider(p)
}

private fun Panel.header(p: StudyHomePage, v: ReviewSession, w: Float, inset: Float, count: String) {
    val showDirectory = v.source == CardSource.Images && v.figures == null && !v.zoom
    val title = when {
        v.figures?.choosing == true -> "选择页码"
        v.figures != null -> "图卡目录"
        v.zoom -> "查看题图"
        v.picker == ReviewPicker.RANGE -> "选择范围"
        v.picker == ReviewPicker.ORIGIN -> "错题来源"
        v.picker == ReviewPicker.RULES -> "归集规则"
        v.page == ReviewPage.DETAIL -> "错题解析"
        v.page == ReviewPage.BOOK -> "错题本"
        v.source == CardSource.Images -> "看图速记"
        else -> "背诵卡"
    }
    val backTitle = when {
        v.figures?.choosing == true -> "返回图卡目录"
        v.figures != null -> "返回原图卡"
        v.zoom -> "返回题目"
        v.picker != null -> "收起$title"
        v.page == ReviewPage.DETAIL -> "返回错题本"
        v.page == ReviewPage.CARD && v.fromBook -> "返回错题"
        v.page == ReviewPage.CARD && !v.direct -> "返回背诵"
        else -> "返回首页"
    }
    View {
        attr {
            width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); flexDirectionRow()
            alignItemsCenter(); justifyContentSpaceBetween(); minHeight(62f)
        }
        View {
            attr {
                width(76f); height(48f); flexDirectionRow(); alignItemsCenter()
                accessibilityRole(AccessibilityRole.BUTTON); accessibility(backTitle)
            }
            event { click { p.reviewAction(v.epoch) { back() } } }
            Text { attr { text("‹"); color(p.colors.ink); fontSize(32f) } }
        }
        heading(p, title, if (w < 360f) 18f else 19f)
        val right = when {
            showDirectory -> "目录"
            v.figures != null -> p.state.region?.label ?: "仅全国"
            v.picker != null || v.zoom -> ""
            v.page == ReviewPage.BOOK -> "归集规则"
            v.page == ReviewPage.DETAIL -> "背这题"
            else -> count
        }
        val actionable = showDirectory || !v.zoom && v.picker == null && v.fromBook && v.page != ReviewPage.CARD
        View {
            attr {
                width(76f); height(48f); flexDirectionRow(); justifyContentFlexEnd(); alignItemsCenter()
                if (actionable) {
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility(if (showDirectory) "图卡目录，当前 $count" else right)
                }
            }
            if (actionable) event {
                click {
                    p.reviewAction(v.epoch) {
                        when {
                            showDirectory -> browseImages(it)
                            detail != null -> begin(it)
                            else -> choose(ReviewPicker.RULES)
                        }
                    }
                }
            }
            Text {
                attr {
                    text(right); fontSize(if (showDirectory) 16f else 14f); fontWeightSemiBold()
                    color(if (actionable) p.colors.rim else p.colors.muted)
                }
            }
        }
    }
}

internal fun Panel.reviewScreen(p: StudyHomePage, w: Float, inset: Float) {
    val v = p.review
    val c = p.catalog
    val deck = if (v.page == ReviewPage.CARD) c.deck(v) else emptyList()
    val at = deck.indexOfFirst { it.ref(c.bank.version) == v.card }
    val item = v.current?.let(c.bank::find)
    header(p, v, w, inset, if (at >= 0) "${at + 1} / ${deck.size}" else p.state.region?.label ?: "仅全国")
    Scroller {
        attr { flex(1f) }
        if (v.current == null && v.picker == null) {
            val scroller = this
            val position = p.reviewOffsets
            if (position.directoryId != v.directoryId) {
                position.directoryId = v.directoryId
                position.y = 0f
            }
            val offset = position.y
            event {
                scroll { if (v.epoch == p.review.epoch) position.y = it.offsetY.coerceAtLeast(0f) }
                if (offset > 0f) contentSizeChanged { _, height ->
                    setTimeout(16) {
                        if (v.epoch == p.review.epoch) scroller.setContentOffset(
                            0f, minOf(offset, (height - scroller.frame.height).coerceAtLeast(0f)), false)
                    }
                }
            }
        }
        View {
            attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(32f) }
            if (v.notice.isNotEmpty()) caption(p, v.notice, 4f)
            when {
                v.figures != null -> figureDirectory(p, v, v.figures, w - inset * 2)
                v.picker != null -> picker(p, v, c)
                v.page == ReviewPage.INDEX -> recallIndex(p, c)
                v.page == ReviewPage.BOOK -> directory(p, v, c, w - inset * 2)
                item != null -> {
                    if (v.source == CardSource.Images && !v.zoom) caption(p, "第 ${at + 1} / ${deck.size} 张")
                    readItem(p, v, c, item, w - inset * 2)
                }
            }
        }
    }
    if (v.figures != null) {
        if (!v.figures.choosing) figureFooter(p, v.figures, w, inset)
    } else if (at >= 0 && !v.zoom) {
        View {
            attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
            divider(p)
            pair({
                button(p, "上一张", enabled = at > 0) { step(it, -1) }
            }, {
                if (!v.revealed) {
                    vif({ item?.media != null && !p.review.loaded }) { button(p, "加载题图…", enabled = false) { this } }
                    vif({ item?.media == null || p.review.loaded }) {
                        button(p, "揭晓答案", primary = true) { reveal(it) }
                    }
                } else if (at < deck.lastIndex) button(p, "下一张", primary = true) { step(it, 1) }
                else button(p, when {
                    v.fromBook -> "返回错题"
                    v.direct -> "返回首页"
                    else -> "返回背诵目录"
                }, primary = true) { back() }
            })
        }
    }
}

private fun Panel.figureDirectory(p: StudyHomePage, v: ReviewSession, dir: FigureDirectory, width: Float) {
    val side = (width - 10f) / 2
    if (dir.choosing) {
        // Two compact columns keep even the later ranges within reach on narrow screens.
        for (row in (0 until dir.pages).chunked(2)) {
            View {
                attr { flexDirectionRow(); marginTop(10f) }
                for (index in row) {
                    val selected = index == dir.page
                    val label = "第 ${index + 1} 页"
                    val range = dir.range(index)
                    View {
                        attr {
                            width(side); minHeight(72f); borderRadius(14f); allCenter()
                            if (index != row.first()) marginLeft(10f)
                            backgroundColor(if (selected) p.colors.accent else p.colors.tile)
                            accessibilityRole(AccessibilityRole.BUTTON)
                            accessibility("$label，$range" + if (selected) "，当前页" else "")
                        }
                        event { click { p.reviewAction(v.epoch) { figurePage(it, index) } } }
                        Text {
                            attr {
                                text(label); fontSize(14f); lineHeight(22f)
                                color(if (selected) p.colors.onAccent else p.colors.muted)
                            }
                        }
                        Text {
                            attr {
                                text(range); fontSize(14f); lineHeight(22f); fontWeightSemiBold()
                                color(if (selected) p.colors.onAccent else p.colors.ink)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    val range = dir.range(dir.page)
    View {
        attr {
            minHeight(50f); paddingLeft(12f); paddingRight(12f); borderRadius(14f)
            flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
            backgroundColor(p.colors.tile); accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("选择题号范围，$range")
        }
        event { click { p.reviewAction(v.epoch) { chooseFigurePage() } } }
        Text { attr { text(range); fontSize(15f); fontWeightSemiBold(); color(p.colors.ink) } }
        Text { attr { text("选页  ▾"); fontSize(15f); fontWeightMedium(); color(p.colors.rim) } }
    }
    vif({ p.review.figures?.failed?.isNotEmpty() == true }) {
        View { attr { height(8f) } }
        button(p, "重试本页缩略图") { figurePage(it, dir.page) }
    }
    for (row in dir.visible.chunked(2)) {
        View {
            attr { flexDirectionRow(); marginTop(12f) }
            for (tile in row) {
                if (tile != row.first()) View { attr { width(10f) } }
                figureTile(p, v.epoch, tile, side)
            }
        }
    }
}

private fun Panel.figureTile(p: StudyHomePage, token: Long, tile: FigureTile, side: Float) {
    val height = side * 9f / 16f
    View {
        attr {
            width(side); backgroundColor(p.colors.tile); borderRadius(12f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("${tile.ref.id}，${tile.category}，${tile.alt}")
        }
        event { click { p.reviewAction(token) { openTile(it, token, tile) } } }
        // Only the full-size card may mark a resource missing or unlock its answer.
        vif({ p.review.figures?.failed?.contains(tile.ref) != true }) {
            Image {
                attr { size(side, height); src(tile.media); resizeContain() }
                event {
                    loadFailure { p.reviewAction(token) { thumbnailFailed(it, token, tile) } }
                }
            }
        }
        vif({ p.review.figures?.failed?.contains(tile.ref) == true }) {
            View {
                attr { size(side, height); allCenter() }
                Text { attr { text("点开看原图"); fontSize(14f); color(p.colors.rim) } }
            }
        }
        View {
            attr {
                flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
                paddingLeft(9f); paddingRight(9f); minHeight(34f)
            }
            Text { attr { text(tile.ref.id); fontSize(15f); fontWeightSemiBold(); color(p.colors.ink) } }
            Text { attr { text(tile.category); fontSize(14f); color(p.colors.muted) } }
        }
    }
}

private fun Panel.figureFooter(p: StudyHomePage, dir: FigureDirectory, w: Float, inset: Float) {
    View {
        attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
        divider(p)
        View {
            attr { flexDirectionRow(); alignItemsCenter(); marginTop(10f) }
            View {
                attr { flex(1f) }
                button(p, "上一页", enabled = dir.page > 0) { figurePage(it, dir.page - 1) }
            }
            View {
                attr { width(82f); allCenter() }
                Text { attr { text("${dir.page + 1} / ${dir.pages}"); fontSize(14f); color(p.colors.ink) } }
            }
            View {
                attr { flex(1f) }
                button(p, "下一页", enabled = dir.page + 1 < dir.pages) { figurePage(it, dir.page + 1) }
            }
        }
    }
}

private val topicHints = mapOf(
    "points" to "对比道路、车型与违法情形",
    "alcohol" to "分清饮酒、醉酒和再次违法",
    "speed" to "看车道、能见度和距离条件",
    "signals" to "判断能否通行、谁先让行",
    "dashboard" to "从指示灯辨认车辆状态",
    "documents" to "换证、备案和车辆登记",
)

private val MistakeOrigin.choice get() = when (this) {
    MistakeOrigin.ALL -> "全部来源"
    MistakeOrigin.PRACTICE -> "练习错过"
    MistakeOrigin.TEST -> "自测错过"
}

private fun Panel.picker(p: StudyHomePage, v: ReviewSession, c: ReviewCatalog) {
    val book = v.page == ReviewPage.BOOK
    when (v.picker) {
        ReviewPicker.RULES -> {
            heading(p, "同一道题只列一次", 18f, 10f)
            paragraph(p, "练习提交或自测交卷后，选错的题会进入错题本。自测漏答的题只在成绩中回顾。")
            heading(p, "看最近一次作答", 18f, 18f)
            paragraph(p, "最近一次答错的题在「待重练」里，答对后移到「已纠正」。再次答错时会回到「待重练」。")
            heading(p, "按错过的来源筛选", 18f, 18f)
            paragraph(p, "练习和自测都错过的题，在两个来源中都能找到。错次为两者之和，列表按最近错选排序。")
            View { attr { height(18f) } }
            button(p, "知道了", primary = true) { back() }
        }
        ReviewPicker.ORIGIN -> {
            for (origin in MistakeOrigin.entries) {
                val f = v.filter.copy(origin = origin)
                val selected = if (origin == v.filter.origin) "✓ " else ""
                link(p, selected + origin.choice, "${c.group(f, v.corrected).size} 题") { list(f, corrected) }
            }
            caption(p, "选定来源后，状态和累计错次仍合并计算。", 14f)
        }
        ReviewPicker.RANGE -> {
            for (range in c.ranges) {
                val f = range.copy(origin = v.filter.origin)
                val selected = if (book && f == v.filter) "✓ " else ""
                val count = if (book) c.group(f, v.corrected).size else c.items.count(f::accepts)
                link(p, selected + f.title, "$count 题") { if (book) list(f, corrected) else begin(it, range = f) }
            }
        }
        null -> Unit
    }
}

private fun Panel.recallIndex(p: StudyHomePage, c: ReviewCatalog) {
    caption(p, "先回想，再看答案。翻卡不计入练习。", 4f)
    val count = c.images.size
    View {
        attr {
            flexDirectionRow(); padding(16f); marginTop(14f); borderRadius(18f)
            backgroundColor(p.colors.blue); alignItemsCenter()
        }
        View {
            attr { flex(1f) }
            heading(p, "看图速记", 19f)
            if (count == 0) caption(p, "当前范围暂无可用题图。", 8f)
            else {
                View { attr { height(10f) } }
                View {
                    attr { width(136f) }
                    button(p, "翻看 $count 张", primary = true, pill = true) { openImages(it) }
                }
            }
        }
        Image { attr { size(82f, 82f); src("assets://home/recall.png"); resizeContain() } }
    }
    link(p, "按范围背诵", "共 ${c.items.size} 题") { choose(ReviewPicker.RANGE) }
    heading(p, "精选专题", 18f, 20f)
    for ((topic, items) in c.decks) {
        if (items.isNotEmpty()) link(p, topic.title, "${items.size} 张", topicHints[topic.id]) {
            begin(it, topicId = topic.id)
        }
    }
    if (c.decks.values.all { it.isEmpty() }) caption(p, "暂无可用专题，可按范围背诵。", 10f)
}

private fun Panel.bookSummary(p: StudyHomePage, v: ReviewSession, count: Int, width: Float) {
    val side = (width * .36f).coerceAtMost(120f)
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); borderRadius(20f); backgroundColor(p.colors.answerPaper)
            paddingLeft(16f); paddingRight(9f); paddingTop(12f); paddingBottom(12f)
        }
        View {
            attr { flex(1f) }
            View {
                attr { flexDirectionRow(); alignItemsCenter() }
                Text { attr { text("待重练"); fontSize(16f); color(p.colors.ink) } }
                Text {
                    attr {
                        text(count.toString()); fontSize(32f); marginLeft(6f); marginRight(6f)
                        fontWeightBold(); color(p.colors.ink)
                    }
                }
                Text { attr { text("题"); fontSize(16f); color(p.colors.ink) } }
            }
            View {
                attr { width(if (width < 288f) 126f else 140f); marginTop(8f) }
                when {
                    count > 0 -> button(p, "开始重练", primary = true, enabled = p.practice.ready, pill = true) {
                        if (p.practice.ready && it.group(filter, false).isNotEmpty()) p.flow.setupFromMistakes(filter)
                        this
                    }
                    v.filter != Filter() -> button(p, "清除筛选", primary = true, pill = true) { list(Filter(), corrected) }
                    else -> button(p, "去练习", primary = true, enabled = p.practice.ready, pill = true) {
                        if (p.practice.ready) p.flow.setup()
                        this
                    }
                }
            }
        }
        Image { attr { size(side, side); src("assets://home/notebook.png"); resizeContain() } }
    }
}

private fun Panel.bookTab(p: StudyHomePage, v: ReviewSession, done: Boolean, count: Int) {
    val selected = v.corrected == done
    val label = if (done) "已纠正 $count" else "待重练 $count"
    View {
        attr {
            flex(1f); minHeight(50f); alignItemsCenter(); justifyContentCenter()
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(label + if (selected) "，已选中" else "")
        }
        event { click { if (!selected) p.reviewAction(v.epoch) { list(filter, done) } } }
        Text {
            attr {
                text(label); fontSize(16f); color(if (selected) p.colors.rim else p.colors.muted)
                if (selected) fontWeightBold() else fontWeightMedium()
            }
        }
        if (selected) View {
            attr {
                absolutePosition(bottom = 0f); size(96f, 3f)
                borderRadius(2f); backgroundColor(p.colors.rim)
            }
        }
    }
}

private fun Panel.bookFilter(p: StudyHomePage, v: ReviewSession, choice: ReviewPicker, label: String) {
    View {
        attr {
            flex(1f); minHeight(48f); flexDirectionRow(); alignItemsCenter()
            if (choice == ReviewPicker.RANGE) justifyContentFlexEnd()
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility((if (choice == ReviewPicker.ORIGIN) "错题来源，" else "范围，") + label)
        }
        event { click { p.reviewAction(v.epoch) { choose(choice) } } }
        Text { attr { text("$label  ⌄"); fontSize(14f); fontWeightMedium(); color(p.colors.ink) } }
    }
}

private fun Panel.focusRow(p: StudyHomePage, v: ReviewSession, suggestion: RetryGroup) {
    val title = suggestion.filter.category?.let { "全国$it" } ?: suggestion.filter.title
    val action = if (suggestion.roundSize < suggestion.count) "先练 ${suggestion.roundSize} 题" else "重练这组"
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); minHeight(52f); paddingTop(10f); paddingBottom(10f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("$title，${suggestion.count} 道待重练，进入重练设置，本轮 ${suggestion.roundSize} 题")
        }
        event {
            click {
                p.reviewAction(v.epoch) { current ->
                    if (p.practice.ready && current.focus(this, p.state.region) == suggestion) {
                        p.flow.setupFromMistakes(suggestion.filter)
                    }
                    this
                }
            }
        }
        Text {
            attr {
                text("${title}还剩 ${suggestion.count}题"); flex(1f); marginRight(8f)
                fontSize(16f); lineHeight(23f); fontWeightMedium(); color(p.colors.ink)
            }
        }
        Text { attr { text("$action  ›"); fontSize(15f); fontWeightSemiBold(); color(p.colors.accent) } }
    }
    divider(p)
}

private fun Panel.directory(p: StudyHomePage, v: ReviewSession, c: ReviewCatalog, width: Float) {
    val waiting = c.group(v.filter, false)
    val done = c.group(v.filter, true)
    bookSummary(p, v, waiting.size, width)
    View {
        attr { flexDirectionRow(); marginTop(10f) }
        bookTab(p, v, false, waiting.size)
        bookTab(p, v, true, done.size)
    }
    divider(p)
    View {
        attr { flexDirectionRow(); marginTop(4f) }
        bookFilter(p, v, ReviewPicker.ORIGIN, v.filter.origin.choice)
        val range = if (v.filter.category != null) v.filter.title else v.filter.scope?.label ?: "全部范围"
        bookFilter(p, v, ReviewPicker.RANGE, range)
    }
    if (p.practice.ready) c.focus(v, p.state.region)?.let { focusRow(p, v, it) }
    val rows = if (v.corrected) done else waiting
    if (rows.isEmpty()) {
        heading(p, if (v.corrected) "还没有已纠正的题" else "这个范围暂无待重练题", 18f, 18f)
        caption(p, when {
            v.filter != Filter() -> "换一个来源或范围看看。"
            v.corrected -> "曾经答错的题，再次答对后可以在这里回看。"
            done.isNotEmpty() -> "切到「已纠正」，可以回看之前选错的原因。"
            else -> "练习答错和自测交卷后错选的题会收在这里。"
        }, 8f)
        return
    }
    for (row in rows.drop(v.sheet * StudyState.PAGE_SIZE).take(StudyState.PAGE_SIZE)) {
        mistakeRow(p, row) { p.reviewAction(v.epoch) { inspect(it, row.item.ref(c.bank.version)) } }
    }
    val pages = c.pages(v)
    if (pages > 1) {
        caption(p, "第 ${v.sheet + 1} / $pages 页", 14f)
        pair({
            button(p, "上一页", enabled = v.sheet > 0) { list(filter, corrected, sheet - 1) }
        }, {
            button(p, "下一页", enabled = v.sheet + 1 < pages) { list(filter, corrected, sheet + 1) }
        })
    }
    val region = p.state.region?.label?.let { "$it · " } ?: "仅全国 · "
    caption(p, region + v.filter.description, 14f)
    caption(p, "同一题只列一次，按最近一次作答区分状态。", 3f)
}

internal fun Panel.mistakeRow(p: StudyHomePage, row: Mistake, open: () -> Unit) {
    val q = row.item
    val sub = "${row.history.errorSource} · ${q.scope.label} · ${q.category}"
    val count = "错 ${row.history.wrong} 次"
    val compact = p.pageData.pageViewWidth < 360f
    val side = if (compact) 46f else 58f
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); paddingTop(12f); paddingBottom(12f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("${q.topic}，${q.id}，最近错在$sub，$count")
        }
        event { click { open() } }
        View {
            attr { size(side, 48f); borderRadius(10f); backgroundColor(p.colors.tile); allCenter() }
            Image {
                attr {
                    val media = q.media
                    if (media == null) size(32f, 32f) else size(side, 46f)
                    src(media ?: "assets://home/book.png"); resizeContain()
                }
            }
        }
        View {
            attr { flex(1f); marginLeft(if (compact) 8f else 12f); marginRight(6f) }
            heading(p, q.topic, if (compact) 15f else 16f)
            Text { attr { text(sub); fontSize(13f); lineHeight(20f); marginTop(3f); color(p.colors.muted) } }
            if (row.history.wrong >= 1000) {
                Text { attr { text(count); fontSize(13f); color(p.colors.error) } }
            }
        }
        if (row.history.wrong < 1000) Text { attr { text(count); fontSize(13f); color(p.colors.error) } }
        Text { attr { text("›"); fontSize(23f); marginLeft(9f); color(p.colors.muted) } }
    }
    divider(p)
}

internal fun Panel.answerNote(p: StudyHomePage, title: String, option: String, reason: String, wrong: Boolean = false) {
    View {
        attr {
            marginTop(14f); padding(16f); borderRadius(15f)
            backgroundColor(if (wrong) p.colors.errorPaper else p.colors.answerPaper)
        }
        Text {
            attr {
                text((if (wrong) "×  " else "✓  ") + title); accessibility(title)
                fontWeightBold(); fontSize(17f); lineHeight(24f)
                color(if (wrong) p.colors.error else p.colors.success)
            }
        }
        heading(p, option, 16f, 7f)
        Text { attr { text(reason); accessibility(reason); marginTop(6f); fontSize(15f); lineHeight(25f); color(p.colors.ink) } }
    }
}

private fun Panel.explanation(p: StudyHomePage, item: BankItem, wrong: Mistake?) {
    heading(p, item.topic, 19f, 6f)
    if (wrong != null) {
        val status = if (wrong.history.last.correct) "已纠正" else "待重练"
        caption(p, "$status　累计答错 ${wrong.history.wrong} 次", 5f)
        caption(p, "练习 ${wrong.history.practiceWrong} 次　自测 ${wrong.history.testWrong} 次", 3f)
        val opt = wrong.wrongOption
        answerNote(p, "最近错选 ${opt.id.uppercase()} · 来自${wrong.history.errorSource}", opt.text, opt.mistake.orEmpty(), true)
    }
    answerNote(p, "正确答案 · ${item.correct.uppercase()}", item.answer.text, item.reason)
    View { attr { height(12f) } }
    vif({ !p.review.expanded }) { button(p, "查看各项错因") { toggleReasons() } }
    vif({ p.review.expanded }) {
        button(p, "收起各项错因") { toggleReasons() }
        for (opt in item.options.filterNot { it.id == item.correct }) {
            paragraph(p, opt.text, opt.id.uppercase())
            paragraph(p, opt.mistake.orEmpty())
        }
    }
    referenceInfo(p, item)
    heading(p, "回看题目", 18f, 22f)
}

private fun Panel.readItem(
    p: StudyHomePage, v: ReviewSession, c: ReviewCatalog, item: BankItem, width: Float,
) {
    if (v.zoom) {
        caption(p, "左右滑动查看题图")
        Scroller {
            attr { flexDirectionRow(); height(width * 1.38f); marginTop(12f); backgroundColor(Color.WHITE) }
            scene(p, v, item, width * 2f)
        }
        caption(p, item.alt.orEmpty(), 14f)
        return
    }
    val detail = v.page == ReviewPage.DETAIL
    val showAnswer = detail || v.revealed
    val wrong = if (detail) c.group(v.filter, v.corrected).find { it.item.id == item.id } else null
    vif({ item.media == null || p.review.loaded }) {
        if (showAnswer) explanation(p, item, wrong)
        caption(p, "${item.scope.label}　${item.kind}　${item.id}", 6f)
        heading(p, item.stem, if (showAnswer) 17f else 19f, 10f)
    }
    if (item.media != null) {
        View {
            attr {
                marginTop(14f); borderRadius(12f); backgroundColor(Color.WHITE)
                accessibilityRole(AccessibilityRole.BUTTON); accessibility("放大题图，" + item.alt.orEmpty())
            }
            event { click { p.reviewAction(v.epoch) { enlarge() } } }
            scene(p, v, item, width)
        }
        vif({ !p.review.loaded }) { caption(p, "正在加载题图…", 8f) }
        vif({ p.review.loaded }) { caption(p, "轻触图片查看大图", 6f) }
    }
    vif({ item.media == null || p.review.loaded }) {
        for (opt in item.options) {
            View {
                attr {
                    flexDirectionRow(); minHeight(52f); padding(10f); alignItemsCenter()
                    marginTop(10f); borderRadius(14f)
                    border(Border(1f, BorderStyle.SOLID, p.colors.edge))
                }
                View {
                    attr { size(30f, 30f); borderRadius(15f); marginRight(10f); allCenter(); backgroundColor(p.colors.tile) }
                    Text { attr { text(opt.id.uppercase()); fontWeightSemiBold(); fontSize(16f); color(p.colors.ink) } }
                }
                Text { attr { flex(1f); text(opt.text); fontSize(16f); lineHeight(24f); color(p.colors.ink) } }
            }
        }
    }
}

private fun Panel.scene(p: StudyHomePage, v: ReviewSession, item: BankItem, width: Float) {
    val media = item.media ?: return
    Image {
        attr {
            size(width, width * 0.64f)
            src(media); resizeContain(); accessibility(item.alt.orEmpty())
        }
        event {
            loadSuccess { p.reviewAction(v.epoch) { image(it, v.epoch, media) } }
            loadFailure {
                if (p.review.acceptsImage(p.catalog, v.epoch, media)) p.update { imageFailed(media) }
            }
        }
    }
}
