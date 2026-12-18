package com.mindy.app

import com.mindy.app.data.security.LockPolicy
import com.mindy.app.data.security.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.mindy.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * أساس قفل التطبيق: الرمز بيتحفظ مجزّأ بملح (مفيش نص صريح)، والتحقق بيرفض الرمز الغلط،
 * وقاعدة القفل التلقائي واحدة ومحددة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppLockTest {

    @Test
    fun pinIsStoredAsSaltedHashAndNeverAsText() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("4821", salt)
        assertNotEquals("الرمز نفسه مايتخزنش", "4821", hash)
        assertFalse("التجزئة ما بتحتوِش الرمز", hash.contains("4821"))
        assertEquals("نفس الرمز ونفس الملح = نفس التجزئة", hash, PinHasher.hash("4821", salt))
        assertNotEquals("ملح مختلف = تجزئة مختلفة", hash, PinHasher.hash("4821", PinHasher.newSalt()))
        assertNotEquals("رمز مختلف = تجزئة مختلفة", hash, PinHasher.hash("4822", salt))
        assertEquals("طول التجزئة 256 بت", 64, hash.length)
        assertEquals("طول الملح 16 بايت", 32, salt.length)
    }

    @Test
    fun verifyAcceptsOnlyTheRightPin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1379", salt)
        assertTrue(PinHasher.verify("1379", salt, hash))
        assertFalse(PinHasher.verify("1378", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
        assertFalse("بدون تجزئة مفيش قبول", PinHasher.verify("1379", salt, ""))
        assertFalse("بدون ملح مفيش قبول", PinHasher.verify("1379", "", hash))
    }

    @Test
    fun autoLockFollowsTheChosenDuration() {
        val now = 1_000_000_000L
        // صفر = فورًا عند الخروج
        assertTrue(LockPolicy.shouldLock(now, now - 1, 0))
        // مدة 5 دقايق: 4:59 مش وقت القفل، 5:00 بالظبط بيقفل
        assertFalse(LockPolicy.shouldLock(now, now - 4 * 60_000L - 59_000L, 5))
        assertTrue(LockPolicy.shouldLock(now, now - 5 * 60_000L, 5))
        assertTrue(LockPolicy.shouldLock(now, now - 60 * 60_000L, 5))
        // مفيش خروج مسجل: مفيش قفل
        assertFalse(LockPolicy.shouldLock(now, 0L, 5))
    }

    /**
     * البوابة كاملة: تشغيل القفل، القفل عند الرجوع للمقدمة، الفتح بالرمز، تغيير الرمز،
     * وإطفاء القفل بيرجّع التطبيق مفتوح من غير رمز.
     */
    @Test
    fun controllerLocksOnReturnAndFollowsPinChangesAndDisable() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = SettingsRepository(context)
        // Unconfined عشان الكوروتين يشتغل من غير ما نعتمد على looper أندرويد في التست
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        val controller = com.mindy.app.data.security.AppLockController(repo, scope)

        // قبل التشغيل: مفيش قفل خالص
        controller.startLocked()
        settle { !controller.locked.value }
        assertFalse("القفل متوقف افتراضيًا", controller.locked.value)

        // تشغيل القفل برمز
        repo.setPin("2468")
        repo.setLockEnabled(true)
        repo.setLockTimeoutMinutes(5)
        controller.startLocked()
        settle { controller.locked.value }
        val snapshot = repo.settings.first()
        assertTrue(
            "بعد التشغيل الشاشة مقفولة (enabled=${snapshot.lockEnabled} salt=${snapshot.lockSalt.length} hash=${snapshot.lockHash.length} locked=${controller.locked.value})",
            controller.locked.value
        )

        // رمز غلط ما بيفتحش
        assertFalse(controller.unlock("1111"))
        assertTrue("فضل مقفول", controller.locked.value)
        // الرمز الصح بيفتح
        assertTrue(controller.unlock("2468"))
        assertFalse("اتفتح", controller.locked.value)

        // خروج ورجوع بعد أقل من المدة: ما يقفلش
        val t0 = 1_000_000L
        controller.onBackground(t0)
        controller.onForeground(t0 + 60_000L)
        settle { false }
        assertFalse("رجوع سريع ما يقفلش", controller.locked.value)

        // خروج ورجوع بعد أكتر من المدة: يقفل
        controller.onBackground(t0)
        controller.onForeground(t0 + 6 * 60_000L)
        settle { controller.locked.value }
        assertTrue("رجوع بعد المدة يقفل", controller.locked.value)

        // تغيير الرمز: القديم مبقاش ينفع والجديد ينفع
        repo.setPin("9753")
        assertTrue(controller.unlock("9753"))
        assertFalse("الرمز القديم مبقاش ينفع", controller.unlock("2468"))

        // إطفاء القفل: الرجوع للمقدمة ما بيقفلش
        repo.setLockEnabled(false)
        controller.onBackground(t0)
        controller.onForeground(t0 + 60 * 60_000L)
        settle { false }
        assertFalse("القفل متوقف فمافيش قفل", controller.locked.value)
    }

    /** القراءة من DataStore بتحصل على خيط تاني، فبنستنى القيمة تتغير لحد وقت محدد. */
    private fun settle(until: () -> Boolean) {
        repeat(100) {
            if (until()) return
            Thread.sleep(50)
        }
    }
}
