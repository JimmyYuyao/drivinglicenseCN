package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion.KUNSHAN
import com.jimmyyuyao.drivinglicensecn.domain.ExamRegion.NANJING
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegionsTest {
    @Test fun unselectedAcceptsNational() = assertTrue(ContentScope.NATIONAL.appliesTo(null))
    @Test fun unselectedExcludesJiangsu() = assertFalse(ContentScope.JIANGSU.appliesTo(null))
    @Test fun unselectedExcludesNanjing() = assertFalse(ContentScope.NANJING.appliesTo(null))
    @Test fun unselectedExcludesSuzhouCitywide() = assertFalse(ContentScope.SUZHOU_CITYWIDE.appliesTo(null))
    @Test fun unselectedExcludesKunshan() = assertFalse(ContentScope.KUNSHAN.appliesTo(null))
    @Test fun unselectedExcludesUnknown() = assertFalse(ContentScope.UNKNOWN.appliesTo(null))

    @Test fun nanjingAcceptsNational() = assertTrue(ContentScope.NATIONAL.appliesTo(NANJING))
    @Test fun nanjingAcceptsJiangsu() = assertTrue(ContentScope.JIANGSU.appliesTo(NANJING))
    @Test fun nanjingAcceptsNanjing() = assertTrue(ContentScope.NANJING.appliesTo(NANJING))
    @Test fun nanjingExcludesSuzhouCitywide() = assertFalse(ContentScope.SUZHOU_CITYWIDE.appliesTo(NANJING))
    @Test fun nanjingExcludesKunshan() = assertFalse(ContentScope.KUNSHAN.appliesTo(NANJING))
    @Test fun nanjingExcludesUnknown() = assertFalse(ContentScope.UNKNOWN.appliesTo(NANJING))

    @Test fun kunshanAcceptsNational() = assertTrue(ContentScope.NATIONAL.appliesTo(KUNSHAN))
    @Test fun kunshanAcceptsJiangsu() = assertTrue(ContentScope.JIANGSU.appliesTo(KUNSHAN))
    @Test fun kunshanExcludesNanjing() = assertFalse(ContentScope.NANJING.appliesTo(KUNSHAN))
    @Test fun kunshanAcceptsSuzhouCitywide() = assertTrue(ContentScope.SUZHOU_CITYWIDE.appliesTo(KUNSHAN))
    @Test fun kunshanAcceptsKunshan() = assertTrue(ContentScope.KUNSHAN.appliesTo(KUNSHAN))
    @Test fun kunshanExcludesUnknown() = assertFalse(ContentScope.UNKNOWN.appliesTo(KUNSHAN))
}
