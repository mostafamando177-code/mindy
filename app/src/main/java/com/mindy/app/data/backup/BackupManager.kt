package com.mindy.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import java.io.IOException

class BackupManager(
    private val context: Context,
    private val db: MindyDatabase,
    private val settingsRepository: SettingsRepository
) {

    companion object {
        const val APP_VERSION = "1.0.6"
    }

    /**
     * نتيجة الاستعادة. السجلات تُكتب في معاملة Room واحدة، والإعدادات في DataStore منفصل،
     * فمفيش ذرّية بين المخزنين. الضمانة: السجلات كلها أو ولا حاجة، والإعدادات ممكن تتأخر،
     * والاستعادة قابلة للتكرار — إعادة تشغيلها من نفس الملف توصل لنفس الحالة وتصلّح أي نقص.
     */
    sealed class RestoreOutcome {
        object Complete : RestoreOutcome()
        data class RecordsOnly(val error: String) : RestoreOutcome()
    }

    suspend fun snapshot(): BackupPayload = BackupPayload(
        tasks = db.taskDao().all(),
        events = db.eventDao().all(),
        notes = db.noteDao().all(),
        transactions = db.transactionDao().all(),
        debts = db.debtDao().all(),
        budgets = db.budgetDao().all(),
        habits = db.habitDao().all(),
        habitLogs = db.habitLogDao().all(),
        focusSessions = db.focusDao().all(),
        fileSources = db.fileDao().sources(),
        fileEntries = db.fileDao().entries(),
        workEntries = db.workDao().all(),
        workAdvances = db.workAdvanceDao().all(),
        jobs = db.jobDao().all(),
        wallets = db.walletDao().all(),
        walletTransfers = db.walletTransferDao().all(),
        savingsGoals = db.savingsGoalDao().all(),
        projects = db.projectDao().all(),
        debtPayments = db.debtPaymentDao().all(),
        taskChecklists = db.taskChecklistDao().all(),
        goals = db.goalDao().all(),
        workAudit = db.workAuditDao().all(),
        savingsContributions = db.savingsContributionDao().all(),
        payAdjustments = db.payAdjustmentDao().all(),
        activityLog = db.activityLogDao().all(),
        notifications = db.notificationDao().all(),
        settings = settingsRepository.settings.first().let { current ->
            BackupSettings(
                userName = current.userName,
                currency = current.currency,
                notificationsEnabled = current.notificationsEnabled,
                focusMinutes = current.focusMinutes,
                breakMinutes = current.breakMinutes,
                defaultReminderMinutes = current.defaultReminderMinutes,
                themeStyle = current.themeStyle,
                accentHex = current.accentHex,
                glassTransparency = current.glassTransparency,
                blurStrength = current.blurStrength,
                workEnabled = current.workEnabled,
                workDays = current.workDays,
                workStartMinute = current.workStartMinute,
                workEndMinute = current.workEndMinute,
                streakCelebratedLevel = settingsRepository.streakCelebratedLevel(),
                dashboardLayout = current.dashboardLayout,
                radarConfig = current.radarConfig
            )
        }
    )

    suspend fun exportTo(uri: Uri): BackupPayload {
        val payload = snapshot()
        val json = BackupCodec.encode(payload, APP_VERSION, System.currentTimeMillis())
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("تعذر فتح الملف للكتابة.")
        stream.use {
            it.write(json.toByteArray(Charsets.UTF_8))
            it.flush()
        }
        return payload
    }

    suspend fun readAndValidate(uri: Uri): BackupResult {
        val text = context.contentResolver.openInputStream(uri)?.use {
            it.readBytes().toString(Charsets.UTF_8)
        } ?: return BackupResult.Failure("تعذر فتح الملف للقراءة.")
        return BackupCodec.decode(text)
    }

    suspend fun restore(
        payload: BackupPayload,
        /** يُستخدم في الاختبارات لحقن فشل حقيقي بعد كتابة السجلات. */
        settingsWriter: (suspend (BackupSettings) -> Unit)? = null
    ): RestoreOutcome {
        restoreRecords(payload)
        val writer: suspend (BackupSettings) -> Unit = settingsWriter ?: { applySettings(it, payload.missingSettings) }
        return try {
            writer(payload.settings)
            RestoreOutcome.Complete
        } catch (e: Exception) {
            RestoreOutcome.RecordsOnly(e.message ?: "خطأ غير معروف")
        }
    }

    private suspend fun restoreRecords(payload: BackupPayload) {
        db.withTransaction {
            db.taskChecklistDao().deleteAll()
            db.taskDao().deleteAll()
            db.taskDao().insertAll(payload.tasks)
            db.taskChecklistDao().insertAll(payload.taskChecklists)
            db.goalDao().deleteAll()
            db.goalDao().insertAll(payload.goals)
            db.workAuditDao().deleteAll()
            db.workAuditDao().insertAll(payload.workAudit)
            db.savingsContributionDao().deleteAll()
            db.savingsContributionDao().insertAll(payload.savingsContributions)
            db.payAdjustmentDao().deleteAll()
            db.payAdjustmentDao().insertAll(payload.payAdjustments)
            db.eventDao().deleteAll()
            db.eventDao().insertAll(payload.events)
            db.noteDao().deleteAll()
            db.noteDao().insertAll(payload.notes)
            db.transactionDao().deleteAll()
            db.transactionDao().insertAll(payload.transactions)
            db.debtDao().deleteAll()
            db.debtDao().insertAll(payload.debts)
            db.budgetDao().deleteAll()
            db.budgetDao().insertAll(payload.budgets)
            db.habitLogDao().deleteAll()
            db.habitDao().deleteAll()
            db.habitDao().insertAll(payload.habits)
            db.habitLogDao().insertAll(payload.habitLogs)
            db.focusDao().deleteAll()
            db.focusDao().insertAll(payload.focusSessions)
            db.fileDao().deleteAllSources()
            db.fileDao().deleteAllEntries()
            db.fileDao().insertSources(payload.fileSources)
            db.fileDao().insertEntries(payload.fileEntries)
            db.workDao().deleteAll()
            db.workDao().insertAll(payload.workEntries)
            db.workAdvanceDao().deleteAll()
            db.workAdvanceDao().insertAll(payload.workAdvances)
            // phase 2 tables: parents first so references stay valid
            db.projectDao().deleteAll()
            db.projectDao().insertAll(payload.projects)
            db.walletTransferDao().deleteAll()
            db.walletDao().deleteAll()
            db.walletDao().insertAll(payload.wallets)
            db.walletTransferDao().insertAll(payload.walletTransfers)
            db.savingsGoalDao().deleteAll()
            db.savingsGoalDao().insertAll(payload.savingsGoals)
            db.debtPaymentDao().deleteAll()
            db.debtPaymentDao().insertAll(payload.debtPayments)
            db.jobDao().deleteAll()
            db.jobDao().insertAll(payload.jobs)
            // v3: السجل بيتقرا من الملف زي أي جدول تاني؛ ملف قديم بيسيب السجل فاضي
            db.notificationDao().deleteAll()
            db.notificationDao().insertAll(payload.notifications)
            db.activityLogDao().deleteAll()
            db.activityLogDao().insertAll(payload.activityLog)

            // بعد أي استعادة: لازم تفضل وظيفة ومحفظة موجودتين.
            // ملف 1.0.5 ما فيهوش الجداول دي أصلًا، فبدون الخطوة دي الاستعادة بتسيب التطبيق بلا محفظة
            // وكل الحركات القديمة على معرّف محفظة صفر. والأرقام ما بتتغيرش: الحركة بتنقل للمحفظة الافتراضية.
            // وظيفة افتراضية بتتعمل بس لو فيه بيانات شغل محتاجة تتنسّب لوظيفة.
            // غير كده مفيش وظيفة بتتزرع، فمفيش «وظيفتي» وهمية في التقويم بعد الاستعادة.
            val hasWorkData = runCatching { db.workDao().all().isNotEmpty() }.getOrDefault(false) ||
                runCatching { db.workAdvanceDao().all().isNotEmpty() }.getOrDefault(false)
            if (db.jobDao().count() == 0 && hasWorkData) {
                db.jobDao().insert(JobEntity(name = Phase2Schema.DEFAULT_JOB_NAME, usesDefaultName = true))
            }
            if (db.walletDao().count() == 0) {
                db.walletDao().insert(
                    WalletEntity(name = Phase2Schema.DEFAULT_WALLET_NAME, isDefault = true, usesDefaultName = true)
                )
            }
            val defaultJobId = db.jobDao().all().let { list ->
                (list.firstOrNull { it.isActive } ?: list.firstOrNull())?.id
            }
            val defaultWalletId = (db.walletDao().defaultWallet() ?: db.walletDao().all().firstOrNull())?.id
            defaultWalletId?.let { db.walletDao().reassignMissingWallet(it) }
            defaultJobId?.let {
                db.workDao().reassignMissingJob(it)
                db.workAdvanceDao().reassignMissingJob(it)
            }
        }
    }

    /**
     * يطبّق الإعدادات اللي الملف بيحتويها فعلاً. أي مفتاح مش موجود في الملف (نسخة قديمة)
     * يفضل على قيمته الحالية بدل ما يُستبدل بالافتراضي.
     */
    private suspend fun applySettings(restored: BackupSettings, missing: List<String>) {
        val skipped = missing.toSet()
        // تخصيص الرئيسية والرادار بيتستعادوا زي باقي الإعدادات (وملف قديم ما بيمسحهمش).
        if (!skipped.contains("dashboardLayout") && restored.dashboardLayout.isNotBlank()) {
            settingsRepository.setDashboardLayout(restored.dashboardLayout)
        }
        if (!skipped.contains("radarConfig") && restored.radarConfig.isNotBlank()) {
            settingsRepository.setRadarConfig(restored.radarConfig)
        }
        settingsRepository.setUserName(restored.userName)
        settingsRepository.setCurrency(restored.currency)
        settingsRepository.setNotifications(restored.notificationsEnabled)
        settingsRepository.setFocusMinutes(restored.focusMinutes)
        settingsRepository.setBreakMinutes(restored.breakMinutes)
        settingsRepository.setDefaultReminder(restored.defaultReminderMinutes)
        settingsRepository.setThemeStyle(restored.themeStyle)
        settingsRepository.setAccentHex(restored.accentHex)
        settingsRepository.setGlassTransparency(restored.glassTransparency)
        settingsRepository.setBlurStrength(restored.blurStrength)
        settingsRepository.setWorkEnabled(restored.workEnabled)
        settingsRepository.setWorkDays(restored.workDays)
        // ملف بايظ بساعات مستحيلة ما يصفّرش وردية المستخدم: القاعدة نفسها اللي في الشاشة والمخزن.
        if (com.mindy.app.data.prefs.WorkSchedule.isValidHours(restored.workStartMinute, restored.workEndMinute)) {
            settingsRepository.setWorkHours(restored.workStartMinute, restored.workEndMinute)
        }
        if ("workDailyRate" !in skipped) settingsRepository.setWorkDailyRate(restored.workDailyRate)
        if ("paydayDay" !in skipped) settingsRepository.setPaydayDay(restored.paydayDay)
        // ملف قديم ما بيعرفش المستوى ده: بنسيب القيمة الحالية بدل ما نصفّرها فيتكرر الاحتفال.
        if ("streakCelebratedLevel" !in skipped) settingsRepository.setStreakCelebratedLevel(restored.streakCelebratedLevel)
        if ("workAlertBefore" !in skipped) settingsRepository.setWorkAlertBefore(restored.workAlertBefore)
        if ("workAlertAtStart" !in skipped) settingsRepository.setWorkAlertAtStart(restored.workAlertAtStart)
        if ("workAlertLeadMinutes" !in skipped) settingsRepository.setWorkAlertLeadMinutes(restored.workAlertLeadMinutes)
        if ("language" !in skipped) settingsRepository.setLanguage(restored.language)
        // صورة الثيم مش جوه النسخة الاحتياطية: المسار بيتصفّر، والستايل بيرجع للأصل
        // (مش يفضل USER من غير صورة)، وملفات الصور القديمة بتتمسح عشان ما تفضلش يتيمة.
        settingsRepository.setBackgroundImagePath("")
        // ملف قديم ما بيعرفش المفتاح ده: بنسيب ستايل الخلفية الحالي زي ما هو،
        // بدل ما نرجّعه لـDEFAULT ونضيّع اختيار المستخدم.
        if ("backgroundStyle" !in skipped) {
            settingsRepository.setBackgroundStyle(
                if (restored.backgroundStyle == "ART") "ART" else "DEFAULT"
            )
        }
        runCatching {
            java.io.File(context.filesDir, "theme").listFiles()?.forEach { it.delete() }
        }
    }
}
