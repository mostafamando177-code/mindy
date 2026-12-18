package com.mindy.app

import com.mindy.app.ui.nav.SectionSwipe
import org.junit.Assert.assertEquals
import org.junit.Test

/** قرار السحب الأفقي: عتبة، اتجاه، رفض الحركة الرأسية، وانعكاس الاتجاه في RTL. */
class SectionSwipeTest {

    private val threshold = 180f // 72dp على كثافة 2.5

    @Test
    fun shortDragIsIgnored() {
        assertEquals(0, SectionSwipe.decide(40f, 5f, threshold, isRtl = true))
    }

    @Test
    fun verticalDragIsIgnoredSoScrollingStillWorks() {
        assertEquals(0, SectionSwipe.decide(200f, 260f, threshold, isRtl = true))
    }

    @Test
    fun rtlRightSwipeGoesForwardAndLeftGoesBack() {
        // في RTL الصفحة التالية تقع على اليسار، فسحب المحتوى لليمين هو الذي يجلبها.
        assertEquals(1, SectionSwipe.decide(260f, 20f, threshold, isRtl = true))
        assertEquals(-1, SectionSwipe.decide(-260f, 20f, threshold, isRtl = true))
    }

    @Test
    fun ltrIsMirrored() {
        // في LTR الصفحة التالية على اليمين، فسحب المحتوى لليسار هو الذي يجلبها.
        assertEquals(1, SectionSwipe.decide(-260f, 20f, threshold, isRtl = false))
        assertEquals(-1, SectionSwipe.decide(260f, 20f, threshold, isRtl = false))
    }

    @Test
    fun slightDiagonalStillCountsAsHorizontal() {
        assertEquals(1, SectionSwipe.decide(260f, 90f, threshold, isRtl = true))
    }
}
