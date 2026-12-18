package com.mindy.app

import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.SavingsContributionEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.repo.SavingsTransferService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * المساهمة الادخارية على البيانات المحفوظة فعلًا (مش على حساب مجرد):
 * المحفظة بتنقص، الهدف بيزيد، والمجموع ثابت. التراجع والحذف بيرجّعوا الطرفين،
 * والنسخة الاحتياطية بتحمل المساهمات وترجّعها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class SavingsTransferPersistedTest {

    private val container get() = MindyApp.instance.container
    private val db get() = container.database
    private val service get() = container.savingsTransfers

    @Before
    fun clean() = runBlocking {
        db.savingsContributionDao().deleteAll()
        db.savingsGoalDao().deleteAll()
        container.financeRepo.clear()
        container.walletRepo.all().forEach { container.walletRepo.delete(it.id) }
    }

    private suspend fun walletWith(amount: Double, name: String = "نقدية"): Long {
        val id = container.walletRepo.save(WalletEntity(name = name, isDefault = true))
        container.financeRepo.saveTransaction(
            TransactionEntity(
                type = "INCOME",
                amount = amount,
                category = "رصيد",
                description = "",
                date = 0L,
                walletId = id
            )
        )
        return id
    }

    private suspend fun goal(target: Double = 5000.0): Long =
        container.savingsRepo.save(SavingsGoalEntity(name = "لابتوب", targetAmount = target, savedAmount = 0.0))

    private suspend fun balanceOf(walletId: Long): Double =
        container.walletRepo.balanceOf(db.walletDao().byId(walletId)!!)

    @Test
    fun aContributionDebitsTheWalletAndCreditsTheGoalConservingTheTotal() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        val before = container.walletRepo.totalBalance()

        val result = service.contribute(goalId, walletId, 300.0)

        assertTrue("المساهمة المفروض تنجح", result is SavingsTransferService.Result.Done)
        assertEquals("المحفظة نقصت بالقيمة", 700.0, balanceOf(walletId), 0.0001)
        assertEquals("الهدف زاد بنفس القيمة", 300.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(
            "المجموع ثابت: حركة داخلية مش مصروف",
            before,
            container.walletRepo.totalBalance() + db.savingsGoalDao().byId(goalId)!!.savedAmount,
            0.0001
        )
        assertEquals(300.0, db.savingsContributionDao().activeTotalForWallet(walletId), 0.0001)
        assertEquals("المتجمع على الهدف = مجموع مساهماته السارية", 300.0, db.savingsContributionDao().activeTotalForGoal(goalId), 0.0001)
        assertEquals("المساهمة مش مصروف مسجل", 1, db.transactionDao().all().size)
    }

    @Test
    fun theTotalAcrossWalletsAndGoalsStaysConserved() = runBlocking {
        val first = walletWith(1000.0, "نقدية")
        val second = walletWith(500.0, "بنك")
        val goalId = goal()
        val totalBefore = container.walletRepo.totalBalance()
        assertEquals(1500.0, totalBefore, 0.0001)

        service.contribute(goalId, first, 200.0)

        assertEquals(1300.0, container.walletRepo.totalBalance(), 0.0001)
        assertEquals(
            "إجمالي المحافظ + المدخر ثابت",
            totalBefore,
            container.walletRepo.totalBalance() + db.savingsGoalDao().byId(goalId)!!.savedAmount,
            0.0001
        )
        assertEquals(500.0, balanceOf(second), 0.0001)
    }

    @Test
    fun aReversalRestoresBothSidesAndKeepsTheRowAsHistory() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        val done = service.contribute(goalId, walletId, 400.0) as SavingsTransferService.Result.Done

        val reversed = service.reverse(done.contribution.id)

        assertTrue(reversed is SavingsTransferService.Result.Done)
        assertEquals("المحفظة رجعت لرصيدها", 1000.0, balanceOf(walletId), 0.0001)
        assertEquals("الهدف رجع زي ما كان", 0.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals("السطر موجود كسجل", 1, db.savingsContributionDao().forGoal(goalId).size)
        assertTrue("ومتعلّم متراجع", db.savingsContributionDao().forGoal(goalId).single().reversed)
        assertEquals(0.0, db.savingsContributionDao().activeTotalForWallet(walletId), 0.0001)
    }

    @Test
    fun reversingTwiceDoesNotDoubleCount() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        val done = service.contribute(goalId, walletId, 400.0) as SavingsTransferService.Result.Done

        service.reverse(done.contribution.id)
        val second = service.reverse(done.contribution.id)

        assertTrue("التراجع التاني مرفوض", second is SavingsTransferService.Result.NotFound)
        assertEquals(1000.0, balanceOf(walletId), 0.0001)
        assertEquals(0.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
    }

    @Test
    fun aContributionBeyondTheWalletBalanceIsRejectedWithTheAvailableAmount() = runBlocking {
        val walletId = walletWith(100.0)
        val goalId = goal()

        val result = service.contribute(goalId, walletId, 500.0)

        assertTrue(result is SavingsTransferService.Result.Rejected)
        result as SavingsTransferService.Result.Rejected
        assertEquals(SavingsTransferService.Reason.EXCEEDS_BALANCE, result.reason)
        assertEquals("المتاح الحقيقي معروف للمستخدم", 100.0, result.available, 0.0001)
        assertEquals("مفيش سطر اتكتب", 0, db.savingsContributionDao().all().size)
        assertEquals(0.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(100.0, balanceOf(walletId), 0.0001)
    }

    @Test
    fun aContributionBeyondTheRemainingTargetIsRejectedNotSilentlyTrimmed() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal(target = 250.0)

        val result = service.contribute(goalId, walletId, 400.0)

        assertTrue(result is SavingsTransferService.Result.Rejected)
        result as SavingsTransferService.Result.Rejected
        assertEquals(SavingsTransferService.Reason.EXCEEDS_TARGET, result.reason)
        assertEquals(250.0, result.available, 0.0001)
        assertEquals("المبلغ ما اتقصّش بصمت", 0.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(1000.0, balanceOf(walletId), 0.0001)
        assertEquals(0, db.savingsContributionDao().all().size)
    }

    @Test
    fun twoContributionsCountOnceEachAndReversingOneKeepsTheOther() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        val first = service.contribute(goalId, walletId, 100.0) as SavingsTransferService.Result.Done
        service.contribute(goalId, walletId, 150.0)

        assertEquals(250.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(750.0, balanceOf(walletId), 0.0001)

        service.reverse(first.contribution.id)

        assertEquals("التانية لسه محسوبة", 150.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(850.0, balanceOf(walletId), 0.0001)
    }

    @Test
    fun deletingAGoalReturnsItsActiveContributionsToTheWallet() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        service.contribute(goalId, walletId, 300.0)
        assertEquals(700.0, balanceOf(walletId), 0.0001)

        val result = service.deleteGoal(goalId)

        assertTrue(result is SavingsTransferService.DeleteResult.Deleted)
        assertEquals(300.0, (result as SavingsTransferService.DeleteResult.Deleted).restored, 0.0001)
        assertNull("الهدف اتمسح", db.savingsGoalDao().byId(goalId))
        assertEquals("الفلوس رجعت للمحفظة", 1000.0, balanceOf(walletId), 0.0001)
        assertEquals("السجل فضل شاهد", 1, db.savingsContributionDao().all().size)
        assertTrue(db.savingsContributionDao().all().single().reversed)
    }

    @Test
    fun aBackupRoundTripCarriesContributionsAndRestoringRebuildsTheBalances() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        service.contribute(goalId, walletId, 300.0)
        val backup = container.backup
        val payload = backup.snapshot()
        val json = BackupCodec.encode(payload, "2.0", 1_700_000_000_000L)

        // تغيير الحالة بعد النسخة: مساهمة تانية
        service.contribute(goalId, walletId, 200.0)
        assertEquals(500.0, db.savingsGoalDao().byId(goalId)!!.savedAmount, 0.0001)
        assertEquals(500.0, balanceOf(walletId), 0.0001)

        val decoded = BackupCodec.decode(json)
        assertTrue(decoded is BackupResult.Success)
        val restoredPayload = (decoded as BackupResult.Success).payload
        assertEquals("المساهمة محفوظة في الملف", 1, restoredPayload.savingsContributions.size)
        assertEquals(300.0, restoredPayload.savingsContributions.first().amount, 0.0001)
        assertFalse(restoredPayload.savingsContributions.first().reversed)

        val outcome = backup.restore(restoredPayload)
        assertTrue("الاستعادة اكتملت", outcome is BackupManager.RestoreOutcome.Complete)

        val goalNow = db.savingsGoalDao().byId(goalId)
        assertNotNull(goalNow)
        assertEquals("المتجمع رجع لقيمة النسخة", 300.0, goalNow!!.savedAmount, 0.0001)
        assertEquals("ورصيد المحفظة رجع يتخصم بنفس المساهمة", 700.0, balanceOf(walletId), 0.0001)
        assertEquals(300.0, db.savingsContributionDao().activeTotalForWallet(walletId), 0.0001)
        assertEquals(
            "المجموع محفوظ بعد الاستعادة",
            1000.0,
            container.walletRepo.totalBalance() + goalNow.savedAmount,
            0.0001
        )
    }

    @Test
    fun aRestoredReversedContributionStaysReversedAndDoesNotTouchTheBalance() = runBlocking {
        val walletId = walletWith(1000.0)
        val goalId = goal()
        val done = service.contribute(goalId, walletId, 300.0) as SavingsTransferService.Result.Done
        service.reverse(done.contribution.id)

        val payload = container.backup.snapshot()
        val json = BackupCodec.encode(payload, "2.0", 1L)
        val decoded = BackupCodec.decode(json) as BackupResult.Success
        container.backup.restore(decoded.payload)

        assertEquals(1000.0, balanceOf(walletId), 0.0001)
        assertEquals(0.0, db.savingsContributionDao().activeTotalForWallet(walletId), 0.0001)
        assertTrue(db.savingsContributionDao().all().single().reversed)
    }

    @Test
    fun theMigratedDatabaseIsAtTheDeclaredVersionAndHasTheContributionTable() = runBlocking {
        // المقارنة بالإصدار المعلن، مش برقم ثابت: رقم ثابت بيبقى قديم مع أول ترحيل جديد.
        val version = db.openHelper.writableDatabase.version
        assertEquals(MindyDatabase.VERSION, version)
        db.savingsContributionDao().insert(
            SavingsContributionEntity(goalId = 1, walletId = 1, amount = 5.0)
        )
        assertEquals(5.0, db.savingsContributionDao().activeTotalForWallet(1), 0.0001)
        assertEquals(1, db.savingsContributionDao().all().size)
    }
}
