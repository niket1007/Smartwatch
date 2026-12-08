package com.nsw.companion.log

import org.junit.Assert.assertEquals
import org.junit.Test

class DropOldestTest {
    private fun drop(text: String, keep: Int) = String(dropOldest(text.toByteArray(), keep))

    @Test
    fun underLimitIsUntouched() = assertEquals("a\nb\n", drop("a\nb\n", 10))

    @Test
    fun cutsAtLineStartNeverMidLine() {
        // last 6 bytes = "2\nccc\n" -> the partial "2" line is dropped too
        assertEquals("ccc\n", drop("W 1\nP 2\nccc\n", 6))
    }

    @Test
    fun cutExactlyOnLineBoundaryKeepsThatLine() = assertEquals("P 2\n", drop("W 1\nP 2\n", 4))

    @Test
    fun singleLineLongerThanLimitDropsEverything() = assertEquals("", drop("abcdefgh\n", 4))
}
