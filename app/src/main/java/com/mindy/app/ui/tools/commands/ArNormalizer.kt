package com.mindy.app.ui.tools.commands

/**
 * تطبيع النص العربي قبل أي مطابقة.
 *
 * كل المطابقة بتحصل على نص مطبَّع (بدون تشكيل، أ/إ/آ → ا، ة → ه، ى → ي، أرقام عربية → إنجليزية)
 * عشان «حضرت» و«حَضَرْتُ» و«حضرت» كلهم يبقوا نفس الكلمة. النص الأصلي بيتحفظ زي ما هو
 * للعرض والتسجيل، فالتطبيع للمطابقة بس.
 */
object ArNormalizer {

    private val TASHKEEL = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        var s = TASHKEEL.replace(input.trim(), "")
        val sb = StringBuilder(s.length)
        for (c in s) {
            val mapped = when (c) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى', 'ئ' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                in '٠'..'٩' -> ('0' + (c - '٠'))
                in '۰'..'۹' -> ('0' + (c - '۰'))
                '٫', '،' -> ' '
                else -> c
            }
            sb.append(mapped)
        }
        s = sb.toString().lowercase()
        // علامات الترقيم بتبقى فواصل. النقطة العشرية بين رقمين بتفضل.
        s = Regex("(?<!\\d)[.,:;!?؟؛\\u060C\\u061B]").replace(s, " ")
        return s.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    fun words(input: String): List<String> =
        normalize(input).split(' ').filter { it.isNotEmpty() }

    /**
     * بدائل الكلمة للمطابقة: زي ما هي، وبدون «ال»، وبدون واو/فاء/باء العطف،
     * وبدون «وال» — عشان «وصرفت» و«المهمة» و«وبالمصروف» كلهم يوصلوا لجذرهم.
     */
    fun variants(token: String): List<String> {
        val out = LinkedHashSet<String>()
        out.add(token)
        var s = token
        for (prefix in listOf("وال", "بال", "فال", "كال")) {
            if (s.startsWith(prefix) && s.length > prefix.length) {
                s = s.substring(prefix.length)
                out.add(s)
                break
            }
        }
        if (s.length > 2 && s.startsWith("ال")) {
            s = s.substring(2)
            out.add(s)
        }
        if (s.length > 2 && (s.startsWith("و") || s.startsWith("ف"))) {
            s = s.substring(1)
            out.add(s)
            if (s.length > 2 && s.startsWith("ال")) {
                s = s.substring(2)
                out.add(s)
            }
        }
        return out.toList()
    }

    /** أقرب شكل مطبَّع لكلمة واحدة، مع إزالة «ال» التعريف. */
    fun stem(token: String): String = variants(token).last()

    fun digitsOnly(token: String): String = token.filter { it.isDigit() || it == '.' }
}
