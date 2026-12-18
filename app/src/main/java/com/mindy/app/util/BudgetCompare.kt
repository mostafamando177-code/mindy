package com.mindy.app.util

/**
 * مقارنة المصروف بين شهرين بنفس التصنيفات: بتجمع مبالغ كل تصنيف في الشهرين،
 * وبتطلع صفوف لكل تصنيف موجود في أي من الشهرين، مرتبة بالأكبر إنفاقًا في الشهر الحالي.
 * الدالة نقيّة: بتاخد مجاميع جاهزة، فبتتختبر بدون قاعدة بيانات.
 */
object BudgetCompare {

    data class Row(val category: String, val previous: Double, val current: Double) {
        val delta: Double get() = current - previous
        /** نسبة التغيير، أو null لو مفيش إنفاق في الشهر السابق (مفيش قسمة على صفر). */
        val percentChange: Double? get() = if (previous > 0.0) (current - previous) / previous else null
        val increased: Boolean get() = delta > 0.0
    }

    fun rows(previous: Map<String, Double>, current: Map<String, Double>): List<Row> {
        val categories = (previous.keys + current.keys).filter { it.isNotBlank() }.distinct()
        return categories
            .map { category -> Row(category, previous[category] ?: 0.0, current[category] ?: 0.0) }
            .sortedWith(
                compareByDescending<Row> { it.current }
                    .thenByDescending { it.previous }
                    .thenBy { it.category }
            )
    }

    fun totalPrevious(rows: List<Row>): Double = rows.sumOf { it.previous }

    fun totalCurrent(rows: List<Row>): Double = rows.sumOf { it.current }
}
