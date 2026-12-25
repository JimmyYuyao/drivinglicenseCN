package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.recall.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

private typealias CompareAction = ComparisonSession.(ComparisonCatalog) -> ComparisonSession

private val StudyHomePage.mountedCompare get() = compare.mounted(comparisonOffsets.generation)

private fun StudyHomePage.compareFrame(epoch: Long, generation: Long, change: CompareAction) {
    if (comparisonOffsets.generation != generation) return
    compareAction(epoch) { c -> comparisonOffsets.onFrame(generation, this) { change(c) } }
}

private fun Panel.compareButton(
    p: StudyHomePage, v: ComparisonSession, label: String, primary: Boolean = false,
    enabled: Boolean = true, action: CompareAction,
) {
    val generation = p.comparisonOffsets.generation
    View {
        attr {
            minHeight(52f); paddingLeft(8f); paddingRight(8f); borderRadius(14f); allCenter()
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(if (enabled) label else "$label，暂不可用")
            backgroundColor(if (primary && enabled) p.colors.accent else p.colors.tile)
        }
        event { click { if (enabled) p.compareFrame(v.epoch, generation, action) } }
        Text {
            attr {
                text(label); fontWeightSemiBold(); textAlignCenter(); fontSize(16f)
                color(if (!enabled) p.colors.muted else if (primary) p.colors.onAccent else p.colors.rim)
            }
        }
    }
}

internal fun Panel.comparisonScreen(p: StudyHomePage, width: Float, inset: Float) {
    val v = p.compare
    val c = p.comparisonCatalog
    val items = c.items(v.group)
    val content = width - 2 * inset
    val zoom = items.find { it.ref(c.bank.version) == v.zoom }
    val position = p.comparisonOffsets
    val generation = position.attach(v)
    val backTitle = when {
        zoom != null -> "返回对照"
        v.group != null && !v.direct -> "返回选组"
        p.state.directory -> "返回题库"
        else -> "返回学习"
    }
    View {
        attr {
            width(width); paddingLeft(inset); paddingRight(inset); alignSelfCenter()
            flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
        }
        View {
            attr { minHeight(54f); width(68f); justifyContentCenter()
                accessibilityRole(AccessibilityRole.BUTTON); accessibility(backTitle) }
            event { click { p.compareAction(v.epoch) { back() } } }
            Text { attr { text("‹  返回"); fontSize(16f); color(p.colors.ink) } }
        }
        heading(p, if (zoom == null) "易混对照" else zoom.id, 18f)
        View {
            attr { width(68f); flexDirectionRow(); alignItemsCenter(); justifyContentFlexEnd() }
            if (v.group != null && zoom == null) {
                View {
                    attr { minHeight(50f); width(54f); flexDirectionRow(); alignItemsCenter(); justifyContentFlexEnd()
                        accessibilityRole(AccessibilityRole.BUTTON); accessibility("选组") }
                    event { click { p.compareAction(v.epoch) { open() } } }
                    Text { attr { text("选组"); fontSize(16f); fontWeightSemiBold(); color(p.colors.rim) } }
                }
            } else if (zoom == null) caption(p, "${c.groups.size} 组")
        }
    }
    Scroller {
        attr { flex(1f) }
        if (zoom == null) {
            val list = this
            val offset = if (v.group == null) position.directory else position.reading
            fun current() = position.generation == generation && p.compare.epoch == v.epoch
            event {
                scroll {
                    if (current()) {
                        val y = it.offsetY.coerceAtLeast(0f)
                        if (v.group == null) position.directory = y else position.reading = y
                    }
                }
                if (offset > 0f) contentSizeChanged { _, height ->
                    setTimeout(16) {
                        if (current()) position.consumeOffset(generation, list.frame.height, height)?.let {
                            list.setContentOffset(0f, it, false)
                        }
                    }
                }
            }
        }
        View {
            attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(32f) }
            when {
                zoom != null -> {
                    caption(p, "左右滑动查看题图", 10f)
                    Scroller {
                        attr { flexDirectionRow(); height(content * 1.125f); marginTop(12f); backgroundColor(Color.WHITE) }
                        original(p, v, zoom, content * 2f, generation)
                    }
                    caption(p, zoom.alt.orEmpty(), 12f)
                    retryPictures(p, v)
                }
                v.group == null -> comparisonDirectory(p, v, c)
                else -> {
                    heading(p, v.group.title, 23f, 10f)
                    caption(p, if (v.revealed) "对照两题的条件和理由。" else "先想一想，也可以试选。这里不记分。", 6f)
                    if (items.any { it.media != null }) {
                        picturePair(p, v, items, content, generation)
                        retryPictures(p, v)
                    }
                    if (v.revealed) comparisonResults(p, v, items, content)
                    else trialQuestions(p, v, c, items)
                }
            }
        }
    }
    if (v.revealed && zoom == null) View {
        attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
        divider(p)
        View {
            attr { flexDirectionRow(); marginTop(10f) }
            View {
                attr { flex(1f) }
                compareButton(p, v, "重看") { restart(it) }
            }
            if (c.groups.size > 1) View {
                attr { flex(1.35f); marginLeft(10f) }
                compareButton(p, v, if (v.group == c.groups.last()) "回到首组" else "下一组", true) { next(it) }
            }
        }
    }
}

private fun Panel.comparisonDirectory(p: StudyHomePage, v: ComparisonSession, c: ComparisonCatalog) {
    heading(p, "选一组，找找不同", 22f, 14f)
    if (v.notice.isNotEmpty()) caption(p, v.notice, 10f)
    if (c.groups.isEmpty()) caption(p, "当前范围暂无可用对照组，请返回后再试。", 12f)
    else caption(p, "每组两道原题，可以先试选再一起揭晓。", 8f)
    View { attr { height(12f) } }
    for (group in c.groups) {
        val ids = "${group.firstId}  /  ${group.secondId}"
        divider(p)
        View {
            attr {
                minHeight(72f); flexDirectionRow(); alignItemsCenter(); paddingTop(12f); paddingBottom(12f)
                accessibilityRole(AccessibilityRole.BUTTON); accessibility("${group.title}，$ids")
            }
            event { click { p.compareAction(v.epoch) { open(it, group) } } }
            View {
                attr { flex(1f) }
                heading(p, group.title, 17f)
                caption(p, ids, 4f)
            }
            Text { attr { text("›"); fontSize(24f); color(p.colors.rim); marginRight(8f) } }
        }
    }
}

private fun label(index: Int) = if (index == 0) "第一题" else "第二题"

private fun Panel.picturePair(
    p: StudyHomePage, v: ComparisonSession, items: List<BankItem>, width: Float, generation: Long,
) {
    val side = (width - 8f) / 2
    View {
        attr { flexDirectionRow(); marginTop(16f) }
        items.forEachIndexed { index, item ->
            val ref = item.ref(v.version)
            val title = "${label(index)}  ${item.id}"
            View {
                attr {
                    width(side); if (index == 1) marginLeft(8f)
                    borderRadius(12f); backgroundColor(p.colors.tile)
                    if (item.media != null) {
                        accessibilityRole(AccessibilityRole.BUTTON)
                        accessibility("放大$title，${item.alt}")
                    }
                }
                if (item.media != null) {
                    event { click { p.compareFrame(v.epoch, generation) { enlarge(it, ref) } } }
                    original(p, v, item, side, generation)
                }
                Text {
                    attr {
                        width(side); text(title); fontWeightSemiBold(); fontSize(14f); textAlignCenter()
                        marginTop(7f); marginBottom(7f); color(p.colors.rim)
                    }
                }
            }
        }
    }
}

private fun Panel.original(
    p: StudyHomePage, v: ComparisonSession, item: BankItem, width: Float, generation: Long,
) {
    val media = item.media ?: return
    val ref = item.ref(v.version)
    Image {
        attr { size(width, width * 9f / 16f); src(media); resizeContain(); accessibility(item.alt.orEmpty()) }
        event {
            loadSuccess { p.compareFrame(v.epoch, generation) { image(it, v.epoch, ref, media, true) } }
            loadFailure { p.compareFrame(v.epoch, generation) { image(it, v.epoch, ref, media, false) } }
        }
    }
}

private fun Panel.retryPictures(p: StudyHomePage, v: ComparisonSession) {
    vif({ p.mountedCompare.failed.isNotEmpty() }) {
        View { attr { height(10f) } }
        compareButton(p, v, "题图加载失败，点此重试") { reload() }
    }
}

private fun Panel.trialQuestions(
    p: StudyHomePage, v: ComparisonSession, c: ComparisonCatalog, items: List<BankItem>,
) {
    items.forEachIndexed { index, item ->
        val ref = item.ref(v.version)
        caption(p, "${label(index)}　${item.id}　${item.scope.label}", 20f)
        heading(p, item.stem, 18f, 8f)
        for (option in item.options) {
            val letter = option.id.uppercase()
            View {
                attr {
                    val selected = p.compare.choices[ref] == option.id
                    minHeight(52f); padding(10f); borderRadius(13f); marginTop(9f)
                    flexDirectionRow(); alignItemsCenter()
                    backgroundColor(if (selected) p.colors.lake else p.colors.paper)
                    border(Border(if (selected) 2f else 1f, BorderStyle.SOLID, if (selected) p.colors.rim else p.colors.edge))
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility("${label(index)}　$letter　${option.text}" + if (selected) "，已试选" else "")
                }
                event { click { p.compareAction(v.epoch) { select(it, ref, option.id) } } }
                View {
                    attr {
                        size(30f, 30f); borderRadius(15f); marginRight(10f); allCenter()
                        backgroundColor(if (p.compare.choices[ref] == option.id) p.colors.accent else p.colors.tile)
                    }
                    Text {
                        attr {
                            text(letter); fontSize(16f); fontWeightSemiBold()
                            color(if (p.compare.choices[ref] == option.id) p.colors.onAccent else p.colors.ink)
                        }
                    }
                }
                Text { attr { flex(1f); text(option.text); fontSize(16f); lineHeight(24f); color(p.colors.ink) } }
            }
        }
        if (index == 0) {
            View { attr { height(20f) } }
            divider(p)
        }
    }
    View { attr { height(20f) } }
    vbind({ p.mountedCompare.run { canReveal(c) to failed.isNotEmpty() } }) {
        val current = p.mountedCompare
        if (current.failed.isNotEmpty()) compareButton(p, v, "重试加载题图") { reload() }
        else {
            val ready = current.canReveal(c)
            compareButton(p, v, if (ready) "一起揭晓" else "等待题图就绪", true, ready) { reveal(it) }
        }
    }
}

private fun Panel.comparisonResults(p: StudyHomePage, v: ComparisonSession, items: List<BankItem>, width: Float) {
    val columns = !p.largeType && width >= 320f && items.all { it.reason.length <= 50 && it.answer.text.length <= 24 }
    View {
        attr { if (columns) flexDirectionRow() }
        items.forEachIndexed { index, item ->
            val chosen = v.choices[item.ref(v.version)]
            val note = when (chosen) {
                null -> "未试选"
                item.correct -> "答对了 · ${chosen.uppercase()}"
                else -> "选错了 · ${chosen.uppercase()}"
            }
            View {
                attr {
                    if (columns) {
                        flex(1f)
                        if (index == 1) marginLeft(8f)
                    }
                    marginTop(14f); padding(12f); borderRadius(14f); backgroundColor(p.colors.tile)
                }
                caption(p, "${item.id}　$note")
                heading(p, item.topic, 17f, 8f)
                paragraph(p, item.reason)
                Text {
                    attr {
                        val answer = "答案 ${item.correct.uppercase()}　${item.answer.text}"
                        text(answer); accessibility("${item.id}，$answer")
                        fontSize(16f); lineHeight(25f); fontWeightSemiBold(); color(p.colors.rim); marginTop(12f)
                    }
                }
            }
        }
    }
    for (item in items) {
        val ref = item.ref(v.version)
        val chosen = item.options.find { it.id == v.choices[ref] }
        if (chosen != null && chosen.id != item.correct) {
            answerNote(p, "${item.id} · 你选了 ${chosen.id.uppercase()}", chosen.text, chosen.mistake.orEmpty(), true)
        }
        View { attr { height(12f) } }
        vbind({ ref in p.compare.details }) {
            val expanded = ref in p.compare.details
            val title = if (expanded) "收起原题与依据" else "原题、错因和依据"
            compareButton(p, v, "${item.id}　$title") { toggle(it, ref) }
            if (expanded) {
                heading(p, item.stem, 17f, 14f)
                for (option in item.options) {
                    paragraph(p, option.text, option.id.uppercase())
                    caption(p, option.mistake ?: item.reason, 6f)
                }
                referenceInfo(p, item)
            }
        }
    }
}
