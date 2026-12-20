package com.mindy.app

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mindy.app.reminder.ReminderSweepWorker
import com.mindy.app.reminder.TimerRecovery
import com.mindy.app.reminder.WorkPayReminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MindyApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
        container.notifier.ensureChannels()
        // استعادة المؤقتات التي كانت تعمل قبل إعادة تشغيل الجهاز أو موت العملية
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { TimerRecovery.reconcile(container) }
            // بعد الترقية أو التثبيت الجديد: وظيفة ومحفظة افتراضيتان موجودتان دايمًا،
            // والوظيفة الافتراضية تاخد مواعيد الشغل والأجر ويوم القبض من الإعدادات الموجودة مرة واحدة
            // مفيش وظيفة افتراضية بتتزرع: الوظائف بقت بيانات المستخدم وحده.
            // المزامنة لسه بتشتغل بس على الوظيفة القديمة اللي كانت متزرعة قبل كده.
            runCatching {
                // مرة واحدة بعد الترقية: نشيل "وظيفتي" الافتراضية لو لسه ما اتلمستش.
                if (!container.settings.settings.first().defaultJobCleanupDone) {
                    container.jobRepo.removeUntouchedDefaultJob()
                    container.settings.setDefaultJobCleanupDone(true)
                }
                container.jobRepo.syncDefaultJobFromSettingsOnce()
            }
            runCatching {
                container.walletRepo.ensureDefaultWallet()
                container.walletRepo.attributeUnassignedToDefault()
            }
            // استكمال مرات المهام المتكررة عند فتح التطبيق: التقويم والتنبيهات بيشوفوا المرات الجديدة
            // من غير ما تحتاج تفتح شاشة المهام. (التنبيه نفسه بيتم جدولته وقت التوليد.)
            runCatching { container.taskSeries.ensureAll() }
            runCatching { WorkPayReminder.armNext(container) }
            runCatching { com.mindy.app.reminder.WorkStartReminder.armNext(container) }
            runCatching { WorkPayReminder.armAll(container) }
            runCatching { com.mindy.app.reminder.WorkStartReminder.armAll(container) }
        }
        runCatching {
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                ReminderSweepWorker.NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderSweepWorker>(6, TimeUnit.HOURS).build()
            )
        }
    }

    companion object {
        lateinit var instance: MindyApp
            private set
    }
}
