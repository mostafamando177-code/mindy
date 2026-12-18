package com.mindy.app

import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun samplePayload() = BackupPayload(
        tasks = listOf(
            TaskEntity(id = 1, title = "مراجعة الدرس", description = "فصل ٣", priority = 2, category = "دراسة"),
            TaskEntity(id = 2, title = "شراء أغراض", isCompleted = true, completedAt = 1000L)
        ),
        notes = listOf(NoteEntity(id = 1, title = "فكرة", content = "تطبيق يعمل أوفلاين")),
        transactions = listOf(
            TransactionEntity(id = 1, type = "INCOME", amount = 500.0, category = "راتب", date = 1000L),
            TransactionEntity(id = 2, type = "EXPENSE", amount = 120.5, category = "طعام", date = 2000L)
        ),
        habits = listOf(HabitEntity(id = 1, name = "قراءة", targetPerWeek = 7)),
        habitLogs = listOf(HabitLogEntity(id = 1, habitId = 1, epochDay = 20_000L))
    )

    @Test
    fun roundTripPreservesData() {
        val original = samplePayload()
        val json = BackupCodec.encode(original, "1.0.0", 123456L)
        val decoded = BackupCodec.decode(json)
        assertTrue(decoded is BackupResult.Success)
        val payload = (decoded as BackupResult.Success).payload
        assertEquals(2, payload.tasks.size)
        assertEquals("مراجعة الدرس", payload.tasks[0].title)
        assertEquals(2, payload.tasks[0].priority)
        assertEquals(120.5, payload.transactions[1].amount, 0.0001)
        assertEquals(1, payload.habits.size)
        assertEquals(20_000L, payload.habitLogs[0].epochDay)
        assertEquals(123456L, decoded.createdAt)
        assertEquals(original.recordCount, payload.recordCount)
    }

    @Test
    fun rejectsTamperedChecksum() {
        val json = BackupCodec.encode(samplePayload(), "1.0.0", 1L)
        val tampered = json.replace("مراجعة الدرس", "مراجعة الدرس المعدل")
        val result = BackupCodec.decode(tampered)
        assertTrue(result is BackupResult.Failure)
    }

    @Test
    fun rejectsUnknownFormat() {
        val result = BackupCodec.decode("""{"format":"OTHER","version":1,"data":{}}""")
        assertTrue(result is BackupResult.Failure)
    }

    @Test
    fun rejectsFutureVersion() {
        val json = BackupCodec.encode(samplePayload(), "1.0.0", 1L)
        val future = json.replace("\"version\": " + BackupCodec.VERSION, "\"version\": 99")
        val result = BackupCodec.decode(future)
        assertTrue(result is BackupResult.Failure)
    }

    @Test
    fun rejectsInvalidJson() {
        assertTrue(BackupCodec.decode("not json") is BackupResult.Failure)
        assertTrue(BackupCodec.decode("") is BackupResult.Failure)
    }

    @Test
    fun validationCatchesBrokenRecords() {
        val broken = BackupPayload(
            tasks = listOf(TaskEntity(title = "  ")),
            transactions = listOf(TransactionEntity(type = "WRONG", amount = 5.0, category = "x", date = 0))
        )
        val problems = BackupCodec.validate(broken)
        assertTrue(problems.isNotEmpty())
    }

    @Test
    fun checksumIsStable() {
        val a = BackupCodec.sha256("MINDY")
        val b = BackupCodec.sha256("MINDY")
        assertEquals(a, b)
        assertEquals(64, a.length)
    }
}
