package com.mindy.app.util

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import com.mindy.app.AppContainer
import com.mindy.app.MindyApp

fun AndroidViewModel.appContainer(): AppContainer =
    (getApplication<android.app.Application>() as MindyApp).container

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

suspend fun writeTextToUri(context: Context, uri: Uri, text: String) {
    val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("تعذر فتح الملف للكتابة")
    stream.use {
        it.write(text.toByteArray(Charsets.UTF_8))
        it.flush()
    }
}

fun humanFileSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    return when {
        kb < 1 -> "$bytes بايت"
        kb < 1024 -> String.format(java.util.Locale.US, "%.0f ك.ب", kb)
        kb < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f م.ب", kb / 1024)
        else -> String.format(java.util.Locale.US, "%.1f ج.ب", kb / (1024 * 1024))
    }
}
