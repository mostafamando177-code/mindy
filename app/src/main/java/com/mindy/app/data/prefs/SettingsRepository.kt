package com.mindy.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.mindyDataStore: DataStore<Preferences> by preferencesDataStore(name = "mindy_settings")

data class AppSettings(
    val userName: String = "",
    val currency: String = "ج.م",
    val notificationsEnabled: Boolean = true,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val defaultReminderMinutes: Int = 10,
    val onboarded: Boolean = false,
    val themeStyle: String = "MIDNIGHT",
    val accentHex: String = "#D4AF37",
    val glassTransparency: Int = 40,
    val blurStrength: Int = 55,
    val workEnabled: Boolean = false,
    val workDays: String = "7,1,2,3,4",
    val workStartMinute: Int = 9 * 60,
    val workEndMinute: Int = 17 * 60,
    val workDailyRate: Double = 0.0,
    val paydayDay: Int = 3,
    /** تنبيه قبل بداية الشغل بنص ساعة (افتراضي) — قابل للتعديل من الإعدادات */
    val workAlertBefore: Boolean = true,
    /** تنبيه في ميعاد بداية الشغل نفسه */
    val workAlertAtStart: Boolean = true,
    /** عدد الدقائق قبل بداية الشغل للتنبيه الأول */
    val workAlertLeadMinutes: Int = 30,
    val payNotifiedEpochDay: Long = -1L,
    val language: String = "AR",
    val backgroundStyle: String = "DEFAULT",
    /** مسار صورة الخلفية اللي المستخدم اختارها من المعرض؛ فاضي = مفيش صورة. */
    val backgroundImagePath: String = "",
    /** هل تمت مزامنة الوظيفة الافتراضية مع إعدادات الشغل الموجودة بعد الترقية؟ */
    val defaultJobSynced: Boolean = false,
    /** تمّت محاولة مسح الوظيفة الافتراضية القديمة مرة واحدة. */
    val defaultJobCleanupDone: Boolean = false,
    /** قفل التطبيق شغّال ولا لأ؛ ولو شغّال مفيش PIN مخزّن يبقى القفل مش جاهز. */
    val lockEnabled: Boolean = false,
    /** ملح التجزئة وتجزئة الرمز — مفيش رمز صريح في أي مكان. */
    val lockSalt: String = "",
    val lockHash: String = "",
    val lockIterations: Int = com.mindy.app.data.security.PinHasher.ITERATIONS,
    /** مدة القفل التلقائي بالدقائق؛ صفر = فورًا عند الخروج من التطبيق. */
    val lockTimeoutMinutes: Int = 5,
    /** ترتيب وأحجام وأدوات الداشبورد كما اختارها المستخدم (نص مشفّر واحد). */
    val dashboardLayout: String = "",
    /** تخصيص Life Radar: المجالات المخفية وأوزانها. */
    val radarConfig: String = "",
    /** الوظيفة المختارة: مصدر واحد للشغل في كل الشاشات (الاستريك، الوردية الجاية، الرئيسية). */
    val selectedJobId: Long = 0L
) {
    val workSchedule: WorkSchedule
        get() = WorkSchedule(
            enabled = workEnabled,
            days = WorkSchedule.decodeDays(workDays),
            startMinute = workStartMinute,
            endMinute = workEndMinute
        ).normalized()
}

data class TimerState(
    val stopwatchStartedAt: Long = 0L,
    val stopwatchAccumMs: Long = 0L,
    val countdownEndAt: Long = 0L,
    val countdownTotalSec: Int = 0,
    val countdownLabel: String = "",
    /** المهمة المرتبطة بالمؤقت الحالي؛ صفر معناها بدون مهمة. */
    val countdownTaskId: Long = 0L,
    val pomodoroEndAt: Long = 0L,
    val pomodoroPhase: String = "focus",
    val pomodoroTotalSec: Int = 0,
    val pomodoroRound: Int = 0,
    val pomodoroStartedAt: Long = 0L
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val userName = stringPreferencesKey("user_name")
        val currency = stringPreferencesKey("currency")
        val notifications = booleanPreferencesKey("notifications_enabled")
        val focusMinutes = intPreferencesKey("focus_minutes")
        val breakMinutes = intPreferencesKey("break_minutes")
        val defaultReminder = intPreferencesKey("default_reminder_minutes")
        val onboarded = booleanPreferencesKey("onboarded")
        val themeStyle = stringPreferencesKey("theme_style")
        val accentHex = stringPreferencesKey("accent_hex")
        val glassTransparency = intPreferencesKey("glass_transparency")
        val blurStrength = intPreferencesKey("blur_strength")
        val workEnabled = booleanPreferencesKey("work_enabled")
        val workDays = stringPreferencesKey("work_days")
        val workStart = intPreferencesKey("work_start_minute")
        val workEnd = intPreferencesKey("work_end_minute")
        val workDailyRate = doublePreferencesKey("work_daily_rate")
        val paydayDay = intPreferencesKey("work_payday_day")
        val workAlertBefore = booleanPreferencesKey("work_alert_before")
        val workAlertAtStart = booleanPreferencesKey("work_alert_at_start")
        val workAlertLead = intPreferencesKey("work_alert_lead_minutes")
        val payNotified = longPreferencesKey("work_pay_notified_day")
        val language = stringPreferencesKey("language")
        val backgroundStyle = stringPreferencesKey("background_style")
        val backgroundImagePath = stringPreferencesKey("background_image_path")
        val defaultJobSynced = booleanPreferencesKey("default_job_synced")
        val defaultJobCleanupDone = booleanPreferencesKey("default_job_cleanup_done")

        /** أعلى مستوى استريك اتاحتفل بيه، عشان الاحتفال ما يتكررش لو الصفحة اتفتحت تاني. */
        val streakCelebrated = intPreferencesKey("streak_celebrated_level")

        // نظام الأصوات: مفتاح رئيسي، مستوى، تصنيفات، نمط، ونغمة افتتاح اختيارية.
        val soundEnabled = booleanPreferencesKey("sound_enabled")
        val soundVolume = intPreferencesKey("sound_volume_percent")
        val soundButtons = booleanPreferencesKey("sound_buttons")
        val soundAchievements = booleanPreferencesKey("sound_achievements")
        val soundAlerts = booleanPreferencesKey("sound_alerts")
        val soundStyle = stringPreferencesKey("sound_style")
        val soundOpening = booleanPreferencesKey("sound_opening_tone")
        /** آخر يوم اتشغل فيه صوت "خلصت كل مهام اليوم"، عشان ما يتكررش في نفس اليوم. */
        val soundAllDoneDay = longPreferencesKey("sound_all_done_day")
        /** آخر يوم اتشغل فيه صوت استحقاق المرتب. */
        val soundPaydayDay = longPreferencesKey("sound_payday_day")

        val swStarted = longPreferencesKey("sw_started_at")
        val swAccum = longPreferencesKey("sw_accum_ms")
        val cdEnd = longPreferencesKey("cd_end_at")
        val cdTotal = intPreferencesKey("cd_total_sec")
        val cdLabel = stringPreferencesKey("cd_label")
        val cdTask = longPreferencesKey("cd_task_id")
        val pomoEnd = longPreferencesKey("pomo_end_at")
        val pomoPhase = stringPreferencesKey("pomo_phase")
        val pomoTotal = intPreferencesKey("pomo_total_sec")
        val pomoRound = intPreferencesKey("pomo_round")
        val pomoStarted = longPreferencesKey("pomo_started_at")

        // قفل التطبيق: تشغيل/إطفاء، تجزئة الرمز بملحها، ومدة القفل التلقائي.
        val lockEnabled = booleanPreferencesKey("app_lock_enabled")
        val lockSalt = stringPreferencesKey("app_lock_salt")
        val lockHash = stringPreferencesKey("app_lock_hash")
        val lockIterations = intPreferencesKey("app_lock_iterations")
        val lockTimeoutMinutes = intPreferencesKey("app_lock_timeout_minutes")
        val dashboardLayout = stringPreferencesKey("dashboard_layout")
        val upcomingCardMigrated = booleanPreferencesKey("upcoming_card_migrated")
        val radarConfig = stringPreferencesKey("radar_config")
        val selectedJobId = longPreferencesKey("selected_job_id")
    }

    val settings: Flow<AppSettings> = context.mindyDataStore.data.map { p ->
        AppSettings(
            userName = p[Keys.userName] ?: "",
            currency = p[Keys.currency] ?: "ج.م",
            notificationsEnabled = p[Keys.notifications] ?: true,
            focusMinutes = p[Keys.focusMinutes] ?: 25,
            breakMinutes = p[Keys.breakMinutes] ?: 5,
            defaultReminderMinutes = p[Keys.defaultReminder] ?: 10,
            onboarded = p[Keys.onboarded] ?: false,
            themeStyle = p[Keys.themeStyle] ?: "MIDNIGHT",
            accentHex = p[Keys.accentHex] ?: "#D4AF37",
            glassTransparency = p[Keys.glassTransparency] ?: 40,
            blurStrength = p[Keys.blurStrength] ?: 55,
            workEnabled = p[Keys.workEnabled] ?: false,
            workDays = p[Keys.workDays] ?: "7,1,2,3,4",
            workStartMinute = p[Keys.workStart] ?: 9 * 60,
            workEndMinute = p[Keys.workEnd] ?: 17 * 60,
            workDailyRate = p[Keys.workDailyRate] ?: 0.0,
            paydayDay = p[Keys.paydayDay] ?: 3,
            workAlertBefore = p[Keys.workAlertBefore] ?: true,
            workAlertAtStart = p[Keys.workAlertAtStart] ?: true,
            workAlertLeadMinutes = p[Keys.workAlertLead] ?: 30,
            payNotifiedEpochDay = p[Keys.payNotified] ?: -1L,
            language = p[Keys.language] ?: "AR",
            // حالة معلّقة: ستايل «صورة المستخدم» من غير صورة موجودة (اتمسحت من النظام أو
            // رجعت من نسخة احتياطية قديمة) بترجع للخلفية الأصلية بدل ما تفضل معلّقة.
            backgroundStyle = run {
                val raw = p[Keys.backgroundStyle] ?: "DEFAULT"
                val imagePath = p[Keys.backgroundImagePath] ?: ""
                if (raw == "USER" && (imagePath.isBlank() || !java.io.File(imagePath).isFile)) "DEFAULT" else raw
            },
            backgroundImagePath = p[Keys.backgroundImagePath] ?: "",
            defaultJobSynced = p[Keys.defaultJobSynced] ?: false,
            defaultJobCleanupDone = p[Keys.defaultJobCleanupDone] ?: false,
            lockEnabled = p[Keys.lockEnabled] ?: false,
            lockSalt = p[Keys.lockSalt] ?: "",
            lockHash = p[Keys.lockHash] ?: "",
            lockIterations = p[Keys.lockIterations] ?: com.mindy.app.data.security.PinHasher.ITERATIONS,
            lockTimeoutMinutes = p[Keys.lockTimeoutMinutes] ?: 5,
            dashboardLayout = p[Keys.dashboardLayout] ?: "",
            radarConfig = p[Keys.radarConfig] ?: "",
            selectedJobId = p[Keys.selectedJobId] ?: 0L
        )
    }

    val timerState: Flow<TimerState> = context.mindyDataStore.data.map { p ->
        TimerState(
            stopwatchStartedAt = p[Keys.swStarted] ?: 0L,
            stopwatchAccumMs = p[Keys.swAccum] ?: 0L,
            countdownEndAt = p[Keys.cdEnd] ?: 0L,
            countdownTotalSec = p[Keys.cdTotal] ?: 0,
            countdownLabel = p[Keys.cdLabel] ?: "",
            countdownTaskId = p[Keys.cdTask] ?: 0L,
            pomodoroEndAt = p[Keys.pomoEnd] ?: 0L,
            pomodoroPhase = p[Keys.pomoPhase] ?: "focus",
            pomodoroTotalSec = p[Keys.pomoTotal] ?: 0,
            pomodoroRound = p[Keys.pomoRound] ?: 0,
            pomodoroStartedAt = p[Keys.pomoStarted] ?: 0L
        )
    }

    suspend fun setUserName(value: String) = context.mindyDataStore.edit { it[Keys.userName] = value.trim() }
    suspend fun setCurrency(value: String) = context.mindyDataStore.edit { it[Keys.currency] = value.trim() }
    suspend fun setNotifications(value: Boolean) = context.mindyDataStore.edit { it[Keys.notifications] = value }
    suspend fun setFocusMinutes(value: Int) = context.mindyDataStore.edit { it[Keys.focusMinutes] = value.coerceIn(1, 180) }
    suspend fun setBreakMinutes(value: Int) = context.mindyDataStore.edit { it[Keys.breakMinutes] = value.coerceIn(1, 60) }
    suspend fun setDefaultReminder(value: Int) = context.mindyDataStore.edit { it[Keys.defaultReminder] = value.coerceIn(0, 1440) }
    suspend fun setOnboarded(value: Boolean) = context.mindyDataStore.edit { it[Keys.onboarded] = value }
    suspend fun setThemeStyle(value: String) = context.mindyDataStore.edit { it[Keys.themeStyle] = value }
    suspend fun setAccentHex(value: String) = context.mindyDataStore.edit { it[Keys.accentHex] = value }
    suspend fun setGlassTransparency(value: Int) =
        context.mindyDataStore.edit { it[Keys.glassTransparency] = value.coerceIn(0, 100) }
    suspend fun setBlurStrength(value: Int) =
        context.mindyDataStore.edit { it[Keys.blurStrength] = value.coerceIn(0, 100) }

    suspend fun setLanguage(value: String) =
        context.mindyDataStore.edit { it[Keys.language] = if (value == "EN" || value == "AR_MSA") value else "AR" }

    suspend fun setDefaultJobSynced(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.defaultJobSynced] = value }

    suspend fun setDefaultJobCleanupDone(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.defaultJobCleanupDone] = value }

    suspend fun setRadarConfig(value: String) =
        context.mindyDataStore.edit { it[Keys.radarConfig] = value }

    /** حفظ الوظيفة المختارة عشان كل الشاشات تقرأ نفس الوظيفة. */
    suspend fun setSelectedJobId(value: Long) =
        context.mindyDataStore.edit { it[Keys.selectedJobId] = value }

    suspend fun setDashboardLayout(value: String) =
        context.mindyDataStore.edit { it[Keys.dashboardLayout] = value }

    /** ترحيل «كارت المواعيد القادمة» اتنفّذ مرة واحدة بس. */
    suspend fun upcomingCardMigrated(): Boolean =
        context.mindyDataStore.data.first()[Keys.upcomingCardMigrated] ?: false

    suspend fun setUpcomingCardMigrated() =
        context.mindyDataStore.edit { it[Keys.upcomingCardMigrated] = true }

    suspend fun setBackgroundStyle(value: String) =
        context.mindyDataStore.edit {
            it[Keys.backgroundStyle] = if (value == "ART" || value == "USER") value else "DEFAULT"
        }

    /** مسار صورة خلفية المستخدم؛ يُخزَّن كمسار ملف جوه التطبيق مش كـ URI من المعرض. */
    suspend fun setBackgroundImagePath(value: String) =
        context.mindyDataStore.edit { it[Keys.backgroundImagePath] = value }

    suspend fun setWorkEnabled(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.workEnabled] = value }

    suspend fun setWorkDays(value: String) =
        context.mindyDataStore.edit { it[Keys.workDays] = value }

    /** بترفض الوردية المستحيلة (بداية = نهاية) وتسيبلها زي ما هي بدل ما تخزّن يوم شغل صفري. */
    suspend fun setWorkHours(startMinute: Int, endMinute: Int) {
        if (!WorkSchedule.isValidHours(startMinute, endMinute)) return
        context.mindyDataStore.edit {
            it[Keys.workStart] = startMinute
            it[Keys.workEnd] = endMinute
        }
    }

    suspend fun setWorkDailyRate(value: Double) =
        context.mindyDataStore.edit { it[Keys.workDailyRate] = if (value < 0) 0.0 else value }

    suspend fun setWorkAlertBefore(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.workAlertBefore] = value }

    suspend fun setWorkAlertAtStart(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.workAlertAtStart] = value }

    suspend fun setWorkAlertLeadMinutes(value: Int) =
        context.mindyDataStore.edit { it[Keys.workAlertLead] = value.coerceIn(5, 180) }

    suspend fun setPaydayDay(value: Int) =
        context.mindyDataStore.edit { it[Keys.paydayDay] = value.coerceIn(1, 31) }

    /** تفضيلات الصوت، بتتقرأ لحالها عشان المشغّل ما يستناش بقية الإعدادات. */
    val soundPrefs: Flow<SoundPrefs> = context.mindyDataStore.data.map { p ->
        SoundPrefs(
            enabled = p[Keys.soundEnabled] ?: true,
            volumePercent = p[Keys.soundVolume] ?: 70,
            buttonSounds = p[Keys.soundButtons] ?: true,
            achievementSounds = p[Keys.soundAchievements] ?: true,
            alertSounds = p[Keys.soundAlerts] ?: true,
            style = runCatching {
                SoundStyle.valueOf(p[Keys.soundStyle] ?: SoundStyle.BALANCED.name)
            }.getOrDefault(SoundStyle.BALANCED),
            openingTone = p[Keys.soundOpening] ?: false
        )
    }

    suspend fun setSoundEnabled(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.soundEnabled] = value }

    suspend fun setSoundVolume(value: Int) =
        context.mindyDataStore.edit { it[Keys.soundVolume] = value.coerceIn(0, 100) }

    suspend fun setSoundButtons(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.soundButtons] = value }

    suspend fun setSoundAchievements(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.soundAchievements] = value }

    suspend fun setSoundAlerts(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.soundAlerts] = value }

    suspend fun setSoundStyle(value: SoundStyle) =
        context.mindyDataStore.edit { it[Keys.soundStyle] = value.name }

    suspend fun setSoundOpeningTone(value: Boolean) =
        context.mindyDataStore.edit { it[Keys.soundOpening] = value }

    suspend fun soundAllDoneDay(): Long =
        context.mindyDataStore.data.first()[Keys.soundAllDoneDay] ?: 0L

    suspend fun setSoundAllDoneDay(value: Long) =
        context.mindyDataStore.edit { it[Keys.soundAllDoneDay] = value }

    suspend fun soundPaydayDay(): Long =
        context.mindyDataStore.data.first()[Keys.soundPaydayDay] ?: 0L

    suspend fun setSoundPaydayDay(value: Long) =
        context.mindyDataStore.edit { it[Keys.soundPaydayDay] = value }

    /** المستوى اللي اتاحتفل بيه قبل كده؛ صفر معناها مفيش احتفال اتسجل. */
    suspend fun streakCelebratedLevel(): Int =
        context.mindyDataStore.data.first()[Keys.streakCelebrated] ?: 0

    suspend fun setStreakCelebratedLevel(value: Int) =
        context.mindyDataStore.edit { it[Keys.streakCelebrated] = value.coerceAtLeast(0) }

    suspend fun setPayNotifiedDay(value: Long) =
        context.mindyDataStore.edit { it[Keys.payNotified] = value }

    suspend fun saveStopwatch(startedAt: Long, accumMs: Long) = context.mindyDataStore.edit {
        it[Keys.swStarted] = startedAt
        it[Keys.swAccum] = accumMs
    }

    suspend fun saveCountdown(endAt: Long, totalSec: Int, label: String, taskId: Long = 0L) = context.mindyDataStore.edit {
        it[Keys.cdEnd] = endAt
        it[Keys.cdTotal] = totalSec
        it[Keys.cdLabel] = label
        it[Keys.cdTask] = taskId
    }

    suspend fun clearCountdown() = context.mindyDataStore.edit {
        it[Keys.cdEnd] = 0L
        it[Keys.cdTotal] = 0
        it[Keys.cdLabel] = ""
        it[Keys.cdTask] = 0L
    }

    suspend fun savePomodoro(endAt: Long, phase: String, totalSec: Int, round: Int, startedAt: Long) =
        context.mindyDataStore.edit {
            it[Keys.pomoEnd] = endAt
            it[Keys.pomoPhase] = phase
            it[Keys.pomoTotal] = totalSec
            it[Keys.pomoRound] = round
            it[Keys.pomoStarted] = startedAt
        }

    suspend fun clearPomodoro() = context.mindyDataStore.edit {
        it[Keys.pomoEnd] = 0L
        it[Keys.pomoTotal] = 0
        it[Keys.pomoStarted] = 0L
    }

    /** تشغيل القفل بيتطلب تجزئة موجودة؛ إطفاؤه بيسيب التجزئة زي ما هي عشان الرجوع ما يحتاجش رمز جديد. */
    suspend fun setLockEnabled(value: Boolean) = context.mindyDataStore.edit { prefs ->
        prefs[Keys.lockEnabled] = value
    }

    /** حفظ رمز جديد: بيتحفظ كملح + تجزئة + عدد لفات، والرمز الخام ما بيوصلش للمخزن. */
    suspend fun setPin(pin: String) {
        val salt = com.mindy.app.data.security.PinHasher.newSalt()
        val iterations = com.mindy.app.data.security.PinHasher.ITERATIONS
        val hash = com.mindy.app.data.security.PinHasher.hash(pin, salt, iterations)
        context.mindyDataStore.edit { prefs ->
            prefs[Keys.lockSalt] = salt
            prefs[Keys.lockHash] = hash
            prefs[Keys.lockIterations] = iterations
        }
    }

    suspend fun setLockTimeoutMinutes(minutes: Int) = context.mindyDataStore.edit { prefs ->
        prefs[Keys.lockTimeoutMinutes] = minutes.coerceIn(0, 120)
    }

    /** التحقق من الرمز بالملح واللفات المحفوظين معه. */
    fun verifyPin(pin: String, current: AppSettings): Boolean =
        com.mindy.app.data.security.PinHasher.verify(pin, current.lockSalt, current.lockHash, current.lockIterations)
}
