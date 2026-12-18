package com.mindy.app.ui.jobs

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.JobEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** وظائف ومصادر دخل متعددة: إضافة وتعديل وحذف، وأجر يومي أو شهري لكل وظيفة. */
class JobsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.jobRepo
    private val work = (app as MindyApp).container.workRepo

    private val _jobs = MutableStateFlow<List<JobEntity>>(emptyList())
    val jobs: StateFlow<List<JobEntity>> = _jobs.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { _jobs.value = repo.all() }
    }

    fun clearMessage() { _message.value = null }

    fun save(job: JobEntity) {
        viewModelScope.launch {
            repo.save(job)
            container.sounds.play(com.mindy.app.util.SoundEvent.SAVE_OK)
            _message.value = "تم حفظ الوظيفة."
            refresh()
            // تعديل جدول أو يوم قبض وظيفة بيعيد جدولة تنبيهاتها لوحدها.
            rearmReminders()
        }
    }

    /** إعادة جدولة تنبيهات الشغل والقبض لكل وظيفة نشطة بعد أي تعديل. */
    private fun rearmReminders() {
        viewModelScope.launch {
            runCatching { com.mindy.app.reminder.WorkStartReminder.armAll(container) }
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    fun rename(job: JobEntity, newName: String) {
        viewModelScope.launch {
            repo.rename(job, newName)
            _message.value = "تم تغيير اسم الوظيفة."
            refresh()
            rearmReminders()
        }
    }

    /**
     * حذف آمن: لو الوظيفة عليها حضور أو سلف، لا تُحذف ولا يُمس أي سجل —
     * تُوقف بدل الحذف، فيفضل التاريخ المالي كامل ويختفي من الاختيار.
     */
    fun delete(job: JobEntity) {
        viewModelScope.launch {
            val entries = runCatching { work.all().count { it.jobId == job.id } }.getOrDefault(0)
            val advances = runCatching { work.allAdvances().count { it.jobId == job.id } }.getOrDefault(0)
            if (entries > 0 || advances > 0) {
                repo.save(job.copy(isActive = false))
                _message.value = "الوظيفة عليها $entries يوم حضور و$advances سلفة، فاتوقفت بدل الحذف. سجلها المالي كما هو."
            } else {
                repo.delete(job.id)
                _message.value = "تم حذف الوظيفة."
            }
            refresh()
            // الوظيفة المتوقفة أو المحذوفة لازم تنبيهاتها تتلغي — بالهوية وبالكود الثابت.
            runCatching { com.mindy.app.reminder.WorkStartReminder.cancelJob(container, job.id) }
            runCatching { com.mindy.app.reminder.WorkPayReminder.cancelJob(container, job.id) }
            rearmReminders()
        }
    }
}
