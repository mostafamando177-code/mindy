package com.mindy.app.ui.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.R
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.nav.Routes
import com.mindy.app.ui.theme.ClockStyle
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Gold
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.ui.theme.WordmarkStyle
import com.mindy.app.ui.work.WorkShortcutTile
import com.mindy.app.util.DashboardCharts
import com.mindy.app.util.Dates
import com.mindy.app.util.Money
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay


/**
 * الرئيسية في MINDY 3.0: شريط علوي، أدوات قابلة للترتيب والإخفاء وتغيير الحجم،
 * ووضع تعديل كامل (سحب + أحجام + حفظ + رجوع للافتراضي) — زي فريمات الداشبورد.
 */
@Composable
fun DashboardScreen(
    onOpenRoute: (String) -> Unit,
    /** للاختبارات والرندر بس: يبدأ الشاشة في وضع التخصيص عشان المقابض تبان في الصورة. */
    initialEditing: Boolean = false,
    /** للاختبارات والرندر بس: تخطيط بديل بدل المحفوظ، عشان نجرّب الأحجام بسرعة. */
    layoutOverride: DashboardLayout? = null
) {
    val viewModel: DashboardViewModel = viewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val pending by viewModel.pendingTasks.collectAsStateWithLifecycle()
    val completed by viewModel.completedTasks.collectAsStateWithLifecycle()
    val completedToday by viewModel.completedToday.collectAsStateWithLifecycle()
    val overdue by viewModel.overdueTasks.collectAsStateWithLifecycle()
    val income by viewModel.monthIncome.collectAsStateWithLifecycle()
    val expense by viewModel.monthExpense.collectAsStateWithLifecycle()
    val netBalance by viewModel.netBalance.collectAsStateWithLifecycle()
    val events by viewModel.upcomingEvents.collectAsStateWithLifecycle()
    val upcomingShifts by viewModel.upcomingShifts.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val habitsDone by viewModel.habitsDoneToday.collectAsStateWithLifecycle()
    val habitsSummary by viewModel.habitsSummary.collectAsStateWithLifecycle()
    val openTasks by viewModel.openTasks.collectAsStateWithLifecycle()
    val bucket by viewModel.bucket.collectAsStateWithLifecycle()
    val expensePoints by viewModel.expensePoints.collectAsStateWithLifecycle()
    val expenseTotal by viewModel.expenseTotal.collectAsStateWithLifecycle()
    val selectedExpense by viewModel.selectedExpense.collectAsStateWithLifecycle()
    val advancePoints by viewModel.advancePoints.collectAsStateWithLifecycle()
    val advanceTotal by viewModel.advanceTotal.collectAsStateWithLifecycle()
    val advanceCount by viewModel.advanceCount.collectAsStateWithLifecycle()
    val selectedAdvance by viewModel.selectedAdvance.collectAsStateWithLifecycle()
    val advanceOperations by viewModel.selectedAdvanceOperations.collectAsStateWithLifecycle()
    val advanceBucket by viewModel.advanceBucket.collectAsStateWithLifecycle()
    val loadingCharts by viewModel.loadingCharts.collectAsStateWithLifecycle()
    // التحديث اللحظي للتغييرات جوه التطبيق من مراقب «مواعيد الشغل» في الـViewModel،
    // وده تحديث تاني مقصود عند الرجوع للتطبيق: أي تغيير حصل والتطبيق في الخلفية
    // (استرجاع نسخة، تعديل من شاشة تانية، تغيّر اليوم) بيتقرأ من جديد أول ما يرجع.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        viewModel.refreshOnResume()
    }
    val streak by viewModel.streak.collectAsStateWithLifecycle()
    val streakCells by viewModel.streakCells.collectAsStateWithLifecycle()
    val monthPresent by viewModel.monthPresent.collectAsStateWithLifecycle()
    val lastTenDays by viewModel.lastTenDays.collectAsStateWithLifecycle()
    val milestoneReached by viewModel.milestoneReached.collectAsStateWithLifecycle()
    val milestoneNext by viewModel.milestoneNext.collectAsStateWithLifecycle()
    val milestoneRemaining by viewModel.milestoneRemaining.collectAsStateWithLifecycle()
    val shownJob by viewModel.shownJob.collectAsStateWithLifecycle()

    LaunchedEffect(milestoneReached) {
        if (milestoneReached != null) viewModel.celebrateMilestoneOnce()
    }

    val savedLayout = remember(settings.dashboardLayout, layoutOverride) {
        layoutOverride ?: DashboardLayout.decode(settings.dashboardLayout)
    }
    var editing by remember { mutableStateOf(initialEditing) }
    var draft by remember { mutableStateOf(savedLayout) }
    var showManager by remember { mutableStateOf(false) }
    var sizeSheetFor by remember { mutableStateOf<String?>(null) }
    var showReset by remember { mutableStateOf(false) }

    // الدخول في وضع التعديل بيبدأ دايماً من الحالة المحفوظة.
    LaunchedEffect(editing) { if (editing) draft = savedLayout }

    val activeLayout = if (editing) draft else savedLayout

    // ===== سحب وترتيب الأدوات =====
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val slotHeights = remember { mutableStateMapOf<String, Int>() }
    val density = LocalDensity.current
    val slotGapPx = with(density) { 10.dp.toPx() }

    fun moveBy(id: String, amountPx: Float) {
        val order = draft.order.filter { draft.isVisible(it) }
        val index = order.indexOf(id)
        if (index < 0) return
        dragOffset += amountPx
        var current = index
        while (dragOffset > 0f && current < order.lastIndex) {
            val nextId = order[current + 1]
            val nextHeight = slotHeights[nextId]?.toFloat() ?: 0f
            if (dragOffset < (nextHeight + slotGapPx) / 2f) break
            dragOffset -= (nextHeight + slotGapPx)
            val full = draft.order.toMutableList()
            val from = full.indexOf(id)
            val to = full.indexOf(nextId)
            if (from >= 0 && to >= 0) {
                full[from] = nextId
                full[to] = id
                draft = draft.withOrder(full)
            }
            current++
        }
        while (dragOffset < 0f && current > 0) {
            val prevId = order[current - 1]
            val prevHeight = slotHeights[prevId]?.toFloat() ?: 0f
            if (-dragOffset < (prevHeight + slotGapPx) / 2f) break
            dragOffset += (prevHeight + slotGapPx)
            val full = draft.order.toMutableList()
            val from = full.indexOf(id)
            val to = full.indexOf(prevId)
            if (from >= 0 && to >= 0) {
                full[from] = prevId
                full[to] = id
                draft = draft.withOrder(full)
            }
            current--
        }
    }

    val visibleWidgets = activeLayout.visibleWidgets()
    // حفظ تلقائي أثناء التخصيص: أي تغيير في الأحجام أو الترتيب بيتخزّن بعد وقفة قصيرة،
    // فمهما خرج من الشاشة أو قفل التطبيق التخصيص بيفضل زي ما هو.
    androidx.compose.runtime.LaunchedEffect(editing, draft) {
        if (editing) {
            kotlinx.coroutines.delay(500)
            runCatching { viewModel.saveDashboardLayout(draft) }
        }
    }

    // عرض المساحة المتاحة للكروت بالـ dp — منه بنحوّل سحب المقبض لنسبة من الشاشة.
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
    val usableWidthDp = (screenWidthDp - 32f).coerceAtLeast(200f)

    // قفل سحب الأقسام أثناء التعديل أو أي شريحة مفتوحة، عشان سلايدر العرض ما ينقّلش الصفحة.
    androidx.compose.runtime.DisposableEffect(editing, sizeSheetFor, showManager, showReset) {
        com.mindy.app.ui.nav.SectionSwipeLock.locked = editing || sizeSheetFor != null || showManager || showReset
        onDispose { com.mindy.app.ui.nav.SectionSwipeLock.locked = false }
    }

    val todayMillis = remember { System.currentTimeMillis() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .testTag("dashboard_root")
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            HomeTopBar(
                userName = settings.userName,
                editing = editing,
                onOpenSettings = { onOpenRoute(Routes.SETTINGS) },
                onEdit = { editing = true },
                onCancel = { draft = savedLayout; editing = false },
                onSave = {
                    viewModel.saveDashboardLayout(draft)
                    editing = false
                }
            )
            if (editing) {
                Text(
                    text = tr("اسحب الكروت لترتيبها، واضغط على المقاس لتغيير الحجم"),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            Spacer(Modifier.height(4.dp))

            if (activeLayout.visibleWidgets().isEmpty()) {
                MindyCard {
                    Text(
                        tr("كل الكروت مخفية"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.current.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        tr("افتح إدارة الأدوات وارجّع اللي تحبه — مفيش حاجة بتتشال نهائي."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            // كل كارت بيتحسب لوحده: عمودين مستقلين للصغير، وعرض كامل للمتوسط والكبير.
            // القصير بيسيب مكانه واللي بعده بينزل تحته، فمفيش فراغات ضايعة.
            val renderCard: @androidx.compose.runtime.Composable (DashboardWidget) -> Unit = { widget ->
                val isDragged = draggedId == widget.id
                val animatedOffset by animateFloatAsState(
                    targetValue = if (isDragged) dragOffset else 0f,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                    label = "widget_drag"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .onGloballyPositioned { slotHeights[widget.id] = it.size.height }
                        // مفيش إزاحة/تكبير للكارت المسحوب: الترتيب بيتغيّر لحظياً وهو في مكانه،
                        // فالكروت ما بتركبش فوق بعضها أثناء السحب أو التغيير.
                        .zIndex(0f)
                ) {
                    if (editing) {
                        EditSlot(
                            widget = widget,
                            size = draft.sizeOf(widget.id),
                            width = draft.widthOf(widget.id),
                            onWidth = { draft = draft.withWidth(widget.id, it) },
                            onSizeClick = { sizeSheetFor = widget.id },
                            onHide = { draft = draft.withVisibility(widget.id, false) },
                            onResetCard = {
                                draft = draft
                                    .withoutHeight(widget.id)
                                    .withWidth(widget.id, 1f)
                                    .withSize(
                                        widget.id,
                                        DashboardWidgets.byId(widget.id)?.defaultSize ?: WidgetSize.STANDARD
                                    )
                            },
                            dragModifier = Modifier.pointerInput(widget.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggedId = widget.id
                                        dragOffset = 0f
                                    },
                                    onDragEnd = {
                                        draggedId = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggedId = null
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        moveBy(widget.id, amount.y)
                                    }
                                )
                            }
                        ) {
                            Box(
                                modifier = Modifier.clickable { sizeSheetFor = widget.id }
                            ) {
                            WidgetContent(
                                widget = widget,
                                size = draft.sizeOf(widget.id),
                                compact = draft.sizeOf(widget.id) == WidgetSize.COMPACT || draft.widthOf(widget.id) < 0.8f,
                                settings = settings,
                                pending = pending,
                                completed = completed,
                                completedToday = completedToday,
                                overdue = overdue,
                                income = income,
                                expense = expense,
                                netBalance = netBalance,
                                events = events,
                                upcomingShifts = upcomingShifts,
                                habits = habits,
                                habitsDone = habitsDone,
                                habitsSummary = habitsSummary,
                                openTasks = openTasks,
                                streak = streak,
                        streakCells = streakCells,
                        monthPresent = monthPresent,
                                lastTenDays = lastTenDays,
                                milestoneReached = milestoneReached,
                                milestoneNext = milestoneNext,
                                milestoneRemaining = milestoneRemaining,
                                shownJob = shownJob,
                                todayMillis = todayMillis,
                                viewModel = viewModel,
                                bucket = bucket,
                                expensePoints = expensePoints,
                                expenseTotal = expenseTotal,
                                selectedExpense = selectedExpense,
                                advancePoints = advancePoints,
                                advanceTotal = advanceTotal,
                                advanceCount = advanceCount,
                                selectedAdvance = selectedAdvance,
                                advanceOperations = advanceOperations,
                                advanceBucket = advanceBucket,
                                loadingCharts = loadingCharts,
                                onOpenRoute = onOpenRoute
                            )
                            }
                        }
                    } else {
                        WidgetContent(
                            widget = widget,
                            size = activeLayout.sizeOf(widget.id),
                            compact = activeLayout.sizeOf(widget.id) == WidgetSize.COMPACT || activeLayout.widthOf(widget.id) < 0.8f,
                            settings = settings,
                            pending = pending,
                            completed = completed,
                            completedToday = completedToday,
                            overdue = overdue,
                            income = income,
                            expense = expense,
                            netBalance = netBalance,
                            events = events,
                            upcomingShifts = upcomingShifts,
                            habits = habits,
                            habitsDone = habitsDone,
                            habitsSummary = habitsSummary,
                            openTasks = openTasks,
                            streak = streak,
                        streakCells = streakCells,
                        monthPresent = monthPresent,
                            lastTenDays = lastTenDays,
                            milestoneReached = milestoneReached,
                            milestoneNext = milestoneNext,
                            milestoneRemaining = milestoneRemaining,
                            shownJob = shownJob,
                            todayMillis = todayMillis,
                            viewModel = viewModel,
                            bucket = bucket,
                            expensePoints = expensePoints,
                            expenseTotal = expenseTotal,
                            selectedExpense = selectedExpense,
                            advancePoints = advancePoints,
                            advanceTotal = advanceTotal,
                            advanceCount = advanceCount,
                            selectedAdvance = selectedAdvance,
                            advanceOperations = advanceOperations,
                            advanceBucket = advanceBucket,
                            loadingCharts = loadingCharts,
                            onOpenRoute = onOpenRoute
                        )
                    }
                }
            
                // مفيش فراغ في آخر الصف: الكروت بتتمدّد بنفس نسبتها لتغطية الصف بالكامل.
                // الترتيب اليدوي بيتحفظ زي ما هو، إحنا بنقفل الفراغ بس.
            }

            val estimatedHeights = mapOf(
                DashboardWidgets.GREETING to 160f, DashboardWidgets.DAY to 150f,
                DashboardWidgets.NEXT_EVENT to 90f, DashboardWidgets.FINANCE to 110f,
                DashboardWidgets.EXPENSES to 230f, DashboardWidgets.EVENTS to 210f,
                DashboardWidgets.HABITS to 130f, DashboardWidgets.STREAK to 260f,
                DashboardWidgets.UPCOMING to 210f, DashboardWidgets.RECENT_TASKS to 170f,
                DashboardWidgets.QUICK to 210f, DashboardWidgets.ADVANCES to 230f,
                DashboardWidgets.RADAR to 220f,
                DashboardWidgets.COMMANDS to 150f
            )
            val layoutForBlocks = if (editing) draft else activeLayout
            layoutForBlocks.blocks { w -> slotHeights[w.id]?.toFloat() ?: (estimatedHeights[w.id] ?: 180f) }
                .forEach { block ->
                    val full = block.full
                    if (full != null) {
                        Row(modifier = Modifier.fillMaxWidth()) { renderCard(full) }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                block.left.forEach { renderCard(it) }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                block.right.forEach { renderCard(it) }
                            }
                        }
                    }
                }

            // مساحة تحت آخر كارت عشان ما يلزقش في شريط التنقّل العائم.
            Spacer(Modifier.height(18.dp))

            if (editing) {
                Spacer(Modifier.height(6.dp))
                EditToolbar(
                    onDefault = { showReset = true },
                    onWidgets = { showManager = true },
                    onSave = {
                        viewModel.saveDashboardLayout(draft)
                        editing = false
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
        }

        if (showManager) {
            WidgetManager(
                draft = draft,
                onChange = { draft = it },
                onClose = { showManager = false },
                onSave = {
                    viewModel.saveDashboardLayout(draft)
                    showManager = false
                }
            )
        }

        sizeSheetFor?.let { id ->
            val widget = DashboardWidgets.byId(id)
            if (widget != null) {
                SizeSheet(
                    widget = widget,
                    current = draft.sizeOf(id),
                    currentWidth = draft.widthOf(id),
                    onWidth = { fraction -> draft = draft.withWidth(id, fraction) },
                    onPick = { size -> draft = draft.withSize(id, size) },
                    onDismiss = {
                        viewModel.saveDashboardLayout(draft)
                        sizeSheetFor = null
                    },
                    onSave = {
                        viewModel.saveDashboardLayout(draft)
                        sizeSheetFor = null
                    }
                )
            } else {
                sizeSheetFor = null
            }
        }

        if (showReset) {
            ResetDialog(
                onConfirm = {
                    // إعادة الترتيب والأحجام للوضع الأصلي، والمخفي بيفضل مخفي زي ما هو.
                    draft = draft.copy(
                        order = DashboardWidgets.defaultOrder,
                        sizes = DashboardWidgets.defaultSizes,
                        widths = emptyMap(),
                        heights = emptyMap()
                    )
                    showReset = false
                },
                onDismiss = { showReset = false }
            )
        }
    }
}

/** الشريط العلوي: شعار MINDY 3.0، وزر التعديل (أو إلغاء/حفظ في وضع التعديل)، وحرف المستخدم. */
@Composable
private fun HomeTopBar(
    userName: String,
    editing: Boolean,
    onOpenSettings: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "MINDY 3.0", style = WordmarkStyle, color = Palette.current.accent)
            Text(
                text = tr("Control your life"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        }
        if (editing) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(text = tr("إلغاء"), filled = false, onClick = onCancel)
                PillButton(text = tr("حفظ"), filled = true, icon = Icons.Filled.Check, onClick = onSave)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(13.dp))
                        .clickable { onOpenSettings() }
                        .testTag("dashboard_settings"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Settings,
                        contentDescription = tr("الإعدادات"),
                        tint = Palette.current.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.testTag("dashboard_edit")) {
                    PillButton(
                        text = tr("تخصيص الواجهة"),
                        filled = false,
                        onClick = onEdit,
                        icon = Icons.Filled.Create
                    )
                }
                Spacer(Modifier.width(8.dp))
                val avatarContext = androidx.compose.ui.platform.LocalContext.current
                val avatarStore = androidx.compose.runtime.remember {
                    (avatarContext.applicationContext as com.mindy.app.MindyApp).container.avatar
                }
                val avatarPath by avatarStore.path.collectAsStateWithLifecycle()
                val avatarBitmap = androidx.compose.runtime.remember(avatarPath) {
                    avatarPath?.let { path ->
                        runCatching {
                            android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()
                        }.getOrNull()
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Palette.current.accent.copy(alpha = 0.12f), CircleShape)
                        .border(1.dp, Palette.current.accent.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarBitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = avatarBitmap,
                            contentDescription = tr("صورة الملف الشخصي"),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = userName.trim().take(1).ifBlank { "M" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .background(
                if (filled) Palette.current.accent else Palette.current.surfaceVariant,
                RoundedCornerShape(14.dp)
            )
            .then(
                if (filled) Modifier
                else Modifier.border(1.dp, Palette.current.cardBorder, RoundedCornerShape(14.dp))
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (filled) Palette.current.background else Palette.current.textPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) Palette.current.background else Palette.current.textPrimary
        )
    }
}

/** إطار وضع التعديل: مقبض سحب + اسم الأداة + شارة الحجم، حوالي محتوى الأداة نفسه. */
@Composable
private fun EditSlot(
    widget: DashboardWidget,
    size: WidgetSize,
    width: Float,
    onWidth: (Float) -> Unit,
    onSizeClick: () -> Unit,
    onHide: () -> Unit,
    onResetCard: () -> Unit,
    dragModifier: Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Palette.current.accent.copy(alpha = 0.05f))
            .border(1.dp, Palette.current.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(10.dp))
                    .then(dragModifier)
                    .testTag("drag_${widget.id}"),
                contentAlignment = Alignment.Center
            ) {
                DragDots()
            }
            Spacer(Modifier.width(8.dp))
            if (widget.resizable) {
                Box(
                    modifier = Modifier
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                        .clickable { onSizeClick() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("size_${widget.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sizeLabel(size),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.accent
                    )
                }
                Spacer(Modifier.width(6.dp))
                // إرجاع الكارت لحجمه الافتراضي من غير ما يمس باقي الكروت.
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                        .clickable { onResetCard() }
                        .testTag("reset_${widget.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = tr("إرجاع الحجم الافتراضي"),
                        tint = Palette.current.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                // إخفاء الكارت — بيرجع من إدارة الأدوات في أي وقت.
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                        .clickable { onHide() }
                        .testTag("hide_${widget.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.textSecondary
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tr("الحجم ثابت"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = widget.title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.textPrimary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun DragDots() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(2) {
                    Box(
                        Modifier
                            .size(3.dp)
                            .background(Palette.current.textTertiary, CircleShape)
                    )
                }
            }
        }
    }
}

internal fun sizeLabel(size: WidgetSize): String = when (size) {
    WidgetSize.COMPACT -> tr("صغير")
    WidgetSize.STANDARD -> tr("متوسط")
    WidgetSize.WIDE -> tr("كبير")
}

@Composable
private fun EditToolbar(onDefault: () -> Unit, onWidgets: () -> Unit, onSave: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.current.surface, RoundedCornerShape(20.dp))
            .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(20.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ToolbarAction(
            modifier = Modifier.weight(1f),
            label = tr("الافتراضي"),
            icon = Icons.Filled.Refresh,
            onClick = onDefault
        )
        ToolbarAction(
            modifier = Modifier.weight(1f),
            label = tr("الأدوات"),
            icon = Icons.Filled.Build,
            onClick = onWidgets
        )
        Row(
            modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 44.dp)
                .background(Palette.current.accent, RoundedCornerShape(14.dp))
                .clickable { onSave() }
                .testTag("dashboard_save"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = Palette.current.background,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = tr("حفظ التغييرات"),
                style = MaterialTheme.typography.labelLarge,
                color = Palette.current.background
            )
        }
    }
}

@Composable
private fun ToolbarAction(
    modifier: Modifier,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Palette.current.textPrimary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Palette.current.textPrimary,
            maxLines = 1
        )
    }
}

/** رأس بطاقة الأداة: العنوان على اليمين ولينك «التفاصيل» على الشمال، زي فريم 3.0. */
@Composable
internal fun WidgetHeader(
    title: String,
    onDetails: (() -> Unit)? = null,
    compact: Boolean = false,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // في RTL أول عنصر بيقع على اليمين: العنوان يمين، ولينك «التفاصيل» على الشمال.
        // في النص عرض العنوان بيتقصّ بنقط بدل ما يتكسّر على سطرين.
        // في النص عرض: خط 13، وسطرين بالكتير، والتقسيم بين الكلمات بس — مش جوه الكلمة.
        Text(
            text = title,
            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            color = Palette.current.textPrimary,
            maxLines = if (compact) 2 else 1,
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (onDetails != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onDetails() }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // في النص عرض بنستغنى عن كلمة «التفاصيل» ونسيب سهم صغير، عشان العنوان ياخد المساحة.
                if (!compact) {
                    Text(
                        text = tr("التفاصيل"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.accent
                    )
                }
                Icon(
                    Icons.Filled.KeyboardArrowLeft,
                    contentDescription = tr("التفاصيل"),
                    tint = Palette.current.accent,
                    modifier = Modifier.size(if (compact) 18.dp else 16.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetContent(
    widget: DashboardWidget,
    size: WidgetSize,
    compact: Boolean,
    settings: AppSettings,
    pending: Int,
    completed: Int,
    completedToday: Int,
    overdue: Int,
    income: Double,
    expense: Double,
    netBalance: Double,
    events: List<com.mindy.app.data.db.EventEntity>,
    upcomingShifts: List<DashboardViewModel.NextShift>,
    habits: List<com.mindy.app.data.db.HabitEntity>,
    habitsDone: Set<Long>,
    habitsSummary: HabitsSummary,
    openTasks: List<TaskEntity>,
    streak: Int,
    streakCells: List<DashboardCharts.DayCell>,
    monthPresent: Int,
    lastTenDays: List<DashboardCharts.DayCell>,
    milestoneReached: Int?,
    milestoneNext: Int?,
    milestoneRemaining: Int?,
    shownJob: com.mindy.app.data.db.JobEntity?,
    todayMillis: Long,
    viewModel: DashboardViewModel,
    bucket: DashboardCharts.Bucket,
    expensePoints: List<DashboardCharts.ExpensePoint>,
    expenseTotal: Double,
    selectedExpense: DashboardCharts.ExpensePoint?,
    advancePoints: List<DashboardCharts.AdvancePoint>,
    advanceTotal: Double,
    advanceCount: Int,
    selectedAdvance: DashboardCharts.AdvancePoint?,
    advanceOperations: List<com.mindy.app.data.db.WorkAdvanceEntity>,
    advanceBucket: DashboardCharts.Bucket,
    loadingCharts: Boolean,
    onOpenRoute: (String) -> Unit
) {
    when (widget.id) {
        DashboardWidgets.GREETING -> GreetingCard(
            settings = settings,
            pending = pending,
            completed = completed,
            compact = compact
        )

        DashboardWidgets.DAY -> DayOverviewCard(
            total = pending + completed,
            completed = completed,
            pending = pending,
            overdue = overdue,
            compact = compact,
            onDetails = { onOpenRoute(Routes.TASKS) }
        )

        DashboardWidgets.NEXT_EVENT -> NextEventCard(
            events = events,
            shifts = upcomingShifts,
            compact = compact,
            onDetails = { onOpenRoute(Routes.CALENDAR) }
        )

        DashboardWidgets.FINANCE -> FinanceSummaryCard(
            // نفس رقم شاشة المالية: صافي الشهر = دخل الشهر − مصروف الشهر.
            // رصيد المحفظة النقدية رقم تاني وبيتعرض في شاشة المحافظ.
            net = income - expense,
            income = income,
            expense = expense,
            currency = tr(settings.currency),
            compact = compact,
            wide = size == WidgetSize.WIDE,
            onDetails = { onOpenRoute(Routes.FINANCE) }
        )

        DashboardWidgets.EXPENSES -> ExpensesChartCard(
            month = viewModel.chartMonth,
            bucket = bucket,
            points = expensePoints,
            total = expenseTotal,
            currency = tr(settings.currency),
            selected = selectedExpense,
            loading = loadingCharts,
            onBucket = { viewModel.setBucket(it) },
            onSelect = { viewModel.selectExpense(it) },
            compact = compact
        )

        DashboardWidgets.EVENTS -> TodayEventsCard(
            events = events,
            shifts = upcomingShifts,
            openTasks = openTasks,
            compact = compact,
            wide = size == WidgetSize.WIDE,
            onDetails = { onOpenRoute(Routes.CALENDAR) }
        )

        DashboardWidgets.HABITS -> HabitsCard(
            habits = habits,
            doneIds = habitsDone,
            summary = habitsSummary,
            compact = compact,
            wide = size == WidgetSize.WIDE,
            onDetails = { onOpenRoute(Routes.HABITS) }
        )

        DashboardWidgets.STREAK -> StreakCard(
            jobName = shownJob?.let { com.mindy.app.ui.i18n.jobDisplayName(it) },
            streak = streak,
            // صف الشرايط = أيام السلسلة نفسها، مش آخر ١٠ أيام، فما يتعارضش مع الرقم.
            days = streakCells,
            monthPresent = monthPresent,
            // أيام الشغل من نفس جدول الوظيفة المعروضة (مش الإعدادات العامة بس)،
            // وفاضي لو الجدول مش مفعّل فالسطر ما يظهرش.
            workDaysLabel = com.mindy.app.util.JobScheduleResolver
                .schedule(shownJob, settings.workSchedule)
                .let { if (it.enabled) it.daysLabel() else "" },
            reached = milestoneReached,
            next = milestoneNext,
            remaining = milestoneRemaining,
            onOpenCalendar = { onOpenRoute(Routes.WORK) },
            compact = compact
        )

        DashboardWidgets.UPCOMING -> UpcomingCard(
            events = events,
            shifts = upcomingShifts,
            compact = compact,
            onDetails = { onOpenRoute(Routes.CALENDAR) }
        )

        DashboardWidgets.RECENT_TASKS -> RecentTasksCard(
            tasks = openTasks.take(if (compact) 2 else 3),
            compact = compact,
            onDetails = { onOpenRoute(Routes.TASKS) }
        )

        DashboardWidgets.QUICK -> QuickActionsCard(
            onOpenRoute = onOpenRoute,
            compact = compact
        )

        DashboardWidgets.COMMANDS -> CommandsShortcutCard(
            compact = compact,
            onOpen = { onOpenRoute(Routes.COMMANDS) }
        )

        DashboardWidgets.RADAR -> com.mindy.app.ui.components.MindyCard {
            RadarCard(
                compact = compact,
                onDetails = { onOpenRoute(Routes.LIFE_RADAR) }
            )
        }

        DashboardWidgets.ADVANCES -> AdvancesChartCard(
            month = viewModel.chartMonth,
            bucket = advanceBucket,
            points = advancePoints,
            total = advanceTotal,
            count = advanceCount,
            currency = tr(settings.currency),
            selected = selectedAdvance,
            operations = advanceOperations,
            jobName = { id -> viewModel.jobNameOf(id) },
            loading = loadingCharts,
            onBucket = { viewModel.setAdvanceBucket(it) },
            onSelect = { viewModel.selectAdvance(it) },
            compact = compact
        )
    }
}
