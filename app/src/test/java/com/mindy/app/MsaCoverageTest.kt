package com.mindy.app

import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.i18n.MsaDict
import com.mindy.app.ui.i18n.SameAsArabic
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.tools.QuickCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * تغطية الفصحى: كل نص بيعدي على tr()/trf() لازم يكون له مقابل فصحى،
 * إما تحويل في MsaDict أو تأكيد إنه أصلاً فصحى في SameAsArabic.
 */
class MsaCoverageTest {

    private val keyRegex = Regex("trf?\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")

    /** المفاتيح في الكود ممكن تكون فيها \uXXXX؛ لازم تتحوّل لطابعها الحقيقي قبل المقارنة. */
    private fun unescape(raw: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val n = raw[i + 1]) {
                    'u' -> {
                        val hex = raw.substring(i + 2, minOf(i + 6, raw.length))
                        sb.append(hex.toInt(16).toChar())
                        i += 6
                    }
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    else -> { sb.append(n); i += 2 }
                }
            } else {
                sb.append(c); i++
            }
        }
        return sb.toString()
    }

    private fun keys(): List<String> {
        val out = mutableListOf<String>()
        File("src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                keyRegex.findAll(file.readText()).forEach { m ->
                    val key = unescape(m.groupValues[1])
                    if (key.isNotBlank()) out.add(key)
                }
            }
        return out
    }

    @Test
    fun everyKeyHasMsaText() {
        val missing = sortedSetOf<String>()
        keys().distinct().forEach { key ->
            // النصوص اللي فيها متغيرات Kotlin اتحوّلت لقوالب %s، فأي مفتاح فيه $ يبقى خارج التغطية.
            if (key.contains("$")) return@forEach
            if (key !in MsaDict && key !in SameAsArabic) missing.add(key)
        }
        assertTrue("مفاتيح من غير فصحى (${missing.size}): $missing", missing.isEmpty())
    }

    @Test
    fun dictionaryIsBigEnoughToBeReal() {
        val total = keys().distinct().count { !it.contains("$") }
        assertTrue("عدد المفاتيح المتوقع أكبر من 500 لكنه $total", total > 500)
        val covered = keys().distinct().count { it in MsaDict || it in SameAsArabic }
        assertTrue("التغطية $covered من $total", covered >= total)
    }

    @Test
    fun everyMsaValueIsNonEmptyAndDifferent() {
        val bad = MsaDict.filter { (k, v) -> v.isBlank() || v == k }
        assertTrue("قيم فصحى فاضية أو مطابقة للمصري: ${bad.keys}", bad.isEmpty())
    }

    @Test
    fun msaValuesCarryNoEgyptianWords() {
        // حدود كلمات: «بالسهم» مش «لسه»، و«التاني» مش «تاني» كلمة مستقلة.
        val markers = listOf(
            "مش", "عشان", "بتاع", "لسه", "كده", "حاجة", "اللي", "دلوقتي", "بكرة",
            "امبارح", "مفيش", "هتفضل", "هيرجع", "بيتم", "بيتحسب", "اتعمل", "جوه",
            "أوي", "تاني", "بتتحدث", "شغّال", "ينفع"
        ).map { Regex("(?<![\\p{L}])" + Regex.escape(it) + "(?![\\p{L}])") }
        val bad = MsaDict.filter { (_, v) -> markers.any { it.containsMatchIn(v) } }
        assertTrue("صياغة فصحى فيها كلمات عامية: $bad", bad.isEmpty())
    }

    @Test
    fun languageSwitchRendersMsaAndKeepsParserWorking() {
        val today = LocalDate.of(2026, 12, 19)
        val commands = listOf(
            "صرفت 50 بنزين",
            "حضور امبارح",
            "اجازة النهاردة",
            "قبضت 3000 مرتب",
            "مهمة مراجعة التقرير"
        )

        Lang.apply("AR")
        assertEquals("مفيش بيانات للفترة السابقة", tr("مفيش بيانات للفترة السابقة"))
        val inArabic = commands.map { QuickCommands.parse(it, today) }

        Lang.apply("AR_MSA")
        assertEquals("لا توجد بيانات للفترة السابقة", tr("مفيش بيانات للفترة السابقة"))
        val inMsa = commands.map { QuickCommands.parse(it, today) }

        // اللغة بتغيّر النص الظاهر بس — المحلل بيفهم المصري في الوضعين.
        assertEquals(inArabic, inMsa)
        Lang.apply("AR")
    }
}
