package com.mindy.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.mindy.app.R

/**
 * شاشة الافتتاح: المفهوم المعتمد من المستخدم كصورة واحدة كاملة (الخلفية واللمعة الذهبية،
 * اللوجو والاسم، القائمة، الرسمة، وحقوق الملكية) — مفيش أي عنصر مرسوم فوقها،
 * فالصورة هي الشاشة بالظبط زي ما اعتمدها.
 */
@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("splash"),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.splash_concept),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .testTag("splash_art")
        )
    }
}
