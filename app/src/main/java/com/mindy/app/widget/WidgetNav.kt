package com.mindy.app.widget

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * جسر بسيط بين الودجت والتطبيق: الودجت بيحط اسم القسم اللي المستخدم داس عليه،
 * وشاشة التنقل بتقراه وتفتحه وبعدها بتفضّيه. مفيش أي حالة مخزنة على القرص.
 */
object WidgetNav {
    const val EXTRA_ROUTE = "mindy_route"
    val route = MutableStateFlow<String?>(null)

    fun offer(routeName: String?) {
        if (!routeName.isNullOrBlank()) route.value = routeName
    }

    fun consume(): String? = route.value?.also { route.value = null }
}
