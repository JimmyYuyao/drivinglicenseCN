package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.tencent.kuikly.core.directives.vbind
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vif
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

private fun duration(seconds: Int) =
    (seconds / 60).toString().padStart(2, '0') + ":" + (seconds % 60).toString().padStart(2, '0')

private fun Panel.testButton(
    p: StudyHomePage, label: String, action: TestAction, primary: Boolean = false,
    enabled: Boolean = true, selected: Boolean = false, city: ExamRegion? = null,
) {
    val epoch = p.exam.epoch
    val solid = (primary || selected) && enabled
    View {
        attr {
            height(52f); borderRadius(14f); allCenter()
            backgroundColor(if (solid && !p.practice.busy) p.colors.accent else p.colors.tile)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(label + when {
                !enabled || p.practice.busy -> "，暂不可用"
                selected -> "，已选中"
                else -> ""
            })
        }
        event {
            click {
                if (enabled && p.practice.ready && epoch == p.exam.epoch) {
                    if (city != null) p.update { select(city) } else p.testAction(epoch, action)
                }
            }
        }
        Text {
            attr {
                text(if (selected) "✓  $label" else label)
                fontSize(16f); fontWeightSemiBold()
                color(when {
                    !enabled || p.practice.busy -> p.colors.muted
                    solid -> Color.WHITE
                    else -> p.colors.rim
                })
            }
        }
    }
}

private fun Panel.rowOfActions(vararg items: Panel.() -> Unit) {
    View {
        attr { flexDirectionRow(); marginTop(12f) }
        items.forEachIndexed { i, content ->
            View {
                attr { flex(1f); if (i != 0) marginLeft(8f) }
                content()
            }
        }
    }
}

internal fun Panel.selfTestEntry(p: StudyHomePage) {
    val draft = p.practice.progress?.ledger?.draft
    if (!p.practice.ready) {
        caption(p, if (p.practice.busy) "正在核对自测进度…" else "核验进度后可自测和查看成绩。", 12f)
        return
    }
    if (draft != null) {
        val paper = draft.paper
        val label = if (p.state.region != null && p.state.region != paper.region)
            "切回${paper.region.label}并续考" else "继续${paper.region.label}自测"
        val count = paper.rows.count { it.option != null }
        View {
            attr { marginTop(14f); borderRadius(16f); backgroundColor(p.colors.tile); padding(14f) }
            View {
                attr { flexDirectionRow(); justifyContentSpaceBetween(); alignItemsCenter(); marginBottom(10f) }
                caption(p, "已答 $count / ${paper.mode.count} 题")
                Text { attr { val clock = "剩余 " + duration(p.remaining); text(clock); accessibility(clock); color(p.colors.rim); fontSize(17f); fontWeightBold() } }
            }
            testButton(p, label, TestAction.Resume, primary = true)
        }
        return
    }
    val token = p.exam.epoch
    View {
        attr {
            marginTop(12f); height(60f); paddingLeft(16f); paddingRight(16f)
            flexDirectionRow(); alignItemsCenter(); borderRadius(14f)
            border(Border(1.5f, BorderStyle.SOLID, p.colors.edge))
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("限时自测，20 题或 100 题")
        }
        event { click { p.testAction(token, TestAction.Open) } }
        Text { attr { text("限时自测"); flex(1f); fontSize(17f); fontWeightBold(); color(p.colors.ink) } }
        caption(p, "20 题 / 100 题")
        Text { attr { text("›"); marginLeft(14f); fontSize(26f); color(p.colors.rim) } }
    }
}

private fun Panel.testHeader(p: StudyHomePage, v: SelfTestSession, width: Float, inset: Float) {
    val back = when {
        p.practice.problem -> "返回首页"
        v.zoom -> "返回题目"
        v.page == TestPage.QUESTION -> "离开自测"
        v.page == TestPage.CLEAR || v.page == TestPage.RESULT && v.history != null -> "返回列表"
        v.page == TestPage.REVIEW -> "返回成绩"
        v.page == TestPage.SHEET -> "返回答题"
        v.running -> "取消"
        else -> "返回首页"
    }
    View {
        attr { backgroundColor(p.colors.sky); alignItemsCenter() }
        View {
            attr {
                width(width); paddingLeft(inset); paddingRight(inset)
                flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
            }
            View {
                attr {
                    height(54f); paddingRight(14f); flexDirectionRow(); alignItemsCenter()
                    opacity(if (p.practice.busy) 0.55f else 1f)
                    accessibilityRole(AccessibilityRole.BUTTON); accessibility(if (p.practice.busy) "保存中暂不可用" else back)
                }
                event { click { p.testAction(v.epoch, TestAction.Back) } }
                Text { attr { text("‹"); fontSize(29f); color(p.colors.ink) } }
                Text { attr { text(back); marginLeft(8f); fontSize(16f); color(p.colors.ink) } }
            }
            Text {
                attr {
                    val secs = p.remaining
                    val label = when {
                        v.page == TestPage.HISTORY || v.page == TestPage.CLEAR -> "自测成绩"
                        v.running -> (if (secs <= 60) "最后一分钟 " else "剩余 ") + duration(secs)
                        v.page == TestPage.REVIEW -> "第 ${v.index + 1} 题"
                        else -> v.region?.label ?: "选择考试地"
                    }
                    text(label); accessibility(label); fontWeightBold()
                    fontSize(if (v.running && secs > 60) 19f else 16f)
                    color(p.colors.ink)
                }
            }
        }
    }
}

internal fun Panel.selfTestScreen(p: StudyHomePage, width: Float, inset: Float) {
    val v = p.exam
    testHeader(p, v, width, inset)
    if (p.practice.problem) {
        View {
            attr { padding(inset) }
            heading(p, "进度待核对")
            paragraph(p, "尚未确认保存，计时不会暂停。重读后请核对上一步。")
            View {
                attr { marginTop(16f); height(52f); allCenter(); borderRadius(14f); backgroundColor(p.colors.accent)
                    accessibilityRole(AccessibilityRole.BUTTON); accessibility("重新读取记录") }
                event { click { if (p.practice.problem) p.flow.load() } }
                Text { attr { text("重新读取记录"); fontSize(17f); color(Color.WHITE) } }
            }
        }
        return
    }
    if (v.running || v.page == TestPage.SETUP || v.page == TestPage.CLEAR) {
        Text {
            attr {
                width(width); alignSelfCenter(); height(30f); textAlignCenter(); fontSize(14f); lineHeight(28f)
                val status = when {
                    p.practice.busy -> "正在保存，请稍候…"
                    v.notice.isNotBlank() -> "请核对当前进度"
                    v.running -> "进度已保存到本机"
                    else -> "仅保存在这台设备"
                }
                text(status); accessibility(status); color(p.colors.muted)
            }
        }
    }
    if (v.page == TestPage.SHEET) {
        testSheet(p, v, width, inset)
        return
    }
    Scroller {
        attr { flex(1f) }
        if (v.page == TestPage.HISTORY) {
            val list = this
            val offset = p.scoreOffset
            event {
                scroll { if (p.exam.epoch == v.epoch) p.scoreOffset = it.offsetY.coerceAtLeast(0f) }
                if (offset > 0f) contentSizeChanged { _, height ->
                    setTimeout(16) {
                        if (p.exam.epoch == v.epoch) list.setContentOffset(0f,
                            minOf(offset, (height - list.frame.height).coerceAtLeast(0f)), false)
                    }
                }
            }
        }
        View {
            attr { width(width); padding(inset); paddingBottom(32f); alignSelfCenter() }
            if (v.notice.isNotBlank()) caption(p, v.notice, 6f)
            when (v.page) {
                TestPage.SETUP -> testSetup(p, v)
                TestPage.QUESTION, TestPage.REVIEW -> testItem(p, v, width - 2 * inset)
                TestPage.HISTORY, TestPage.CLEAR -> scoreList(p, v)
                TestPage.SUBMIT, TestPage.QUIT, TestPage.ABANDON -> testConfirm(p, v)
                TestPage.RESULT -> testResult(p, v)
                else -> Unit
            }
        }
    }
    if (v.page == TestPage.QUESTION && !v.zoom) {
        View {
            attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
            divider(p)
            val previous: Panel.() -> Unit = {
                testButton(p, "上一题", TestAction.Go(v.index - 1), enabled = v.index > 0)
            }
            if (v.index == v.queue.lastIndex) {
                rowOfActions(previous, { testButton(p, "检查答题卡", TestAction.Sheet, primary = true) })
            } else {
                rowOfActions(previous, { testButton(p, "答题卡", TestAction.Sheet) }, {
                    testButton(p, "下一题", TestAction.Go(v.index + 1), primary = true)
                })
            }
        }
    }
}

private fun Panel.testSetup(p: StudyHomePage, v: SelfTestSession) {
    heading(p, "限时自测", 26f)
    caption(p, "非官方学习题，交卷后统一看解析。", 6f)
    if (v.region == null) {
        heading(p, "你在哪里考试？", 19f, 24f)
        rowOfActions({
            testButton(p, "南京", TestAction.Open, city = ExamRegion.NANJING)
        }, {
            testButton(p, "昆山", TestAction.Open, city = ExamRegion.KUNSHAN)
        })
        caption(p, "选好考试地后，才会加入适用的地方题。", 12f)
        return
    }
    for (mode in TestMode.entries) {
        val problem = mode.problem(p.state.snapshot, v.region)
        val chosen = v.mode == mode
        val label = "${mode.count} 题　${mode.seconds / 60} 分钟"
        View { attr { height(14f) } }
        testButton(p, label, TestAction.Configure(mode), enabled = problem == null, selected = chosen)
        if (problem != null) caption(p, problem, 6f)
    }
    heading(p, "判断 ${v.mode.judgments} 题　单选 ${v.mode.count - v.mode.judgments} 题", 19f, 22f)
    caption(p, "含 ${v.mode.quotas.getValue("地方")} 道地方性法规题。每题 ${v.mode.points} 分，未答计零，90 分为训练参考线。", 6f)
    paragraph(p, "可跳题、改选。离开后仍计时，到时自动交卷。重开应用可继续已保存的进度。")
    caption(p, "本机保留最近 20 场，错选进入错题本。题目可能重复，尚未覆盖急救、视频等内容。", 12f)
    View { attr { height(18f) } }
    testButton(p, "开始自测", TestAction.Start, primary = true,
        enabled = v.mode.problem(p.state.snapshot, v.region) == null)
}

private fun Panel.testConfirm(p: StudyHomePage, v: SelfTestSession) {
    if (v.page == TestPage.QUIT) {
        heading(p, "离开自测？", 24f)
        paragraph(p, "已答 ${v.answers.size} / ${v.queue.size} 题。离开后倒计时继续，到时自动交卷。")
        View { attr { height(20f) } }
        testButton(p, "稍后继续", TestAction.Later, primary = true)
        View { attr { height(12f) } }
        testButton(p, "继续答题", TestAction.Back)
        View { attr { height(12f) } }
        testButton(p, "放弃本卷", TestAction.Abandon)
        return
    }
    val quit = v.page == TestPage.ABANDON
    val pending = v.queue.size - v.answers.size
    heading(p, if (quit) "放弃这次自测？" else "确认交卷？", 24f)
    paragraph(p, "已答 ${v.answers.size} 题，还有 $pending 题未答。")
    caption(p, if (quit) "放弃后将清除本次作答，不计分。原练习不受影响。"
        else "未答题计零分。交卷后可查看解析，无法改选。", 10f)
    View { attr { height(22f) } }
    testButton(p, if (quit) "暂不放弃" else "确认交卷", if (quit) TestAction.Back else TestAction.Confirm, primary = true)
    View { attr { height(12f) } }
    testButton(p, if (quit) "确认放弃" else "返回检查", if (quit) TestAction.Confirm else TestAction.Back)
}

private fun Panel.testSheet(p: StudyHomePage, v: SelfTestSession, width: Float, inset: Float) {
    val pending = v.queue.size - v.answers.size
    View {
        attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
        if (v.notice.isNotBlank()) caption(p, v.notice, 6f)
        heading(p, "答题卡", 24f, 14f)
        caption(p, "✓ 已答 ${v.answers.size}　未答 $pending　边框为当前题", 6f)
    }
    Scroller {
        attr { flex(1f) }
        val scroller = this
        // Wait for the real viewport and keep the offset inside the last scrollable row.
        if (v.index >= 5) event {
            contentSizeChanged { _, height ->
                setTimeout(16) {
                    if (p.exam.epoch == v.epoch) {
                        val viewport = scroller.frame.height
                        val offset = (v.index / 5 * 58f - viewport / 2 + 25f)
                            .coerceIn(0f, (height - viewport).coerceAtLeast(0f))
                        scroller.setContentOffset(0f, offset, false)
                    }
                }
            }
        }
        View {
            attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset) }
            for (row in v.queue.indices.chunked(5)) {
                View {
                    attr { flexDirectionRow(); marginBottom(8f) }
                    for (i in row) {
                        val current = v.index == i
                        val done = v.queue[i] in v.answers
                        View {
                            attr {
                                flex(1f); height(50f); allCenter(); borderRadius(12f)
                                if (i != row.first()) marginLeft(8f)
                                backgroundColor(if (done) p.colors.accent else p.colors.tile)
                                if (current) border(Border(2.5f, BorderStyle.SOLID, if (done) p.colors.amber else p.colors.rim))
                                accessibilityRole(AccessibilityRole.BUTTON)
                                opacity(if (p.practice.busy) 0.55f else 1f)
                                accessibility(if (p.practice.busy) "保存中暂不可用" else "第 ${i + 1} 题，" + (if (done) "已答" else "未答") +
                                    if (current) "，当前题" else "")
                            }
                            event { click { if (p.practice.ready) p.testAction(v.epoch, TestAction.Go(i)) } }
                            Text {
                                attr {
                                    text("${i + 1}" + if (done) "✓" else "")
                                    color(if (done) Color.WHITE else p.colors.ink)
                                    fontSize(if (i >= 99 && done) 15f else 17f); fontWeightSemiBold()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    View {
        attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
        divider(p)
        rowOfActions({
            testButton(p, "首个未答", TestAction.Go(v.firstUnanswered), enabled = pending > 0)
        }, {
            testButton(p, "交卷", TestAction.Submit, primary = true)
        })
    }
}

private fun Panel.testFigure(p: StudyHomePage, v: SelfTestSession, item: BankItem, width: Float) {
    val media = item.media ?: return
    Image {
        attr {
            size(width, width * 0.64f); src(media); resizeContain()
            accessibility(item.alt.orEmpty())
        }
        event {
            loadSuccess { p.testAction(v.epoch, TestAction.Image(media)) }
            loadFailure {
                if (p.exam.acceptsImage(v.epoch, media, p.state.snapshot)) p.update { imageFailed(media) }
            }
        }
    }
}

private fun Panel.testItem(p: StudyHomePage, v: SelfTestSession, width: Float) {
    val item = v.current?.let(p.state.snapshot::find) ?: return
    if (v.zoom) {
        caption(p, "左右滑动查看题图")
        Scroller {
            attr { flexDirectionRow(); height(width * 1.38f); marginTop(12f); backgroundColor(Color.WHITE) }
            testFigure(p, v, item, width * 2f)
        }
        caption(p, item.alt.orEmpty(), 14f)
        return
    }
    val review = v.page == TestPage.REVIEW
    if (review) {
        val selected = item.options.find { it.id == v.choice }
        caption(p, "${item.id}　${item.scope.label}　${item.topic}")
        if (selected == null) heading(p, "此题未答", 23f, 10f)
        else {
            heading(p, "错选了 ${selected.id.uppercase()}", 23f, 10f)
            paragraph(p, selected.text)
            paragraph(p, selected.mistake.orEmpty())
            p.practice.progress?.mistake(item)?.let {
                caption(p, if (it.history.last.correct) "错题本中已纠正" else "错题本中待重练", 8f)
            }
        }
        View {
            attr { padding(16f); borderRadius(14f); marginTop(16f); backgroundColor(p.colors.answerPaper) }
            heading(p, "正确答案　${item.correct.uppercase()}　${item.answer.text}", 18f)
            paragraph(p, item.reason)
        }
        heading(p, "回看题目", 18f, 24f)
    } else {
        caption(p, "第 ${v.index + 1} / ${v.queue.size} 题　${item.kind}　${item.scope.label}")
    }
    if (item.media != null) {
        View {
            attr {
                marginTop(14f); borderRadius(12f); backgroundColor(Color.WHITE)
                accessibilityRole(AccessibilityRole.BUTTON); accessibility("放大题图，" + item.alt.orEmpty())
            }
            event { click { p.testAction(v.epoch, TestAction.Zoom) } }
            testFigure(p, v, item, width)
        }
        vif({ !p.exam.loaded }) { caption(p, "正在加载题图…", 8f) }
        vif({ p.exam.loaded }) { caption(p, "轻触图片查看大图", 6f) }
    }
    vif({ item.media == null || p.exam.loaded }) {
        heading(p, item.stem, if (review) 17f else 21f, 14f)
        View { attr { height(8f) } }
        for (option in item.options) {
            if (review) paragraph(p, option.text, option.id.uppercase())
            else answerChoice(p, option, { p.exam.choice == option.id }) {
                p.testAction(v.epoch, TestAction.Select(option.id))
            }
        }
        if (review) {
            View { attr { height(20f) } }
            vif({ !p.exam.expanded }) {
                testButton(p, "查看各项错因", TestAction.ToggleReasons)
            }
            vif({ p.exam.expanded }) {
                testButton(p, "收起各项错因", TestAction.ToggleReasons)
                for (opt in item.options.filterNot { it.id == item.correct }) {
                    paragraph(p, opt.mistake.orEmpty(), opt.id.uppercase())
                }
            }
            referenceInfo(p, item)
        }
    }
}

private fun Panel.testResult(p: StudyHomePage, v: SelfTestSession) {
    val result = v.result ?: return
    caption(p, "${if (result.timedOut) "到时自动交卷" else "已交卷"}　用时 ${duration(result.elapsedSeconds)}")
    heading(p, "${result.score} 分", 36f, 6f)
    val reached = if (result.score >= v.mode.passMark) "已达到" else "未达到"
    caption(p, "${reached}本次自测参考线（90 分）")
    heading(p, "答对 ${result.correct}　错选 ${result.wrong}　未答 ${result.unanswered}", 17f, 16f)
    caption(p, "非官方自测，仅供学习参考。错选进入错题本，未答不计错次。", 10f)
    heading(p, "各类答对情况", 19f, 22f)
    for ((name, total) in v.mode.quotas) {
        val count = result.byCategory.getValue(name)
        View {
            attr { flexDirectionRow(); alignItemsCenter(); height(36f) }
            Text { attr { width(53f); text(name); color(p.colors.ink); fontSize(16f) } }
            View {
                attr { flex(1f); flexDirectionRow(); height(6f); borderRadius(3f); backgroundColor(p.colors.edge) }
                if (count > 0) View {
                    attr { flex(count.toFloat()); borderRadius(3f); backgroundColor(p.colors.rim) }
                }
                if (count < total) View { attr { flex((total - count).toFloat()) } }
            }
            Text {
                attr {
                    text("$count / $total"); accessibility("$name $total 题，答对 $count 题")
                    width(66f); textAlignRight(); fontSize(15f); color(p.colors.ink)
                }
            }
        }
    }
    if (v.region != p.state.region) {
        caption(p, "请切回本卷考试地查看错选和未答。", 18f)
        View { attr { height(12f) } }
        testButton(p, "切回${v.region?.label}查看", TestAction.SwitchCity)
        return
    }
    if (v.queue.any { p.state.snapshot.find(it) == null })
        caption(p, "标为失效的题目已变更、缺图或不再可用，原成绩保留。", 12f)
    for ((label, indices) in listOf("错选" to result.wrongIndices, "未答" to result.unansweredIndices)) {
        if (indices.isEmpty()) continue
        heading(p, "$label ${indices.size} 题", 19f, 24f)
        for (row in indices.chunked(4)) {
            View {
                attr { flexDirectionRow(); marginTop(8f) }
                for (j in 0..3) {
                    val i = row.getOrNull(j)
                    View {
                        attr { flex(1f); if (j > 0) marginLeft(8f) }
                        if (i != null) {
                            val item = p.state.snapshot.find(v.queue[i])
                            testButton(p, if (item != null) "第${i + 1}题" else "${i + 1}失效",
                                TestAction.Review(i), enabled = item != null)
                        }
                    }
                }
            }
        }
    }
    View { attr { height(22f) } }
    testButton(p, if (v.history == null) "返回首页" else "返回成绩列表", TestAction.Back, primary = true)
}

internal fun Panel.scoreEntry(p: StudyHomePage) {
    vbind({ p.practice to p.state.snapshot.status }) {
        val view = p.practice
        val scores = view.progress?.ledger?.scores
        if (view.ready && scores != null) {
            if (p.state.snapshot.status != BankStatus.AVAILABLE && view.progress?.ledger?.draft != null)
                caption(p, "暂时无法核验自测题目，草稿保留，恢复题库后可重试。", 12f)
            testButton(p, if (scores.isEmpty()) "自测成绩" else "自测成绩　${scores.size} 场　›", TestAction.History)
        } else if (p.state.snapshot.status != BankStatus.AVAILABLE) {
            caption(p, view.notice.ifEmpty { "正在读取成绩…" }, 10f)
            if (view.problem) View {
                attr { height(50f); allCenter(); accessibility("重读记录"); accessibilityRole(AccessibilityRole.BUTTON) }
                event { click { p.flow.load() } }
                heading(p, "重读记录", 16f)
            }
        }
    }
}

private fun Panel.scoreList(p: StudyHomePage, v: SelfTestSession) {
    val ledger = p.practice.progress?.ledger ?: return
    val filter = v.history ?: return
    if (v.page == TestPage.CLEAR) {
        heading(p, "清空全部 ${ledger.scores.size} 场成绩？", 23f)
        paragraph(p, "南京和昆山的短测、长卷成绩及逐题明细都会删除，包含筛选外的成绩。清空后无法恢复。")
        caption(p, "保留错题记录、练习进度和正在计时的自测。", 12f)
        View { attr { height(18f) } }
        testButton(p, "取消", TestAction.Back, primary = true)
        View { attr { height(12f) } }
        testButton(p, "确认清空全部成绩", TestAction.Confirm)
        return
    }
    heading(p, "自测成绩", 24f)
    caption(p, "本机保留最近 20 场，按交卷顺序排列。时间为北京时间。", 6f)
    if (ledger.scores.isEmpty()) {
        heading(p, "还没有成绩", 19f, 30f)
        paragraph(p, "完成一场限时自测后，可以在这里回看错选和未答的题目。")
        return
    }
    rowOfActions(*listOf(null, ExamRegion.NANJING, ExamRegion.KUNSHAN).map { city ->
        val button: Panel.() -> Unit = {
            testButton(p, city?.label ?: "全部", TestAction.ScoresBy(city, filter.mode), selected = filter.city == city)
        }
        button
    }.toTypedArray())
    rowOfActions(*listOf(null, TestMode.SHORT, TestMode.LONG).map { mode ->
        val button: Panel.() -> Unit = {
            testButton(p, mode?.let { "${it.count}题" } ?: "不限", TestAction.ScoresBy(filter.city, mode),
                selected = filter.mode == mode)
        }
        button
    }.toTypedArray())
    val visible = ledger.visible(filter)
    if (visible.isEmpty()) caption(p, "这个范围还没有成绩。", 24f)
    var previous = ""
    for (score in visible) {
        val paper = score.paper
        val result = score.summary()
        val day = ChinaDate.today(score.finished)
        if (day != previous) heading(p, day, 18f, 22f)
        previous = day
        val time = duration(((86_400_000 - ChinaDate.untilMidnight(score.finished)) / 60_000))
        val title = "${paper.region.label}　${paper.mode.count} 题"
        val line = "用时 ${duration(result.elapsedSeconds)}　错选 ${result.wrong}　未答 ${result.unanswered}"
        val finish = if (score.timedOut) "到时交卷" else "主动交卷"
        View {
            attr {
                marginTop(10f); padding(14f); borderRadius(14f); backgroundColor(p.colors.tile)
                accessibilityRole(AccessibilityRole.BUTTON)
                opacity(if (p.practice.busy) 0.55f else 1f)
                accessibility(if (p.practice.busy) "保存中暂不可用" else "$day $time $title，${result.score} 分，$finish，$line，查看详情")
            }
            event { click { if (p.practice.ready) p.testAction(v.epoch, TestAction.Detail(paper.id)) } }
            View {
                attr { flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween() }
                heading(p, title, 17f)
                Text { attr { text("${result.score} 分 ›"); color(p.colors.rim); fontSize(21f); fontWeightBold() } }
            }
            caption(p, "$time　$finish", 6f)
            caption(p, line, 4f)
        }
    }
    View { attr { height(24f) } }
    testButton(p, "清空全部成绩", TestAction.Clear)
}
