package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.practice.*
import com.jimmyyuyao.drivinglicensecn.domain.selftest.*
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.views.*

/** A preview is tied to what was actually shown. No additional journal or draft. */
internal data class RetryPreview(val plan: RetryPlan, val batch: Int? = null, val notice: String = "")

private fun Panel.retryButton(
    p: StudyHomePage, title: String, solid: Boolean = false, enabled: Boolean = true, clickAction: () -> Unit,
) {
    View {
        attr {
            minHeight(52f); paddingLeft(8f); paddingRight(8f); borderRadius(14f); allCenter()
            backgroundColor(if (solid && enabled) p.colors.accent else p.colors.tile)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility(if (enabled) title else "$title，暂不可用")
        }
        event { click { if (enabled && p.practice.ready) clickAction() } }
        Text {
            attr {
                text(title); fontSize(16f); fontWeightSemiBold(); textAlignCenter()
                color(if (!enabled) p.colors.muted else if (solid) p.colors.onAccent else p.colors.rim)
            }
        }
    }
}

internal fun Panel.retryEntry(p: StudyHomePage, exam: Boolean) {
    val plan = p.currentRetryPlan()
    if (plan == null) {
        caption(p, if (p.practice.busy) "正在核对记录…" else "暂时无法核对待重练题目。", 14f)
        return
    }
    val count = plan.positions.size
    val origin = if (exam) "本卷" else "本轮"
    val detail = buildList {
        if (plan.corrected > 0) add("已纠正 ${plan.corrected} 题")
        if (plan.unavailable > 0) add("暂不可用 ${plan.unavailable} 题")
    }.joinToString("，")
    if (count == 0) {
        if (detail.isNotEmpty()) caption(p, detail + "。", 14f)
        return
    }
    View {
        attr { backgroundColor(p.colors.tile); borderRadius(16f); marginTop(16f); padding(14f) }
        heading(p, "${origin}还有 $count 道错题待重练", 17f)
        if (detail.isNotEmpty()) caption(p, detail, 5f)
        if (count > Practice.LIMIT) caption(p, "每轮最多 10 题，可选择题号。", 5f)
        View { attr { height(12f) } }
        retryButton(p, "重练${origin}错题　$count 题", solid = true) { p.openRetry(plan) }
    }
}

private fun List<Int>.positionsText() = joinToString("、", "第 ", " 题")

internal fun Panel.retryPreview(p: StudyHomePage, preview: RetryPreview, w: Float, inset: Float) {
    val plan = preview.plan
    val exam = plan.origin == MistakeOrigin.TEST
    val origin = if (exam) "本卷" else "本轮"
    val selected = preview.batch?.let { plan.batches.getOrNull(it) }
    val previous = plan.previous
    val busy = p.practice.busy
    val changed = !busy && p.currentRetryPlan() != plan
    val cancel = if (exam) "返回成绩" else "返回结果"
    View {
        attr {
            width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset)
            flexDirectionRow(); alignItemsCenter(); justifyContentSpaceBetween()
        }
        View {
            attr {
                height(54f); paddingRight(16f); allCenter()
                accessibilityRole(AccessibilityRole.BUTTON); accessibility(cancel)
            }
            event { click { p.closeRetry(preview) } }
            Text { attr { text("‹  $cancel"); fontSize(17f); color(p.colors.ink) } }
        }
        heading(p, plan.region?.label ?: "仅全国", 16f)
    }
    Scroller {
        attr { flex(1f) }
        View {
            attr { width(w); alignSelfCenter(); padding(inset); paddingBottom(32f) }
            heading(p, "重练${origin}错题", 23f)
            if (changed) {
                paragraph(p, "记录或可用题目已变化，请返回核对后重新选择。")
            } else if (selected == null) {
                caption(p, "按原题号选择一组，每次最多 10 题。", 12f)
                plan.batches.forEachIndexed { index, positions ->
                    View { attr { marginTop(14f) } }
                    retryButton(p, "第 ${index + 1} 组　${positions.size} 题", enabled = !busy) {
                        p.pickRetry(preview, index)
                    }
                    caption(p, positions.positionsText(), 6f)
                }
            } else {
                heading(p, selected.positionsText(), 19f, 18f)
                paragraph(p, "按原题顺序练 ${selected.size} 题。提交会更新日常练习和错题本。" +
                    if (exam) "原卷成绩不变。" else "")
                if (previous != null) View {
                    attr { marginTop(20f); padding(16f); backgroundColor(p.colors.tile); borderRadius(16f) }
                    heading(p, "手上还有一轮练习", 18f)
                    val left = previous.queue.size - previous.answers.size
                    paragraph(p, "${previous.city} · ${previous.mode.title}，已提交 ${previous.answers.size} / ${previous.queue.size} 题。")
                    caption(p, if (left == 0) "替换后将关闭最后一题的反馈，已提交记录保留。"
                        else "替换后，已提交记录保留，剩余 $left 题不能再续练。", 8f)
                }
                if (plan.batches.size > 1) {
                    View { attr { marginTop(16f) } }
                    retryButton(p, "重新选组", enabled = !busy) { p.pickRetry(preview, null) }
                }
            }
            if (preview.notice.isNotBlank()) caption(p, preview.notice, 14f)
        }
    }
    View {
        attr { width(w); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(12f) }
        divider(p)
        View {
            attr { flexDirectionRow(); marginTop(12f) }
            View {
                attr { flex(1f) }
                retryButton(p, if (changed) cancel else "取消", enabled = !busy) { p.closeRetry(preview) }
            }
            if (!changed && selected != null) View {
                attr { flex(1.45f); marginLeft(10f) }
                val label = when {
                    busy -> "正在保存…"
                    previous != null -> "替换并开始"
                    else -> "开始重练"
                }
                retryButton(p, label, solid = true, enabled = !busy) { p.confirmRetry(preview) }
            }
        }
    }
}

/** The result and the history list have independent scroll positions. */
internal class ResultScroll {
    private var last: Pair<Boolean, Long>? = null
    var y = 0f
    var generation = 0L
        private set

    fun clear() {
        last = null
        y = 0f
        generation++
    }

    fun attach(test: Boolean, id: Long): Long {
        val key = test to id
        if (last != key) {
            last = key
            y = 0f
        }
        return ++generation
    }
}

internal fun Panel.paperBreakdown(p: StudyHomePage, v: SelfTestSession, result: TestResult) {
    heading(p, "各类答题情况", 19f, 22f)
    View {
        attr { flexDirectionRow(); marginTop(12f); minHeight(34f); alignItemsCenter() }
        for ((i, label) in listOf("分类", "答对", "错选", "未答").withIndex()) Text {
            attr {
                flex(1f); text(label); fontSize(15f); color(p.colors.muted)
                if (i > 0) textAlignRight()
            }
        }
    }
    for (name in v.mode.quotas.keys) {
        val correct = result.byCategory.getValue(name)
        val wrong = result.wrongByCategory.getValue(name)
        val skipped = result.unansweredByCategory.getValue(name)
        divider(p)
        View {
            attr {
                flexDirectionRow(); minHeight(40f); alignItemsCenter()
                accessibility("$name，答对 $correct 题，错选 $wrong 题，未答 $skipped 题")
            }
            Text { attr { flex(1f); text(name); color(p.colors.ink); fontSize(16f) } }
            for ((i, value) in listOf(correct, wrong, skipped).withIndex()) Text {
                attr {
                    flex(1f); text(value.toString()); fontSize(16f); textAlignRight()
                    color(if (i == 1 && wrong > 0) p.colors.error else p.colors.ink)
                    if (value > 0) fontWeightSemiBold()
                }
            }
        }
    }
}

internal fun Panel.paperStrip(p: StudyHomePage, v: SelfTestSession, result: TestResult) {
    val mistakes = result.wrongIndices.toSet()
    val skipped = result.unansweredIndices.toSet()
    // Rows of twenty keep a long sheet readable even on narrow screens.
    for (row in (0 until v.mode.count).chunked(20)) View {
        attr { flexDirectionRow(); marginTop(5f); height(8f) }
        for (i in row) View {
            attr {
                flex(1f); if (i != row.first()) marginLeft(3f); borderRadius(2f)
                backgroundColor(when (i) {
                    in mistakes -> p.colors.error
                    in skipped -> p.colors.edge
                    else -> p.colors.accent
                })
            }
        }
    }
}
