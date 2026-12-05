package com.safestitch.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardCalculatorTest {
    private val day = FindingDefaults.DAY_MILLIS
    private val now = 1_800_000_000_000L

    private fun insp(daysAgo: Long?, outcome: Outcome, score: Int, group: String = "F › B1") =
        DashboardInspection(daysAgo?.let { now - it * day }, outcome, score, group)

    @Test
    fun emptyDataShowsDashesNotZeroPercent() {
        val s = DashboardCalculator.compute(emptyList(), now)
        assertEquals(0, s.completed)
        assertNull(s.passRatePercent)
        assertNull(s.averageScorePercent)
        assertEquals(0, s.totalInspections)
    }

    @Test
    fun windowCountsOnlyInspectionsSubmittedInTheLast30Days() {
        val s = DashboardCalculator.compute(
            listOf(
                insp(1, Outcome.PASS, 100),
                insp(10, Outcome.FAIL, 50),
                insp(29, Outcome.PASS, 90),
                insp(31, Outcome.FAIL, 0), // outside the window
                insp(null, Outcome.IN_PROGRESS, 0), // draft
            ),
            now,
        )
        assertEquals(3, s.completed)
        assertEquals(2, s.passed)
        assertEquals(1, s.failed)
        assertEquals(67, s.passRatePercent) // 2/3 = 66.7 -> 67
        assertEquals(80, s.averageScorePercent) // (100+50+90)/3
        assertEquals(1, s.drafts)
        assertEquals(5, s.totalInspections)
    }

    @Test
    fun locationsAreSortedWorstFirst() {
        val s = DashboardCalculator.compute(
            listOf(
                insp(1, Outcome.PASS, 100, "F › A"),
                insp(1, Outcome.PASS, 100, "F › A"),
                insp(1, Outcome.FAIL, 40, "F › B"),
                insp(1, Outcome.PASS, 90, "F › B"),
                insp(1, Outcome.PASS, 90, ""),
            ),
            now,
        )
        assertEquals(listOf("F › B", "F › A", "No location set"), s.byLocation.map { it.label })
        assertEquals(50, s.byLocation.first().passRatePercent)
    }
}
