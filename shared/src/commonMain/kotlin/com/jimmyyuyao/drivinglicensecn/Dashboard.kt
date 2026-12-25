package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.*
import com.jimmyyuyao.drivinglicensecn.domain.bank.*
import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

private fun Panel.label(p: StudyHomePage, value: String, size: Float, emphasis: Boolean = false) {
    Text {
        attr {
            text(value); accessibility(value); fontSize(size); fontWeightSemiBold()
            color(if (emphasis) p.colors.rim else p.colors.ink)
        }
    }
}

private fun Panel.icon(name: String, side: Float) {
    Image { attr { size(side, side); src("assets://home/$name.png"); resizeContain() } }
}

private fun Panel.cityHeader(p: StudyHomePage, width: Float) {
    val s = p.state
    View {
        attr { minHeight(58f); flexDirectionRow(); alignItemsCenter() }
        heading(p, if (s.directory) "题库" else s.title, if (width < 360f) 22f else 25f)
        Text {
            attr {
                flex(1f); marginLeft(8f); text(if (s.directory) "" else "C1/C2 初领"); accessibility(if (s.directory) "" else s.license)
                fontSize(if (width < 360f) 12f else 13f); color(p.colors.muted)
            }
        }
        View {
            attr {
                flexDirectionRow(); height(48f); alignItemsCenter()
                accessibilityRole(AccessibilityRole.BUTTON)
                accessibility("选择考试地，" + (p.state.region?.label ?: "未选择"))
            }
            event { click { p.update { chooseCity() } } }
            Image {
                attr {
                    size(18f, 18f); resizeContain(); marginRight(3f)
                    src(if (p.state.night) "assets://home/pin-bright.png" else "assets://home/pin-active.png")
                }
            }
            label(p, (s.region?.label ?: "选择考区") + " ▾", 14f, true)
        }
    }
}

private fun Panel.cities(p: StudyHomePage, width: Float, inset: Float) {
    Scroller {
        attr { flex(1f) }
        View {
            attr { width(width); padding(inset); alignSelfCenter() }
            heading(p, p.state.regionPrompt, 25f, 18f)
            caption(p, "C1/C2 初次申领 · 切换考试地不会替换练习或暂停计时。", 10f)
            for (city in listOf(ExamRegion.NANJING, ExamRegion.KUNSHAN, null)) {
                val name = city?.label ?: "仅全国"
                val selected = city == p.state.region
                View {
                    attr {
                        marginTop(16f); padding(16f); borderRadius(16f)
                        flexDirectionRow(); alignItemsCenter()
                        backgroundColor(if (selected) p.colors.answerPaper else p.colors.tile)
                        accessibilityRole(AccessibilityRole.BUTTON)
                        accessibility(name + if (selected) "，已选中" else "，未选中")
                    }
                    event { click { p.update { select(city) } } }
                    View {
                        attr { flex(1f) }
                        heading(p, name, 19f)
                        caption(p, when (city) {
                            ExamRegion.NANJING -> "全国、江苏全省、南京"
                            ExamRegion.KUNSHAN -> "全国、江苏全省、苏州全市及适用昆山"
                            null -> "暂不加入地方题"
                        }, 4f)
                    }
                    label(p, if (selected) "●" else "○", 20f, true)
                }
            }
            View {
                attr {
                    height(52f); marginTop(20f); allCenter()
                    accessibilityRole(AccessibilityRole.BUTTON); accessibility("取消")
                }
                event { click { p.update { back() } } }
                label(p, "取消", 16f, true)
            }
        }
    }
}

private val Round.continueLabel get() = if (region == null) "继续练习（仅全国）" else "继续${city}练习"

private fun Panel.task(p: StudyHomePage, w: Float, mode: HomeTask) {
    val view = p.practice
    val s = p.state
    val paper = view.progress?.ledger?.draft?.paper
    val r = view.round
    val token = p.exam.epoch
    val test = mode == HomeTask.RESUME_TEST && paper != null
    val continuing = mode == HomeTask.RESUME_PRACTICE && r != null
    val title = when {
        test -> paper!!.region.label + if (paper.mode == TestMode.LONG) " · 长卷" else " · 短测"
        continuing -> r!!.mode.title
        mode == HomeTask.START -> "日常练习"
        mode == HomeTask.UNAVAILABLE -> "题库状态"
        else -> "本机学习记录"
    }
    val button = when {
        test -> if (s.region != null && s.region != paper!!.region) "切回${paper.region.label}并续考"
            else "继续${paper!!.region.label}自测"
        continuing -> if (s.region != null && r!!.region != null && s.region != r.region) "切回${r.city}并继续" else r!!.continueLabel
        mode == HomeTask.START -> "开始练习"
        else -> ""
    }
    val inset = if (p.pageData.pageViewWidth < 360f) 13f else 18f
    val bleed = w + inset * 2
    Image {
        attr {
            marginLeft(-inset); width(bleed); height(bleed * 0.526f)
            backgroundColor(p.colors.lake); src(p.state.cover); resizeCover()
        }
    }
    View {
        attr {
            marginTop(-10f); marginLeft(-inset); width(bleed); paddingLeft(inset); paddingRight(inset)
            paddingTop(15f); borderRadius(18f); backgroundColor(p.colors.paper)
        }
        View {
            attr { flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween() }
            heading(p, title, if (w < 310f) 17f else 18f)
            if (test) {
                Text {
                    attr {
                        val time = "剩余 " + duration(p.remaining)
                        text(time); accessibility(time); fontSize(18f); fontWeightBold(); color(p.colors.rim)
                    }
                }
            } else if (continuing) {
                caption(p, "已答 ${r!!.answers.size} / ${r.queue.size} 题")
            } else if (mode == HomeTask.START) {
                caption(p, "每轮最多 ${minOf(Practice.LIMIT, s.snapshot.items.size)} 题")
            }
        }
        if (test) caption(p, "已答 ${paper!!.rows.count { it.option != null }} / ${paper.mode.count} 题", 3f)
        if (continuing) caption(p, r!!.filter.description + if (r.feedback) " · 待看反馈" else "", 3f)
        if (button.isNotEmpty()) {
            View {
                attr {
                    minHeight(52f); marginTop(10f); borderRadius(15f); allCenter()
                    backgroundColor(p.colors.accent); accessibilityRole(AccessibilityRole.BUTTON); accessibility(button)
                }
                event {
                    click {
                        if (p.practice.epoch == view.epoch && p.state.homeTask(p.practice, p.remaining) == mode) {
                            if (test) p.testAction(token, TestAction.Resume)
                            else p.practiceAction { if (continuing) resume() else setup() }
                        }
                    }
                }
                Text { attr { text("$button  →"); color(p.colors.onAccent); fontWeightBold(); fontSize(17f) } }
            }
        } else {
            caption(p, when {
                mode == HomeTask.UNAVAILABLE -> s.bankStatus
                view.problem -> "进度待核对"
                view.busy -> "正在核对…"
                else -> "等待确认"
            }, 8f)
        }
    }
}

private fun Panel.shortcut(p: StudyHomePage, title: String, asset: String, enabled: Boolean, clickAction: () -> Unit) {
    View {
        attr {
            flex(1f); allCenter(); minHeight(78f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(title + if (enabled) "" else "，暂不可用")
        }
        event { click { if (enabled) clickAction() } }
        View {
            attr { opacity(if (enabled) 1f else 0.48f) }
            icon(asset, 39f)
        }
        Text {
            attr {
                text(title); marginTop(6f); fontSize(if (p.largeType) 16f else if (p.pageData.pageViewWidth < 360f) 13f else 14f)
                fontWeightSemiBold(); color(if (enabled) p.colors.ink else p.colors.muted)
            }
        }
    }
}

private fun Panel.feature(p: StudyHomePage, image: Boolean, count: Int, narrow: Boolean) {
    val title = if (image) "看图速记" else "江苏法规"
    val choose = !image && p.state.region == null
    val subtitle = when {
        choose -> "先选考区"
        count == 0 -> "暂无可用题"
        image -> "$count 题"
        else -> "全省 $count 题"
    }
    val epoch = p.review.epoch
    View {
        attr {
            flex(1f); height(94f); borderRadius(16f); justifyContentCenter()
            if (!image) marginLeft(10f)
            backgroundColor(if (image) p.colors.blue else p.colors.gold)
            paddingLeft(if (narrow) 10f else 13f)
            accessibilityRole(AccessibilityRole.BUTTON); accessibility("$title，$subtitle")
        }
        event {
            click {
                if (choose) p.update { chooseCity() }
                else if (count > 0) p.reviewAction(epoch) {
                    if (image) openImages(it) else openRange(it, Filter(ContentScope.JIANGSU))
                }
            }
        }
        val side = if (narrow) 49f else 61f
        Image {
            attr {
                absolutePosition(right = 2f, bottom = 4f)
                size(side, side); resizeContain()
                src(if (image) "assets://home/signal.png" else "assets://home/bridge.png")
            }
        }
        label(p, title, if (narrow) 15f else 16f)
        Text { attr { text(subtitle); marginTop(7f); fontSize(12f); color(p.colors.muted) } }
    }
}

private fun Panel.sectionTitle(p: StudyHomePage, title: String, see: String, perform: () -> Unit) {
    View {
        attr { marginTop(10f); flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween() }
        heading(p, title, 18f)
        View {
            attr { height(48f); allCenter(); accessibility(see); accessibilityRole(AccessibilityRole.BUTTON) }
            event { click { perform() } }
            label(p, "$see  ›", 14f, true)
        }
    }
}

internal fun Panel.comparisonEntry(p: StudyHomePage, width: Float, preview: Boolean) {
    val groups = p.comparisonCatalog.groups
    val token = p.compare.epoch
    val label = if (groups.isEmpty()) "查看目录" else "全部 ${groups.size} 组"
    sectionTitle(p, "易混对照", label) { p.compareAction(token) { open() } }
    if (!preview) return
    val pair = groups.firstOrNull { it.firstId == "T039" } ?: return
    val items = p.state.snapshot.items
    val first = items.firstOrNull { it.id == pair.firstId }?.media ?: return
    val second = items.firstOrNull { it.id == pair.secondId }?.media ?: return
    View {
        attr {
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("对照${pair.title}，${pair.firstId} 和 ${pair.secondId}")
        }
        event { click { p.compareAction(token) { open(it, pair) } } }
        vbind({ p.hiddenPreview != pair.id }) {
            if (p.hiddenPreview != pair.id) View {
                attr { flexDirectionRow(); borderRadius(14f); backgroundColor(p.colors.tile) }
                for (url in listOf(first, second)) {
                    Image {
                        attr { size(width / 2f, width * 9f / 32f); src(url); resizeContain() }
                        // Only the preview failed. The original question may still be usable.
                        event {
                            loadFailure {
                                if (!p.compare.active && p.compare.epoch == token && !p.state.directory)
                                    p.hiddenPreview = pair.id
                            }
                        }
                    }
                }
            }
        }
        View {
            attr { minHeight(48f); flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween() }
            label(p, pair.title, 16f)
            caption(p, "两道图题  ›")
        }
    }
    divider(p)
}

private fun Panel.learning(p: StudyHomePage, w: Float) {
    val v = p.practice
    val bank = p.state.snapshot
    val progress = v.confirmedFor(bank.version)
    val ready = progress != null
    val reviewEpoch = p.review.epoch
    val testEpoch = p.exam.epoch
    val catalog = p.catalog
    val errors = if (ready) catalog.group(Filter(), false) else emptyList()
    val mode = p.state.homeTask(v, p.remaining)
    task(p, w, mode)
    if (v.problem) issue(p)
    else if (v.notice.isNotBlank()) caption(p, v.notice, 10f)
    if (mode == HomeTask.UNAVAILABLE) {
        if (v.progress?.ledger?.draft != null) caption(p, "暂时无法核验自测题目，草稿保留，恢复题库后可重试。", 10f)
        return
    }
    if (progress != null) {
        val covered = bank.items.count { progress.matches(it) != null }
        val round = progress.round
        if (round != null && mode == HomeTask.RESUME_TEST) View {
            attr { flexDirectionRow(); alignItemsCenter(); marginTop(5f) }
            View {
                attr { flex(1f) }
                heading(p, "${round.city}练习 · ${round.answers.size}/${round.queue.size}", 15f)
                caption(p, when {
                    !round.feedback -> round.mode.title
                    p.largeType -> "待看反馈"
                    else -> round.mode.title + " · 待看反馈"
                })
            }
            val cta = if (round.region != null && p.state.region != null && round.region != p.state.region)
                "切回${round.city}并继续" else round.continueLabel
            View {
                attr { minHeight(48f); marginLeft(6f); allCenter(); accessibilityRole(AccessibilityRole.BUTTON); accessibility(cta) }
                event { click { if (v.epoch == p.practice.epoch) p.practiceAction { resume() } } }
                label(p, if (round.region == null) "继续练习" else cta, 14f, true)
            }
        }
        View {
            attr { flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween(); marginTop(14f) }
            label(p, "已练 $covered / ${bank.items.size} 题", 14f)
            Text {
                attr {
                    val pending = "待重练 ${errors.size} 题"
                    text(pending); accessibility(pending); fontSize(14f); fontWeightSemiBold()
                    color(if (errors.isEmpty()) p.colors.muted else p.colors.error)
                }
            }
        }
        progressLine(p, bank.items.size, covered, w)
    } else caption(p, p.state.bankStatus, 12f)
    if (p.state.region == null) caption(p, "当前仅全国题，选择南京或昆山后加入地方题。", 10f)
    if (bank.missingCount > 0) caption(p, "已移除 ${bank.missingCount} 道缺图题，请更新应用。", 8f)
    fun Panel.practiceLinks() {
        shortcut(p, "练习设置", "route", ready) { p.practiceAction { setup() } }
        shortcut(p, "限时自测", "timer", ready && progress?.ledger?.draft == null) {
            p.testAction(testEpoch, TestAction.Open)
        }
    }
    fun Panel.reviewLinks() {
        shortcut(p, "错题本", "book", ready) { p.reviewAction(reviewEpoch) { open(it, true) } }
        shortcut(p, "背诵卡", "recall", true) { p.reviewAction(reviewEpoch) { open(it, false) } }
    }
    View {
        attr { flexDirectionRow(); marginTop(14f) }
        practiceLinks()
        if (!p.largeType) reviewLinks()
    }
    if (p.largeType) View {
        attr { flexDirectionRow(); marginTop(4f) }
        reviewLinks()
    }
    View { attr { height(6f); marginTop(10f); backgroundColor(p.colors.tile) } }
    comparisonEntry(p, w, true)
    sectionTitle(p, "专项学习", "全部题库") { p.update { dashboard(true) } }
    View {
        attr { flexDirectionRow() }
        feature(p, true, catalog.images.size, w < 325f)
        feature(p, false, bank.groups[ContentScope.JIANGSU].orEmpty().size, w < 325f)
    }
    if (errors.isNotEmpty()) {
        sectionTitle(p, "最近错题", "错题本") { p.reviewAction(reviewEpoch) { open(it, true) } }
        for (row in errors.take(2)) {
            val q = row.item
            val ref = q.ref(bank.version)
            mistakeRow(p, row) { p.reviewAction(reviewEpoch) { open(it, true).inspect(it, ref) } }
        }
    }
    Text {
        attr {
            val value = "非官方学习题 · ${bank.version} · 核查 ${bank.asOf}"
            text(value); accessibility(value)
            fontSize(if (w < 325f) 12f else 13f); marginTop(9f); color(p.colors.muted)
        }
    }
    caption(p, "本版仅覆盖部分考点，暂缺现场急救题。", 14f)
}

internal fun Panel.bottomNav(p: StudyHomePage, active: Int) {
    val examEpoch = p.exam.epoch
    divider(p)
    View {
        attr { flexDirectionRow(); height(64f); backgroundColor(p.colors.paper); paddingLeft(12f); paddingRight(12f) }
        listOf("学习" to "home", "题库" to "bank", "成绩" to "score").forEachIndexed { i, (title, asset) ->
            val selected = i == active
            View {
                attr {
                    flex(1f); allCenter()
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility((if (i == 2) "自测成绩" else title) + when {
                        selected -> "，已选中"
                        i == 2 && !p.practice.ready -> "，暂不可用"
                        else -> ""
                    })
                }
                event {
                    click {
                        val current = if (active == 2) p.exam.page == TestPage.HISTORY && p.exam.epoch == examEpoch
                            else !p.exam.active && p.practice.screen == Screen.HOME && !p.review.active && !p.compare.active &&
                                !p.state.choosingCity && p.state.selected == null && p.state.group == null &&
                                p.state.directory == (active == 1)
                        if (!selected && current) {
                            p.homeOffset = 0f
                            if (active == 2) p.testAction(examEpoch, TestAction.Back)
                            if (!p.exam.active && p.practice.screen == Screen.HOME && !p.review.active && !p.compare.active) {
                                if (i == 2) {
                                    if (p.practice.ready) {
                                        p.update { dashboard(false) }
                                        p.testAction(p.exam.epoch, TestAction.History)
                                    }
                                } else p.update { dashboard(i == 1) }
                            }
                        }
                    }
                }
                Image {
                    attr {
                        val suffix = when {
                            p.state.night -> if (selected) "-bright" else "-dark"
                            selected -> "-active"
                            else -> ""
                        }
                        size(23f, 23f); src("assets://home/$asset$suffix.png"); resizeContain()
                    }
                }
                Text {
                    attr {
                        text(title); fontSize(13f); marginTop(3f); fontWeightSemiBold()
                        color(if (selected) p.colors.rim else p.colors.muted)
                    }
                }
            }
        }
    }
}

internal fun Panel.studyDashboard(p: StudyHomePage, width: Float, inset: Float) {
    if (p.state.choosingCity) {
        cities(p, width, inset)
        return
    }
    if (p.state.directory) {
        bankLanding(p, width, inset, header = { cityHeader(p, width) }, extras = {
            comparisonEntry(p, width - 2 * inset, false)
        })
        bottomNav(p, 1)
        return
    }
    Scroller {
        attr { flex(1f) }
        val dashboard = this
        val offset = p.homeOffset
        val token = ++p.homeGeneration
        fun current() = token == p.homeGeneration && !p.review.active && !p.exam.active &&
            !p.compare.active && p.practice.screen == Screen.HOME && !p.state.directory && !p.state.choosingCity
        var restored = offset == 0f
        event {
            scroll { if (current() && restored) p.homeOffset = it.offsetY.coerceAtLeast(0f) }
            if (offset > 0f) contentSizeChanged { _, height ->
                setTimeout(16) {
                    if (current() && !restored && height > dashboard.frame.height) {
                        restored = true
                        dashboard.setContentOffset(0f, minOf(offset, height - dashboard.frame.height), false)
                    }
                }
            }
        }
        View {
            attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(24f) }
            vbind({ p.state.region?.label.orEmpty() }) { cityHeader(p, width) }
            vbind({ listOf(p.practice, p.state.snapshot, p.state.region, p.remaining > 0) }) {
                learning(p, width - 2 * inset)
            }
        }
    }
    bottomNav(p, 0)
}
