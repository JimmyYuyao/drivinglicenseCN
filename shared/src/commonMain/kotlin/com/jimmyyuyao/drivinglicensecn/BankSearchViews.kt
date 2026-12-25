package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.jimmyyuyao.drivinglicensecn.domain.bank.BankStatus
import com.jimmyyuyao.drivinglicensecn.domain.bank.SearchHit
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.directives.vbind
import com.tencent.kuikly.core.timer.setTimeout
import com.tencent.kuikly.core.views.*

/** The native editor owns its text, composition and selection until an explicit replacement. */
internal class BankEditor(private val page: StudyHomePage) {
    var field: InputView? = null
    var mount = 0L

    fun dismiss() {
        field?.blur()
        page.bankKeyboardHeight = 0f
    }

    fun release() {
        val old = field ?: return
        field = null
        old.blur()
        page.bankKeyboardHeight = 0f
    }

    fun replace(text: String) {
        if (!page.onBankLanding) return
        release()
        page.update { findQuestions(text) }
        page.bankInputGeneration++
    }
}

internal fun Panel.bankLanding(
    p: StudyHomePage, width: Float, inset: Float, header: Panel.() -> Unit, extras: Panel.() -> Unit,
) {
    View {
        attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(10f) }
        header()
        View {
            attr { height(52f); flexDirectionRow(); alignItemsCenter(); borderRadius(15f); backgroundColor(p.colors.tile) }
            View {
                attr { size(21f, 21f); marginLeft(13f); marginRight(7f) }
                View {
                    attr {
                        size(15f, 15f); borderRadius(8f)
                        border(Border(2f, BorderStyle.SOLID, p.colors.rim))
                    }
                }
                View {
                    attr {
                        absolutePosition(top = 15f, left = 11f); size(9f, 2f); transform(Rotate(45f))
                        borderRadius(1f); backgroundColor(p.colors.rim)
                    }
                }
            }
            val editor = p.bankEditor
            vbind({ p.bankInputGeneration }) {
                val token = ++editor.mount
                val initial = p.state.search?.input.orEmpty()
                var seed = true
                Input {
                    val field = this
                    editor.field = field
                    fun current() = p.onBankLanding && editor.field === field
                    attr {
                        flex(1f); height(50f); fontSize(if (width < 360f) 15f else 16f)
                        if (seed) { text(initial); seed = false }
                        color(p.colors.ink); tintColor(p.colors.rim); placeholderColor(p.colors.muted)
                        placeholder("搜题号、考点或题干"); accessibility("搜题号、考点或题干")
                        returnKeyTypeSearch(); imeNoFullscreen(true); enablePinyinCallback(false)
                    }
                    event {
                        textDidChange(false) { change ->
                            if (current()) p.update { findQuestions(change.text) }
                        }
                        inputReturn { if (current()) editor.dismiss() }
                        inputBlur { if (current()) p.bankKeyboardHeight = 0f }
                        keyboardHeightChange(false) { if (current()) p.bankKeyboardHeight = it.height.coerceAtLeast(0f) }
                    }
                }
                View {
                    attr {
                        size(48f, 48f); allCenter()
                        accessibilityRole(AccessibilityRole.BUTTON); accessibility("清空搜索")
                    }
                    event { click { if (editor.mount == token && editor.field != null && p.onBankLanding) editor.replace("") } }
                    Text { attr { text("×"); fontSize(23f); color(p.colors.muted) } }
                }
            }
        }
    }
    vbind({ listOf(p.state.search, p.state.page, p.state.snapshot) }) {
        val state = p.state
        val offsets = p.bankOffsets
        val token = ++offsets.landingGeneration
        val saved = offsets.landingY
        fun current() = p.onBankLanding && token == offsets.landingGeneration &&
            p.state.search === state.search && p.state.page == state.page && p.state.region == state.region
        Scroller {
            attr { flex(1f) }
            val scroller = this
            var restoring = saved > 0f
            event {
                scroll { if (current() && !restoring) offsets.landingY = it.offsetY.coerceAtLeast(0f) }
                if (restoring) contentSizeChanged { _, height ->
                    setTimeout(16) {
                        if (current() && restoring) {
                            restoring = false
                            scroller.setContentOffset(0f, minOf(saved, (height - scroller.frame.height).coerceAtLeast(0f)), false)
                        }
                    }
                }
            }
            View {
                attr { width(width); alignSelfCenter(); paddingLeft(inset); paddingRight(inset); paddingBottom(24f) }
                if (state.searching) {
                    searchResults(p, ::current)
                } else {
                    if (state.snapshot.status == BankStatus.AVAILABLE) {
                        heading(p, "试试这些词", 18f, 10f)
                        View {
                            attr { flexDirectionRow(); marginTop(10f); marginBottom(6f) }
                            for ((index, word) in listOf("会车", "实习期", "T162", "C1").withIndex()) {
                                View {
                                    attr {
                                        flex(if (index == 1 || index == 2) 1.2f else 1f)
                                        if (index > 0) marginLeft(6f)
                                        minHeight(48f); borderRadius(14f); allCenter(); backgroundColor(p.colors.tile)
                                        accessibilityRole(AccessibilityRole.BUTTON); accessibility("查找$word")
                                    }
                                    event { click { if (current()) p.bankEditor.replace(word) } }
                                    Text {
                                        attr { text(word); textAlignCenter(); fontWeightMedium(); fontSize(15f); color(p.colors.rim) }
                                    }
                                }
                            }
                        }
                        extras()
                    }
                    bankDirectory(p, ::current)
                }
                // Some hosts overlay the keyboard rather than resizing the root view.
                View { attr { height(p.bankKeyboardHeight) } }
            }
        }
    }
}

private fun Panel.searchResults(p: StudyHomePage, current: () -> Boolean) {
    val state = p.state
    val search = state.search ?: return
    val count = search.hits.size
    val page = state.page
    caption(p, when {
        state.snapshot.status != BankStatus.AVAILABLE -> state.bankStatus
        count == 0 -> "当前范围没有匹配的题目。换个词，或核对考试地和题号。"
        else -> "找到 $count 题　　第 ${page + 1} / ${state.pages} 页"
    }, 8f)
    if (count == 0) {
        View {
            attr {
                height(50f); marginTop(16f); backgroundColor(p.colors.tile); borderRadius(14f); allCenter()
                accessibilityRole(AccessibilityRole.BUTTON); accessibility("清除并返回题库")
            }
            event { click { if (current()) p.bankEditor.replace("") } }
            Text { attr { text("清除并返回题库"); color(p.colors.rim); fontSize(16f); fontWeightMedium() } }
        }
        return
    }
    val size = StudyState.PAGE_SIZE
    search.hits.drop(page * size).take(size).forEach { searchRow(p, it, current) }
    if (state.pages > 1) {
        View {
            attr { flexDirectionRow(); justifyContentSpaceBetween(); alignItemsCenter(); marginTop(16f) }
            pageButton(p, "上一页", page - 1, current)
            caption(p, "${page + 1} / ${state.pages}")
            pageButton(p, "下一页", page + 1, current)
        }
    }
}

private fun Panel.searchRow(p: StudyHomePage, hit: SearchHit, current: () -> Boolean) {
    val item = hit.item
    val ref = item.ref(p.state.snapshot.version)
    val scope = item.scope.label
    val detail = "$scope · ${hit.field.label}命中"
    View {
        attr {
            paddingTop(16f); paddingBottom(15f); minHeight(52f)
            accessibilityRole(AccessibilityRole.BUTTON)
            accessibility("${item.id}，${item.category}，$detail，${item.stem}")
        }
        event { click { if (current()) p.update { open(ref) } } }
        View {
            attr { flexDirectionRow(); alignItemsCenter() }
            Text { attr { text(item.id); fontSize(17f); fontWeightBold(); color(p.colors.rim) } }
            View {
                attr {
                    marginLeft(8f); paddingLeft(7f); paddingRight(7f); paddingTop(3f); paddingBottom(3f)
                    borderRadius(7f); backgroundColor(p.colors.tile)
                }
                Text { attr { text(item.category); fontSize(13f); color(p.colors.ink); fontWeightMedium() } }
            }
            Text { attr { marginLeft(8f); flex(1f); text(detail); fontSize(14f); color(p.colors.muted) } }
            Text { attr { text("›"); fontSize(23f); color(p.colors.rim) } }
        }
        val media = item.media
        if (media != null) Image {
            // No thumbnail callback can unlock a detail or retire an asset.
            attr {
                marginTop(10f); size(128f, 72f); borderRadius(8f); backgroundColor(Color.WHITE)
                resizeContain(); src(media); accessibility(item.alt.orEmpty())
            }
        }
        Text { attr { marginTop(7f); text(item.stem); fontSize(17f); lineHeight(26f); color(p.colors.ink) } }
    }
    divider(p)
}
