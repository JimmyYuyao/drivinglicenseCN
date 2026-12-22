package com.jimmyyuyao.drivinglicensecn.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StudyStateTest {
    @Test
    fun nightLaunchUsesOfflineArtworkWithoutChoosingACity() {
        val state = StudyState(night = true)
        assertNull(state.region)
        assertEquals("assets://home/jiangsu-night.png", state.cover)
        assertEquals(true, state.select(ExamRegion.NANJING).night)
    }

    @Test
    fun switchingAppearanceKeepsTheCurrentRegionAndScope() {
        val initial = StudyState().select(ExamRegion.KUNSHAN)
        val night = initial.withAppearance(true)
        assertEquals("assets://home/jiangsu.png", initial.cover)
        assertEquals(ExamRegion.KUNSHAN, night.region)
        assertEquals(initial.scopeText, night.scopeText)
        assertEquals(initial, night.withAppearance(false))
    }

    @Test
    fun freshPageAsksForRegionAndShowsNoBank() {
        val state = StudyState()
        assertNull(state.region)
        assertEquals("科目一", state.title)
        assertEquals("C1/C2 初次申领", state.license)
        assertEquals("你在哪里考试？", state.regionPrompt)
        assertEquals("全国", state.scopeText)
        assertEquals("题库尚未接入", state.bankStatus)
    }

    @Test
    fun switchingRegionReplacesLocalScopeAndKeepsBankUnavailable() {
        val nanjing = StudyState().select(ExamRegion.NANJING)
        assertEquals(ExamRegion.NANJING, nanjing.region)
        assertEquals("南京", nanjing.region?.label)
        assertEquals("全国、江苏全省、南京", nanjing.scopeText)
        assertEquals("题库尚未接入", nanjing.bankStatus)

        val kunshan = nanjing.select(ExamRegion.KUNSHAN)
        assertEquals(ExamRegion.KUNSHAN, kunshan.region)
        assertEquals("昆山", kunshan.region?.label)
        assertEquals("全国、江苏全省、苏州全市、昆山", kunshan.scopeText)
        assertEquals("题库尚未接入", kunshan.bankStatus)

        val restored = kunshan.select(ExamRegion.NANJING)
        assertEquals(nanjing, restored)
        assertEquals(nanjing.scopeText, restored.scopeText)
    }

    @Test
    fun repeatingSameSelectionKeepsRegionAndScope() {
        for (region in ExamRegion.entries) {
            val first = StudyState().select(region)
            val repeated = first.select(region)
            assertEquals(first, repeated)
            assertEquals(first.scopeText, repeated.scopeText)
            assertEquals(first.bankStatus, repeated.bankStatus)
        }
    }

    @Test
    fun newPageDoesNotInheritSelection() {
        val previous = StudyState().select(ExamRegion.KUNSHAN)
        val fresh = StudyState()
        assertNull(fresh.region)
        assertEquals("全国", fresh.scopeText)
        assertEquals(ExamRegion.KUNSHAN, previous.region)
    }
}
