package com.mindy.app.ui.wallets

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.WalletEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** المحافظ: إضافة محفظة، عرض رصيد كل محفظة، وتحويل بين محفظتين. */
class WalletsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as MindyApp).container.walletRepo
    private val finance = (app as MindyApp).container.financeRepo

    private val _wallets = MutableStateFlow<List<WalletEntity>>(emptyList())
    val wallets: StateFlow<List<WalletEntity>> = _wallets.asStateFlow()

    /**
     * لقطة واحدة متسقة: المحافظ وأرصدتها معًا. الإجمالي محسوب من نفس الخريطة،
     * فمستحيل الواجهة تعرض إجمالي مختلف عن مجموع الأرصدة اللي جانبها.
     */
    data class Snapshot(
        val wallets: List<WalletEntity> = emptyList(),
        val balances: Map<Long, Double> = emptyMap()
    ) {
        /** إجمالي كل المحافظ (مجموع الأرصدة) — بيفضل معروض للشفافية. */
        val total: Double get() = balances.values.sum()

        /** المحفظة النقدية: هي اللي بتحمل صافي الرصيد. */
        val cashWallet: WalletEntity?
            get() = wallets.firstOrNull { it.kind == WalletEntity.KIND_CASH }
                ?: wallets.firstOrNull { it.isDefault }
                ?: wallets.firstOrNull()

        /** صافي الرصيد = رصيد المحفظة النقدية، وهو نفس الرقم اللي في الرئيسية. */
        val net: Double get() = cashWallet?.let { balances[it.id] ?: 0.0 } ?: 0.0
    }

    private val _snapshot = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val wallets = repo.all()
            val balances = repo.balances()
            // انبعاث واحد: المحافظ والأرصدة والإجمالي بيتغيروا مع بعض
            _snapshot.value = Snapshot(wallets = wallets, balances = balances)
            _wallets.value = wallets
        }
    }

    fun clearMessage() { _message.value = null }

    fun save(wallet: WalletEntity) {
        viewModelScope.launch {
            repo.save(wallet)
            _message.value = "تم حفظ المحفظة."
            refresh()
        }
    }

    /** تعديل رصيد أي محفظة باليد (نقدية أو إلكترونية) بنفس الطريقة. */
    fun setAmount(wallet: WalletEntity, value: Double) {
        viewModelScope.launch {
            repo.setBalanceByHand(wallet, value)
            _message.value = "تم تعديل رصيد المحفظة."
            refresh()
        }
    }

    fun rename(wallet: WalletEntity, newName: String) {
        viewModelScope.launch {
            repo.rename(wallet, newName)
            refresh()
        }
    }

    /**
     * لا تُحذف محفظة عليها حركات أو تحويلات: الحذف كان هيخلي الحركة بلا محفظة.
     * المستخدم لازم ينقل الحركات أو يحذفها بنفسه الأول.
     */
    fun delete(wallet: WalletEntity) {
        viewModelScope.launch {
            val movements = runCatching {
                finance.allTransactions().count { it.walletId == wallet.id }
            }.getOrDefault(0)
            val transfers = runCatching {
                repo.allTransfers().count { it.fromWalletId == wallet.id || it.toWalletId == wallet.id }
            }.getOrDefault(0)
            if (movements > 0 || transfers > 0) {
                _message.value = "المحفظة عليها $movements حركة و$transfers تحويل، فمش هتتحذف. انقل حركاتها الأول."
            } else {
                repo.delete(wallet.id)
                _message.value = "تم حذف المحفظة."
            }
            refresh()
        }
    }

    fun transfer(fromWalletId: Long, toWalletId: Long, amount: Double, note: String = "") {
        viewModelScope.launch {
            val result = runCatching { repo.transfer(fromWalletId, toWalletId, amount, note) }
            _message.value = result.fold(
                onSuccess = { "تم التحويل." },
                onFailure = { it.message ?: "تعذر التحويل." }
            )
            refresh()
        }
    }
}
