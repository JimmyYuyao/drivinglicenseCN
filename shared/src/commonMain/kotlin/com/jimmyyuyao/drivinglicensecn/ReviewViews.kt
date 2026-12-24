package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankItem
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.views.*

private typealias Change = ReviewSession.(ReviewCatalog) -> ReviewSession

private fun Panel.button(
    p: StudyHomePage, label: String, primary: Boolean = false, enabled: Boolean = true,
    selected: Boolean = false, perform: Change,
) {
    val token = p.review.epoch
    View {
        attr {
            height(52f); borderRadius(14f); allCenter()
            backgroundColor(if (enabled && (primary || selected)) p.colors.accent else p.colors.tile)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(label + when {
                !enabled -> "，暂不可用"
                selected -> "，已选中"
                else -> ""
            })
        }
        event { click { if (enabled) p.reviewAction(token, perform) } }
        Text {
            attr {
                text((if (selected) "✓ " else "") + label); fontSize(16f); fontWeightSemiBold()
                color(when {
                    !enabled -> p.colors.muted
                    primary || selected -> Color.WHITE
                    else -> p.colors.rim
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

internal fun Panel.reviewEntry(p: StudyHomePage, ready: Boolean) {
    pair({
        button(p, "错题本", enabled = ready) { open(it, book = true) }
    }, {
        button(p, "背诵") { open(it, book = false) }
    })
}

private fun Panel.link(
    p: StudyHomePage, title: String, note: String, subtitle: String? = null, perform: Change,
) {
    val token = p.review.epoch
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); paddingTop(14f); paddingBottom(14f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(listOfNotNull(title, subtitle, note).joinToString("，"))
        }
        event { click { p.reviewAction(token, perform) } }
        View {
            attr { flex(1f); marginRight(10f) }
            Text { attr { text(title); fontSize(17f); lineHeight(25f); color(p.colors.ink); fontWeightSemiBold() } }
            if (subtitle != null) caption(p, subtitle, 3f)
        }
        Text { attr { text(note); color(p.colors.rim); fontSize(15f); fontWeightMedium() } }
        Text { attr { text("›"); color(p.colors.rim); fontSize(24f); marginLeft(10f) } }
    }
    divider(p)
}

internal fun Panel.reviewScreen(p: StudyHomePage, w: Float, inset: Float) {
    val v = p.review
    val c = p.catalog
    val deck = if (v.page == ReviewPage.CARD) c.deck(v) else emptyList()
    val at = deck.indexOfFirst { it.ref(c.bank.version) == v.card }
    val backTitle = when {
        v.zoom -> "返回题目"
        v.choosing -> "收起范围"
        v.page == ReviewPage.DETAIL -> "返回错题本"
        v.page == ReviewPage.CARD -> if (v.fromBook) "返回错题" else "返回背诵"
        else -> "返回首页"
    }
    val title = if (at >= 0) "第 ${at + 1} / ${deck.size} 张" else p.state.region?.label ?: "仅全国"
    View {
        attr { backgroundColor(p.colors.sky); alignItemsCenter() }
        View {
            attr {
                width(w); paddingLeft(inset); paddingRight(inset); flexDirectionRow()
                alignItemsCenter(); justifyContentSpaceBetween()
            }
            View {
                attr {
                    height(54f); paddingRight(14f); flexDirectionRow(); alignItemsCenter()
                    accessibilityRole(AccessibilityRole.BUTTON); accessibility(backTitle)
                }
                event { click { p.reviewAction(v.epoch) { back() } } }
                Text { attr { text("‹"); color(p.colors.ink); fontSize(29f) } }
                Text { attr { text(backTitle); marginLeft(8f); color(p.colors.ink); fontSize(16f) } }
            }
            Text { attr { text(title); accessibility(title); fontSize(16f); fontWeightSemiBold(); color(p.colors.ink) } }
        }
    }
    Scroller {
        attr { flex(1f) }
        View {
            attr { width(w); alignSelfCenter(); padding(inset); paddingBottom(32f) }
            if (v.notice.isNotEmpty()) caption(p, v.notice, 4f)
            when (v.page) {
                ReviewPage.INDEX, ReviewPage.BOOK -> directory(p, v, c)
                ReviewPage.CARD, ReviewPage.DETAIL -> {
                    val item = v.current?.let(c.bank::find)
                    if (item != null) readItem(p, v, c, item, w - inset * 2)
                }
                ReviewPage.HOME -> Unit
            }
        }
    }
    if (at >= 0 && !v.zoom) {
        View {
            attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
            divider(p)
            pair({
                button(p, "上一张", enabled = at > 0) { step(it, -1) }
            }, {
                if (at < deck.lastIndex) button(p, "下一张") { step(it, 1) }
                else button(p, if (v.fromBook) "返回错题" else "返回背诵目录") { back() }
            })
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

private fun Panel.directory(p: StudyHomePage, v: ReviewSession, c: ReviewCatalog) {
    val book = v.page == ReviewPage.BOOK
    heading(p, if (book) "错题本" else "背诵", 26f)
    if (!book) caption(p, "先回想，再看答案。翻卡不计入练习。", 6f)
    val waiting = c.group(v.filter, false)
    val done = c.group(v.filter, true)
    if (book) {
        pair({
            button(p, "待重练 ${waiting.size}", selected = !v.corrected) { list(filter, false) }
        }, {
            button(p, "已纠正 ${done.size}", selected = v.corrected) { list(filter, true) }
        })
        originPicker(p, v.filter.origin) { source ->
            p.reviewAction(v.epoch) { list(filter.copy(origin = source), corrected) }
        }
    }
    View { attr { height(14f) } }
    val range = if (book) "范围　${v.filter.title}" else "按范围背诵　共 ${c.items.size} 题"
    button(p, if (v.choosing) "收起范围　⌃" else "$range　⌄") { toggleRanges() }
    if (v.choosing) {
        for (rangeFilter in c.ranges) {
            val f = rangeFilter.copy(origin = v.filter.origin)
            val count = if (book) c.group(f, v.corrected).size else c.items.count(f::accepts)
            link(p, f.title, "$count 题") { if (book) list(f, corrected) else begin(it, range = f) }
        }
    } else if (book) {
        val rows = if (v.corrected) done else waiting
        bookList(p, v, c, rows, done.isNotEmpty())
    } else {
        heading(p, "精选专题", 19f, 24f)
        for ((topic, items) in c.decks) {
            if (items.isNotEmpty()) link(p, topic.title, "${items.size} 张", topicHints[topic.id]) {
                begin(it, topicId = topic.id)
            }
        }
        if (c.decks.values.all { it.isEmpty() }) caption(p, "暂无可用专题，可按范围背诵。", 10f)
    }
}

private fun Panel.bookList(
    p: StudyHomePage, v: ReviewSession, c: ReviewCatalog, rows: List<Mistake>, hasCorrected: Boolean,
) {
    if (rows.isEmpty()) {
        heading(p, if (v.corrected) "还没有已纠正的题" else "这个范围暂无待重练题", 19f, 28f)
        caption(p, when {
            v.corrected -> "曾经答错的题，再次答对后可以在这里回看。"
            hasCorrected -> "切到「已纠正」，可以回看之前选错的原因。"
            v.filter.origin != MistakeOrigin.ALL -> "试试切换错题来源或范围。"
            else -> "练习答错和自测交卷后错选的题会收在这里。也可以换个范围看看。"
        }, 8f)
        return
    }
    if (!v.corrected) {
        View { attr { height(12f) } }
        val label = "重练本范围　${minOf(rows.size, Practice.LIMIT)} 题"
        button(p, label, primary = true, enabled = p.practice.ready) { source ->
            if (p.practice.ready && source.group(filter, false).isNotEmpty()) p.flow.setupFromMistakes(filter)
            this
        }
    }
    caption(p, when {
        v.filter.origin != MistakeOrigin.ALL -> "按曾经错过的来源筛选，状态和错次合并计算。"
        v.corrected -> "最近一次已答对，仍可回看错因。"
        else -> "按最近错答排序，点题目查看错因。"
    }, 16f)
    for (row in rows.drop(v.sheet * StudyState.PAGE_SIZE).take(StudyState.PAGE_SIZE)) {
        val item = row.item
        val source = "最近错在${row.history.errorSource}"
        link(p, item.topic, source, "${item.id}　${item.scope.label}　错 ${row.history.wrong} 次") {
            inspect(it, item.ref(c.bank.version))
        }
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
    val wrong = if (detail) c.group(v.filter, v.corrected).find { it.item.id == item.id } else null
    val showAnswer = detail || v.revealed
    if (wrong != null) {
        caption(p, "${item.id}　${item.scope.label}　${item.topic}")
        heading(p, if (v.corrected) "已纠正" else "待重练", 24f, 8f)
        caption(p, "累计答错 ${wrong.history.wrong} 次", 4f)
        caption(p, "练习 ${wrong.history.practiceWrong} 次　自测 ${wrong.history.testWrong} 次", 4f)
        val opt = wrong.wrongOption
        heading(p, "最近错选 ${opt.id.uppercase()}　来自${wrong.history.errorSource}", 18f, 18f)
        paragraph(p, opt.text)
        paragraph(p, opt.mistake.orEmpty())
        View { attr { height(16f) } }
        button(p, "背这题", primary = true) { begin(it) }
    } else {
        caption(p, "${item.scope.label}　${item.kind}　${item.id}")
    }
    if (showAnswer) {
        View {
            attr { marginTop(16f); padding(16f); borderRadius(14f); backgroundColor(p.colors.answerPaper) }
            Text {
                attr {
                    val label = "正确答案　${item.correct.uppercase()}　${item.answer.text}"
                    text(label); accessibility(label); fontWeightBold(); fontSize(18f); lineHeight(27f)
                    color(p.colors.success)
                }
            }
            paragraph(p, item.reason)
        }
        heading(p, "回看题目", 18f, 22f)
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
        heading(p, item.stem, if (showAnswer) 17f else 21f, 14f)
        View { attr { height(10f) } }
        for (opt in item.options) {
            divider(p)
            paragraph(p, opt.text, opt.id.uppercase())
            View { attr { height(10f) } }
        }
        divider(p)
        View { attr { height(14f) } }
        if (showAnswer) {
            if (!detail) {
                vif({ !p.review.expanded }) { button(p, "查看各项错因") { toggleReasons() } }
                vif({ p.review.expanded }) {
                    button(p, "收起各项错因") { toggleReasons() }
                    for (opt in item.options.filterNot { it.id == item.correct }) {
                        paragraph(p, opt.mistake.orEmpty(), opt.id.uppercase())
                    }
                }
            }
            referenceInfo(p, item)
        } else {
            button(p, "查看答案与理由", primary = true) { reveal(it) }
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
