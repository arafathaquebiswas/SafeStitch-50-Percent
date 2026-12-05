package com.safestitch.app.domain

import kotlin.math.roundToInt

/** What the dashboard needs to know about one inspection. */
data class DashboardInspection(
    val completedAt: Long?,
    val outcome: Outcome,
    val scorePercent: Int,
    /** Grouping label, e.g. "Factory A › Building 1". Blank when the equipment has no location. */
    val locationGroup: String,
)

data class LocationStat(val label: String, val completed: Int, val passed: Int) {
    val passRatePercent: Int get() = percent(passed, completed) ?: 0
}

data class DashboardStats(
    val windowDays: Int,
    val completed: Int,
    val passed: Int,
    val failed: Int,
    /** Null when nothing was completed in the window (shown as "—", not 0%). */
    val passRatePercent: Int?,
    val averageScorePercent: Int?,
    val drafts: Int,
    val totalInspections: Int,
    /** Completed inspections in the window per location, worst pass rate first. */
    val byLocation: List<LocationStat>,
)

internal fun percent(part: Int, whole: Int): Int? = if (whole <= 0) null else (part * 100.0 / whole).roundToInt()

/**
 * Dashboard rules (unit-tested):
 *  - The window covers inspections SUBMITTED in the last [windowDays] days (drafts are counted separately).
 *  - Pass rate = passed / submitted in the window; average score = mean of their scores.
 */
object DashboardCalculator {
    fun compute(
        inspections: List<DashboardInspection>,
        now: Long,
        windowDays: Int = 30,
    ): DashboardStats {
        val windowStart = now - windowDays * FindingDefaults.DAY_MILLIS
        val completed = inspections.filter { it.completedAt != null && it.completedAt in windowStart..now }
        val passed = completed.count { it.outcome == Outcome.PASS }
        return DashboardStats(
            windowDays = windowDays,
            completed = completed.size,
            passed = passed,
            failed = completed.count { it.outcome == Outcome.FAIL },
            passRatePercent = percent(passed, completed.size),
            averageScorePercent = if (completed.isEmpty()) null else completed.map { it.scorePercent }.average().roundToInt(),
            drafts = inspections.count { it.completedAt == null },
            totalInspections = inspections.size,
            byLocation = completed
                .groupBy { it.locationGroup.ifBlank { "No location set" } }
                .map { (label, list) -> LocationStat(label, list.size, list.count { it.outcome == Outcome.PASS }) }
                .sortedWith(compareBy<LocationStat> { it.passRatePercent }.thenBy { it.label }),
        )
    }
}
