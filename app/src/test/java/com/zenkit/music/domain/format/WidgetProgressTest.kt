package com.zenkit.music.domain.format

import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetProgressTest {

    @Test
    fun timeLabelShowsElapsedAndTotal() {
        assertEquals("0:00 / 0:00", WidgetProgress.timeLabel(0L, 0L))
        assertEquals("1:05 / 4:32", WidgetProgress.timeLabel(65_000L, 272_000L))
        assertEquals("1:02:03 / 1:02:03", WidgetProgress.timeLabel(3_723_000L, 3_723_000L))
    }

    @Test
    fun timeLabelClampsNegativeValues() {
        assertEquals("0:00 / 3:00", WidgetProgress.timeLabel(-5_000L, 180_000L))
        assertEquals("0:00 / 0:00", WidgetProgress.timeLabel(5_000L, -1L))
        assertEquals("3:00 / 3:00", WidgetProgress.timeLabel(500_000L, 180_000L))
    }

    @Test
    fun progressValueMapsDurationToThousands() {
        assertEquals(0, WidgetProgress.progressValue(0L, 200_000L))
        assertEquals(250, WidgetProgress.progressValue(50_000L, 200_000L))
        assertEquals(500, WidgetProgress.progressValue(100_000L, 200_000L))
        assertEquals(WidgetProgress.MAX, WidgetProgress.progressValue(200_000L, 200_000L))
    }

    @Test
    fun progressValueClampsOutOfRangeAndZeroDuration() {
        assertEquals(WidgetProgress.MAX, WidgetProgress.progressValue(500_000L, 200_000L))
        assertEquals(0, WidgetProgress.progressValue(-10_000L, 200_000L))
        assertEquals(0, WidgetProgress.progressValue(50_000L, 0L))
        assertEquals(0, WidgetProgress.progressValue(50_000L, -1L))
    }
}
