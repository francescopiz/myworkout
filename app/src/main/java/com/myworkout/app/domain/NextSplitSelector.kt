package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.WorkoutSplitEntity

object NextSplitSelector {
    /**
     * Deterministically selects the next split to suggest on the "Oggi" tab:
     * - Empty split list -> null
     * - No previous completed session in the active plan -> first split by sortOrder
     * - Otherwise -> cyclic next split after the last completed splitId
     * - If last completed splitId is no longer in the plan -> first split
     */
    fun selectNextSplit(
        splits: List<WorkoutSplitEntity>,
        lastCompletedSplitId: Long?,
    ): WorkoutSplitEntity? {
        val ordered = splits.sortedWith(compareBy<WorkoutSplitEntity> { it.sortOrder }.thenBy { it.id })
        if (ordered.isEmpty()) return null
        if (lastCompletedSplitId == null) return ordered.first()
        val lastIndex = ordered.indexOfFirst { it.id == lastCompletedSplitId }
        if (lastIndex == -1) return ordered.first()
        return ordered[(lastIndex + 1) % ordered.size]
    }
}
