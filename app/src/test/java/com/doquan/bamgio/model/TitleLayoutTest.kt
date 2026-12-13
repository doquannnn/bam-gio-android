package com.doquan.bamgio.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleLayoutTest {
    // Chữ rộng 10, số "1" hẹp hơn (6), khoảng trắng đệm 4.
    private fun measure(text: String): Float =
        text.sumOf { c -> when (c) { '\u00A0' -> 4L; '1' -> 6L; else -> 10L } }.toFloat()

    @Test fun pushesTimeTowardsTheRightEdge() {
        val line = spreadTitle("Work", "0:26", 103f, ::measure)
        assertTrue(line.startsWith("Work") && line.endsWith("0:26"))
        assertTrue("Never wider than the card", measure(line) <= 103f)
        assertTrue("Less than one space short", measure(line) > 103f - 4f)
    }

    @Test fun timeStaysPutWhileDigitsChange() {
        assertEquals(
            spreadTitle("Work", "0:20", 200f, ::measure).indexOf("0:20"),
            spreadTitle("Work", "0:11", 200f, ::measure).indexOf("0:11"),
        )
    }

    @Test fun fallsBackWhenThereIsNoRoom() {
        assertEquals("Get Ready · 10:26", spreadTitle("Get Ready", "10:26", 140f, ::measure))
    }
}
