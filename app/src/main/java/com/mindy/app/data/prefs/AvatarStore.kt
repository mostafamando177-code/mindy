package com.mindy.app.data.prefs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * صورة الملف الشخصي: نسخة محلية واحدة داخل مجلد التطبيق.
 *
 * الصورة مش بتتسجل في قاعدة البيانات ولا في ملف النسخة الاحتياطية — بتتحفظ كملف
 * في مساحة التطبيق، ومسارها في تفضيلات منفصلة. لو المستخدم مسحها بنرجع للحرف الأول.
 * مفيش أي صلاحية صور مطلوبة: الاختيار بيمر على منتقي النظام اللي بيدّي التطبيق صورة واحدة.
 */
class AvatarStore(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _path = MutableStateFlow(existingPath())
    val path: StateFlow<String?> = _path

    private fun file(): File = File(context.filesDir, FILE_NAME)

    private fun existingPath(): String? {
        val stored = prefs.getString(KEY_PATH, null) ?: return null
        return if (File(stored).exists()) stored else null
    }

    /** يقرأ الصورة من المعرض، بيقصّها مربع من النص، ويصغّرها ويحفظها محليًا. */
    suspend fun saveFromUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false

            val sample = sampleSize(bounds.outWidth, bounds.outHeight, TARGET)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching false

            val side = minOf(decoded.width, decoded.height)
            val square = Bitmap.createBitmap(
                decoded,
                (decoded.width - side) / 2,
                (decoded.height - side) / 2,
                side,
                side
            )
            val scaled = Bitmap.createScaledBitmap(square, TARGET, TARGET, true)
            FileOutputStream(file()).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (square !== decoded) square.recycle()
            if (scaled !== square) scaled.recycle()
            decoded.recycle()
            prefs.edit().putString(KEY_PATH, file().absolutePath).apply()
            _path.value = file().absolutePath
            true
        }.getOrDefault(false)
    }

    /** الرجوع للحرف الأول. */
    fun clear() {
        runCatching { file().delete() }
        prefs.edit().remove(KEY_PATH).apply()
        _path.value = null
    }

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= target && h / 2 >= target) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    companion object {
        private const val PREFS = "mindy_avatar"
        private const val KEY_PATH = "path"
        private const val FILE_NAME = "profile-avatar.jpg"
        private const val TARGET = 512
    }
}
