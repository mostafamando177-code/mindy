package com.mindy.app.tools

data class UnitDef(val label: String, val factor: Double)

data class UnitCategory(val name: String, val units: List<UnitDef>)

object UnitConverter {

    val categories: List<UnitCategory> = listOf(
        UnitCategory(
            "الطول",
            listOf(
                UnitDef("مليمتر", 0.001),
                UnitDef("سنتيمتر", 0.01),
                UnitDef("متر", 1.0),
                UnitDef("كيلومتر", 1000.0),
                UnitDef("بوصة", 0.0254),
                UnitDef("قدم", 0.3048),
                UnitDef("ميل", 1609.344)
            )
        ),
        UnitCategory(
            "الوزن",
            listOf(
                UnitDef("جرام", 0.001),
                UnitDef("كيلوجرام", 1.0),
                UnitDef("طن", 1000.0),
                UnitDef("أونصة", 0.0283495),
                UnitDef("رطل", 0.453592)
            )
        ),
        UnitCategory(
            "الحجم",
            listOf(
                UnitDef("ملليلتر", 0.001),
                UnitDef("لتر", 1.0),
                UnitDef("متر مكعب", 1000.0),
                UnitDef("جالون", 3.78541)
            )
        ),
        UnitCategory(
            "المساحة",
            listOf(
                UnitDef("متر مربع", 1.0),
                UnitDef("كيلومتر مربع", 1_000_000.0),
                UnitDef("هكتار", 10_000.0),
                UnitDef("فدان", 4200.83),
                UnitDef("قدم مربع", 0.092903)
            )
        ),
        UnitCategory(
            "السرعة",
            listOf(
                UnitDef("متر/ثانية", 1.0),
                UnitDef("كم/ساعة", 0.277778),
                UnitDef("ميل/ساعة", 0.44704),
                UnitDef("عقدة", 0.514444)
            )
        ),
        UnitCategory(
            "البيانات",
            listOf(
                UnitDef("بايت", 1.0),
                UnitDef("كيلوبايت", 1024.0),
                UnitDef("ميجابايت", 1048576.0),
                UnitDef("جيجابايت", 1073741824.0),
                UnitDef("تيرابايت", 1099511627776.0)
            )
        ),
        UnitCategory(
            "الوقت",
            listOf(
                UnitDef("ثانية", 1.0),
                UnitDef("دقيقة", 60.0),
                UnitDef("ساعة", 3600.0),
                UnitDef("يوم", 86400.0),
                UnitDef("أسبوع", 604800.0)
            )
        ),
        UnitCategory(
            "الحرارة",
            listOf(
                UnitDef("سيلزيوس", 1.0),
                UnitDef("فهرنهايت", 1.0),
                UnitDef("كلفن", 1.0)
            )
        )
    )

    fun convert(category: String, value: Double, from: String, to: String): Double? {
        if (category == "الحرارة") return convertTemperature(value, from, to)
        val cat = categories.firstOrNull { it.name == category } ?: return null
        val fromUnit = cat.units.firstOrNull { it.label == from } ?: return null
        val toUnit = cat.units.firstOrNull { it.label == to } ?: return null
        if (toUnit.factor == 0.0) return null
        return value * fromUnit.factor / toUnit.factor
    }

    private fun convertTemperature(value: Double, from: String, to: String): Double? {
        val celsius = when (from) {
            "سيلزيوس" -> value
            "فهرنهايت" -> (value - 32.0) * 5.0 / 9.0
            "كلفن" -> value - 273.15
            else -> return null
        }
        return when (to) {
            "سيلزيوس" -> celsius
            "فهرنهايت" -> celsius * 9.0 / 5.0 + 32.0
            "كلفن" -> celsius + 273.15
            else -> null
        }
    }
}
