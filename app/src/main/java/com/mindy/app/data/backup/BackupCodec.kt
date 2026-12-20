package com.mindy.app.data.backup

import com.mindy.app.data.db.ActivityLogEntity
import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.FileEntryEntity
import com.mindy.app.data.db.FileSourceEntity
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.db.WalletTransferEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.PayAdjustmentEntity
import com.mindy.app.data.db.SavingsContributionEntity
import com.mindy.app.data.db.WorkAuditEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.db.TaskChecklistEntity
import com.mindy.app.data.db.TaskFeatureSchema
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.util.TaskRepeat
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class BackupSettings(
    val userName: String = "",
    val currency: String = "ج.م",
    val notificationsEnabled: Boolean = true,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val defaultReminderMinutes: Int = 10,
    val themeStyle: String = "MIDNIGHT",
    val accentHex: String = "#D4AF37",
    val glassTransparency: Int = 40,
    val blurStrength: Int = 55,
    val workEnabled: Boolean = false,
    val workDays: String = "7,1,2,3,4",
    val workStartMinute: Int = 540,
    val workEndMinute: Int = 1020,
    val workDailyRate: Double = 0.0,
    val paydayDay: Int = 3,
    val workAlertBefore: Boolean = true,
    val workAlertAtStart: Boolean = true,
    val workAlertLeadMinutes: Int = 30,
    val language: String = "AR",
    val backgroundStyle: String = "DEFAULT",
    /** أعلى مستوى استريك اتاحتفل بيه، عشان الاستعادة ما تعيدش الاحتفال بنفس المستوى. */
    val streakCelebratedLevel: Int = 0,
    /** ترتيب وأحجام وأعرض كروت الرئيسية — بتتحفظ زي أي إعداد تاني. */
    val dashboardLayout: String = "",
    /** ترتيب وإخفاء وأوزان مجالات Life Radar. */
    val radarConfig: String = ""
)

data class BackupPayload(
    val tasks: List<TaskEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val fileSources: List<FileSourceEntity> = emptyList(),
    val fileEntries: List<FileEntryEntity> = emptyList(),
    val workEntries: List<WorkEntryEntity> = emptyList(),
    val workAdvances: List<WorkAdvanceEntity> = emptyList(),
    // phase 2: jobs, wallets, goals, projects, debt payment ledger
    val jobs: List<JobEntity> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val walletTransfers: List<WalletTransferEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    // phase 2: بنود قوائم التحقق (تابعة للمهام)
    val taskChecklists: List<TaskChecklistEntity> = emptyList(),
    /** هل الملف فيه جداول المرحلة ٢؟ ملف 1.0.5 ما فيهاش، فبيتعامل كملف قديم. */
    val hasPhaseTwoTables: Boolean = false,
    // phase 2: الأهداف الأسبوعية والشهرية
    val goals: List<GoalEntity> = emptyList(),
    // phase 2: سجل تدقيق الحضور والسلف
    val workAudit: List<WorkAuditEntity> = emptyList(),
    // phase 2: مساهمات الادخار (حركة داخلية)
    val savingsContributions: List<SavingsContributionEntity> = emptyList(),
    val payAdjustments: List<PayAdjustmentEntity> = emptyList(),
    // v3: سجل النشاط (وقت + نوع العملية + القسم + وصف قصير، بلا أي نص من بيانات المستخدم)
    val activityLog: List<ActivityLogEntity> = emptyList(),
    /** v3.1: سجل الإشعارات المحلي. النسخ القديمة ما فيهاش الحقل، فبتتقري كقائمة فاضية. */
    val notifications: List<com.mindy.app.data.db.NotificationEntity> = emptyList(),
    val settings: BackupSettings = BackupSettings(),
    /** إعدادات مش موجودة في الملف (نسخة قديمة) — تظهر للمستخدم قبل الاستعادة. */
    val missingSettings: List<String> = emptyList()
) {
    val recordCount: Int
        get() = tasks.size + events.size + notes.size + transactions.size + debts.size +
            budgets.size + habits.size + habitLogs.size + focusSessions.size +
            fileSources.size + fileEntries.size + workEntries.size + workAdvances.size +
            jobs.size + wallets.size + walletTransfers.size + savingsGoals.size +
            projects.size + debtPayments.size + taskChecklists.size + goals.size + workAudit.size + savingsContributions.size + payAdjustments.size + activityLog.size

    fun summary(): String = buildString {
        append("المهام: ${tasks.size}")
        append(" • المواعيد: ${events.size}")
        append(" • الملاحظات: ${notes.size}")
        append(" • الحركات المالية: ${transactions.size}")
        append(" • الديون: ${debts.size}")
        append(" • الميزانيات: ${budgets.size}")
        append(" • العادات: ${habits.size}")
        append(" • سجلات العادات: ${habitLogs.size}")
        append(" • جلسات التركيز: ${focusSessions.size}")
        append(" • مصادر الملفات: ${fileSources.size}")
        if (jobs.isNotEmpty()) append(" • الوظائف: ${jobs.size}")
        if (wallets.isNotEmpty()) append(" • المحافظ: ${wallets.size}")
        if (savingsGoals.isNotEmpty()) append(" • أهداف الادخار: ${savingsGoals.size}")
        if (projects.isNotEmpty()) append(" • المشروعات: ${projects.size}")
        if (debtPayments.isNotEmpty()) append(" • دفعات الديون: ${debtPayments.size}")
        if (taskChecklists.isNotEmpty()) append(" • بنود التحقق: ${taskChecklists.size}")
        if (goals.isNotEmpty()) append(" • الأهداف: ${goals.size}")
        if (workAudit.isNotEmpty()) append(" • سجل التدقيق: ${workAudit.size}")
        if (activityLog.isNotEmpty()) append(" • سجل النشاط: ${activityLog.size}")
    }
}

sealed class BackupResult {
    data class Success(val payload: BackupPayload, val createdAt: Long) : BackupResult()
    data class Failure(val reason: String) : BackupResult()
}

object BackupCodec {

    const val FORMAT = "MINDY_BACKUP"
    const val VERSION = 3

    fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    fun encode(payload: BackupPayload, appVersion: String, now: Long): String {
        val data = JSONObject()
        data.put("tasks", tasksToJson(payload.tasks))
        data.put("events", eventsToJson(payload.events))
        data.put("notes", notesToJson(payload.notes))
        data.put("transactions", transactionsToJson(payload.transactions))
        data.put("debts", debtsToJson(payload.debts))
        data.put("budgets", budgetsToJson(payload.budgets))
        data.put("habits", habitsToJson(payload.habits))
        data.put("habitLogs", logsToJson(payload.habitLogs))
        data.put("focusSessions", sessionsToJson(payload.focusSessions))
        data.put("fileSources", sourcesToJson(payload.fileSources))
        data.put("fileEntries", entriesToJson(payload.fileEntries))
        data.put("workEntries", workEntriesToJson(payload.workEntries))
        data.put("workAdvances", workAdvancesToJson(payload.workAdvances))
        data.put("jobs", jobsToJson(payload.jobs))
        data.put("wallets", walletsToJson(payload.wallets))
        data.put("walletTransfers", transfersToJson(payload.walletTransfers))
        data.put("savingsGoals", goalsToJson(payload.savingsGoals))
        data.put("projects", projectsToJson(payload.projects))
        data.put("debtPayments", debtPaymentsToJson(payload.debtPayments))
        data.put("taskChecklists", taskChecklistsToJson(payload.taskChecklists))
        data.put("goals", goalTargetsToJson(payload.goals))
        data.put("workAudit", workAuditToJson(payload.workAudit))
        data.put("savingsContributions", savingsContributionsToJson(payload.savingsContributions))
        data.put("payAdjustments", payAdjustmentsToJson(payload.payAdjustments))
        data.put("activityLog", activityLogToJson(payload.activityLog))
        data.put("settings", settingsToJson(payload.settings))

        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("appVersion", appVersion)
        root.put("createdAt", now)
        root.put("recordCount", payload.recordCount)
        root.put("checksum", sha256(data.toString()))
        root.put("data", data)
        return root.toString(2)
    }

    fun decode(text: String): BackupResult {
        if (text.isBlank()) return BackupResult.Failure("الملف فارغ.")
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            return BackupResult.Failure("الملف ليس نسخة احتياطية صالحة بصيغة JSON.")
        }
        val format = root.optString("format", "")
        if (format != FORMAT) return BackupResult.Failure("صيغة الملف غير معروفة. المتوقع: $FORMAT")
        val version = root.optInt("version", -1)
        if (version <= 0) return BackupResult.Failure("رقم إصدار النسخة غير موجود.")
        if (version > VERSION) return BackupResult.Failure("النسخة الاحتياطية أحدث من التطبيق الحالي (إصدار $version).")
        val data = root.optJSONObject("data") ?: return BackupResult.Failure("لا توجد بيانات داخل النسخة الاحتياطية.")
        val checksum = root.optString("checksum", "")
        if (checksum.isBlank()) return BackupResult.Failure("لا توجد بصمة تحقق داخل الملف.")
        if (sha256(data.toString()) != checksum) return BackupResult.Failure("بصمة التحقق غير مطابقة، الملف تالف أو تم تعديله.")

        return try {
            val payload = BackupPayload(
                tasks = parseTasks(data.optJSONArray("tasks")),
                events = parseEvents(data.optJSONArray("events")),
                notes = parseNotes(data.optJSONArray("notes")),
                transactions = parseTransactions(data.optJSONArray("transactions")),
                debts = parseDebts(data.optJSONArray("debts")),
                budgets = parseBudgets(data.optJSONArray("budgets")),
                habits = parseHabits(data.optJSONArray("habits")),
                habitLogs = parseLogs(data.optJSONArray("habitLogs")),
                focusSessions = parseSessions(data.optJSONArray("focusSessions")),
                fileSources = parseSources(data.optJSONArray("fileSources")),
                fileEntries = parseEntries(data.optJSONArray("fileEntries")),
                workEntries = parseWorkEntries(data.optJSONArray("workEntries")),
                workAdvances = parseWorkAdvances(data.optJSONArray("workAdvances")),
                jobs = parseJobs(data.optJSONArray("jobs")),
                wallets = parseWallets(data.optJSONArray("wallets")),
                walletTransfers = parseTransfers(data.optJSONArray("walletTransfers")),
                savingsGoals = parseGoals(data.optJSONArray("savingsGoals")),
                projects = parseProjects(data.optJSONArray("projects")),
                debtPayments = parseDebtPayments(data.optJSONArray("debtPayments")),
                taskChecklists = parseTaskChecklists(data.optJSONArray("taskChecklists")),
                hasPhaseTwoTables = data.has("wallets") || data.has("jobs"),
                goals = parseGoalTargets(data.optJSONArray("goals")),
                workAudit = parseWorkAudit(data.optJSONArray("workAudit")),
                savingsContributions = parseSavingsContributions(data.optJSONArray("savingsContributions")),
                payAdjustments = parsePayAdjustments(data.optJSONArray("payAdjustments")),
                // ملف 1.0.5 أو 2.0 القديم ما فيهوش المفتاح ده: بيتقرا كسجل فاضي بدل ما يفشل
                activityLog = parseActivityLog(data.optJSONArray("activityLog")),
                settings = parseSettings(data.optJSONObject("settings")),
                missingSettings = settingsKeysMissing(data.optJSONObject("settings"))
            )
            val problems = validate(payload).toMutableList()
            // ملف حديث: أي مرجع بالاسم لمحفظة أو وظيفة أو مشروع أو دين مش موجود = ملف تالف
            if (payload.hasPhaseTwoTables) danglingReferences(payload)?.let { problems.add(it) }
            if (problems.isNotEmpty()) BackupResult.Failure(problems.first())
            else BackupResult.Success(payload, root.optLong("createdAt", 0L))
        } catch (e: Exception) {
            BackupResult.Failure("تعذر قراءة محتوى النسخة: ${e.message ?: "خطأ غير معروف"}")
        }
    }

    /** مفاتيح الإعدادات اللي اتضافت بعد صيغة 1.0.5 — ملف قديم ما بيحتوِيهاش. */
    val LATER_SETTINGS_KEYS = listOf(
        "workDailyRate", "paydayDay", "workAlertBefore", "workAlertAtStart",
        "workAlertLeadMinutes", "language", "backgroundStyle", "streakCelebratedLevel",
        "dashboardLayout", "radarConfig"
    )

    private fun settingsKeysMissing(o: JSONObject?): List<String> =
        LATER_SETTINGS_KEYS.filter { o == null || !o.has(it) }

    fun validate(payload: BackupPayload): List<String> {
        val problems = mutableListOf<String>()
        payload.tasks.forEach {
            if (it.title.isBlank()) problems.add("توجد مهمة بدون عنوان.")
            if (it.priority !in 0..2) problems.add("أولوية مهمة غير صالحة.")
        }
        payload.events.forEach {
            if (it.title.isBlank()) problems.add("يوجد موعد بدون عنوان.")
            if (it.endAt < it.startAt) problems.add("موعد ينتهي قبل بدايته.")
        }
        payload.notes.forEach { if (it.title.isBlank() && it.content.isBlank()) problems.add("توجد ملاحظة فارغة.") }
        payload.transactions.forEach {
            if (it.type != "INCOME" && it.type != "EXPENSE") problems.add("نوع حركة مالية غير معروف.")
            if (it.amount < 0) problems.add("قيمة حركة مالية سالبة.")
        }
        payload.debts.forEach {
            if (it.direction != "LENT" && it.direction != "BORROWED") problems.add("اتجاه دين غير معروف.")
            if (it.paidAmount > it.amount) problems.add("مبلغ مسدد أكبر من أصل الدين.")
        }
        payload.habits.forEach { if (it.name.isBlank()) problems.add("توجد عادة بدون اسم.") }
        val habitIds = payload.habits.map { it.id }.toSet()
        payload.habitLogs.forEach { if (!habitIds.contains(it.habitId)) problems.add("سجل عادة مرتبط بعادة غير موجودة.") }
        return problems
    }

    private fun settingsToJson(settings: BackupSettings) = JSONObject().apply {
        put("userName", settings.userName)
        put("currency", settings.currency)
        put("notificationsEnabled", settings.notificationsEnabled)
        put("focusMinutes", settings.focusMinutes)
        put("breakMinutes", settings.breakMinutes)
        put("defaultReminderMinutes", settings.defaultReminderMinutes)
        put("themeStyle", settings.themeStyle)
        put("accentHex", settings.accentHex)
        put("glassTransparency", settings.glassTransparency)
        put("blurStrength", settings.blurStrength)
        put("workEnabled", settings.workEnabled)
        put("workDays", settings.workDays)
        put("workStartMinute", settings.workStartMinute)
        put("workEndMinute", settings.workEndMinute)
        put("workDailyRate", settings.workDailyRate)
        put("paydayDay", settings.paydayDay)
        put("workAlertBefore", settings.workAlertBefore)
        put("workAlertAtStart", settings.workAlertAtStart)
        put("workAlertLeadMinutes", settings.workAlertLeadMinutes)
        put("language", settings.language)
        put("dashboardLayout", settings.dashboardLayout)
        put("radarConfig", settings.radarConfig)
        put("backgroundStyle", settings.backgroundStyle)
        put("streakCelebratedLevel", settings.streakCelebratedLevel)
    }

    private fun parseSettings(o: JSONObject?): BackupSettings {
        if (o == null) return BackupSettings()
        return BackupSettings(
            userName = o.optString("userName", ""),
            currency = o.optString("currency", "ج.م"),
            notificationsEnabled = o.optBoolean("notificationsEnabled", true),
            focusMinutes = o.optInt("focusMinutes", 25),
            breakMinutes = o.optInt("breakMinutes", 5),
            defaultReminderMinutes = o.optInt("defaultReminderMinutes", 10),
            themeStyle = o.optString("themeStyle", "MIDNIGHT"),
            accentHex = o.optString("accentHex", "#D4AF37"),
            glassTransparency = o.optInt("glassTransparency", 40),
            blurStrength = o.optInt("blurStrength", 55),
            workEnabled = o.optBoolean("workEnabled", false),
            workDays = o.optString("workDays", "7,1,2,3,4"),
            workStartMinute = o.optInt("workStartMinute", 540),
            workEndMinute = o.optInt("workEndMinute", 1020),
            workDailyRate = o.optDouble("workDailyRate", 0.0),
            paydayDay = o.optInt("paydayDay", 3).coerceIn(1, 31),
            streakCelebratedLevel = o.optInt("streakCelebratedLevel", 0).coerceAtLeast(0),
            workAlertBefore = o.optBoolean("workAlertBefore", true),
            workAlertAtStart = o.optBoolean("workAlertAtStart", true),
            workAlertLeadMinutes = o.optInt("workAlertLeadMinutes", 30).coerceIn(0, 180),
            language = if (o.optString("language", "AR") == "EN") "EN" else "AR",
            backgroundStyle = if (o.optString("backgroundStyle", "DEFAULT") == "ART") "ART" else "DEFAULT",
            dashboardLayout = o.optString("dashboardLayout", ""),
            radarConfig = o.optString("radarConfig", "")
        )
    }

    private fun tasksToJson(items: List<TaskEntity>) = JSONArray().apply {
        items.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("description", t.description)
                put("dueAt", t.dueAt ?: JSONObject.NULL); put("priority", t.priority)
                put("category", t.category); put("isCompleted", t.isCompleted)
                put("completedAt", t.completedAt ?: JSONObject.NULL)
                put("remindMinutes", t.remindMinutes ?: JSONObject.NULL)
                put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                put("projectId", t.projectId ?: JSONObject.NULL)
                put("repeatRule", t.repeatRule); put("repeatEvery", t.repeatEvery)
                put("repeatAnchor", t.repeatAnchor)
                put("eventId", t.eventId ?: JSONObject.NULL)
                put("parentTaskId", t.parentTaskId ?: JSONObject.NULL)
            })
        }
    }

    private fun parseTasks(arr: JSONArray?): List<TaskEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<TaskEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                TaskEntity(
                    id = o.optLong("id"), title = o.optString("title"), description = o.optString("description"),
                    dueAt = if (o.isNull("dueAt")) null else o.optLong("dueAt"),
                    priority = o.optInt("priority", 1), category = o.optString("category", "عام"),
                    isCompleted = o.optBoolean("isCompleted"),
                    completedAt = if (o.isNull("completedAt")) null else o.optLong("completedAt"),
                    remindMinutes = if (o.isNull("remindMinutes")) null else o.optInt("remindMinutes"),
                    createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt"),
                    projectId = if (o.isNull("projectId")) null else o.optLong("projectId"),
                    repeatRule = o.optString("repeatRule", TaskFeatureSchema.REPEAT_NONE)
                        .takeIf { it in TaskRepeat.ALL } ?: TaskRepeat.NONE,
                    repeatEvery = o.optInt("repeatEvery", 1).coerceAtLeast(1),
                    repeatAnchor = o.optLong("repeatAnchor", 0L),
                    eventId = if (o.isNull("eventId")) null else o.optLong("eventId"),
                    parentTaskId = if (o.isNull("parentTaskId")) null else o.optLong("parentTaskId")
                )
            )
        }
        return out
    }

    private fun payAdjustmentsToJson(items: List<PayAdjustmentEntity>) = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject().apply {
                put("id", item.id)
                put("jobId", item.jobId)
                put("epochDay", item.epochDay)
                put("kind", item.kind)
                put("amount", item.amount)
                put("note", item.note)
                put("createdAt", item.createdAt)
            })
        }
    }

    private fun parsePayAdjustments(arr: JSONArray?): List<PayAdjustmentEntity> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { index ->
            val o = arr.optJSONObject(index) ?: return@mapNotNull null
            PayAdjustmentEntity(
                id = o.optLong("id"),
                jobId = o.optLong("jobId"),
                epochDay = o.optLong("epochDay"),
                kind = o.optString("kind", PayAdjustmentEntity.REWARD),
                amount = o.optDouble("amount", 0.0),
                note = o.optString("note", ""),
                createdAt = o.optLong("createdAt")
            )
        }
    }

    private fun savingsContributionsToJson(items: List<SavingsContributionEntity>) = JSONArray().apply {
        items.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id); put("goalId", c.goalId); put("walletId", c.walletId)
                put("amount", c.amount); put("reversed", c.reversed); put("at", c.at); put("note", c.note)
            })
        }
    }

    private fun parseSavingsContributions(arr: JSONArray?): List<SavingsContributionEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<SavingsContributionEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                SavingsContributionEntity(
                    id = o.optLong("id"),
                    goalId = o.optLong("goalId"),
                    walletId = o.optLong("walletId"),
                    amount = o.optDouble("amount", 0.0),
                    reversed = o.optBoolean("reversed"),
                    at = o.optLong("at"),
                    note = o.optString("note")
                )
            )
        }
        return out
    }

    private fun workAuditToJson(items: List<WorkAuditEntity>) = JSONArray().apply {
        items.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id); put("entryId", a.entryId); put("jobId", a.jobId)
                put("epochDay", a.epochDay); put("action", a.action)
                put("beforeText", a.beforeText); put("afterText", a.afterText); put("at", a.at)
            })
        }
    }

    private fun parseWorkAudit(arr: JSONArray?): List<WorkAuditEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<WorkAuditEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                WorkAuditEntity(
                    id = o.optLong("id"),
                    entryId = o.optLong("entryId"),
                    jobId = o.optLong("jobId"),
                    epochDay = o.optLong("epochDay"),
                    action = o.optString("action"),
                    beforeText = o.optString("beforeText"),
                    afterText = o.optString("afterText"),
                    at = o.optLong("at")
                )
            )
        }
        return out
    }

    private fun goalTargetsToJson(items: List<GoalEntity>) = JSONArray().apply {
        items.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id); put("title", g.title); put("period", g.period)
                put("metric", g.metric); put("target", g.target)
                put("manualValue", g.manualValue); put("isArchived", g.isArchived)
                put("createdAt", g.createdAt)
            })
        }
    }

    private fun activityLogToJson(items: List<ActivityLogEntity>) = JSONArray().apply {
        items.forEach { a ->
            put(JSONObject().apply {
                put("at", a.at); put("action", a.action); put("section", a.section); put("summary", a.summary)
            })
        }
    }

    private fun parseActivityLog(arr: JSONArray?): List<ActivityLogEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<ActivityLogEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val action = o.optString("action")
            val section = o.optString("section")
            if (action.isBlank() || section.isBlank()) continue
            out.add(
                ActivityLogEntity(
                    id = 0L,
                    at = o.optLong("at"),
                    action = action,
                    section = section,
                    summary = o.optString("summary")
                )
            )
        }
        return out
    }

    private fun parseGoalTargets(arr: JSONArray?): List<GoalEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<GoalEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                GoalEntity(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    period = o.optString("period", GoalSchema.PERIOD_WEEKLY),
                    metric = o.optString("metric", GoalSchema.METRIC_TASKS),
                    target = o.optInt("target"),
                    manualValue = o.optInt("manualValue"),
                    isArchived = o.optBoolean("isArchived"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun taskChecklistsToJson(items: List<TaskChecklistEntity>) = JSONArray().apply {
        items.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id); put("taskId", c.taskId); put("text", c.text)
                put("isDone", c.isDone); put("position", c.position); put("createdAt", c.createdAt)
            })
        }
    }

    private fun parseTaskChecklists(arr: JSONArray?): List<TaskChecklistEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<TaskChecklistEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                TaskChecklistEntity(
                    id = o.optLong("id"),
                    taskId = o.optLong("taskId"),
                    text = o.optString("text"),
                    isDone = o.optBoolean("isDone"),
                    position = o.optInt("position"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun eventsToJson(items: List<EventEntity>) = JSONArray().apply {
        items.forEach { e ->
            put(JSONObject().apply {
                put("id", e.id); put("title", e.title); put("description", e.description)
                put("startAt", e.startAt); put("endAt", e.endAt); put("location", e.location)
                put("remindMinutes", e.remindMinutes ?: JSONObject.NULL)
                put("taskId", e.taskId ?: JSONObject.NULL)
                put("colorIndex", e.colorIndex); put("createdAt", e.createdAt)
            })
        }
    }

    private fun parseEvents(arr: JSONArray?): List<EventEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<EventEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                EventEntity(
                    id = o.optLong("id"), title = o.optString("title"), description = o.optString("description"),
                    startAt = o.optLong("startAt"), endAt = o.optLong("endAt"),
                    location = o.optString("location"),
                    remindMinutes = if (o.isNull("remindMinutes")) null else o.optInt("remindMinutes"),
                    taskId = if (o.isNull("taskId")) null else o.optLong("taskId"),
                    colorIndex = o.optInt("colorIndex"), createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun notesToJson(items: List<NoteEntity>) = JSONArray().apply {
        items.forEach { n ->
            put(JSONObject().apply {
                put("id", n.id); put("title", n.title); put("content", n.content)
                put("category", n.category); put("colorIndex", n.colorIndex)
                put("isPinned", n.isPinned); put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
            })
        }
    }

    private fun parseNotes(arr: JSONArray?): List<NoteEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<NoteEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                NoteEntity(
                    id = o.optLong("id"), title = o.optString("title"), content = o.optString("content"),
                    category = o.optString("category", "عام"), colorIndex = o.optInt("colorIndex"),
                    isPinned = o.optBoolean("isPinned"), createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt")
                )
            )
        }
        return out
    }

    private fun transactionsToJson(items: List<TransactionEntity>) = JSONArray().apply {
        items.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id); put("type", t.type); put("amount", t.amount)
                put("category", t.category); put("description", t.description)
                put("date", t.date); put("createdAt", t.createdAt)
                put("walletId", t.walletId)
            })
        }
    }

    private fun parseTransactions(arr: JSONArray?): List<TransactionEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<TransactionEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                TransactionEntity(
                    id = o.optLong("id"), type = o.optString("type"), amount = o.optDouble("amount", 0.0),
                    category = o.optString("category"), description = o.optString("description"),
                    date = o.optLong("date"), createdAt = o.optLong("createdAt"),
                    // الملفات القديمة (1.0.5) ما فيهاش محفظة: صفر يعني "بلا محفظة" وتُصلَّح عند الاستعادة
                    walletId = o.optLong("walletId", 0L)
                )
            )
        }
        return out
    }

    private fun debtsToJson(items: List<DebtEntity>) = JSONArray().apply {
        items.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id); put("personName", d.personName); put("direction", d.direction)
                put("amount", d.amount); put("paidAmount", d.paidAmount); put("date", d.date)
                put("dueDate", d.dueDate ?: JSONObject.NULL); put("note", d.note)
                put("isSettled", d.isSettled); put("createdAt", d.createdAt)
            })
        }
    }

    private fun parseDebts(arr: JSONArray?): List<DebtEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<DebtEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                DebtEntity(
                    id = o.optLong("id"), personName = o.optString("personName"),
                    direction = o.optString("direction"), amount = o.optDouble("amount", 0.0),
                    paidAmount = o.optDouble("paidAmount", 0.0), date = o.optLong("date"),
                    dueDate = if (o.isNull("dueDate")) null else o.optLong("dueDate"),
                    note = o.optString("note"), isSettled = o.optBoolean("isSettled"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun budgetsToJson(items: List<BudgetEntity>) = JSONArray().apply {
        items.forEach { b ->
            put(JSONObject().apply {
                put("id", b.id); put("month", b.month); put("category", b.category); put("amount", b.amount)
            })
        }
    }

    private fun parseBudgets(arr: JSONArray?): List<BudgetEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<BudgetEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                BudgetEntity(
                    id = o.optLong("id"), month = o.optString("month"),
                    category = o.optString("category"), amount = o.optDouble("amount", 0.0)
                )
            )
        }
        return out
    }

    private fun habitsToJson(items: List<HabitEntity>) = JSONArray().apply {
        items.forEach { h ->
            put(JSONObject().apply {
                put("id", h.id); put("name", h.name); put("description", h.description)
                put("frequency", h.frequency); put("targetPerWeek", h.targetPerWeek)
                put("daysOfWeek", h.daysOfWeek)
                put("reminderHour", h.reminderHour ?: JSONObject.NULL)
                put("reminderMinute", h.reminderMinute ?: JSONObject.NULL)
                put("colorIndex", h.colorIndex); put("isArchived", h.isArchived)
                put("createdAt", h.createdAt)
            })
        }
    }

    private fun parseHabits(arr: JSONArray?): List<HabitEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<HabitEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                HabitEntity(
                    id = o.optLong("id"), name = o.optString("name"), description = o.optString("description"),
                    frequency = o.optString("frequency", "DAILY"),
                    targetPerWeek = o.optInt("targetPerWeek", 7),
                    daysOfWeek = o.optString("daysOfWeek", ""),
                    reminderHour = if (o.isNull("reminderHour")) null else o.optInt("reminderHour"),
                    reminderMinute = if (o.isNull("reminderMinute")) null else o.optInt("reminderMinute"),
                    colorIndex = o.optInt("colorIndex"), isArchived = o.optBoolean("isArchived"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun logsToJson(items: List<HabitLogEntity>) = JSONArray().apply {
        items.forEach { l ->
            put(JSONObject().apply {
                put("id", l.id); put("habitId", l.habitId); put("epochDay", l.epochDay)
                put("completedAt", l.completedAt)
            })
        }
    }

    private fun parseLogs(arr: JSONArray?): List<HabitLogEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<HabitLogEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                HabitLogEntity(
                    id = o.optLong("id"), habitId = o.optLong("habitId"),
                    epochDay = o.optLong("epochDay"), completedAt = o.optLong("completedAt")
                )
            )
        }
        return out
    }

    private fun sessionsToJson(items: List<FocusSessionEntity>) = JSONArray().apply {
        items.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id); put("type", s.type); put("label", s.label)
                put("startedAt", s.startedAt); put("endedAt", s.endedAt)
                put("plannedSeconds", s.plannedSeconds); put("actualSeconds", s.actualSeconds)
                put("isCompleted", s.isCompleted)
                put("taskId", s.taskId ?: JSONObject.NULL)
            })
        }
    }

    private fun parseSessions(arr: JSONArray?): List<FocusSessionEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<FocusSessionEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                FocusSessionEntity(
                    id = o.optLong("id"), type = o.optString("type"), label = o.optString("label"),
                    startedAt = o.optLong("startedAt"), endedAt = o.optLong("endedAt"),
                    plannedSeconds = o.optInt("plannedSeconds"), actualSeconds = o.optInt("actualSeconds"),
                    isCompleted = o.optBoolean("isCompleted", true),
                    taskId = if (o.isNull("taskId")) null else o.optLong("taskId")
                )
            )
        }
        return out
    }

    private fun workEntriesToJson(items: List<WorkEntryEntity>) = JSONArray().apply {
        items.forEach { w ->
            put(JSONObject().apply {
                put("id", w.id); put("epochDay", w.epochDay)
                put("checkInMinute", w.checkInMinute); put("checkOutMinute", w.checkOutMinute)
                put("dayRate", w.dayRate); put("note", w.note); put("createdAt", w.createdAt)
                put("isRest", w.isRest); put("isAbsent", w.isAbsent); put("jobId", w.jobId)
            })
        }
    }

    private fun parseWorkEntries(arr: JSONArray?): List<WorkEntryEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<WorkEntryEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                WorkEntryEntity(
                    id = o.optLong("id"), epochDay = o.optLong("epochDay"),
                    checkInMinute = o.optInt("checkInMinute", -1),
                    checkOutMinute = o.optInt("checkOutMinute", -1),
                    dayRate = o.optDouble("dayRate", 0.0), note = o.optString("note", ""),
                    createdAt = o.optLong("createdAt"),
                    isRest = o.optBoolean("isRest", false), isAbsent = o.optBoolean("isAbsent", false),
                    jobId = o.optLong("jobId", 0L)
                )
            )
        }
        return out
    }

    private fun workAdvancesToJson(items: List<WorkAdvanceEntity>) = JSONArray().apply {
        items.forEach { a ->
            put(JSONObject().apply {
                put("id", a.id); put("epochDay", a.epochDay); put("amount", a.amount)
                put("note", a.note); put("createdAt", a.createdAt)
                put("jobId", a.jobId); put("repaidAmount", a.repaidAmount)
            })
        }
    }

    private fun parseWorkAdvances(arr: JSONArray?): List<WorkAdvanceEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<WorkAdvanceEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                WorkAdvanceEntity(
                    id = o.optLong("id"), epochDay = o.optLong("epochDay"),
                    amount = o.optDouble("amount", 0.0), note = o.optString("note", ""),
                    createdAt = o.optLong("createdAt"),
                    // ملفات 1.0.5 ما فيهاش وظيفة ولا سداد جزئي: صفر يعني غير مربوط/غير مسدد
                    jobId = o.optLong("jobId", 0L), repaidAmount = o.optDouble("repaidAmount", 0.0)
                )
            )
        }
        return out
    }

    private fun sourcesToJson(items: List<FileSourceEntity>) = JSONArray().apply {
        items.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id); put("treeUri", s.treeUri); put("displayName", s.displayName); put("addedAt", s.addedAt)
            })
        }
    }

    private fun parseSources(arr: JSONArray?): List<FileSourceEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<FileSourceEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                FileSourceEntity(
                    id = o.optLong("id"), treeUri = o.optString("treeUri"),
                    displayName = o.optString("displayName"), addedAt = o.optLong("addedAt")
                )
            )
        }
        return out
    }

    private fun entriesToJson(items: List<FileEntryEntity>) = JSONArray().apply {
        items.forEach { f ->
            put(JSONObject().apply {
                put("id", f.id); put("uri", f.uri); put("name", f.name); put("mimeType", f.mimeType)
                put("size", f.size); put("category", f.category); put("isFavorite", f.isFavorite)
                put("addedAt", f.addedAt)
                put("lastOpenedAt", f.lastOpenedAt ?: JSONObject.NULL)
            })
        }
    }

    private fun parseEntries(arr: JSONArray?): List<FileEntryEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<FileEntryEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                FileEntryEntity(
                    id = o.optLong("id"), uri = o.optString("uri"), name = o.optString("name"),
                    mimeType = o.optString("mimeType"), size = o.optLong("size"),
                    category = o.optString("category", "عام"), isFavorite = o.optBoolean("isFavorite"),
                    addedAt = o.optLong("addedAt"),
                    lastOpenedAt = if (o.isNull("lastOpenedAt")) null else o.optLong("lastOpenedAt")
                )
            )
        }
        return out
    }
    // ===== phase 2: jobs, wallets, goals, projects, debt payments =====

    /**
     * معرّف صفر معناه "مش مربوط" (سجل قديم قبل ربط المحافظ)، وأي معرّف تاني مش موجود في الملف
     * معناه ملف تالف: بنرفضه بصراحة بدل ما ننقل السجل لمحفظة تانية بالغلط.
     */
    private fun danglingReferences(payload: BackupPayload): String? {
        val walletIds = payload.wallets.map { it.id }.toSet()
        val jobIds = payload.jobs.map { it.id }.toSet()
        val projectIds = payload.projects.map { it.id }.toSet()
        val debtIds = payload.debts.map { it.id }.toSet()
        payload.transactions.firstOrNull { it.walletId != 0L && it.walletId !in walletIds }?.let {
            return "حركة مالية بتشير لمحفظة مش موجودة في الملف (المحفظة ${it.walletId}). الملف ناقص أو متعدل."
        }
        payload.walletTransfers.firstOrNull { it.fromWalletId !in walletIds || it.toWalletId !in walletIds }?.let {
            return "تحويل بين محفظتين بيشير لمحفظة مش موجودة في الملف. الملف ناقص أو متعدل."
        }
        payload.workEntries.firstOrNull { it.jobId != 0L && it.jobId !in jobIds }?.let {
            return "يوم حضور بيشير لوظيفة مش موجودة في الملف (الوظيفة ${it.jobId}). الملف ناقص أو متعدل."
        }
        payload.workAdvances.firstOrNull { it.jobId != 0L && it.jobId !in jobIds }?.let {
            return "سلفة بتشير لوظيفة مش موجودة في الملف (الوظيفة ${it.jobId}). الملف ناقص أو متعدل."
        }
        payload.tasks.firstOrNull { it.projectId != null && it.projectId !in projectIds }?.let {
            return "مهمة بتشير لمشروع مش موجود في الملف (المشروع ${it.projectId}). الملف ناقص أو متعدل."
        }
        payload.debtPayments.firstOrNull { it.debtId !in debtIds }?.let {
            return "دفعة دين بتشير لدين مش موجود في الملف (الدين ${it.debtId}). الملف ناقص أو متعدل."
        }
        return null
    }

    private fun jobsToJson(items: List<JobEntity>) = JSONArray().apply {
        items.forEach { j ->
            put(JSONObject().apply {
                put("id", j.id); put("name", j.name); put("rateType", j.rateType)
                put("dailyRate", j.dailyRate); put("monthlyRate", j.monthlyRate)
                put("workDays", j.workDays); put("startMinute", j.startMinute)
                put("endMinute", j.endMinute); put("paydayDay", j.paydayDay)
                put("isActive", j.isActive); put("createdAt", j.createdAt)
                put("usesDefaultName", j.usesDefaultName)
            })
        }
    }

    private fun parseJobs(arr: JSONArray?): List<JobEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<JobEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                JobEntity(
                    id = o.optLong("id"), name = o.optString("name", ""),
                    rateType = o.optString("rateType", JobEntity.RATE_DAILY),
                    dailyRate = o.optDouble("dailyRate", 0.0),
                    monthlyRate = o.optDouble("monthlyRate", 0.0),
                    workDays = o.optString("workDays", "7,1,2,3,4"),
                    startMinute = o.optInt("startMinute", 540),
                    endMinute = o.optInt("endMinute", 1020),
                    paydayDay = o.optInt("paydayDay", 3),
                    isActive = o.optBoolean("isActive", true),
                    createdAt = o.optLong("createdAt"),
                    usesDefaultName = o.optBoolean("usesDefaultName", false)
                )
            )
        }
        return out
    }

    private fun walletsToJson(items: List<WalletEntity>) = JSONArray().apply {
        items.forEach { w ->
            put(JSONObject().apply {
                put("id", w.id); put("name", w.name); put("kind", w.kind)
                put("openingBalance", w.openingBalance); put("isDefault", w.isDefault)
                put("createdAt", w.createdAt); put("usesDefaultName", w.usesDefaultName)
            })
        }
    }

    private fun parseWallets(arr: JSONArray?): List<WalletEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<WalletEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                WalletEntity(
                    id = o.optLong("id"), name = o.optString("name", ""),
                    kind = o.optString("kind", WalletEntity.KIND_CASH),
                    openingBalance = o.optDouble("openingBalance", 0.0),
                    isDefault = o.optBoolean("isDefault", false),
                    createdAt = o.optLong("createdAt"),
                    usesDefaultName = o.optBoolean("usesDefaultName", false)
                )
            )
        }
        return out
    }

    private fun transfersToJson(items: List<WalletTransferEntity>) = JSONArray().apply {
        items.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id); put("fromWalletId", t.fromWalletId); put("toWalletId", t.toWalletId)
                put("amount", t.amount); put("note", t.note); put("date", t.date)
            })
        }
    }

    private fun parseTransfers(arr: JSONArray?): List<WalletTransferEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<WalletTransferEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                WalletTransferEntity(
                    id = o.optLong("id"), fromWalletId = o.optLong("fromWalletId"),
                    toWalletId = o.optLong("toWalletId"), amount = o.optDouble("amount", 0.0),
                    note = o.optString("note", ""), date = o.optLong("date")
                )
            )
        }
        return out
    }

    private fun goalsToJson(items: List<SavingsGoalEntity>) = JSONArray().apply {
        items.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
                put("savedAmount", g.savedAmount)
                put("deadlineEpochDay", g.deadlineEpochDay ?: JSONObject.NULL)
                put("isArchived", g.isArchived); put("createdAt", g.createdAt)
            })
        }
    }

    private fun parseGoals(arr: JSONArray?): List<SavingsGoalEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<SavingsGoalEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                SavingsGoalEntity(
                    id = o.optLong("id"), name = o.optString("name", ""),
                    targetAmount = o.optDouble("targetAmount", 0.0),
                    savedAmount = o.optDouble("savedAmount", 0.0),
                    deadlineEpochDay = if (o.isNull("deadlineEpochDay")) null else o.optLong("deadlineEpochDay"),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun projectsToJson(items: List<ProjectEntity>) = JSONArray().apply {
        items.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("colorIndex", p.colorIndex)
                put("isArchived", p.isArchived); put("createdAt", p.createdAt)
            })
        }
    }

    private fun parseProjects(arr: JSONArray?): List<ProjectEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<ProjectEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ProjectEntity(
                    id = o.optLong("id"), name = o.optString("name", ""),
                    colorIndex = o.optInt("colorIndex", 0),
                    isArchived = o.optBoolean("isArchived", false),
                    createdAt = o.optLong("createdAt")
                )
            )
        }
        return out
    }

    private fun debtPaymentsToJson(items: List<DebtPaymentEntity>) = JSONArray().apply {
        items.forEach { d ->
            put(JSONObject().apply {
                put("id", d.id); put("debtId", d.debtId); put("amount", d.amount)
                put("date", d.date); put("note", d.note)
            })
        }
    }

    private fun parseDebtPayments(arr: JSONArray?): List<DebtPaymentEntity> {
        if (arr == null) return emptyList()
        val out = ArrayList<DebtPaymentEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                DebtPaymentEntity(
                    id = o.optLong("id"), debtId = o.optLong("debtId"),
                    amount = o.optDouble("amount", 0.0), date = o.optLong("date"),
                    note = o.optString("note", "")
                )
            )
        }
        return out
    }
}
