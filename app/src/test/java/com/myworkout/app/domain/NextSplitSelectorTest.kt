package com.myworkout.app.domain

import com.myworkout.app.data.local.entity.WorkoutSplitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextSplitSelectorTest {

    private val splits = listOf(
        WorkoutSplitEntity(id = 10, planId = 1, name = "Giorno 1", sortOrder = 0),
        WorkoutSplitEntity(id = 20, planId = 1, name = "Giorno 2", sortOrder = 1),
        WorkoutSplitEntity(id = 30, planId = 1, name = "Giorno 3", sortOrder = 2),
    )

    @Test
    fun `empty splits returns null`() {
        assertNull(NextSplitSelector.selectNextSplit(emptyList(), null))
        assertNull(NextSplitSelector.selectNextSplit(emptyList(), 10L))
    }

    @Test
    fun `no previous session suggests first split`() {
        val next = NextSplitSelector.selectNextSplit(splits, null)
        assertEquals(10L, next?.id)
    }

    @Test
    fun `rotates cyclically through splits`() {
        assertEquals(20L, NextSplitSelector.selectNextSplit(splits, 10L)?.id)
        assertEquals(30L, NextSplitSelector.selectNextSplit(splits, 20L)?.id)
        assertEquals(10L, NextSplitSelector.selectNextSplit(splits, 30L)?.id)
    }

    @Test
    fun `unknown last split falls back to first`() {
        assertEquals(10L, NextSplitSelector.selectNextSplit(splits, 999L)?.id)
    }
}
