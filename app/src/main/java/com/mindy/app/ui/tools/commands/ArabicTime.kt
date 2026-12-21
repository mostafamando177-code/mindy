package com.mindy.app.ui.tools.commands

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * ما اتقال عن التاريخ والوقت في الأمر.
 * [explicit] معناها إن فيه كلام وقت اتقال، و[ambiguous] معناها إن الكلام ده مش كفاية.
 */
data class WhenSpec(
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val explicit: Boolean = false,
    val ambiguous: Boolean = false,
    val note: String = ""
) {
    val hasDate: Boolean get() = date != null
    val hasTime: Boolean get() = time != null
}

/**
 * محلل التاريخ والوقت العربي والمصري — وحدة مستقلة، ملهاش علاقة بأي أمر.
 *
 * بيفهم: النهاردة، امبارح، بكرة، بعد بكرة، الأسبوع الجاي، الشهر الجاي، أول/آخر الشهر،
 * أسماء الأيام (بما فيها «الجمعة الجاية»)، بعد ٣ أيام، بعد ساعتين، الساعة ٥، ٥ العصر،
 * والتواريخ الصريحة 12/12 و2026-12-12. بيرجع كمان أي كلمات استهلكها عشان تتنزع من العنوان.
 */
object ArabicTime {

    data class Parsed(val moment: WhenSpec, val consumed: Set<Int>)

    private val todayWords = setOf("النهارده", "النهاردة", "اليوم", "today")
    private val yesterdayWords = setOf("امبارح", "امبارحه", "امس", "yesterday")
    private val tomorrowWords = setOf("بكره", "بكرة", "غدا", "غداً", "tomorrow")

    private val periodHours = mapOf(
        "الصبح" to 8, "صباحا" to 9, "الظهر" to 12, "العصر" to 15, "المغرب" to 18,
        "العشا" to 20, "بالليل" to 21, "الليل" to 21, "مساء" to 20, "مساءا" to 20,
        "الفجر" to 4
    )

    private val unitWords = setOf(
        "يوم", "ايام", "يومين", "اسبوع", "اسابيع", "شهر", "شهور", "سنه", "سنين"
    )

    private val nextWords = setOf("الجاي", "القادم", "الجديد", "الجي")

    /** الكلمة ممكن تكون معرّفة بـ«ال»، فبنطابق الشكل الخام والمجرّد. */
    private fun inSet(token: String, set: Set<String>): Boolean {
        if (token in set) return true
        val stem = ArNormalizer.stem(token)
        if (stem in set) return true
        return ("ال" + stem) in set
    }

    private fun weekdayOf(token: String): DayOfWeek? {
        CommandVocabulary.weekdayWords[token]?.let { return it }
        val stem = ArNormalizer.stem(token)
        CommandVocabulary.weekdayWords[stem]?.let { return it }
        return CommandVocabulary.weekdayWords["ال" + stem]
    }

    fun parse(words: List<String>, today: LocalDate, now: LocalTime = LocalTime.now()): Parsed {
        if (words.isEmpty()) return Parsed(WhenSpec(), emptySet())
        var date: LocalDate? = null
        var time: LocalTime? = null
        var explicit = false
        val consumed = mutableSetOf<Int>()
        var i = 0
        while (i < words.size) {
            val w = ArNormalizer.stem(words[i])
            val rawNext = words.getOrNull(i + 1)
            val next = rawNext?.let { ArNormalizer.stem(it) }

            val directDate = explicitDate(words[i])
            if (directDate != null) {
                date = directDate
                explicit = true
                consumed.add(i)
                i++
                continue
            }

            if (inSet(w, todayWords)) {
                date = today; explicit = true; consumed.add(i); i++; continue
            }
            if (inSet(w, yesterdayWords)) {
                date = today.minusDays(1); explicit = true; consumed.add(i); i++; continue
            }
            if (inSet(w, tomorrowWords)) {
                date = today.plusDays(1); explicit = true; consumed.add(i); i++; continue
            }
            if (w == "بعد" && next != null && inSet(next, tomorrowWords)) {
                date = today.plusDays(2); explicit = true
                consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if (w == "بعد" && next != null && inSet(next, setOf("ساعه", "ساعتين", "ساعات", "دقيقه", "دقايق", "نص"))) {
                val delta = durationAfter(next, words.getOrNull(i + 2))
                if (delta != null) {
                    time = LocalTime.from(now.plusMinutes(delta))
                    explicit = true
                    consumed.add(i); consumed.add(i + 1)
                    var k = i + 2
                    if (numberValue(words.getOrNull(k)) != null) { consumed.add(k); k++ }
                    i = k
                    continue
                }
            }
            if (w == "بعد" && next != null) {
                var numberIndex = i + 1
                var count = numberValue(words.getOrNull(numberIndex))
                var unitIndex = numberIndex + 1
                if (count == null) {
                    count = 1
                    unitIndex = i + 1
                }
                val unit = words.getOrNull(unitIndex)?.let { ArNormalizer.stem(it) }
                if (unit != null && inSet(unit, unitWords)) {
                    val span: Long? = when {
                        unit.startsWith("يومين") -> 2L
                        unit.startsWith("اسبوعين") -> 14L
                        unit.startsWith("شهرين") -> 60L
                        unit.startsWith("يوم") || unit.startsWith("ايام") -> count.toLong()
                        unit.startsWith("اسبوع") || unit.startsWith("اسابيع") -> count * 7L
                        unit.startsWith("شهر") || unit.startsWith("شهور") -> count * 30L
                        unit.startsWith("سنه") || unit.startsWith("سنين") -> count * 365L
                        else -> null
                    }
                    if (span != null) {
                        date = today.plusDays(span)
                        explicit = true
                        for (k in i..unitIndex) consumed.add(k)
                        i = unitIndex + 1
                        continue
                    }
                }
            }
            if ((w == "الاسبوع" || w == "اسبوع") && next != null && inSet(next, nextWords)) {
                date = today.plusDays(7); explicit = true
                consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if ((w == "الشهر" || w == "شهر") && next != null && inSet(next, nextWords)) {
                date = today.plusMonths(1); explicit = true
                consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if (w == "اول" && (next == "الشهر" || next == "شهر")) {
                date = today.withDayOfMonth(1); explicit = true
                consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if (w == "اخر" && (next == "الشهر" || next == "شهر")) {
                date = today.with(TemporalAdjusters.lastDayOfMonth()); explicit = true
                consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if (w == "يوم" && next != null && weekdayOf(next) != null) {
                date = nextWeekday(today, weekdayOf(next)!!)
                explicit = true; consumed.add(i); consumed.add(i + 1); i += 2; continue
            }
            if (weekdayOf(w) != null) {
                val upcoming = nextWeekday(today, weekdayOf(w)!!)
                date = if (next != null && inSet(next, nextWords)) {
                    consumed.add(i + 1); i += 2; upcoming.plusWeeks(1)
                } else {
                    i++; upcoming
                }
                explicit = true
                continue
            }
            if (w == "الساعه" || (w == "ساعه" && numberValue(rawNext) != null)) {
                val hourValue = numberValue(rawNext)
                if (hourValue != null && hourValue in 0..23) {
                    var hour = hourValue
                    consumed.add(i); consumed.add(i + 1)
                    var k = i + 2
                    val period = words.getOrNull(k)?.let { ArNormalizer.stem(it) }
                    if (period != null && periodHours.containsKey(period)) {
                        hour = adjustHour(hour, periodHours.getValue(period))
                        consumed.add(k); k++
                    } else if (hour in 1..7) {
                        hour += 12
                    }
                    time = LocalTime.of(hour % 24, 0)
                    explicit = true
                    i = k
                    continue
                }
            }
            i++
        }
        val ambiguous = explicit && date == null && time == null
        return Parsed(
            WhenSpec(date = date, time = time, explicit = explicit, ambiguous = ambiguous,
                note = if (ambiguous) "الكلام عن الوقت مش واضح." else ""),
            consumed
        )
    }

    private fun adjustHour(hour: Int, periodHour: Int): Int {
        val isPm = periodHour >= 12
        val base = if (hour == 12) 0 else hour
        return if (isPm) base + 12 else base
    }

    private fun durationAfter(unit: String, countRaw: String?): Long? = when (unit) {
        "ساعتين" -> 120L
        "نص" -> 30L
        "دقيقه", "دقايق" -> (numberValue(countRaw) ?: 1) * 1L
        else -> (numberValue(countRaw) ?: 1) * 60L
    }

    fun numberValue(token: String?): Int? {
        if (token == null) return null
        val normalized = ArNormalizer.normalize(token)
        val digits = ArNormalizer.digitsOnly(normalized)
        if (digits.isNotEmpty()) return digits.toIntOrNull()
        return CommandVocabulary.numberWords[ArNormalizer.stem(normalized)]
    }

    private fun explicitDate(token: String): LocalDate? {
        val t = ArNormalizer.normalize(token)
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$").find(t)?.let { m ->
            return runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()
        }
        Regex("^(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?$").find(t)?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            var year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt() ?: LocalDate.now().year
            if (year < 100) year += 2000
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()
        }
        return null
    }

    /** أقرب يوم بالاسم، والنهاردة نفسه لو اليوم هو هو. */
    fun nextWeekday(today: LocalDate, day: DayOfWeek): LocalDate {
        val diff = (day.value - today.dayOfWeek.value + 7) % 7
        return today.plusDays(diff.toLong())
    }
}
