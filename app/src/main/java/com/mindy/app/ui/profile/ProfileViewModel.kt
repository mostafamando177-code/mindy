package com.mindy.app.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * الملف الشخصي: قراءة فقط. الاسم والعملة من الإعدادات، والأرقام من البيانات الفعلية.
 * مفيش تخزين جديد ولا تعديل — كل زرار بيرجّع للإعدادات.
 */
class ProfileViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container

    data class State(
        val name: String = "",
        val currency: String = "",
        val wallets: Int = 0,
        val tasks: Int = 0,
        val habits: Int = 0
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val settings = container.settings.settings.first()
            val tasks = runCatching { container.taskRepo.all().size }.getOrDefault(0)
            val habits = runCatching { container.habitRepo.allHabits().size }.getOrDefault(0)
            val wallets = runCatching { container.walletRepo.count() }.getOrDefault(0)
            _state.value = State(
                name = settings.userName,
                currency = settings.currency,
                wallets = wallets,
                tasks = tasks,
                habits = habits
            )
        }
    }
}
