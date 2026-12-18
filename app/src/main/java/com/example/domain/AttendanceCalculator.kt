package com.example.domain

import com.example.data.local.SubjectEntity
import kotlin.math.ceil
import kotlin.math.floor

enum class AttendanceStatus {
    SAFE,
    BORDERLINE,
    CRITICAL,
}

data class SubjectMetrics(
    val subject: SubjectEntity,
    val percentage: Float,
    val status: AttendanceStatus,
    val classesNeededForTarget: Int,
    val safeToSkipCount: Int,
) {
    fun simulate(extraAttended: Int, extraMissed: Int): Float {
        val newAttended = (subject.attendedClasses + extraAttended).coerceAtLeast(0)
        val newTotal = (subject.totalClasses + extraAttended + extraMissed).coerceAtLeast(0)
        return AttendanceCalculator.computePercentage(newAttended, newTotal)
    }
}

data class OverallMetrics(
    val overallPercentage: Float,
    val totalAttended: Int,
    val totalClasses: Int,
    val status: AttendanceStatus,
    val classesNeededForTarget: Int,
    val safeToSkipCount: Int,
    val belowThresholdSubjects: List<SubjectMetrics>,
    val subjects: List<SubjectMetrics>,
)

object AttendanceCalculator {

    fun computePercentage(attended: Int, total: Int): Float {
        if (total <= 0) return 0f
        return (attended.toFloat() / total.toFloat()) * 100f
    }

    fun classifyStatus(percentage: Float, threshold: Float, totalClasses: Int): AttendanceStatus {
        if (totalClasses <= 0) return AttendanceStatus.BORDERLINE
        return when {
            percentage < threshold -> AttendanceStatus.CRITICAL
            percentage < (threshold + 5f).coerceAtMost(100f) -> AttendanceStatus.BORDERLINE
            else -> AttendanceStatus.SAFE
        }
    }

    /**
     * Minimum consecutive classes the student must attend without missing
     * to bring attendance from (attended / total) up to at least [threshold]%.
     */
    fun classesNeededForThreshold(attended: Int, total: Int, threshold: Float = 75f): Int {
        if (threshold <= 0f) return 0
        if (threshold >= 100f) return if (attended < total || total == 0) Int.MAX_VALUE else 0
        if (total == 0) return 1
        val currentPct = computePercentage(attended, total)
        if (currentPct >= threshold) return 0

        val t = threshold.toDouble()
        val numerator = t * total.toDouble() - 100.0 * attended.toDouble()
        val denominator = 100.0 - t
        return ceil(numerator / denominator).toInt().coerceAtLeast(1)
    }

    /**
     * Maximum consecutive classes the student can safely miss
     * while staying at or above [threshold]%.
     */
    fun safeToSkipForThreshold(attended: Int, total: Int, threshold: Float = 75f): Int {
        if (total <= 0 || threshold <= 0f) return 0
        val currentPct = computePercentage(attended, total)
        if (currentPct < threshold) return 0

        val t = threshold.toDouble()
        val numerator = 100.0 * attended.toDouble() - t * total.toDouble()
        return floor(numerator / t).toInt().coerceAtLeast(0)
    }

    fun calculateSubjectMetrics(subject: SubjectEntity, threshold: Float): SubjectMetrics {
        val pct = computePercentage(subject.attendedClasses, subject.totalClasses)
        return SubjectMetrics(
            subject = subject,
            percentage = pct,
            status = classifyStatus(pct, threshold, subject.totalClasses),
            classesNeededForTarget = classesNeededForThreshold(
                subject.attendedClasses,
                subject.totalClasses,
                threshold,
            ),
            safeToSkipCount = safeToSkipForThreshold(
                subject.attendedClasses,
                subject.totalClasses,
                threshold,
            ),
        )
    }

    fun calculateOverall(
        subjects: List<SubjectEntity>,
        threshold: Float = 75f,
        weightedOverall: Boolean = true,
    ): OverallMetrics {
        val subjectMetrics = subjects.map { calculateSubjectMetrics(it, threshold) }
        val totalAttended = subjects.sumOf { it.attendedClasses }
        val totalClasses = subjects.sumOf { it.totalClasses }

        val overallPct = if (subjects.isEmpty() || totalClasses == 0) {
            0f
        } else if (weightedOverall) {
            computePercentage(totalAttended, totalClasses)
        } else {
            val activeSubjects = subjectMetrics.filter { it.subject.totalClasses > 0 }
            if (activeSubjects.isEmpty()) 0f
            else activeSubjects.map { it.percentage }.average().toFloat()
        }

        val overallStatus = classifyStatus(overallPct, threshold, totalClasses)
        val needed = classesNeededForThreshold(totalAttended, totalClasses, threshold)
        val skip = safeToSkipForThreshold(totalAttended, totalClasses, threshold)
        val belowList = subjectMetrics
            .filter { it.subject.totalClasses > 0 && it.percentage < threshold }
            .sortedBy { it.percentage }

        return OverallMetrics(
            overallPercentage = overallPct,
            totalAttended = totalAttended,
            totalClasses = totalClasses,
            status = overallStatus,
            classesNeededForTarget = needed,
            safeToSkipCount = skip,
            belowThresholdSubjects = belowList,
            subjects = subjectMetrics,
        )
    }
}
