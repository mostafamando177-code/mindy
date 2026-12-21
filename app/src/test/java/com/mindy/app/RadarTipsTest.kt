package com.mindy.app

import com.mindy.app.ui.radar.AreaScore
import com.mindy.app.ui.radar.RadarArea
import com.mindy.app.ui.radar.RadarResult
import com.mindy.app.ui.radar.radarTips
import com.mindy.app.ui.radar.routeForRadarArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * قواعد كارت النصائح: أقل المجالات الأول، بعدها اللي ملهاش بيانات، بعدها سطر عام
 * لو المؤشر أقل من 50، وفي الآخر تشجيع على أعلى مجال — بحد أقصى 4 ومن غير تكرار مجال.
 */
class RadarTipsTest {

    private fun area(id: String, score: Int, hasData: Boolean = true): AreaScore {
        val radarArea = RadarArea.byId(id)!!
        return AreaScore(area = radarArea, score = score, hasData = hasData, facts = emptyList(), advice = "")
    }

    private fun result(areas: List<AreaScore>, overall: Int?): RadarResult {
        val scored = areas.filter { it.hasData }
        return RadarResult(
            areas = areas,
            overall = overall,
            best = scored.maxByOrNull { it.score },
            weakest = scored.minByOrNull { it.score },
            suggestion = ""
        )
    }

    @Test
    fun lowestAreaComesFirstWithItsOwnTip() {
        val tips = radarTips(
            result(
                listOf(
                    area("work", 100),
                    area("money", 26),
                    area("goals", 30)
                ),
                overall = 52
            )
        )
        assertEquals("أقل مجال لازم ييجي الأول", "سجّل كل مصروف النهاردة، وشوف أكبر بند وقلّله.", tips.first().text)
        assertEquals("money", tips.first().areaId)
        assertTrue("مجال تاني ضعيف بياخد نصيحته كمان", tips.any { it.areaId == "goals" })
    }

    @Test
    fun missingAreasAskForDataAndNeverExceedFourTips() {
        val tips = radarTips(
            result(
                listOf(
                    area("work", 100),
                    area("money", 20),
                    area("goals", 0, hasData = false),
                    area("habits", 0, hasData = false),
                    area("learning", 0, hasData = false),
                    area("time", 0, hasData = false)
                ),
                overall = 30
            )
        )
        assertTrue("الحد الأقصى 4 نصائح", tips.size <= 4)
        assertEquals("مفيش مجال متكرر", tips.mapNotNull { it.areaId }.distinct().size, tips.mapNotNull { it.areaId }.size)
        assertTrue("المؤشر الأقل من 50 بيطلع سطر عام", tips.any { it.text.contains("المؤشر العام") } || tips.size == 4)
    }

    @Test
    fun bestAreaGetsEncouragementWhenThereIsRoom() {
        val tips = radarTips(
            result(
                listOf(
                    area("work", 100),
                    area("money", 80),
                    area("habits", 70)
                ),
                overall = 83
            )
        )
        assertTrue("لازم يكون فيه تشجيع على أعلى مجال", tips.any { it.text.contains("كمّل بنفس الروتين") })
        assertFalse("مفيش سطر عام لما المؤشر فوق 50", tips.any { it.text.contains("المؤشر العام") })
    }

    @Test
    fun everyAreaOpensItsOwnSection() {
        assertEquals("tasks", routeForRadarArea("work"))
        assertEquals("finance", routeForRadarArea("money"))
        assertEquals("goals", routeForRadarArea("goals"))
        assertEquals("habits", routeForRadarArea("habits"))
        assertEquals("time", routeForRadarArea("learning"))
        assertEquals("time", routeForRadarArea("time"))
    }
}
