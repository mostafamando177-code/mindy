package com.mindy.app.ui.tools

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * حالة «الأوامر السريعة»: نص → معاينة → تأكيد.
 * «إلغاء» لا يكتب شيئًا، و«تأكيد» يعيد التحقق قبل الكتابة.
 */
class QuickCommandsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container

    private val runner = QuickCommandRunner(
        work = container.workRepo,
        tasks = container.taskRepo,
        notes = container.noteRepo,
        finance = container.financeRepo,
        dayRate = { container.settings.settings.first().workDailyRate }
    )

    data class UiState(
        val input: String = "",
        val preview: String = "",
        val blocked: Boolean = false,
        val done: String = "",
        val showSplashHint: Boolean = true
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun onInputChange(value: String) {
        _state.value = _state.value.copy(input = value, done = "")
        val parsed = QuickCommands.parse(value)
        if (value.isBlank()) {
            _state.value = _state.value.copy(preview = "", blocked = false)
            return
        }
        viewModelScope.launch {
            when (val result = runner.describe(parsed)) {
                is QuickApply.Ready -> _state.value = _state.value.copy(preview = result.text, blocked = false)
                is QuickApply.Blocked -> _state.value = _state.value.copy(preview = result.text, blocked = true)
                is QuickApply.Done -> Unit
            }
        }
    }

    fun confirm() {
        val current = _state.value
        if (current.input.isBlank() || current.blocked) return
        val parsed = QuickCommands.parse(current.input)
        viewModelScope.launch {
            when (val result = runner.apply(parsed)) {
                is QuickApply.Done -> _state.value = _state.value.copy(
                    input = "", preview = "", blocked = false, done = result.text
                )
                is QuickApply.Blocked -> _state.value = _state.value.copy(preview = result.text, blocked = true)
                is QuickApply.Ready -> Unit
            }
        }
    }

    fun cancel() {
        _state.value = _state.value.copy(input = "", preview = "", blocked = false, done = "")
    }

    fun todayText(): String = LocalDate.now().toString()
}
