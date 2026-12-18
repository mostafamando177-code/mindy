package com.mindy.app

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.ui.wallets.WalletsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * لقطة أرصدة المحافظ: الإجمالي المعروض لازم يساوي مجموع أرصدة الكروت في نفس اللقطة،
 * قبل التحويل وبعده. التحويل بين محفظتين ما بيغيّرش الإجمالي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WalletsBalanceSnapshotTest {

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** قراءة الأرصدة بتحصل على خيط خلفي، فبنستنى اللقطة تتحمّل قبل القراءة. */
    private fun awaitSnapshot(viewModel: WalletsViewModel): WalletsViewModel.Snapshot {
        repeat(40) {
            idle()
            Thread.sleep(50)
            if (viewModel.snapshot.value.wallets.isNotEmpty()) return viewModel.snapshot.value
        }
        return viewModel.snapshot.value
    }

    @Test
    fun snapshotTotalEqualsTheSumOfTheCardsBeforeAndAfterATransfer() = runBlocking {
        val container = MindyApp.instance.container
        container.walletRepo.all().forEach { container.walletRepo.delete(it.id) }
        container.financeRepo.clear()

        val cash = container.walletRepo.save(WalletEntity(name = "نقدية", isDefault = true, openingBalance = 500.0))
        val bank = container.walletRepo.save(
            WalletEntity(name = "بنك مصر", kind = WalletEntity.KIND_BANK, openingBalance = 4_200.0)
        )
        val ewallet = container.walletRepo.save(
            WalletEntity(name = "فودافون كاش", kind = WalletEntity.KIND_EWALLET, openingBalance = 350.0)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "INCOME", amount = 320.0, category = "أجر", date = 1L, walletId = cash)
        )
        container.financeRepo.saveTransaction(
            TransactionEntity(type = "EXPENSE", amount = 180.0, category = "طعام", date = 1L, walletId = bank)
        )

        // قبل التحويل: 500+320 + 4200−180 + 350
        val before = container.walletRepo.balances()
        assertEquals(5_190.0, before.values.sum(), 0.0001)
        assertEquals(820.0, before[cash]!!, 0.0001)
        assertEquals(4_020.0, before[bank]!!, 0.0001)

        val viewModel = WalletsViewModel(ApplicationProvider.getApplicationContext())
        val first = awaitSnapshot(viewModel)
        assertEquals("الإجمالي المعروض = مجموع الكروت", first.balances.values.sum(), first.total, 0.0001)
        assertEquals(5_190.0, first.total, 0.0001)
        assertEquals(820.0, first.balances[cash]!!, 0.0001)
        assertEquals(3, first.wallets.size)

        // التحويل بيحرّك محفظتين ويسيب الإجمالي زي ما هو
        container.walletRepo.transfer(bank, cash, 250.0)
        viewModel.refresh()
        repeat(40) {
            idle()
            Thread.sleep(50)
            if (viewModel.snapshot.value.balances[cash] == 1_070.0) return@repeat
        }
        val second = viewModel.snapshot.value
        assertEquals("التحويل ما بيغيّرش الإجمالي", 5_190.0, second.total, 0.0001)
        assertEquals(second.balances.values.sum(), second.total, 0.0001)
        assertEquals(1_070.0, second.balances[cash]!!, 0.0001)
        assertEquals(3_770.0, second.balances[bank]!!, 0.0001)
        assertEquals("المحفظة اللي ما اتغيرتش", 350.0, second.balances[ewallet]!!, 0.0001)

        // لقطة واحدة: مفيش حالة يكون فيها الإجمالي صفر والكروت فيها أرقام
        assertTrue("الإجمالي مش صفر والكروت مليانة", second.total > 0.0 && second.balances.isNotEmpty())
    }
}
