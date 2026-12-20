package com.mindy.app.ui.nav

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * سحب أفقي بين الأقسام الرئيسية.
 *
 * نراقب الحركة في مرحلة PointerEventPass.Initial أي قبل أن تستهلكها القوائم القابلة للتمرير،
 * لأن LazyColumn يستهلك كل حركة السحب فور بدئها فيمنع أي مستمع أعلى منه من رؤيتها —
 * وهذا سبب عدم عمل السحب على الجهاز. لا نستهلك أي حدث، فيبقى التمرير والتحرير
 * وأشرطة التحكم وزر الرجوع كما هي، ولا نتفاعل إلا مع حركة أفقية واضحة وطويلة.
 */
/** قرار السحب: +1 القسم التالي، -1 القسم السابق، 0 تجاهل. منفصل عن الرسم ليُختبر مباشرة. */
object SectionSwipe {
    const val VERTICAL_RATIO = 0.8f

    fun decide(totalX: Float, totalY: Float, thresholdPx: Float, isRtl: Boolean): Int {
        if (abs(totalX) < thresholdPx) return 0
        if (abs(totalY) > abs(totalX) * VERTICAL_RATIO) return 0
        val forward = if (isRtl) totalX > 0f else totalX < 0f
        return if (forward) 1 else -1
    }
}

/**
 * قفل السحب الأفقي بين الأقسام. بيتقفل أثناء وضع التعديل أو لما تكون أي شريحة/حوار مفتوح،
 * عشان سحب سلايدر العرض ما ينقّلش الصفحة بدل ما يغيّر الحجم.
 */
object SectionSwipeLock {
    private val state = androidx.compose.runtime.mutableStateOf(false)
    var locked: Boolean
        get() = state.value
        set(value) { state.value = value }
}

fun Modifier.horizontalSectionSwipe(
    enabled: Boolean,
    layoutDirection: LayoutDirection,
    key: Any? = null,
    thresholdDp: Int = 72,
    onSwipeForward: () -> Unit,
    onSwipeBackward: () -> Unit
): Modifier = if (!enabled) this else this.pointerInput(layoutDirection, key, thresholdDp) {
    val threshold = thresholdDp.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val pointerId = down.id
        var total = Offset.Zero
        var active = true
        while (active) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == pointerId }
            if (change == null) { active = false; break }
            total += change.positionChange()
            if (!change.pressed) active = false
        }
        when (SectionSwipe.decide(total.x, total.y, threshold, layoutDirection == LayoutDirection.Rtl)) {
            1 -> onSwipeForward()
            -1 -> onSwipeBackward()
        }
    }
}
