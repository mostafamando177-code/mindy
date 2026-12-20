package com.mindy.app.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.prefs.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.mindy.app.ui.i18n.tr

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val settingsRepo = container.settings

    private companion object {
        /** أقصى حجم مقبول لصورة خلفية الثيم. */
        const val MAX_BACKGROUND_BYTES = 12L * 1024 * 1024
    }
    private val backupManager = container.backup

    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** تفضيلات الصوت لحالها، عشان قسم الأصوات يتحكم فيها كلها في مكان واحد. */
    val soundPrefs: StateFlow<com.mindy.app.data.prefs.SoundPrefs> = settingsRepo.soundPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.mindy.app.data.prefs.SoundPrefs())

    fun setSoundEnabled(value: Boolean) = soundChange { settingsRepo.setSoundEnabled(value) }

    fun setSoundVolume(value: Int) = soundChange { settingsRepo.setSoundVolume(value) }

    fun setSoundButtons(value: Boolean) = soundChange { settingsRepo.setSoundButtons(value) }

    fun setSoundAchievements(value: Boolean) = soundChange { settingsRepo.setSoundAchievements(value) }

    fun setSoundAlerts(value: Boolean) = soundChange { settingsRepo.setSoundAlerts(value) }

    fun setSoundStyle(value: com.mindy.app.data.prefs.SoundStyle) = soundChange { settingsRepo.setSoundStyle(value) }

    fun setSoundOpeningTone(value: Boolean) = soundChange { settingsRepo.setSoundOpeningTone(value) }

    /** تجربة الصوت من الإعدادات: بتتخطى مفاتيح التصنيف والنمط عشان المستخدم يسمعه. */
    fun previewSound(event: com.mindy.app.util.SoundEvent) = container.sounds.preview(event)

    /** كل تغيير في الأصوات بيسمّع نفسه صوت تبديل، عشان المستخدم يعرف إن المفتاح شغال. */
    private fun soundChange(block: suspend () -> Unit) {
        container.sounds.play(com.mindy.app.util.SoundEvent.TOGGLE)
        viewModelScope.launch { block() }
    }

    // ===== قفل التطبيق =====

    /** تشغيل القفل: لازم رمز موجود الأول؛ لو مفيش رمز بيترفض الطلب برسالة. */
    fun enableLock(pin: String, confirm: String) {
        viewModelScope.launch {
            val current = settingsRepo.settings.first()
            if (pin.length < 4) {
                _message.value = tr("الرمز لازم 4 أرقام على الأقل.")
                return@launch
            }
            if (pin != confirm) {
                _message.value = tr("الرمز والتأكيد مش متطابقين.")
                return@launch
            }
            settingsRepo.setPin(pin)
            settingsRepo.setLockEnabled(true)
            container.appLock.lockNow()
            _message.value = tr("قفل التطبيق اتشغّل.")
        }
    }

    /** تغيير الرمز: بيتطلب الرمز الحالي، وبعد الحفظ الشاشة بتتقفل على طول. */
    fun changePin(currentPin: String, newPin: String, confirm: String) {
        viewModelScope.launch {
            val current = settingsRepo.settings.first()
            if (!settingsRepo.verifyPin(currentPin, current)) {
                _message.value = tr("الرمز الحالي غلط.")
                return@launch
            }
            if (newPin.length < 4) {
                _message.value = tr("الرمز الجديد لازم 4 أرقام على الأقل.")
                return@launch
            }
            if (newPin != confirm) {
                _message.value = tr("الرمز الجديد والتأكيد مش متطابقين.")
                return@launch
            }
            settingsRepo.setPin(newPin)
            container.appLock.lockNow()
            _message.value = tr("الرمز اتغير.")
        }
    }

    /** إطفاء القفل: بيتطلب الرمز الحالي عشان حد ما يقفلش/يفتحش بدون علم صاحب الجهاز. */
    fun disableLock(currentPin: String) {
        viewModelScope.launch {
            val current = settingsRepo.settings.first()
            if (!settingsRepo.verifyPin(currentPin, current)) {
                _message.value = tr("الرمز الحالي غلط.")
                return@launch
            }
            settingsRepo.setLockEnabled(false)
            _message.value = tr("قفل التطبيق اتقفل (مش هيطلب رمز).")
        }
    }

    fun setLockTimeout(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setLockTimeoutMinutes(minutes)
            _message.value = tr("مدة القفل التلقائي اتغيرت.")
        }
    }

    /** آخر خطأ في النسخة الاحتياطية — بيتعرض كشريط أحمر جوه الشاشة، مش توست. */
    private val _backupError = MutableStateFlow<String?>(null)
    val backupError: StateFlow<String?> = _backupError.asStateFlow()

    fun clearBackupError() { _backupError.value = null }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _validatedBackup = MutableStateFlow<BackupPayload?>(null)
    val validatedBackup: StateFlow<BackupPayload?> = _validatedBackup.asStateFlow()

    private val _validatedAt = MutableStateFlow(0L)
    val validatedAt: StateFlow<Long> = _validatedAt.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun clearMessage() { _message.value = null }
    fun clearValidated() { _validatedBackup.value = null }

    fun saveProfile(name: String, currency: String) {
        viewModelScope.launch {
            settingsRepo.setUserName(name)
            settingsRepo.setCurrency(currency.ifBlank { tr("ج.م") })
            _message.value = tr("تم حفظ الإعدادات.")
        }
    }

    fun setNotifications(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setNotifications(enabled)
            _message.value = if (enabled) tr("تم تفعيل التذكيرات.") else tr("تم إيقاف التذكيرات.")
        }
    }

    fun createBackup(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val payload = backupManager.exportTo(uri)
                _message.value = "تم إنشاء نسخة احتياطية (${payload.recordCount} سجل)."
            } catch (e: Exception) {
                _message.value = "تعذر إنشاء النسخة: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun validateBackup(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            try {
                when (val result = backupManager.readAndValidate(uri)) {
                    is BackupResult.Failure -> {
                        _message.value = "الملف غير صالح: ${result.reason}"
                        _backupError.value = "الملف غير صالح: ${result.reason}"
                    }
                    is BackupResult.Success -> {
                        _validatedBackup.value = result.payload
                        _validatedAt.value = result.createdAt
                    }
                }
            } catch (e: Exception) {
                _message.value = "تعذر قراءة الملف: ${e.message}"
                _backupError.value = "تعذر قراءة الملف: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun rearmWorkAlerts() {
        val container = (getApplication() as com.mindy.app.MindyApp).container
        com.mindy.app.reminder.ReminderRearm.afterRestore(container)
    }

    fun confirmRestore() {
        val payload = _validatedBackup.value ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                when (val outcome = backupManager.restore(payload)) {
                    is BackupManager.RestoreOutcome.Complete -> {
                        // الاستعادة بتستبدل المهام والمواعيد والعادات والإعدادات، فكل المنبّهات
                        // لازم تتجدول من جديد على البيانات المستعادة بدل ما تفضل على القديمة.
                        rearmWorkAlerts()
                        _message.value = "تمت استعادة البيانات (${payload.recordCount} سجل)."
                        runCatching {
                            (getApplication() as com.mindy.app.MindyApp).container.notifications
                                .record("تمت استعادة البيانات", "${payload.recordCount} سجل", "backup")
                        }
                    }
                    is BackupManager.RestoreOutcome.RecordsOnly ->
                        _message.value = "تمت استعادة السجلات (${payload.recordCount}) لكن الإعدادات لم تكتمل: ${outcome.error}. " +
                            "أعد الاستعادة من نفس الملف لإكمالها — إعادة الاستعادة آمنة ومش بتكرر السجلات."
                }
            } catch (e: Exception) {
                _message.value = "تعذرت الاستعادة: ${e.message}"
            } finally {
                _validatedBackup.value = null
                _busy.value = false
            }
        }
    }

    fun setBackgroundStyle(value: String) {
        viewModelScope.launch { settingsRepo.setBackgroundStyle(value) }
    }

    /**
     * اختيار صورة من المعرض كخلفية للثيم. الصورة بتتنسخ جوه ملفات التطبيق،
     * فمش بنعتمد على إذن مؤقت للـ URI من المعرض (اللي بينتهي بعد إعادة التشغيل).
     * اختيار صورة تانية بيستبدل القديمة، والقديمة بتتمسح.
     */
    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val context = getApplication<Application>()
                val dir = java.io.File(context.filesDir, "theme").apply { mkdirs() }
                // سقف حجم واضح قبل أي نسخ: الصورة الكبيرة بترفض برسالة، مش بتتقص.
                val knownSize = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
                }.getOrNull() ?: -1L
                if (knownSize > MAX_BACKGROUND_BYTES) {
                    _message.value = tr("الصورة كبيرة أوي (أكبر من ١٢ ميجابايت). اختار صورة أصغر.")
                    return@launch
                }
                val target = java.io.File(dir, "background_" + System.currentTimeMillis() + ".img")
                var copied = 0L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            copied += read
                            if (copied > MAX_BACKGROUND_BYTES) {
                                out.flush()
                                break
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                } ?: error("مش قادر أقرأ الصورة")
                if (copied > MAX_BACKGROUND_BYTES) {
                    target.delete()
                    _message.value = tr("الصورة كبيرة أوي (أكبر من ١٢ ميجابايت). اختار صورة أصغر.")
                    return@launch
                }
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(target.absolutePath, bounds)
                // لازم الصورة تتفك فعلاً (مش بس الأبعاد)، وإلا الملف تالف أو صيغة غير مدعومة.
                val decodable = bounds.outWidth > 0 && bounds.outHeight > 0 &&
                    runCatching {
                        val sample = android.graphics.BitmapFactory.Options().apply {
                            inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 512)
                        }
                        android.graphics.BitmapFactory.decodeFile(target.absolutePath, sample) != null
                    }.getOrDefault(false)
                if (!decodable) {
                    target.delete()
                    error("الملف مش صورة صالحة")
                }
                val previous = settingsRepo.settings.first().backgroundImagePath
                settingsRepo.setBackgroundImagePath(target.absolutePath)
                settingsRepo.setBackgroundStyle("USER")
                if (previous.isNotBlank() && previous != target.absolutePath) {
                    runCatching { java.io.File(previous).delete() }
                }
            }.onFailure {
                _message.value = tr("مش قادر أستخدم الصورة دي. جرّب صورة تانية.")
            }
        }
    }

    /** الرجوع للخلفية الأصلية: بنشيل صورة المستخدم ونرجع للافتراضي. */
    fun clearBackgroundImage() {
        viewModelScope.launch {
            val previous = settingsRepo.settings.first().backgroundImagePath
            settingsRepo.setBackgroundImagePath("")
            settingsRepo.setBackgroundStyle("DEFAULT")
            if (previous.isNotBlank()) runCatching { java.io.File(previous).delete() }
        }
    }

    fun setWorkAlertBefore(value: Boolean) {
        viewModelScope.launch {
            settingsRepo.setWorkAlertBefore(value)
            runCatching { com.mindy.app.reminder.WorkStartReminder.armNext((getApplication() as com.mindy.app.MindyApp).container) }
        }
    }

    fun setWorkAlertAtStart(value: Boolean) {
        viewModelScope.launch {
            settingsRepo.setWorkAlertAtStart(value)
            runCatching { com.mindy.app.reminder.WorkStartReminder.armNext((getApplication() as com.mindy.app.MindyApp).container) }
        }
    }

    fun setWorkAlertLead(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.setWorkAlertLeadMinutes(minutes)
            runCatching { com.mindy.app.reminder.WorkStartReminder.armNext((getApplication() as com.mindy.app.MindyApp).container) }
        }
    }

    fun setLanguage(value: String) {
        viewModelScope.launch { settingsRepo.setLanguage(value) }
    }

    fun setThemeStyle(style: String) {
        viewModelScope.launch { settingsRepo.setThemeStyle(style) }
    }

    fun setAccent(hex: String) {
        viewModelScope.launch { settingsRepo.setAccentHex(hex) }
    }

    fun setTransparency(value: Int) {
        viewModelScope.launch { settingsRepo.setGlassTransparency(value) }
    }

    fun setBlur(value: Int) {
        viewModelScope.launch { settingsRepo.setBlurStrength(value) }
    }

    fun resetAllData() {
        viewModelScope.launch {
            container.taskRepo.clear()
            container.eventRepo.clear()
            container.noteRepo.clear()
            container.financeRepo.clear()
            container.habitRepo.clear()
            container.focusRepo.clear()
            container.fileRepo.clear()
            _message.value = tr("تم حذف جميع البيانات.")
        }
    }
}
