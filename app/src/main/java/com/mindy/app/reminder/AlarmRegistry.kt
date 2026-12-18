package com.mindy.app.reminder

import android.content.Context

/**
 * سجل صغير بيربط "هوية المنبّه" (زي task:12) برقم الطلب اللي اتحفظ بيه في AlarmManager.
 *
 * ليه؟ لأن AlarmManager مفيهوش طريقة تعرض كل المنبّهات المسجلة، فمن غير السجل ده
 * ما نقدرش نلغي منبّه قديم اتسجل لسجل اتشال أو اتغيّر بعد استعادة نسخة احتياطية.
 * كمان بيضمن إن رقم الطلب ما يتكررش بين هويتين مختلفتين: لو الرقم المفضّل محجوز
 * لهوية تانية، بندّي الهوية الجديدة رقم فاضي بدل ما تغطي على التانية.
 */
class AlarmRegistry(context: Context) {

    companion object {
        private const val PREFS = "mindy_alarm_registry"
        private const val KEY = "identities"
        /** بداية الأرقام اللي بتتوزع لما الرقم المفضّل يكون محجوز. */
        const val FIRST_ALLOCATABLE = 6_000_000
        private val LOCK = Any()
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun load(): MutableMap<String, Int> {
        val out = LinkedHashMap<String, Int>()
        val raw = prefs.getString(KEY, "").orEmpty()
        if (raw.isNotBlank()) {
            for (entry in raw.split(';')) {
                val cut = entry.lastIndexOf('=')
                if (cut <= 0) continue
                val code = entry.substring(cut + 1).toIntOrNull() ?: continue
                out[entry.substring(0, cut)] = code
            }
        }
        return out
    }

    private fun save(map: Map<String, Int>) {
        val text = map.entries.joinToString(";") { "${it.key}=${it.value}" }
        prefs.edit().putString(KEY, text).apply()
    }

    /** رقم الطلب الثابت للهوية دي، مع توزيع رقم فاضي لو المفضّل محجوز لهوية تانية. */
    fun codeFor(identity: String, preferred: Int): Int = synchronized(LOCK) {
        val map = load()
        map[identity]?.let { return it }
        val used = map.values.toSet()
        val code = if (preferred in used) allocate(used) else preferred
        map[identity] = code
        save(map)
        code
    }

    private fun allocate(used: Set<Int>): Int {
        var candidate = FIRST_ALLOCATABLE
        while (candidate in used && candidate < Int.MAX_VALUE - 1) candidate++
        return candidate
    }

    fun codeOf(identity: String): Int? = synchronized(LOCK) { load()[identity] }

    fun identities(): Set<String> = synchronized(LOCK) { load().keys.toSet() }

    fun forget(identity: String) = synchronized(LOCK) {
        val map = load()
        if (map.remove(identity) != null) save(map)
    }

    fun forgetCode(code: Int) = synchronized(LOCK) {
        val map = load()
        val matches = map.filterValues { it == code }.keys
        if (matches.isNotEmpty()) {
            matches.forEach { map.remove(it) }
            save(map)
        }
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
    }
}
