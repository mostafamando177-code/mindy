package com.mindy.app.ui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.i18n.tr

/**
 * شاشة «MINDY COMMANDS»: نفس مركز الأوامر اللي في الإعدادات، مفتوح على مساحته.
 * مفيش نسخة تانية من المحرك — نفس المكوّن ونفس الحالة.
 */
@Composable
fun CommandsScreen(
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit = {}
) {
    MindyScaffold(
        title = tr("MINDY COMMANDS"),
        subtitle = tr("اكتب أمرك بالعربي، وشوف اللي هيتسجّل قبل التأكيد"),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            QuickCommandsSection(onOpenRoute = onOpenRoute)
        }
    }
}
