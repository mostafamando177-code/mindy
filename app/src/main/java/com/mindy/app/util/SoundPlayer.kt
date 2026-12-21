package com.mindy.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.app.NotificationManager
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.data.prefs.SoundPrefs
import com.mindy.app.data.prefs.SoundStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * مشغّل الأصوات: SoundPool خفيف، كل الملفات مدمجة في التطبيق، مفيش شبكة ولا صلاحيات جديدة.
 * - بيحترم وضع الصامت وعدم الإزعاج ومستوى صوت الوسائط في أندرويد.
 * - مفتاح رئيسي + تصنيفات + مستوى + نمط، كلها من تفضيلات المستخدم.
 * - minIntervalMs لكل حدث بيمنع تداخل الصوت مع الضغط المتكرر.
 * - stopAll() بتتنادى لما التطبيق يروح للخلفية.
 */
class SoundPlayer(
    private val context: Context,
    private val settings: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val soundIds = mutableMapOf<Int, Int>()
    private val lastPlayedAt = mutableMapOf<SoundEvent, Long>()

    @Volatile
    private var prefs = SoundPrefs()

    init {
        scope.launch {
            settings.soundPrefs.collect { prefs = it }
        }
    }

    /** تحميل ملف صوت واحد عند أول استخدام، مش كله في الذاكرة من الأول. */
    private fun soundIdFor(event: SoundEvent): Int = synchronized(soundIds) {
        soundIds.getOrPut(event.res) { pool.load(context, event.res, 1) }
    }

    private fun allowedBySystem(): Boolean {
        val audio = context.getSystemService(AudioManager::class.java) ?: return true
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0) return false
        val notifications = context.getSystemService(NotificationManager::class.java) ?: return true
        return when (notifications.currentInterruptionFilter) {
            NotificationManager.INTERRUPTION_FILTER_ALL,
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> true
            else -> false
        }
    }

    fun play(event: SoundEvent) {
        val current = prefs
        if (!shouldPlaySound(current, event)) return
        if (!allowedBySystem()) return
        val now = System.currentTimeMillis()
        val last = lastPlayedAt[event] ?: 0L
        if (now - last < event.minIntervalMs) return
        lastPlayedAt[event] = now
        playRaw(event, current.volumePercent)
    }

    /** تجربة من الإعدادات: بتتخطى مفاتيح التصنيف والنمط عشان يسمع الصوت، لكن بتحترم الصامت. */
    fun preview(event: SoundEvent) {
        if (!allowedBySystem()) return
        playRaw(event, prefs.volumePercent)
    }

    private fun playRaw(event: SoundEvent, volumePercent: Int) {
        val id = soundIdFor(event)
        val volume = (volumePercent.coerceIn(0, 100) / 100f).coerceIn(0f, 1f)
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    /** نغمة الافتتاح الاختيارية: بتتنادى مرة واحدة عند فتح التطبيق، ومقفولة افتراضياً. */
    fun playOpeningIfEnabled() {
        if (prefs.openingTone) play(SoundEvent.PAGE_OPEN)
    }

    /** إيقاف كل الأصوات فوراً: التطبيق راح للخلفية أو اتقفل. */
    fun stopAll() {
        pool.autoPause()
    }

    fun resume() {
        pool.autoResume()
    }

    fun release() {
        pool.release()
    }
}
