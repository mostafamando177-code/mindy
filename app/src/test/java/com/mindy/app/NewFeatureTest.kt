package com.mindy.app

import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.backup.BackupSettings
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.export.ReportBuilder
import com.mindy.app.export.ReportPeriod
import com.mindy.app.util.BudgetAlert
import com.mindy.app.util.Dates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeatureTest {

    @Test
    fun budgetAlertTriggersAtEightyPercent() {
        assertEquals(80, BudgetAlert.crossedThreshold(700.0, 850.0, 1000.0))
        assertNull(BudgetAlert.crossedThreshold(850.0, 900.0, 1000.0))
    }

    @Test
    fun budgetAlertTriggersOnceWhenCrossingOver() {
        assertEquals(100, BudgetAlert.crossedThreshold(950.0, 1050.0, 1000.0))
        assertNull(BudgetAlert.crossedThreshold(1050.0, 1200.0, 1000.0))
    }

    @Test
    fun budgetAlertIgnoresZeroLimit() {
        assertNull(BudgetAlert.crossedThreshold(0.0, 100.0, 0.0))
        assertNull(BudgetAlert.crossedThreshold(0.0, 100.0, -5.0))
    }

    @Test
    fun backupRoundTripsSettings() {
        val payload = BackupPayload(
            tasks = listOf(TaskEntity(title = "مهمة")),
            settings = BackupSettings(
                userName = "مصطفى",
                currency = "ج.م",
                notificationsEnabled = false,
                focusMinutes = 30,
                breakMinutes = 7,
                defaultReminderMinutes = 15
            )
        )
        val json = BackupCodec.encode(payload, "1.0.0", 5L)
        val decoded = BackupCodec.decode(json) as BackupResult.Success
        assertEquals("مصطفى", decoded.payload.settings.userName)
        assertEquals(false, decoded.payload.settings.notificationsEnabled)
        assertEquals(30, decoded.payload.settings.focusMinutes)
        assertEquals(7, decoded.payload.settings.breakMinutes)
        assertEquals(15, decoded.payload.settings.defaultReminderMinutes)
    }

    @Test
    fun backupFormatVersionIsThreeAndDefaultsApplyWhenSettingsAbsent() {
        assertEquals(3, BackupCodec.VERSION)
        // نسخة قديمة (v1) لا تحتوي قسم الإعدادات: يجب أن تُقرأ بإعدادات افتراضية
        val json = BackupCodec.encode(BackupPayload(tasks = listOf(TaskEntity(title = "قديمة"))), "1.0.0", 1L)
        val decoded = BackupCodec.decode(json)
        assertTrue(decoded is BackupResult.Success)
        val settings = (decoded as BackupResult.Success).payload.settings
        assertEquals("ج.م", settings.currency)
        assertEquals(25, settings.focusMinutes)
        assertEquals(true, settings.notificationsEnabled)
    }

    @Test
    fun reportBuildsDailyExpenseSeries() {
        val today = Dates.startOfToday()
        val report = ReportBuilder.build(
            period = ReportPeriod.WEEK,
            from = Dates.toMillis(Dates.startOfWeek()),
            to = Dates.endOfDay(Dates.startOfWeek().plusDays(6)),
            transactions = listOf(
                TransactionEntity(type = "EXPENSE", amount = 100.0, category = "طعام", date = today + 1000),
                TransactionEntity(type = "EXPENSE", amount = 50.0, category = "مواصلات", date = today + 2000),
                TransactionEntity(type = "INCOME", amount = 500.0, category = "راتب", date = today + 3000)
            ),
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            debts = emptyList(),
            sessions = emptyList(),
            currency = "ج.م"
        )
        assertEquals(1, report.expenseByDay.size)
        assertEquals(150.0, report.expenseByDay[0].amount, 0.0001)
        assertEquals(Dates.epochDay(), report.expenseByDay[0].epochDay)
    }
}
