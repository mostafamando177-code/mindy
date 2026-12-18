package com.mindy.app

import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.backup.BackupSettings
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** النسخة الاحتياطية تحفظ السمات ومواعيد الشغل، والنسخ القديمة تُقرأ بقيم افتراضية. */
class ThemeWorkBackupTest {

    @Test
    fun themeAndWorkScheduleSurviveBackupRoundTrip() {
        val payload = BackupPayload(
            tasks = listOf(TaskEntity(id = 1, title = "مهمة")),
            settings = BackupSettings(
                userName = "مصطفى",
                themeStyle = "GLASS",
                accentHex = "#43C08A",
                glassTransparency = 66,
                blurStrength = 24,
                workEnabled = true,
                workDays = "7,1,2",
                workStartMinute = 510,
                workEndMinute = 990
            )
        )
        val text = BackupCodec.encode(payload, "1.0.2", 1000L)
        val decoded = BackupCodec.decode(text)
        assertTrue(decoded is BackupResult.Success)
        val restored = (decoded as BackupResult.Success).payload.settings
        assertEquals("GLASS", restored.themeStyle)
        assertEquals("#43C08A", restored.accentHex)
        assertEquals(66, restored.glassTransparency)
        assertEquals(24, restored.blurStrength)
        assertEquals(true, restored.workEnabled)
        assertEquals("7,1,2", restored.workDays)
        assertEquals(510, restored.workStartMinute)
        assertEquals(990, restored.workEndMinute)
    }

    @Test
    fun workAttendanceAndAdvancesSurviveBackupRoundTrip() {
        val payload = BackupPayload(
            tasks = listOf(TaskEntity(id = 1, title = "مهمة")),
            workEntries = listOf(
                WorkEntryEntity(id = 1, epochDay = 20_000L, checkInMinute = 540, checkOutMinute = 1020, dayRate = 320.0),
                WorkEntryEntity(id = 2, epochDay = 20_001L, dayRate = 320.0)
            ),
            workAdvances = listOf(WorkAdvanceEntity(id = 1, epochDay = 20_000L, amount = 120.0, note = "سلفة"))
        )
        val text = BackupCodec.encode(payload, "1.0.3", 1000L)
        val restored = (BackupCodec.decode(text) as BackupResult.Success).payload
        assertEquals(2, restored.workEntries.size)
        assertEquals(320.0, restored.workEntries.first { it.epochDay == 20_001L }.dayRate, 0.001)
        assertEquals(1, restored.workAdvances.size)
        assertEquals(120.0, restored.workAdvances.first().amount, 0.001)
    }

    @Test
    fun oldBackupWithoutThemeKeysUsesDefaults() {
        val payload = BackupPayload(tasks = listOf(TaskEntity(id = 1, title = "مهمة")))
        val text = BackupCodec.encode(payload, "1.0.0", 1000L)
        val restored = (BackupCodec.decode(text) as BackupResult.Success).payload.settings
        assertEquals("MIDNIGHT", restored.themeStyle)
        assertEquals("#D4AF37", restored.accentHex)
        assertEquals(40, restored.glassTransparency)
        assertEquals(55, restored.blurStrength)
        assertEquals(false, restored.workEnabled)
    }
}
