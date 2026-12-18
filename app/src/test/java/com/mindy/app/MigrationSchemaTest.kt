package com.mindy.app

import android.database.sqlite.SQLiteDatabase
import com.mindy.app.data.db.WorkSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * فحص ترحيل قاعدة البيانات ٢ → ٣: الأعمدة التي ينشئها الترحيل لازم تطابق تعريف الكيانات
 * بالحرف، وإلا يفشل فتح قاعدة البيانات عند الترقية من نسخة قديمة ويموت التطبيق.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class MigrationSchemaTest {

    private fun columns(db: SQLiteDatabase, table: String): List<String> {
        val out = mutableListOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(1))
        }
        return out
    }

    @Test
    fun migratedWorkEntriesMatchTheEntity() {
        val file = File.createTempFile("mindy-migration", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(WorkSchema.CREATE_WORK_ENTRIES)
            db.execSQL(WorkSchema.CREATE_WORK_ENTRIES_INDEX)
            // نفس الأعمدة في WorkEntryEntity
            assertEquals(
                listOf("id", "epochDay", "checkInMinute", "checkOutMinute", "dayRate", "note", "createdAt", "isRest"),
                columns(db, "work_entries")
            )
            db.rawQuery("PRAGMA index_list(`work_entries`)", null).use { c ->
                var hasUnique = false
                while (c.moveToNext()) if (c.getInt(2) == 1) hasUnique = true
                assertTrue("لازم فهرس فريد على epochDay لمنع تكرار اليوم", hasUnique)
            }
        } finally {
            db.close()
            file.delete()
        }
    }

    @Test
    fun migratedWorkAdvancesMatchTheEntity() {
        val file = File.createTempFile("mindy-migration-adv", ".db").apply { delete() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(WorkSchema.CREATE_WORK_ADVANCES)
            // نفس الأعمدة في WorkAdvanceEntity — لا أعمدة زائدة
            assertEquals(listOf("id", "epochDay", "amount", "note", "createdAt"), columns(db, "work_advances"))
        } finally {
            db.close()
            file.delete()
        }
    }
}
