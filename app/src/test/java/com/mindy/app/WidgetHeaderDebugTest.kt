package com.mindy.app

import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.widget.MindyWidgetProvider
import com.mindy.app.widget.WidgetPrefs
import com.mindy.app.widget.WidgetSize
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetHeaderDebugTest {
    @Test
    fun printHeaderState() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val s = WidgetPrefs.load(context, 0)
        println("DEBUG showWordmark=${s.showWordmark} order='${s.elementOrder}'")
        val view = runBlocking {
            MindyWidgetProvider.buildViews(context, WidgetSize.MEDIUM, 0, 250, 110).apply(context, null)
        }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(220, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 500, 220)
        val wm = view.findViewById<TextView>(R.id.widget_wordmark)
        println("DEBUG wordmark text='${wm?.text}' vis=${wm?.visibility} w=${wm?.width} h=${wm?.height} x=${wm?.x} y=${wm?.y} color=${wm?.currentTextColor?.toString(16)} alpha=${wm?.alpha}")
        val date = view.findViewById<TextView>(R.id.widget_date)
        println("DEBUG date='${date?.text}' vis=${date?.visibility}")
        println("DEBUG stack children=${(view.findViewById<View>(R.id.widget_stack) as? android.view.ViewGroup)?.childCount}")
    }
}
