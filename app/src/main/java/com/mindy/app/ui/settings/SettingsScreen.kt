package com.mindy.app.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.BuildConfig
import com.mindy.app.ui.components.ConfirmDialog
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.Dates
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

private fun settingsLabel(key: String): String = when (key) {
    "workDailyRate" -> "الأجر اليومي"
    "paydayDay" -> "يوم القبض"
    "workAlertBefore" -> "تنبيه قبل الشغل"
    "workAlertAtStart" -> "تنبيه في ميعاد الشغل"
    "workAlertLeadMinutes" -> "مدة التنبيه قبل الشغل"
    "language" -> "اللغة"
    "backgroundStyle" -> "خلفية التطبيق"
    else -> key
}

@Composable
fun SettingsScreen(onOpenRoute: (String) -> Unit = {}) {
    val viewModel: SettingsViewModel = viewModel()
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val soundPrefs by viewModel.soundPrefs.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val backupError by viewModel.backupError.collectAsStateWithLifecycle()
    val validated by viewModel.validatedBackup.collectAsStateWithLifecycle()
    val validatedAt by viewModel.validatedAt.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var currency by remember(settings.currency) { mutableStateOf(settings.currency) }
    var confirmReset by remember { mutableStateOf(false) }
    var exactAlarmAllowed by remember { mutableStateOf(checkExactAlarm(context)) }
    var lockDialog by remember { mutableStateOf(LockDialog.NONE) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.createBackup(it) } }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.validateBackup(it) } }

    // اختيار صورة خلفية الثيم من معرض الصور (منتقي النظام، من غير أي إذن تخزين).
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { viewModel.setBackgroundImage(it) } }

    LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(title = tr("الإعدادات"), subtitle = tr("مخصصة على حسابك")) { padding ->
        // الحوارات بتترسم بره الـ LazyColumn: عنصر جوه القائمة ما بيتركبش إلا لو ظاهر،
        // فكان مفتاح القفل بيغيّر الحالة ومفيش حوار بيظهر (ده سبب «مفيش حاجة بتحصل»).
        LockDialogs(
            dialog = lockDialog,
            onDismiss = { lockDialog = LockDialog.NONE },
            onSet = { pin, confirm -> viewModel.enableLock(pin, confirm) },
            onChange = { current, pin, confirm -> viewModel.changePin(current, pin, confirm) },
            onDisable = { current -> viewModel.disableLock(current) }
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("settings_list"),
            // الفراغ السفلي جوه القائمة نفسها: عشان آخر عنصر يقدر يوصل فوق الشريط السفلي العائم.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SettingsSectionLabel(tr("الحساب")) }
            item {
                MindyCard {
                    val strings = com.mindy.app.ui.i18n.LocalAppStrings.current
                    Text(strings.language, style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.languageHint, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MindyChip(strings.arabic, settings.language == "AR") { viewModel.setLanguage("AR") }
                        MindyChip(strings.arabicMsa, settings.language == "AR_MSA") { viewModel.setLanguage("AR_MSA") }
                        MindyChip(strings.english, settings.language == "EN") { viewModel.setLanguage("EN") }
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("الملف الشخصي"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    MindyTextField(name, { name = it }, tr("الاسم"), placeholder = tr("اكتب اسمك"), supporting = tr("اكتب اسمك"))
                    Spacer(Modifier.height(8.dp))
                    MindyTextField(currency, { currency = it }, tr("العملة"))
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.saveProfile(name, currency) },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = Palette.current.background)
                    ) { Text(tr("حفظ")) }
                }
            }
            item { SettingsSectionLabel(tr("المظهر")) }
            item {
                ThemeSection(
                    settings = settings,
                    onBackgroundChange = viewModel::setBackgroundStyle,
                    onPickImage = {
                        imagePicker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    onResetImage = viewModel::clearBackgroundImage,
                    onStyleChange = viewModel::setThemeStyle,
                    onTransparencyChange = viewModel::setTransparency,
                    onBlurChange = viewModel::setBlur,
                    onAccentChange = viewModel::setAccent
                )
            }
            item { SettingsSectionLabel(tr("Smart Widgets")) }
            item { SmartWidgetsCard() }
            item { DataIntegrityCard() }

            item { SettingsSectionLabel(tr("الأمان")) }
            item {
                MindyCard {
                    Text(tr("قفل التطبيق"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("رمز سري وبصمة (لو الجهاز بيدعمها)، وقفل تلقائي بعد مدة تختارها."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Text(
                            if (settings.lockEnabled) tr("القفل شغّال") else tr("القفل متوقف"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.current.textPrimary
                        )
                        Switch(
                            modifier = Modifier.testTag("lock_switch"),
                            checked = settings.lockEnabled,
                            onCheckedChange = { on ->
                                if (on) lockDialog = LockDialog.SET else lockDialog = LockDialog.DISABLE
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Palette.current.background,
                                checkedTrackColor = Palette.current.accent
                            )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(tr("القفل التلقائي بعد"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.mindy.app.data.security.LockPolicy.TIMEOUT_OPTIONS.forEach { minutes ->
                            MindyChip(
                                text = if (minutes == 0) tr("فوراً") else trf("%d دقيقة", minutes),
                                selected = settings.lockTimeoutMinutes == minutes,
                                onClick = { viewModel.setLockTimeout(minutes) }
                            )
                        }
                    }
                    if (settings.lockEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { lockDialog = LockDialog.CHANGE },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Palette.current.surfaceVariant,
                                contentColor = Palette.current.accent
                            )
                        ) { Text(tr("تغيير الرمز")) }
                    }
                    if (!com.mindy.app.ui.lock.BiometricUnlock.isAvailable(context)) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            tr("البصمة مش متاحة على الجهاز ده، والفتح بالرمز شغّال."),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                    }
                }
            }
            item { SettingsSectionLabel(tr("التذكيرات")) }
            item {
                ReminderTimesSection(
                    settings = settings,
                    onWorkAlertBefore = viewModel::setWorkAlertBefore,
                    onWorkAlertAtStart = viewModel::setWorkAlertAtStart,
                    onWorkAlertLead = viewModel::setWorkAlertLead
                )
            }
            item {
                SoundSection(
                    prefs = soundPrefs,
                    onEnabled = viewModel::setSoundEnabled,
                    onVolume = viewModel::setSoundVolume,
                    onButtons = viewModel::setSoundButtons,
                    onAchievements = viewModel::setSoundAchievements,
                    onAlerts = viewModel::setSoundAlerts,
                    onStyle = viewModel::setSoundStyle,
                    onOpening = viewModel::setSoundOpeningTone,
                    onPreview = viewModel::previewSound
                )
            }
            item {
                MindyCard {
                    Text(tr("التذكيرات والإشعارات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(tr("تفعيل التذكيرات"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { viewModel.setNotifications(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Palette.current.background,
                                checkedTrackColor = Palette.current.accent
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (exactAlarmAllowed) tr("التذكيرات الدقيقة مفعّلة على النظام.")
                        else tr("التذكيرات الدقيقة غير مفعّلة. فعّلها من إعدادات النظام لضمان دقة المواعيد."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    if (!exactAlarmAllowed) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:" + context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                                exactAlarmAllowed = checkExactAlarm(context)
                            }
                        }) { Text(tr("فتح إعدادات التذكيرات الدقيقة"), color = Palette.current.accent) }
                    }
                }
            }
            item { SettingsSectionLabel(tr("البيانات")) }
            if (backupError != null) {
                item {
                    com.mindy.app.ui.components.MindyErrorBanner(
                        title = tr("تعذّر استعادة النسخة"),
                        body = backupError ?: "",
                        onRetry = {
                            viewModel.clearBackupError()
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
            item {
                MindyCard {
                    Text(tr("النسخ الاحتياطي"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("ملف واحد يحتوي كل بيانات التطبيق مع رقم إصدار وبصمة تحقق."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                createBackupLauncher.launch("mindy-backup-${System.currentTimeMillis()}.json")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = Palette.current.background),
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("إنشاء نسخة")) }
                        OutlinedButton(
                            onClick = {
                                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("استعادة"), color = Palette.current.accent) }
                    }
                    if (busy) {
                        Spacer(Modifier.height(8.dp))
                        Text(tr("جاري التنفيذ..."), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("البيانات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("كل البيانات محفوظة في قاعدة بيانات محلية داخل الجهاز، ولا تُرسل إلى أي خادم."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { confirmReset = true }) {
                        Text(tr("حذف جميع البيانات"), color = DangerRed)
                    }
                }
            }
            item {
                MindyCard(containerColor = Palette.current.surfaceVariant) {
                    Text(tr("عن MINDY"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    Text("${tr("الإصدار")} ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
                    Text(
                        tr("تطبيق إدارة حياة يومية يعمل بدون إنترنت بالكامل: بدون حسابات، بدون إعلانات، بدون خدمات سحابية."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("صلاحيات التطبيق: الإشعارات، والمنبّهات الدقيقة، والتشغيل بعد إعادة تشغيل الجهاز، والاهتزاز، ومنع النوم أثناء المؤقت، والوصول للمجلدات اللي تختارها بنفسك. مفيش صلاحية إنترنت."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }
            item {
                MindyCard(modifier = Modifier.testTag("about_credit")) {
                    Text(
                        tr("حقوق الملكية"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.current.accent
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("مصطفى الشامي", style = MaterialTheme.typography.bodyLarge, color = Palette.current.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "MINDY • v${BuildConfig.VERSION_NAME} • © 2026",
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            item { com.mindy.app.ui.tools.QuickCommandsSection(onOpenRoute = onOpenRoute) }
        }
    }

    validated?.let { payload ->
        ConfirmDialog(
            title = tr("تأكيد الاستعادة"),
            message = tr("النسخة صالحة (") +
                Dates.formatDateTime(if (validatedAt > 0) validatedAt else System.currentTimeMillis()) +
                ").\n\n" + payload.summary() + "\n\nسيتم استبدال البيانات الحالية بالكامل." +
                if (payload.missingSettings.isEmpty()) ""
                else "\n\n" + tr("الملف ده من نسخة قديمة، ومش فيه هذه الإعدادات: ") +
                    payload.missingSettings.joinToString("، ") { tr(settingsLabel(it)) } +
                    "\n" + tr("هتفضل على قيمتها الحالية في التطبيق."),
            confirmText = tr("استعادة"),
            destructive = false,
            onConfirm = { viewModel.confirmRestore() },
            onDismiss = { viewModel.clearValidated() }
        )
    }
    if (confirmReset) {
        ConfirmDialog(
            title = tr("حذف كل البيانات"),
            message = tr("سيتم حذف المهام والملاحظات والمواعيد والمالية والعادات نهائياً. لا يمكن التراجع."),
            confirmText = tr("حذف نهائي"),
            onConfirm = {
                viewModel.resetAllData()
                confirmReset = false
            },
            onDismiss = { confirmReset = false }
        )
    }
}

private fun checkExactAlarm(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
    return manager.canScheduleExactAlarms()
}

/** حوارات القفل: تعيين رمز أول مرة، تغيير رمز، وإطفاء القفل. */
private enum class LockDialog { NONE, SET, CHANGE, DISABLE }

@Composable
private fun LockDialogs(
    dialog: LockDialog,
    onDismiss: () -> Unit,
    onSet: (String, String) -> Unit,
    onChange: (String, String, String) -> Unit,
    onDisable: (String) -> Unit
) {
    if (dialog == LockDialog.NONE) return
    var first by remember(dialog) { mutableStateOf("") }
    var second by remember(dialog) { mutableStateOf("") }
    var third by remember(dialog) { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        modifier = Modifier.testTag("lock_dialog"),
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (dialog) {
                    LockDialog.SET -> tr("تعيين رمز القفل")
                    LockDialog.CHANGE -> tr("تغيير الرمز")
                    else -> tr("إطفاء القفل")
                },
                color = Palette.current.accent
            )
        },
        text = {
            Column {
                if (dialog == LockDialog.CHANGE || dialog == LockDialog.DISABLE) {
                    MindyTextField(first, { first = it.filter { c -> c.isDigit() } }, tr("الرمز الحالي"),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
                    Spacer(Modifier.height(8.dp))
                }
                if (dialog != LockDialog.DISABLE) {
                    MindyTextField(
                        if (dialog == LockDialog.CHANGE) second else first,
                        { value -> if (dialog == LockDialog.CHANGE) second = value.filter { it.isDigit() } else first = value.filter { it.isDigit() } },
                        tr("الرمز الجديد"),
                        modifier = Modifier.testTag("lock_pin_new"),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                    )
                    Spacer(Modifier.height(8.dp))
                    MindyTextField(
                        if (dialog == LockDialog.CHANGE) third else second,
                        { value -> if (dialog == LockDialog.CHANGE) third = value.filter { it.isDigit() } else second = value.filter { it.isDigit() } },
                        tr("تأكيد الرمز"),
                        modifier = Modifier.testTag("lock_pin_confirm"),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("lock_save"),
                onClick = {
                when (dialog) {
                    LockDialog.SET -> onSet(first, second)
                    LockDialog.CHANGE -> onChange(first, second, third)
                    else -> onDisable(first)
                }
                onDismiss()
            }) { Text(tr("حفظ"), color = Palette.current.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
        }
    )
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Palette.current.accent,
        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
    )
}


/**
 * قسم «Smart Widgets» في الإعدادات: بيشرح إزاي تضيف الودجت، وبيسمح بتعديل إعدادات
 * كل نسخة موجودة على الشاشة الرئيسية (كل نسخة ليها إعداداتها المستقلة).
 */
/**
 * معاينة حية للويدجت: بترندر نفس الـRemoteViews اللي بتترسم على الشاشة الرئيسية
 * (نفس الحجم ونفس إعدادات النسخة دي) بدل صورة أو layout تقريبي.
 */
/**
 * فحص سلامة البيانات: أداة مستقلة بتقارن كل رقم معروض بمصدره وتطلع أي اختلاف.
 * مابتعدلش أي حاجة — بتقرأ وتحسب وتقرير بس.
 */
@Composable
private fun DataIntegrityCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var report by remember { mutableStateOf<com.mindy.app.util.DataIntegrityChecker.Report?>(null) }
    var running by remember { mutableStateOf(false) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    MindyCard {
        Text(tr("فحص سلامة البيانات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("بيقارن أرقام المهام والعادات والمال والأهداف وأيام الشغل بمصادرها، ويطلع أي اختلاف."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val container = (context.applicationContext as? com.mindy.app.MindyApp)?.container
                if (container == null) return@Button
                running = true
                coroutineScope.launch {
                    report = runCatching { com.mindy.app.util.DataIntegrityChecker.run(container) }.getOrNull()
                    running = false
                }
            },
            modifier = Modifier.testTag("data_integrity_run"),
            colors = ButtonDefaults.buttonColors(
                containerColor = Palette.current.accent,
                contentColor = Palette.current.background
            )
        ) { Text(if (running) tr("بيفحص…") else tr("افحص الآن")) }
        report?.let { r ->
            Spacer(Modifier.height(8.dp))
            Text(
                r.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = if (r.ok) Palette.current.textPrimary else Palette.current.accent
            )
            r.issues.take(12).forEach { issue ->
                Text(
                    "• ${issue.area}: ${issue.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
            }
        }
    }
}

@Composable
private fun WidgetLivePreview(
    widgetId: Int,
    size: com.mindy.app.widget.WidgetSize,
    widthDp: Int,
    heightDp: Int,
    refreshTick: Int
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var rendered by remember(widgetId, size, widthDp, heightDp, refreshTick) {
        mutableStateOf<android.view.View?>(null)
    }
    LaunchedEffect(widgetId, size, widthDp, heightDp, refreshTick) {
        rendered = runCatching {
            val remote = com.mindy.app.widget.MindyWidgetProvider
                .buildViews(context, size, widgetId, widthDp, heightDp)
            remote.apply(context, null)
        }.getOrNull()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rendered?.let { view ->
            AndroidView(
                factory = { ctx ->
                    android.widget.FrameLayout(ctx).apply {
                        addView(
                            view,
                            android.widget.FrameLayout.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier
                    .size(widthDp.dp, heightDp.dp)
                    .testTag("smart_widgets_preview_$widgetId")
            )
        } ?: Text(
            tr("بيتجهز…"),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textTertiary
        )
    }
}

@Composable
internal fun SmartWidgetsCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val manager = remember {
        android.appwidget.AppWidgetManager.getInstance(context)
    }
    val component = remember {
        android.content.ComponentName(context, com.mindy.app.widget.MindyWidgetProvider::class.java)
    }
    var ids by remember { mutableStateOf(manager.getAppWidgetIds(component).toList()) }
    // بيتغير لما المستخدم يعدّل إعدادات نسخة أو يضغط «تحديث الودجت الآن» فالمعاينة تتعاد.
    var previewTick by remember { mutableStateOf(0) }
    // الرجوع من شاشة تعديل النسخة (أو من الشاشة الرئيسية) لازم يجدّد المعاينة،
    // وإلا تفضل على التصميم القديم لحد ما يدوس «تحديث الودجت الآن».
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                ids = manager.getAppWidgetIds(component).toList()
                previewTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    MindyCard {
        Text(tr("ويدجت ذكية"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اضغط مطوّل على الشاشة الرئيسية ← الودجت ← MINDY 3.0. الودجت بتتحدث لوحدها مع أي تغيير في بياناتك."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        if (ids.isEmpty()) {
            Text(
                tr("مفيش نسخة مضافة على الشاشة الرئيسية دلوقتي."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textTertiary
            )
        } else {
            ids.forEachIndexed { index, id ->
                val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
                val height = options?.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
                val sizeLabel = when (com.mindy.app.widget.MindyWidgetProvider.sizeFor(0, height)) {
                    com.mindy.app.widget.WidgetSize.SMALL -> tr("صغير")
                    com.mindy.app.widget.WidgetSize.MEDIUM -> tr("متوسط")
                    com.mindy.app.widget.WidgetSize.LARGE -> tr("كبير")
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        trf("نسخة %d • %s", index + 1, sizeLabel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(context, com.mindy.app.widget.WidgetConfigActivity::class.java)
                                        .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.testTag("smart_widgets_edit_$id")
                    ) { Text(tr("تعديل"), color = Palette.current.accent) }
                }
                val wDp = options?.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
                val hDp = options?.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
                WidgetLivePreview(
                    widgetId = id,
                    size = com.mindy.app.widget.MindyWidgetProvider.sizeFor(wDp, hDp),
                    widthDp = if (wDp > 0) wDp else 250,
                    heightDp = if (hDp > 0) hDp else 110,
                    refreshTick = previewTick
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                ids = manager.getAppWidgetIds(component).toList()
                previewTick++
                com.mindy.app.widget.MindyWidgetProvider.refresh(context)
            },
            modifier = Modifier.testTag("smart_widgets_refresh")
        ) { Text(tr("تحديث الودجت الآن"), color = Palette.current.accent) }
    }
}
