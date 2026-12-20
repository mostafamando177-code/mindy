package com.mindy.app.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.ui.i18n.tr
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * البحث الشامل: بحث نصي واحد في المهام والمواعيد والمعاملات والملاحظات.
 * قراءة فقط — كل نتيجة بتوديك لشاشتها.
 */
class SearchViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container

    enum class Kind { TASKS, EVENTS, TRANSACTIONS, NOTES }

    data class Hit(
        val key: String,
        val kind: Kind,
        val title: String,
        val subtitle: String,
        val date: Long
    )

    data class Group(val kind: Kind, val title: String, val hits: List<Hit>)

    data class UiState(
        val query: String = "",
        val kind: Kind? = null,
        val groups: List<Group> = emptyList(),
        val counts: Map<Kind, Int> = emptyMap()
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var allHits: List<Hit> = emptyList()
    private var lastQuery: String = ""

    init { load() }

    fun load() {
        viewModelScope.launch {
            val tasks = runCatching { container.taskRepo.all() }.getOrDefault(emptyList())
            val events = runCatching { container.eventRepo.all() }.getOrDefault(emptyList())
            val notes = runCatching { container.noteRepo.all() }.getOrDefault(emptyList())
            val transactions = runCatching { container.financeRepo.allTransactions() }.getOrDefault(emptyList())

            allHits = tasks.map {
                Hit(
                    key = "t${it.id}",
                    kind = Kind.TASKS,
                    title = it.title,
                    subtitle = it.category.ifBlank { tr("مهمة") },
                    date = it.dueAt ?: it.createdAt
                )
            } + events.map {
                Hit(
                    key = "e${it.id}",
                    kind = Kind.EVENTS,
                    title = it.title,
                    subtitle = Dates.formatDate(it.startAt),
                    date = it.startAt
                )
            } + transactions.map {
                Hit(
                    key = "f${it.id}",
                    kind = Kind.TRANSACTIONS,
                    title = it.description.ifBlank { it.category.ifBlank { tr("حركة") } },
                    subtitle = (if (it.type == FinanceRepository.INCOME) "+" else "-") +
                        Money.format(it.amount) + " • " + Dates.formatShortDate(it.date),
                    date = it.date
                )
            } + notes.map {
                Hit(
                    key = "n${it.id}",
                    kind = Kind.NOTES,
                    title = it.title.ifBlank { it.content.take(40) },
                    subtitle = it.category.ifBlank { tr("ملاحظة") },
                    date = it.updatedAt
                )
            }
            apply()
        }
    }

    fun setQuery(value: String) {
        _state.value = _state.value.copy(query = value)
        if (value.isNotBlank()) lastQuery = value
        apply()
    }

    fun setKind(kind: Kind?) {
        _state.value = _state.value.copy(kind = kind)
        apply()
    }

    fun lastSearch(): String = lastQuery

    private fun apply() {
        val query = _state.value.query.trim()
        val kind = _state.value.kind
        val matched = if (query.isEmpty()) emptyList() else allHits.filter {
            it.title.contains(query, true) || it.subtitle.contains(query, true)
        }
        val shown = matched.filter { kind == null || it.kind == kind }
        val groups = Kind.values().mapNotNull { k ->
            val hits = shown.filter { it.kind == k }.sortedByDescending { it.date }
            if (hits.isEmpty()) null else Group(k, titleOf(k), hits)
        }
        _state.value = _state.value.copy(
            groups = groups,
            counts = matched.groupingBy { it.kind }.eachCount()
        )
    }

    private fun titleOf(kind: Kind): String = when (kind) {
        Kind.TASKS -> tr("نتائج في المهام")
        Kind.EVENTS -> tr("نتائج في المواعيد")
        Kind.TRANSACTIONS -> tr("نتائج في المعاملات")
        Kind.NOTES -> tr("نتائج في الملاحظات")
    }
}
