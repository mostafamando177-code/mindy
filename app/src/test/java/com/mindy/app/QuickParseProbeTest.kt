package com.mindy.app

import com.mindy.app.ui.tools.QuickCommands
import org.junit.Test
import java.time.LocalDate

class QuickParseProbeTest {
    @Test
    fun probe() {
        val today = LocalDate.of(2026, 12, 16)
        listOf("حضور 32/12", "حضور 20/12", "حضور").forEach { raw ->
            println("PROBE '$raw' -> " + QuickCommands.parse(raw, today))
        }
    }
}
