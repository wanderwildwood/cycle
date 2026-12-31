package com.wanderwildwood.cycle.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DayFormTest {
    @Test fun `three columns while the widest word fits a third`() {
        assertEquals(3, formColumns(widest = 90, width = 270))
    }

    @Test fun `two columns for a wider word, then one`() {
        assertEquals(2, formColumns(widest = 91, width = 270))
        assertEquals(1, formColumns(widest = 136, width = 270))
    }

    @Test fun `words keep their order, row by row`() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(3)), formRows(listOf(10, 10, 10, 10), columns = 3, cell = 20))
    }

    @Test fun `a word wider than a cell has a row to itself`() {
        assertEquals(
            listOf(listOf(0, 1), listOf(2), listOf(3)),
            formRows(listOf(10, 10, 50, 10), columns = 3, cell = 20),
        )
    }

    @Test fun `no words, no rows`() {
        assertEquals(emptyList<List<Int>>(), formRows(emptyList(), columns = 3, cell = 20))
    }
}
