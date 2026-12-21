package com.mindy.app.ui.tools

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.ui.tools.commands.CommandAction
import com.mindy.app.ui.tools.commands.CommandEngine
import com.mindy.app.ui.tools.commands.CommandExecutor
import com.mindy.app.ui.tools.commands.CommandParser
import com.mindy.app.ui.tools.commands.CommandWorld
import com.mindy.app.ui.tools.commands.OpState
import com.mindy.app.ui.tools.commands.ParsedCommand
import com.mindy.app.ui.tools.commands.PlannedOp
import com.mindy.app.ui.tools.commands.TargetMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * حالة «مركز الأوامر»: نص حر → فهم → معاينة → تأكيد.
 *
 * كل أمر في الرسالة بيتحلل لوحده، وأي أمر فيه غموض بيتوقف لوحده ويطلب التفاصيل،
 * والباقي بيكمل. «إلغاء» ما بيكتبش حاجة، و«تأكيد» بيعيد التحقق قبل الكتابة.
 */
class QuickCommandsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val executor = CommandExecutor(container)
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    data class UiState(
        val input: String = "",
        val ops: List<PlannedOp> = emptyList(),
        val suggestions: List<String> = emptyList(),
        val results: List<String> = emptyList(),
        val busy: Boolean = false,
        val navRoute: String? = null,
        val history: List<String> = listOf(),
        val editing: Int = -1
    ) {
        val readyCount: Int get() = ops.count { it.ready }
        val blockedCount: Int get() = ops.count { !it.ready }
        val canConfirm: Boolean get() = ops.isNotEmpty() && blockedCount == 0 && !busy
        val preview: String get() = ops.joinToString("\n") { it.preview }
    }

    private val _state = MutableStateFlow(UiState(history = loadHistory()))
    val state: StateFlow<UiState> = _state

    private var world: CommandWorld = CommandWorld()

    fun onInputChange(value: String) {
        _state.value = _state.value.copy(input = value, results = emptyList())
        if (value.isBlank()) {
            _state.value = _state.value.copy(ops = emptyList(), suggestions = emptyList())
            return
        }
        _state.value = _state.value.copy(suggestions = CommandParser.suggestions(value))
        analyze(value)
    }

    private fun analyze(text: String) {
        viewModelScope.launch {
            val today = LocalDate.now()
            world = executor.world(today)
            val ops = CommandEngine.plan(text, world, today)
            _state.value = _state.value.copy(ops = ops)
        }
    }

    private fun reanalyze(index: Int, transform: (ParsedCommand) -> ParsedCommand) {
        val current = _state.value.ops.getOrNull(index) ?: return
        viewModelScope.launch {
            val today = LocalDate.now()
            world = executor.world(today)
            val updated = CommandEngine.resolve(transform(current.command), world, today)
            val ops = _state.value.ops.toMutableList()
            if (index in ops.indices) ops[index] = updated
            _state.value = _state.value.copy(ops = ops)
        }
    }

    /** تعديل المبلغ قبل التأكيد: اللي بيتعرض هو اللي هيتكتب. */
    fun setAmount(index: Int, amount: Double?) =
        reanalyze(index) { it.copy(amount = amount) }

    /** تعديل النص (عنوان مهمة، نص ملاحظة، اسم عادة/هدف). */
    fun setText(index: Int, text: String) = reanalyze(index) { it.copy(text = text) }

    /** تعديل التصنيف. */
    fun setCategory(index: Int, category: String) = reanalyze(index) { it.copy(category = category) }

    /** تعديل التاريخ. */
    fun setDate(index: Int, date: LocalDate) =
        reanalyze(index) { it.copy(moment = it.moment.copy(date = date, explicit = true, ambiguous = false)) }

    /** اختيار عنصر من عناصر موجودة فعلاً (مهمة، ملاحظة، عادة، هدف). */
    fun choose(index: Int, label: String) =
        reanalyze(index) { it.copy(text = label, targetMode = TargetMode.BY_NAME) }

    fun openEditor(index: Int) {
        _state.value = _state.value.copy(editing = if (_state.value.editing == index) -1 else index)
    }

    fun confirm() {
        val current = _state.value
        if (!current.canConfirm) return
        _state.value = current.copy(busy = true)
        viewModelScope.launch {
            val today = LocalDate.now()
            val results = mutableListOf<String>()
            var navRoute: String? = null
            current.ops.forEach { op ->
                val action = op.action ?: return@forEach
                when (action) {
                    is CommandAction.Navigate -> navRoute = action.route
                    else -> runCatching { executor.run(action, today) }
                        .onSuccess { results.add(it) }
                        .onFailure { results.add("تعذّر التنفيذ: " + (it.message ?: "خطأ غير معروف")) }
                }
            }
            val text = current.input.trim()
            if (text.isNotEmpty()) rememberCommand(text)
            _state.value = _state.value.copy(
                input = "",
                ops = emptyList(),
                suggestions = emptyList(),
                results = results,
                busy = false,
                navRoute = navRoute,
                editing = -1,
                history = loadHistory()
            )
        }
    }

    fun clearNavRoute() {
        _state.value = _state.value.copy(navRoute = null)
    }

    fun cancel() {
        _state.value = _state.value.copy(input = "", ops = emptyList(), results = emptyList(), suggestions = emptyList(), editing = -1)
    }

    /** مسح سجل الأوامر فقط (مش البيانات). */
    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
        _state.value = _state.value.copy(history = emptyList())
    }

    fun todayText(): String = LocalDate.now().toString()

    private fun rememberCommand(text: String) {
        val list = (listOf(text) + loadHistory()).distinct().take(MAX_HISTORY)
        prefs.edit().putString(KEY_HISTORY, list.joinToString("\n")).apply()
    }

    private fun loadHistory(): List<String> =
        prefs.getString(KEY_HISTORY, null)
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?.take(MAX_HISTORY)
            ?: emptyList()

    companion object {
        private const val PREFS = "mindy_commands"
        private const val KEY_HISTORY = "history"
        private const val MAX_HISTORY = 20
    }
}
