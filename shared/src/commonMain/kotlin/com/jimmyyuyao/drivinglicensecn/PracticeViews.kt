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

internal typealias Panel = ViewContainer<*, *>
private val Mode.title get() = when (this) {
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
private val Filter.description get() = if (origin == MistakeOrigin.ALL) title else "$title　${origin.label}"
internal val MistakeHistory.errorSource get() = when (errorMode) {
    null -> "练习"
    TestMode.SHORT -> "短测"
    TestMode.LONG -> "长卷"
}
private val Round.city get() = region?.label ?: "仅全国"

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
            accessibility(title + if (active) "" else "，暂不可用")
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
                    primary -> Color.WHITE
                    else -> p.colors.rim
                })
            }
        }
    }
}

private fun Panel.progressLine(p: StudyHomePage, total: Int, completed: Int, w: Float) {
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

internal fun Panel.practiceEntry(p: StudyHomePage) {
    vbind({ p.practice to p.state.snapshot }) {
        val v = p.practice
        val bank = p.state.snapshot
        val data = v.confirmedFor(bank.version)
        if (bank.status == BankStatus.AVAILABLE) View {
            attr { marginTop(20f) }
            when {
                v.problem -> issue(p)
                data == null -> caption(p, v.notice.ifEmpty { "正在读取练习进度…" })
                else -> {
                    val covered = bank.items.count { data.matches(it) != null }
                    val errors = data.candidates(bank, Filter(), Mode.REVIEW).size
                    val round = data.round
                    val width = p.pageData.pageViewWidth.coerceIn(280f, 540f)
                    View {
                        attr { flexDirectionRow(); justifyContentSpaceBetween(); alignItemsCenter() }
                        heading(p, "已练 $covered / ${bank.items.size} 题", 18f)
                        caption(p, "待重练 $errors 题")
                    }
                    progressLine(p, bank.items.size, covered, width - if (width < 360f) 40f else 48f)
                    if (v.notice.isNotBlank()) caption(p, v.notice, 10f)
                    if (round == null) {
                        action(p, "开始练习") { setup() }
                    } else {
                        val restore = when {
                            round.region == null -> "继续练习（仅全国）"
                            p.state.region == null || p.state.region == round.region -> "继续${round.city}练习"
                            else -> "切回${round.city}并继续"
                        }
                        View {
                            attr { flexDirectionRow(); alignItemsCenter(); marginTop(6f) }
                            View {
                                attr { flex(1f) }
                                caption(p, round.filter.description)
                                caption(p, "${round.mode.title}　已交 ${round.answers.size}/${round.queue.size}")
                            }
                            View {
                                attr {
                                    height(48f); paddingLeft(8f); allCenter()
                                    accessibilityRole(AccessibilityRole.BUTTON); accessibility("换种练法")
                                }
                                event { click { if (p.practice.epoch == v.epoch) p.practiceAction { setup() } } }
                                Text { attr { text("换种练法"); fontSize(15f); fontWeightSemiBold(); color(p.colors.rim) } }
                            }
                        }
                        action(p, restore) { resume() }
                    }
                }
            }
            reviewEntry(p, data != null)
            selfTestEntry(p)
            View { attr { height(22f) } }
            divider(p)
        }
    }
}

private fun Panel.issue(p: StudyHomePage) {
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
        view.fromMistakes -> "返回错题本"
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
                event { click { if (view.epoch == p.practice.epoch) p.flow.back() } }
                Text { attr { text("‹"); color(p.colors.ink); fontSize(29f) } }
                Text { attr { text(backTitle); marginLeft(8f); color(p.colors.ink); fontSize(16f) } }
            }
            Text { attr { text(title); fontSize(16f); fontWeightSemiBold(); color(p.colors.ink) } }
        }
    }
    Scroller {
        attr { flex(1f) }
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
    scopeList.forEach { filter ->
        fun selected() = p.practice.filter.scope == filter.scope && p.practice.filter.category == null
        val count = bank.items.count(filter::accepts)
        View {
            attr {
                height(51f); flexDirectionRow(); alignItemsCenter()
                accessibilityRole(AccessibilityRole.BUTTON)
                accessibility("${filter.title}，$count 题" + if (selected()) "，已选中" else "")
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
            caption(p, "$count 题")
        }
        divider(p)
    }
    caption(p, "全国专项", 18f)
    val national = ContentScope.NATIONAL
    val classes = listOf("管理", "通行", "处罚", "事故", "基础").filter { name ->
        bank.items.any { it.scope == national && it.category == name }
    }
    View {
        attr { flexDirectionRow(); marginTop(8f) }
        classes.forEachIndexed { i, key ->
            pick(p, key, i, { p.practice.filter.category == key }) {
                configure(Filter(national, key, view.filter.origin), view.mode)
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
            else -> "共 $count 道错题，最近答错的优先。"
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
                color(if (selected()) Color.WHITE else p.colors.ink)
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
        caption(p, "${item.scope.label}　${item.kind}　${item.id}")
        if (item.media != null) {
            picture(p, v, item, w)
            vif({ !p.practice.loaded }) { caption(p, "正在加载题图…", 10f) }
        }
        vif({ item.media == null || p.practice.loaded }) {
            heading(p, item.stem, 21f, 16f)
            View { attr { height(8f) } }
            for (option in item.options) {
                answerChoice(p, option, { p.practice.choice == option.id }) {
                    p.practiceAction { select(v.epoch, option.id) }
                }
            }
            action(p, "提交答案", enabled = { p.practice.canSubmit }) { submit(v.epoch) }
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
    }
    caption(p, "轻触图片查看大图", 6f)
}

private fun Panel.scene(p: StudyHomePage, v: PracticeView, item: BankItem, width: Float) {
    val media = item.media ?: return
    val ref = v.ref ?: return
    Image {
        attr {
            size(width, width * 0.64f)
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
            paddingLeft(14f); paddingRight(14f); paddingTop(14f); paddingBottom(14f)
            borderRadius(14f)
            border(Border(if (selected()) 2f else 1f, BorderStyle.SOLID, if (selected()) p.colors.rim else p.colors.edge))
            backgroundColor(if (selected()) p.colors.tile else p.colors.paper)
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
                    color(if (selected()) Color.WHITE else p.colors.ink)
                }
            }
        }
        Text {
            attr { flex(1f); text(option.text); fontSize(17f); lineHeight(25f); color(p.colors.ink) }
        }
        vif({ selected() }) {
            Text { attr { text("✓"); marginLeft(6f); fontWeightBold(); fontSize(17f); color(p.colors.rim) } }
        }
    }
}

private fun Panel.feedback(p: StudyHomePage, v: PracticeView, item: BankItem, answer: Attempt) {
    val selected = item.options.firstOrNull { it.id == answer.option } ?: return
    val letter = selected.id.uppercase()
    caption(p, "${item.id}　${item.topic}")
    if (!answer.correct) {
        Text {
            attr {
                val label = "答错了　你选了 $letter"
                text(label); accessibility(label); marginTop(14f); fontWeightBold(); fontSize(23f)
                color(if (p.state.night) Color(0xFFFFB798) else Color(0xFFAC391E))
            }
        }
        paragraph(p, selected.text, letter)
        paragraph(p, selected.mistake.orEmpty())
    }
    View {
        attr { marginTop(16f); padding(16f); borderRadius(14f); backgroundColor(p.colors.answerPaper) }
        Text {
            attr {
                val label = (if (answer.correct) "答对了　" else "正确答案　") + item.correct.uppercase()
                text(label); accessibility(label); fontWeightBold(); fontSize(20f); color(p.colors.success)
            }
        }
        heading(p, item.answer.text, 18f, 6f)
        paragraph(p, item.reason)
    }
    val record = v.progress?.mistake(item)?.history
    if (record != null) {
        val status = if (record.last.correct) "已纠正" else "待重练"
        caption(p, "当前$status，累计答错 ${record.wrong} 次", 12f)
        if (record.errorMode != null) caption(p, "最近一次错选来自${record.errorSource}。", 4f)
    }
    if (v.screen == Screen.QUESTION) {
        val r = v.round ?: return
        action(p, if (r.answers.size == r.queue.size) "查看结果" else "下一题") { advance(v.epoch) }
    } else {
        action(p, "返回结果") { back() }
    }
    View { attr { height(20f) } }
    divider(p)
    heading(p, "回看题目", 18f, 18f)
    if (item.media != null) picture(p, v, item, p.pageData.pageViewWidth.coerceIn(280f, 540f).let {
        it - if (it < 360f) 40f else 48f
    })
    paragraph(p, item.stem)
    val others = item.options.filter { it.id != item.correct && it.id != answer.option }
    if (others.isNotEmpty()) {
        vbind({ p.practice.details }) {
            val open = p.practice.details
            action(p, if (open) "收起其他错因" else "查看其他错因", false) { details(v.epoch) }
            if (open) others.forEach { opt ->
                paragraph(p, opt.text, opt.id.uppercase())
                paragraph(p, opt.mistake.orEmpty())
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
            it - if (it < 360f) 40f else 48f
        })
    }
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
        action(p, "重练错题") { setup(Mode.REVIEW) }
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
