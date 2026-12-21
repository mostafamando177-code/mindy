package com.mindy.app.data.repo

/**
 * نقطة تسجيل واحدة لكل الأقسام. الـ repositories بتنده عليها من مكان الكتابة نفسه،
 * فمستحيل عملية تعدّي من غير سطر في السجل حتى لو الشاشة نسيت.
 *
 * ليه object مش constructor injection: عشان كل الـ repositories القائمة ما تتغيّرش
 * تواقيعها (وبالتالي اختباراتها)، والتسجيل ما يفشلش أبداً عملية المستخدم لو حصل خطأ فيه.
 */
object ActivityRecorder {

    @Volatile
    private var repository: ActivityLogRepository? = null

    fun attach(repository: ActivityLogRepository) {
        this.repository = repository
    }

    /** تسجيل آمن: أي فشل في السجل ما يوقفش الحفظ نفسه. */
    suspend fun record(action: String, section: String, summary: String = "") {
        val target = repository ?: return
        runCatching { target.record(action, section, summary) }
    }
}
