package com.mindy.app.ui.savings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.util.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** أهداف الادخار: الهدف والمتجمع ونسبة الإنجاز والمطلوب شهرياً ويومياً. */
class SavingsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.savingsRepo
    private val walletRepo = container.walletRepo

    /** المحفظة اللي المساهمة بتتنقل منها. الافتراضي: المحفظة الافتراضية. */
    private val _selectedWalletId = MutableStateFlow(0L)
    val selectedWalletId: StateFlow<Long> = _selectedWalletId.asStateFlow()

    fun selectWallet(walletId: Long) { _selectedWalletId.value = walletId }

    private val _goals = MutableStateFlow<List<SavingsGoalEntity>>(emptyList())
    val goals: StateFlow<List<SavingsGoalEntity>> = _goals.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            runCatching {
                if (_selectedWalletId.value == 0L) {
                    val wallets = walletRepo.all()
                    _selectedWalletId.value = (wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull())?.id ?: 0L
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { _goals.value = repo.all() }
    }

    /** معاينة أثر حذف الهدف: بتتحمّل قبل ما يظهر التأكيد، فالمبلغ ظاهر في نص الحوار. */
    private val _deletePreview = MutableStateFlow<com.mindy.app.data.repo.SavingsTransferService.DeletePreview?>(null)
    val deletePreview: StateFlow<com.mindy.app.data.repo.SavingsTransferService.DeletePreview?> =
        _deletePreview.asStateFlow()

    fun previewDeletion(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            _deletePreview.value = runCatching { container.savingsTransfers.deletionPreview(goal.id) }.getOrNull()
        }
    }

    fun clearDeletionPreview() { _deletePreview.value = null }

    fun clearMessage() { _message.value = null }

    fun save(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repo.save(goal)
            _message.value = "تم حفظ الهدف."
            refresh()
        }
    }

    /** إضافة مبلغ للهدف: المبلغ المتراكم لا يتجاوز قيمة الهدف. */
    fun contribute(goal: SavingsGoalEntity, amount: Double) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            // القاعدة الرابعة: المساهمة حركة داخلية من المحفظة للهدف في معاملة واحدة:
            // سطر مساهمة + خصم من المحفظة + زيادة على الهدف، أو مفيش حاجة خالص.
            val walletId = _selectedWalletId.value
            if (walletId == 0L) {
                _message.value = "اختار محفظة الأول عشان المساهمة تتنقل منها."
                return@launch
            }
            when (val result = runCatching { container.savingsTransfers.contribute(goal.id, walletId, amount) }.getOrNull()) {
                is com.mindy.app.data.repo.SavingsTransferService.Result.Done -> {
                    // صوت الهدف المالي لما المساهمة تخلّص الهدف بالظبط.
                    val after = runCatching {
                        container.savingsRepo.all().firstOrNull { it.id == goal.id }
                    }.getOrNull()
                    if (after != null && after.targetAmount > 0.0 && after.savedAmount >= after.targetAmount &&
                        goal.savedAmount < goal.targetAmount
                    ) {
                        container.sounds.play(com.mindy.app.util.SoundEvent.GOAL_REACHED)
                    }
                }
                is com.mindy.app.data.repo.SavingsTransferService.Result.Rejected -> {
                    val available = Money.format(result.available)
                    _message.value = when (result.reason) {
                        com.mindy.app.data.repo.SavingsTransferService.Reason.NO_WALLET -> "المحفظة المختارة مش موجودة."
                        com.mindy.app.data.repo.SavingsTransferService.Reason.NOTHING_AVAILABLE ->
                            "مفيش مبلغ متاح: رصيد المحفظة أو المتبقي على الهدف صفر."
                        com.mindy.app.data.repo.SavingsTransferService.Reason.EXCEEDS_BALANCE ->
                            "رصيد المحفظة أقل من المبلغ. المتاح منها: $available"
                        com.mindy.app.data.repo.SavingsTransferService.Reason.EXCEEDS_TARGET ->
                            "المبلغ أكبر من المتبقي على الهدف. المتبقي: $available"
                        else -> "المبلغ غير صالح."
                    }
                    return@launch
                }
                else -> {
                    _message.value = "ماحصلش تسجيل المساهمة، حاول تاني."
                    return@launch
                }
            }
            _message.value = "تم تسجيل مبلغ الادخار."
            refresh()
        }
    }

    /**
     * حذف الهدف: المساهمات السارية بترجع لمحافظها في نفس المعاملة،
     * فما ينفعش الفلوس تفضل مخصومة من المحفظة بعد ما الهدف يتمسح.
     */
    fun delete(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            when (val result = runCatching { container.savingsTransfers.deleteGoal(goal.id) }.getOrNull()) {
                is com.mindy.app.data.repo.SavingsTransferService.DeleteResult.Deleted ->
                    _message.value = if (result.restored > 0.0) {
                        "تم حذف الهدف، و" + Money.format(result.restored) + " رجعت للمحفظة."
                    } else {
                        "تم حذف الهدف."
                    }
                is com.mindy.app.data.repo.SavingsTransferService.DeleteResult.NotFound ->
                    _message.value = "الهدف مش موجود."
                else -> _message.value = "ماحصلش حذف الهدف، حاول تاني."
            }
            refresh()
        }
    }
}
