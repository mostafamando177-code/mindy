package com.mindy.app.data.prefs

/** نمط الأصوات: هادئ (إنجاز وتنبيه بس)، متوازن (وزيادة التنقل)، تفاعلي (كل حاجة بما فيها اللمس). */
enum class SoundStyle { CALM, BALANCED, INTERACTIVE }

/**
 * تفضيلات الصوت زي ما المستخدم ظبطها. كلها بتتحفظ في DataStore وبتفضل بعد إغلاق التطبيق.
 * الافتراضي: الأصوات شغالة، مستوى 70%، التنقل واللمس زي النمط المتوازن، ونغمة الافتتاح مقفولة.
 */
data class SoundPrefs(
    val enabled: Boolean = true,
    val volumePercent: Int = 70,
    val buttonSounds: Boolean = true,
    val achievementSounds: Boolean = true,
    val alertSounds: Boolean = true,
    val style: SoundStyle = SoundStyle.BALANCED,
    val openingTone: Boolean = false
)
