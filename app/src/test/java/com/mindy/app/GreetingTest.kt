package com.mindy.app

import com.mindy.app.util.Greeting
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** حد التحية عند 12:00 بالظبط: صبح لحد 11:59 ومساء من 12:00، عشان ما يتزحلقش تاني. */
class GreetingTest {

    @Test
    fun theBoundaryIsNoonNotAfternoon() {
        assertTrue("11:59 لسه صبح", Greeting.isMorning(LocalTime.of(11, 59)))
        assertFalse("12:00 بقى مساء", Greeting.isMorning(LocalTime.of(12, 0)))
    }

    @Test
    fun morningStartsAtFiveAndTheSmallHoursReadAsEvening() {
        assertTrue("5:00 صبح", Greeting.isMorning(LocalTime.of(5, 0)))
        assertFalse("4:59 لسه مساء", Greeting.isMorning(LocalTime.of(4, 59)))
        assertFalse("منتصف الليل مساء", Greeting.isMorning(LocalTime.of(0, 0)))
        assertFalse("11 ليلاً مساء", Greeting.isMorning(LocalTime.of(23, 30)))
    }
}
