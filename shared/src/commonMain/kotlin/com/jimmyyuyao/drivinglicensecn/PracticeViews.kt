package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.ContentScope
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.TestMode
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.views.*
import com.tencent.kuikly.core.timer.setTimeout

internal typealias Panel = ViewContainer<*, *>
internal val Mode.title get() = when (this) {
    Mode.NEW -> "顺序练新题"
    Mode.RANDOM -> "随机练习"
    Mode.REVIEW -> "错题重练"
}
internal val Filter.title get() = when {
    category != null -> "全国 · $category"
    scope == ContentScope.SUZHOU_CITYWIDE -> "苏州全市（含昆山）"
    else -> scope?.label ?: "全部适用题"
}
private val MistakeOrigin.label get() = when (this) {
    MistakeOrigin.ALL -> "全部"
    MistakeOrigin.PRACTICE -> "练习错过"
    MistakeOrigin.TEST -> "自测错过"
}
internal val Filter.description get() = if (origin == MistakeOrigin.ALL) title else "$title　${origin.label}"
internal val MistakeHistory.errorSource get() = when (errorMode) {
    null -> "练习"
    TestMode.SHORT -> "短测"
    TestMode.LONG -> "长卷"
}
internal val Round.city get() = region?.label ?: "仅全国"

internal fun Panel.originPicker(p: StudyHomePage, current: MistakeOrigin, select: (MistakeOrigin) -> Unit) {
    View {
        attr { flexDirectionRow(); marginTop(10f) }
        MistakeOrigin.entries.forEachIndexed { i, origin ->
            val selected = origin == current
            View {
                attr {
                    if (i > 0) marginLeft(6f)
                    flex(1f); height(48f); borderRadius(12f); allCenter()
                    backgroundColor(if (selected) p.colors.tile else p.colors.paper)
                    border(Border(if (selected) 2f else 1f, BorderStyle.SOLID,
                        if (selected) p.colors.rim else p.colors.edge))
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility("错题来源，" + origin.label + if (selected) "，已选中" else "")
                }
                event { click { if (!selected) select(origin) } }
                Text {
                    attr {
                        text((if (selected) "✓" else "") + origin.label)
                        fontSize(14f); fontWeightSemiBold()
                        color(if (selected) p.colors.rim else p.colors.ink)
                    }
                }
            }
        }
    }
}

internal fun Panel.heading(p: StudyHomePage, title: String, size: Float = 22f, gap: Float = 0f) {
    Text {
        attr {
            text(title)
            accessibility(title)
            marginTop(gap)
            color(p.colors.ink)
            fontSize(size)
            lineHeight(size * 1.4f)
            fontWeightBold()
        }
    }
}

private fun Panel.action(
    p: StudyHomePage,
    title: String,
    primary: Boolean = true,
    enabled: () -> Boolean = { true },
    perform: PracticeFlow.() -> Unit,
) {
    val epoch = p.practice.epoch
    View {
        attr {
            val active = enabled() && !p.practice.busy
            height(52f)
            marginTop(14f)
            borderRadius(14f)
            backgroundColor(if (primary && active) p.colors.accent else p.colors.tile)
            allCenter()
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(when {
                primary && p.practice.busy -> "正在核对进度，暂不可用"
                !active -> "$title，暂不可用"
                else -> title
            })
        }
        event {
            click {
                if (enabled() && !p.practice.busy && epoch == p.practice.epoch) {
                    p.practiceAction { if (view.epoch == epoch) perform() }
                }
            }
        }
        Text {
            attr {
                text(if (primary && p.practice.busy) "正在核对进度…" else title)
                fontSize(17f)
                fontWeightSemiBold()
                color(when {
                    !enabled() || p.practice.busy -> p.colors.muted
                    primary -> p.colors.onAccent
                    else -> p.colors.rim
                })
            }
        }
    }
}

internal fun Panel.progressLine(p: StudyHomePage, total: Int, completed: Int, w: Float) {
    View {
        attr { height(5f); marginTop(10f); borderRadius(3f); backgroundColor(p.colors.edge) }
        if (completed > 0 && total > 0) View {
            attr {
                width((w * completed / total).coerceIn(5f, w))
                height(5f)
                borderRadius(3f)
                backgroundColor(p.colors.rim)
            }
        }
    }
}

internal fun Panel.issue(p: StudyHomePage) {
    heading(p, "学习记录需要核对", 19f)
    caption(p, p.practice.notice, 8f)
    action(p, "重新读取进度") { load() }
}

internal fun Panel.practiceScreen(p: StudyHomePage, w: Float, inset: Float) {
    val view = p.practice
    val round = view.round
    val title = when (view.screen) {
        Screen.QUESTION -> if (round != null)
            "第 ${round.answers.size + if (round.feedback) 0 else 1} / ${round.queue.size} 题" else "练习"
        Screen.REVIEW -> "本轮错题"
        Screen.RESULT -> "本轮结果"
        else -> p.state.region?.label ?: "仅全国"
    }
    val backTitle = when {
        view.problem -> "返回首页"
        view.zoom -> "返回题目"
        view.screen == Screen.QUESTION -> "退出练习"
        view.screen == Screen.REVIEW -> "返回结果"
        view.screen == Screen.REPLACE -> "返回设置"
        view.fromMistakes || p.review.active -> "返回错题本"
        else -> "返回首页"
    }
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
                event { click { if (view.epoch == p.practice.epoch && p.retry == null) p.flow.back() } }
                Text { attr { text("‹"); color(p.colors.ink); fontSize(29f) } }
                Text { attr { text(backTitle); marginLeft(8f); color(p.colors.ink); fontSize(16f) } }
            }
            Text { attr { text(title); fontSize(16f); fontWeightSemiBold(); color(p.colors.ink) } }
        }
    }
    if (view.screen == Screen.QUESTION && round != null && !view.zoom) {
        View {
            attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); flexDirectionRow() }
            round.queue.indices.forEach { i ->
                View {
                    attr {
                        if (i > 0) marginLeft(4f)
                        flex(1f); height(4f); borderRadius(2f)
                        backgroundColor(when {
                            i < round.answers.size -> p.colors.rim
                            i == round.answers.size -> p.colors.amber
                            else -> p.colors.edge
                        })
                    }
                }
            }
        }
    }
    Scroller {
        attr { flex(1f) }
        if (view.screen == Screen.RESULT && view.result != null) {
            val list = this
            val cache = p.resultScroll
            val generation = cache.attach(false, view.result.id)
            val offset = cache.y
            event {
                scroll {
                    if (cache.generation == generation && p.retry == null && p.practice.epoch == view.epoch)
                        cache.y = it.offsetY.coerceAtLeast(0f)
                }
                if (offset > 0f) contentSizeChanged { _, height ->
                    setTimeout(16) {
                        if (cache.generation == generation && p.retry == null && p.practice.epoch == view.epoch)
                            list.setContentOffset(0f, minOf(offset, (height - list.frame.height).coerceAtLeast(0f)), false)
                    }
                }
            }
        }
        View {
            attr { width(w); alignSelfCenter(); padding(inset); paddingBottom(36f) }
            if (view.problem) issue(p) else {
                if (view.notice.isNotBlank()) caption(p, view.notice, 6f)
                when (view.screen) {
                    Screen.SETUP -> settings(p)
                    Screen.REPLACE -> {
                        heading(p, "开始新一轮？")
                        if (round != null) {
                            caption(p, "将结束未完成的练习（${round.city}），已交的 ${round.answers.size} 道题仍计入学习记录。", 12f)
                        }
                        val count = view.progress?.candidates(p.state.snapshot, view.filter, view.mode)?.size ?: 0
                        heading(p, view.filter.description, 17f, 24f)
                        if (count > 0) {
                            caption(p, "${view.mode.title}　共 ${minOf(count, Practice.LIMIT)} 题", 8f)
                            action(p, "结束原练习并开始") { start(p.state.region, confirm = true) }
                        } else caption(p, "这个范围已无可练的题目，原练习已保留。", 8f)
                        action(p, "取消", false) { back() }
                    }
                    Screen.QUESTION, Screen.REVIEW -> question(p, view, w - inset * 2)
                    Screen.RESULT -> result(p, view)
                    else -> Unit
                }
            }
        }
    }
    if (view.screen == Screen.QUESTION && !view.zoom && !view.problem && round != null && view.ref?.let(p.state.snapshot::find) != null) {
        divider(p)
        View {
            attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
            if (view.feedback == null) {
                vbind({ p.practice.choice }) {
                    val selected = p.practice.choice?.uppercase()
                    val title = if (selected == null) "提交答案" else "提交答案  ·  已选 $selected"
                    action(p, title, enabled = { p.practice.canSubmit && p.practice.choice?.uppercase() == selected }) {
                        submit(view.epoch)
                    }
                }
            } else {
                action(p, if (round.answers.size == round.queue.size) "查看结果" else "下一题") { advance(view.epoch) }
            }
        }
    }
}

private fun Panel.settings(p: StudyHomePage) {
    val bank = p.state.snapshot
    val data = p.practice.progress ?: return
    heading(p, "怎么练？", 24f)
    View {
        attr { flexDirectionRow(); marginTop(12f) }
        Mode.entries.forEachIndexed { i, mode ->
            pick(p, mode.title, i, { p.practice.mode == mode }) {
                configure(if (mode == Mode.REVIEW) view.filter else view.filter.copy(origin = MistakeOrigin.ALL), mode)
            }
        }
    }
    vbind({ p.practice.mode to p.practice.filter.origin }) {
        if (p.practice.mode == Mode.REVIEW) {
            caption(p, "错题来源", 16f)
            originPicker(p, p.practice.filter.origin) { source ->
                if (p.practice.mode == Mode.REVIEW) p.flow.configure(p.practice.filter.copy(origin = source), Mode.REVIEW)
            }
        }
    }
    heading(p, "练哪一组？", 20f, 24f)
    val scopeList = buildList {
        add(Filter())
        for (s in bank.groups.keys.sortedBy { it.ordinal }) {
            if (s != ContentScope.NATIONAL || bank.groups.size > 1) add(Filter(s))
        }
    }
    vbind({ p.practice.mode to p.practice.filter.origin }) {
        val source = Filter(origin = p.practice.filter.origin)
        val pending = if (p.practice.mode == Mode.REVIEW) data.mistakes(bank).filter { it.matches(source, false) } else null
        scopeList.forEach { filter ->
            fun selected() = p.practice.filter.scope == filter.scope && p.practice.filter.category == null
            val count = if (pending == null) bank.items.count(filter::accepts)
                else pending.count { filter.accepts(it.item) }
            val amount = if (pending == null) "$count 题" else "待重练 $count 题"
            View {
                attr {
                    minHeight(51f); flexDirectionRow(); alignItemsCenter()
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility("${filter.title}，$amount" + if (selected()) "，已选中" else "")
                }
                event { click { p.flow.configure(filter.copy(origin = p.practice.filter.origin), p.practice.mode) } }
                Text {
                    attr {
                        text(if (selected()) "●" else "○")
                        width(26f); fontSize(18f); color(if (selected()) p.colors.rim else p.colors.radio)
                    }
                }
                Text {
                    attr {
                        text(filter.title); flex(1f); fontSize(16f); fontWeightMedium()
                        color(if (selected()) p.colors.rim else p.colors.ink)
                    }
                }
                caption(p, amount)
            }
            divider(p)
        }
    }
    caption(p, "全国专项", 18f)
    val national = ContentScope.NATIONAL
    val classes = listOf("管理", "通行", "处罚", "事故", "基础").filter { name ->
        bank.items.any { it.scope == national && it.category == name }
    }
    for (row in classes.chunked(if (p.pageData.pageViewWidth < 300f) 3 else 5)) {
        View {
            attr { flexDirectionRow(); marginTop(8f) }
            row.forEachIndexed { i, key ->
                pick(p, key, i, { p.practice.filter.category == key }) {
                    configure(Filter(national, key, view.filter.origin), view.mode)
                }
            }
        }
    }
    vbind({ p.practice.filter to p.practice.mode }) {
        val v = p.practice
        val count = data.candidates(bank, v.filter, v.mode).size
        val hint = when {
            count == 0 && v.mode == Mode.NEW -> "新题已练完，可以切到随机练习。"
            count == 0 && v.mode == Mode.REVIEW -> "这个范围没有待重练的错题。"
            count == 0 -> "暂无可用题目，请选择其他范围。"
            v.mode == Mode.NEW -> "还剩 $count 道新题，按题号顺序练习。"
            v.mode == Mode.RANDOM -> "从 $count 道题中随机选取，本轮不重复。"
            else -> "${v.filter.title}，共 $count 道错题，最近答错的优先。"
        }
        caption(p, hint, 18f)
        if (count > 0) action(p, "开始练习　${minOf(count, Practice.LIMIT)} 题") { start(p.state.region) }
    }
}

private fun Panel.pick(
    p: StudyHomePage, title: String, index: Int, selected: () -> Boolean, perform: PracticeFlow.() -> Unit,
) {
    View {
        attr {
            if (index > 0) marginLeft(6f)
            flex(1f); height(48f); borderRadius(12f); allCenter()
            backgroundColor(if (selected()) p.colors.accent else p.colors.tile)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(title + if (selected()) "，已选中" else "")
        }
        event { click { p.flow.perform() } }
        Text {
            attr {
                text(title); fontSize(15f); fontWeightSemiBold()
                color(if (selected()) p.colors.onAccent else p.colors.ink)
            }
        }
    }
}

private fun Panel.question(p: StudyHomePage, v: PracticeView, w: Float) {
    val ref = v.ref ?: return
    val item = p.state.snapshot.find(ref)
    if (item == null) {
        caption(p, "这道题暂不可用，已停止展示。")
        return
    }
    if (v.zoom) {
        caption(p, "左右滑动查看题图")
        Scroller {
            attr { flexDirectionRow(); height(w * 1.38f); marginTop(12f); backgroundColor(Color.WHITE) }
            scene(p, v, item, w * 2f)
        }
        caption(p, item.alt.orEmpty(), 14f)
        return
    }
    val answer = v.feedback
    if (answer != null) {
        feedback(p, v, item, answer)
    } else {
        View {
            attr { flexDirectionRow(); alignItemsCenter(); marginBottom(10f) }
            View {
                attr { backgroundColor(p.colors.answerPaper); padding(6f); borderRadius(8f); marginRight(10f) }
                Text { attr { text(item.kind); fontSize(14f); fontWeightSemiBold(); color(p.colors.rim) } }
            }
            caption(p, "${item.scope.label} · ${item.category}")
        }
        vif({ item.media == null || p.practice.loaded }) { heading(p, item.stem, 19f, 2f) }
        if (item.media != null) {
            picture(p, v, item, w)
            vif({ !p.practice.loaded }) { caption(p, "正在加载题图…", 10f) }
        }
        vif({ item.media == null || p.practice.loaded }) {
            View { attr { height(6f) } }
            for (option in item.options) {
                answerChoice(p, option, { p.practice.choice == option.id }) {
                    p.practiceAction { select(v.epoch, option.id) }
                }
            }
        }
    }
}

private fun Panel.picture(p: StudyHomePage, v: PracticeView, item: BankItem, width: Float) {
    View {
        attr {
            marginTop(14f); borderRadius(12f); backgroundColor(Color.WHITE)
            accessibilityRole(AccessibilityRole.BUTTON); accessibility("放大题图，" + item.alt.orEmpty())
        }
        event { click { p.practiceAction { zoom(v.epoch) } } }
        scene(p, v, item, width)
        View {
            attr {
                absolutePosition(right = 8f, bottom = 8f)
                size(32f, 32f); allCenter(); backgroundColor(Color(0xCC123831)); borderRadius(9f)
            }
            Image { attr { size(19f, 19f); src("assets://home/zoom.png"); resizeContain() } }
        }
    }
}

private fun Panel.scene(p: StudyHomePage, v: PracticeView, item: BankItem, width: Float) {
    val media = item.media ?: return
    val ref = v.ref ?: return
    Image {
        attr {
            size(width, width * 9f / 16f)
            src(media); resizeContain(); accessibility(item.alt.orEmpty())
        }
        event {
            loadSuccess { p.flow.image(v.epoch, ref) }
            loadFailure {
                if (p.practice.epoch == v.epoch && p.practice.ref == ref) {
                    p.update { imageFailed(media) }
                }
            }
        }
    }
}

internal fun Panel.answerChoice(
    p: StudyHomePage, option: BankOption, selected: () -> Boolean, choose: () -> Unit,
) {
    val letter = option.id.uppercase()
    View {
        attr {
            flexDirectionRow(); alignItemsCenter(); marginTop(10f)
            paddingLeft(14f); paddingRight(14f); paddingTop(12f); paddingBottom(12f)
            borderRadius(14f)
            border(Border(if (selected()) 2f else 1f, BorderStyle.SOLID, if (selected()) p.colors.rim else p.colors.edge))
            backgroundColor(if (selected()) p.colors.answerPaper else p.colors.paper)
            accessibilityRole(AccessibilityRole.BUTTON)
            opacity(if (p.practice.busy) 0.55f else 1f)
            accessibility("$letter　${option.text}" + when {
                p.practice.busy -> "，保存中暂不可用"
                selected() -> "，已选中"
                else -> ""
            })
        }
        event { click { if (p.practice.ready) choose() } }
        View {
            attr {
                size(30f, 30f); borderRadius(15f); marginRight(12f); allCenter()
                backgroundColor(if (selected()) p.colors.accent else p.colors.tile)
            }
            Text {
                attr {
                    text(letter); fontWeightBold(); fontSize(16f)
                    color(if (selected()) p.colors.onAccent else p.colors.ink)
                }
            }
        }
        Text {
            attr { flex(1f); text(option.text); fontSize(16f); lineHeight(24f); color(if (selected()) p.colors.rim else p.colors.ink) }
        }
        vif({ selected() }) {
            Text { attr { text("◉"); marginLeft(6f); fontWeightBold(); fontSize(17f); color(p.colors.rim) } }
        }
    }
}

private fun Panel.feedback(p: StudyHomePage, v: PracticeView, item: BankItem, answer: Attempt) {
    val selected = item.options.firstOrNull { it.id == answer.option } ?: return
    val letter = selected.id.uppercase()
    caption(p, "${item.id}  ·  ${item.scope.label}  ·  ${item.kind}")
    if (!answer.correct) {
        answerNote(p, "你选了 $letter　答错了", selected.text, selected.mistake.orEmpty(), wrong = true)
    }
    val label = (if (answer.correct) "答对了　" else "正确答案　") + item.correct.uppercase()
    answerNote(p, label, item.answer.text, item.reason)
    val record = v.progress?.mistake(item)?.history
    if (record != null) {
        val status = if (record.last.correct) "已纠正" else "待重练"
        caption(p, "当前$status，累计答错 ${record.wrong} 次", 12f)
        if (record.errorMode != null) caption(p, "最近一次错选来自${record.errorSource}。", 4f)
    }
    if (v.screen == Screen.REVIEW) {
        action(p, "返回结果") { back() }
    }
    View { attr { height(20f) } }
    divider(p)
    heading(p, item.topic, 19f, 18f)
    caption(p, "回看题目", 5f)
    if (item.media != null) picture(p, v, item, p.pageData.pageViewWidth.coerceIn(280f, 540f).let {
        it - if (it < 360f) 26f else 36f
    })
    paragraph(p, item.stem)
    item.options.forEach { option -> paragraph(p, option.text, option.id.uppercase()) }
    val others = item.options.filter { it.id != item.correct && it.id != answer.option }
    if (others.isNotEmpty()) {
        vbind({ p.practice.details }) {
            val open = p.practice.details
            action(p, if (open) "收起其他错因" else "查看其他错因", false) { details(v.epoch) }
            if (open) others.forEach { opt ->
                paragraph(p, opt.mistake.orEmpty(), opt.id.uppercase())
            }
        }
    }
    referenceInfo(p, item)
}

private fun Panel.result(p: StudyHomePage, v: PracticeView) {
    val r = v.result ?: return
    val count = r.answers.size
    val correct = r.answers.count { it.correct }
    val failed = r.answers.filter { !it.correct && p.state.snapshot.find(it.ref) != null }
    caption(p, "${r.filter.description}　${r.mode.title}")
    heading(p, if (count > 0) "本轮练完了" else "本轮没有作答", 26f, 8f)
    if (count > 0) {
        heading(p, "答对 $correct 题　答错 ${count - correct} 题", 19f, 14f)
        caption(p, "已交 $count 题，本轮正确率 ${r.percent}%", 8f)
        progressLine(p, count, correct, p.pageData.pageViewWidth.coerceIn(280f, 540f).let {
            it - if (it < 360f) 26f else 36f
        })
    }
    if (count > correct) retryEntry(p, exam = false)
    if (failed.isNotEmpty()) {
        heading(p, "回看错题", 18f, 24f)
        failed.forEach { answer ->
            val item = p.state.snapshot.find(answer.ref) ?: return@forEach
            View {
                attr {
                    flexDirectionRow(); paddingTop(15f); paddingBottom(15f); alignItemsCenter()
                    accessibilityRole(AccessibilityRole.BUTTON); accessibility("查看错题 ${item.id}，${item.stem}")
                }
                event { click { p.practiceAction { review(answer) } } }
                Text { attr { text(item.id); fontSize(15f); width(65f); color(p.colors.rim) } }
                Text {
                    attr { text(item.stem); flex(1f); fontSize(16f); lineHeight(24f); color(p.colors.ink); lines(2) }
                }
                Text { attr { text("›"); fontSize(23f); marginLeft(8f); color(p.colors.rim) } }
            }
            divider(p)
        }
        action(p, "全部错题重练", false) { setup(Mode.REVIEW) }
    }
    if (r.mode == Mode.REVIEW) {
        action(p, "选择其他练习", failed.isEmpty()) { setup() }
    } else {
        action(p, "再练一轮", failed.isEmpty()) {
            setup(r.mode)
            configure(r.filter, r.mode)
        }
    }
    action(p, "返回首页", false) { back() }
}
