package com.mindy.app.ui.goals

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.util.GoalProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.mindy.app.ui.i18n.tr

/**
 * أهداف أسبوعية وشهرية: التقدم بيتحسب من السجلات الموجودة (مهام مكتملة،
 * أيام شغل، عادات) في الفترة الحالية، أو بيتسجل يدوياً لو المقياس يدوي.
 */
class GoalsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val goalsRepo = container.goalRepo

    val goals: StateFlow<List<GoalEntity>> = goalsRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _progress = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val progress: StateFlow<Map<Long, Int>> = _progress.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    init { refresh() }

    /** إعادة حساب التقدم لكل الأهداف من البيانات الحالية. */
    fun refresh() {
        viewModelScope.launch {
            runCatching {
                val goalsNow = goalsRepo.all()
                val tasks = container.taskRepo.all()
                val work = container.workRepo.all()
                val habitLogs = container.habitRepo.allLogs()
                val out = HashMap<Long, Int>()
                goalsNow.forEach { goal ->
                    // نفس محرك الحسابات المركزي (الودجت والتقارير بيقروا نفس الرقم).
                    out[goal.id] = com.mindy.app.util.Metrics.goalCurrent(goal, tasks, work, habitLogs)
                }
                _progress.value = out
            }
        }
    }

    fun save(goal: GoalEntity) {
        viewModelScope.launch {
            if (goal.title.isBlank()) {
                _message.value = tr("اكتب عنوان الهدف أولاً.")
                return@launch
            }
            goalsRepo.save(goal)
            refresh()
        }
    }

    fun delete(goal: GoalEntity) {
        viewModelScope.launch {
            goalsRepo.delete(goal.id)
            refresh()
        }
    }

    /** زيادة أو تقليل التقدم اليدوي بهدف واحد. */
    fun bumpManual(goal: GoalEntity, delta: Int) {
        viewModelScope.launch {
            val value = (goal.manualValue + delta).coerceAtLeast(0)
            goalsRepo.save(goal.copy(manualValue = value))
            refresh()
        }
    }
}
