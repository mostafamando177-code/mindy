package com.mindy.app

import android.content.Context
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.data.repo.EventRepository
import com.mindy.app.data.repo.FileRepository
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.FocusRepository
import com.mindy.app.data.repo.HabitRepository
import com.mindy.app.data.repo.NoteRepository
import com.mindy.app.data.repo.TaskRepository
import com.mindy.app.data.repo.WorkRepository
import com.mindy.app.data.repo.JobRepository
import com.mindy.app.data.repo.WalletRepository
import com.mindy.app.data.repo.SavingsRepository
import com.mindy.app.data.repo.ProjectRepository
import com.mindy.app.data.repo.DebtPaymentRepository
import com.mindy.app.data.repo.TaskChecklistRepository
import com.mindy.app.reminder.Notifier
import com.mindy.app.reminder.ReminderScheduler

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: MindyDatabase = MindyDatabase.get(appContext)
    val settings = SettingsRepository(appContext)

    /** صورة الملف الشخصي: ملف محلي واحد، برّه قاعدة البيانات وبرّه النسخة الاحتياطية. */
    val avatar = com.mindy.app.data.prefs.AvatarStore(appContext)

    /** بوابة قفل التطبيق: بتقرأ الإعدادات وتقرر متى الشاشة تتقفل. */
    val appLock = com.mindy.app.data.security.AppLockController(
        settings,
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
        )
    )

    val taskRepo = TaskRepository(database.taskDao())

    /** سجل النشاط: كل الأقسام بتسجّل فيه، والقراءة منه بفلترة وبحث. */
    val activityLog = com.mindy.app.data.repo.ActivityLogRepository(database.activityLogDao())
        .also { com.mindy.app.data.repo.ActivityRecorder.attach(it) }
    val notifications = com.mindy.app.data.repo.NotificationRepository(database.notificationDao())
    val eventRepo = EventRepository(database.eventDao())
    val noteRepo = NoteRepository(database.noteDao())
    val financeRepo = FinanceRepository(database.transactionDao(), database.debtDao(), database.budgetDao(), database.walletDao())
    val habitRepo = HabitRepository(database.habitDao(), database.habitLogDao())
    val focusRepo = FocusRepository(database.focusDao())
    val fileRepo = FileRepository(database.fileDao())
    val workRepo = WorkRepository(
        database.workDao(),
        database.workAdvanceDao(),
        database.workAuditDao(),
        database,
        database.payAdjustmentDao()
    )
    val workAuditRepo = com.mindy.app.data.repo.WorkAuditRepository(database.workAuditDao())

    // مرحلة ٢: الوظائف والمحافظ وأهداف الادخار والمشروعات وسجل سداد الديون
    val jobRepo = JobRepository(database.jobDao(), settings)
    val walletRepo = WalletRepository(database.walletDao(), database.walletTransferDao())
    val savingsRepo = SavingsRepository(database.savingsGoalDao())
    val projectRepo = ProjectRepository(database.projectDao())
    val debtPaymentRepo = DebtPaymentRepository(database.debtPaymentDao())
    val taskChecklistRepo = TaskChecklistRepository(database.taskChecklistDao())
    val goalRepo = com.mindy.app.data.repo.GoalRepository(database.goalDao())
    val savingsTransfers = com.mindy.app.data.repo.SavingsTransferService(database)
    val dashboard = com.mindy.app.data.repo.DashboardRepository(database)
    val debtLedger = com.mindy.app.data.repo.DebtLedgerService(database)

    /** مشغّل الأصوات: ملفات مدمجة، بيقرأ تفضيلات الصوت بنفسه. */
    val sounds = com.mindy.app.util.SoundPlayer(appContext, settings)

    val notifier = Notifier(appContext)
    val reminders = ReminderScheduler(appContext)

    /** مولّد مرات المهام المتكررة: بيشتغل عند فتح التطبيق وفي الفحص الدوري، مش بس في شاشة المهام. */
    val taskSeries = com.mindy.app.data.repo.TaskSeriesEngine(database, taskRepo) { created ->
        runCatching { reminders.armTask(created) }
    }
    val backup = BackupManager(appContext, database, settings)
}
