package com.mindy.app.data.security

import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * بوابة القفل: بتقرر متى الشاشة تتقفل، وبتفتح بالقفل. القرار نفسه في [LockPolicy]
 * عشان يبقى قابل للاختبار من غير أندرويد؛ الكلاس ده بس بيوصّل الحالة والإعدادات.
 */
class AppLockController(
    private val settings: SettingsRepository,
    private val scope: CoroutineScope
) {

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /** آخر لحظة كان التطبيق ظاهر فيها؛ صفر يعني مفيش خروج مسجل. */
    private var lastActiveAt: Long = 0L

    /** القفل يشتغل بس لو المستخدم فعّله وعنده رمز محفوظ. */
    private fun isReady(current: AppSettings): Boolean =
        current.lockEnabled && current.lockSalt.isNotBlank() && current.lockHash.isNotBlank()

    /** أول فتحة بعد تشغيل التطبيق: لو القفل جاهز، الشاشة تبدأ مقفولة. */
    fun startLocked() {
        scope.launch {
            _locked.value = isReady(settings.settings.first())
        }
    }

    /** التطبيق رجع للمقدمة: نقفل لو الغياب عدّى المدة المختارة. */
    fun onForeground(now: Long = System.currentTimeMillis()) {
        scope.launch {
            val current = settings.settings.first()
            if (!isReady(current)) {
                _locked.value = false
                return@launch
            }
            if (_locked.value) return@launch
            if (LockPolicy.shouldLock(now, lastActiveAt, current.lockTimeoutMinutes)) {
                _locked.value = true
            }
        }
    }

    /** التطبيق خرج من المقدمة: بنسجل اللحظة، والقفل نفسه بيحصل عند الرجوع. */
    fun onBackground(now: Long = System.currentTimeMillis()) {
        lastActiveAt = now
    }

    suspend fun unlock(pin: String): Boolean {
        val current = settings.settings.first()
        if (!isReady(current)) return false
        val ok = settings.verifyPin(pin, current)
        if (ok) _locked.value = false
        return ok
    }

    /** فتح بالبصمة: البصمة نفسها بتتأكد من النظام، وهنا بنفتح بس لو القفل جاهز. */
    suspend fun unlockWithBiometric(): Boolean {
        val current = settings.settings.first()
        if (!isReady(current)) return false
        _locked.value = false
        return true
    }

    /** بعد ما المستخدم يشغّل القفل أو يغيّر الرمز: نقفل الشاشة على طول. */
    fun lockNow() {
        _locked.value = true
    }
}
