package com.jimmyyuyao.drivinglicensecn

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion
import com.jimmyyuyao.drivinglicensecn.domain.StudyState
import com.tencent.kuikly.core.annotations.Page
import com.tencent.kuikly.core.base.*
import com.tencent.kuikly.core.base.attr.AccessibilityRole
import com.tencent.kuikly.core.nvi.serialization.json.JSONObject
import com.tencent.kuikly.core.pager.Pager
import com.tencent.kuikly.core.reactive.handler.observable
import com.tencent.kuikly.core.views.*

private class Palette(night: Boolean) {
    val paper = if (night) Color(0xFF0A1832) else Color.WHITE
    val sky = Color(if (night) 0xFF081D48 else 0xFFA9DFFF)
    val ink = Color(if (night) 0xFFF4F8FF else 0xFF102B4F)
    val muted = Color(if (night) 0xFFB6C8E6 else 0xFF51657E)
    val accent = Color(if (night) 0xFF225AD5 else 0xFF155BD7)
    val tile = Color(if (night) 0xFF16294C else 0xFFF4F8FF)
    val edge = Color(if (night) 0xFF3A547D else 0xFFD2DEEF)
    val radio = Color(if (night) 0xFFB4C9F2 else 0xFF8299B9)
    val rim = Color(if (night) 0xFF74BFFF else 0xFF155BD7)
    val amber = Color(if (night) 0xFFFFC25B else 0xFFED9C23)
}

private val dayColors = Palette(false)
private val nightColors = Palette(true)

@Page("StudyHome", supportInLocal = true)
internal class StudyHomePage : Pager() {
    private var state by observable(StudyState())
    private val colors get() = if (state.night) nightColors else dayColors

    override fun created() {
        super.created()
        state = state.withAppearance(pageData.params.optBoolean("isNightMode"))
    }

    override fun themeDidChanged(data: JSONObject) {
        state = state.withAppearance(data.optBoolean("isNightMode"))
    }

    override fun body(): ViewBuilder {
        val page = this
        val width = pageData.pageViewWidth.coerceIn(280f, 540f)
        val inset = if (width < 360f) 20f else 24f
        return {
            attr { backgroundColor(page.colors.paper) }
            Scroller {
                attr { flex(1f) }
                View {
                    attr { width(width); alignSelfCenter() }
                    cover(page, width, inset)
                    View {
                        attr {
                            backgroundColor(page.colors.paper)
                            marginTop(-16f)
                            borderRadius(16f)
                            padding(inset)
                        }
                        Text {
                            attr {
                                text(page.state.regionPrompt)
                                accessibility(page.state.regionPrompt)
                                color(page.colors.ink)
                                fontSize(if (width < 360f) 23f else 25f)
                                fontWeightBold()
                            }
                        }
                        View {
                            attr { flexDirectionRow(); marginTop(18f) }
                            cityButton(page, ExamRegion.NANJING)
                            cityButton(page, ExamRegion.KUNSHAN)
                        }
                        scope(page)
                    }
                }
            }
        }
    }

    private companion object {
        private fun ViewContainer<*, *>.cover(page: StudyHomePage, width: Float, inset: Float) {
            View {
                attr { height(width * 1008f / 1561f); backgroundColor(page.colors.sky) }
                Image {
                    attr {
                        absolutePositionAllZero()
                        src(page.state.cover)
                        resizeContain()
                    }
                }
                Text {
                    attr {
                        text(page.state.title)
                        accessibility(page.state.title)
                        marginLeft(inset)
                        marginTop(width * 0.048f)
                        fontSize((width * 0.11f).coerceIn(34f, 46f))
                        fontWeightExtraBold()
                        color(page.colors.ink)
                    }
                }
                Text {
                    attr {
                        text(page.state.license)
                        accessibility(page.state.license)
                        marginLeft(inset + 1f)
                        marginTop(3f)
                        fontSize(if (width < 360f) 14f else 16f)
                        fontWeightSemiBold()
                        color(page.colors.ink)
                    }
                }
            }
        }

        private fun ViewContainer<*, *>.cityButton(page: StudyHomePage, city: ExamRegion) {
            View {
                attr {
                    val selected = page.state.region == city
                    val palette = page.colors
                    flex(1f)
                    if (city == ExamRegion.KUNSHAN) marginLeft(12f)
                    height(70f)
                    borderRadius(16f)
                    paddingLeft(18f)
                    paddingRight(16f)
                    flexDirectionRow()
                    alignItemsCenter()
                    justifyContentSpaceBetween()
                    backgroundColor(if (selected) palette.accent else palette.tile)
                    border(Border(1.5f, BorderStyle.SOLID, if (selected) palette.rim else palette.edge))
                    accessibilityRole(AccessibilityRole.BUTTON)
                    accessibility(city.label + if (selected) "，已选中" else "，未选中")
                }
                event { click { page.state = page.state.select(city) } }
                Text {
                    attr {
                        text(city.label)
                        fontSize(20f)
                        fontWeightBold()
                        color(if (page.state.region == city) Color.WHITE else page.colors.ink)
                    }
                }
                View {
                    attr {
                        val selected = page.state.region == city
                        size(21f, 21f)
                        borderRadius(11f)
                        allCenter()
                        border(Border(1.6f, BorderStyle.SOLID, if (selected) Color.WHITE else page.colors.radio))
                        backgroundColor(if (selected) Color.WHITE else page.colors.tile)
                    }
                    Text {
                        attr {
                            text(if (page.state.region == city) "✓" else "")
                            fontSize(15f)
                            fontWeightBold()
                            color(page.colors.accent)
                        }
                    }
                }
            }
        }

        private fun ViewContainer<*, *>.scope(page: StudyHomePage) {
            Text {
                attr {
                    text("适用范围")
                    accessibility("适用范围")
                    fontSize(14f)
                    color(page.colors.muted)
                    marginTop(30f)
                }
            }
            Text {
                attr {
                    text(page.state.scopeText)
                    accessibility(page.state.scopeText)
                    fontSize(17f)
                    fontWeightSemiBold()
                    color(page.colors.ink)
                    lineHeight(26f)
                    marginTop(6f)
                }
            }
            View { attr { height(1f); backgroundColor(page.colors.edge); marginTop(24f) } }
            View {
                attr { flexDirectionRow(); alignItemsCenter(); marginTop(20f) }
                View { attr { size(8f, 8f); borderRadius(4f); backgroundColor(page.colors.amber) } }
                Text {
                    attr {
                        text(page.state.bankStatus)
                        accessibility(page.state.bankStatus)
                        fontSize(15f)
                        fontWeightMedium()
                        color(page.colors.ink)
                        marginLeft(9f)
                    }
                }
            }
            Text {
                attr {
                    val hint = "仅预览考区，下次打开需重新选择。"
                    text(hint)
                    accessibility(hint)
                    fontSize(14f)
                    color(page.colors.muted)
                    lineHeight(22f)
                    marginTop(8f)
                    marginBottom(16f)
                }
            }
        }
    }
}
