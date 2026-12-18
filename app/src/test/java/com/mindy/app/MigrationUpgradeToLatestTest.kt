package com.mindy.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskChecklistEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.util.TaskRepeat
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * فتح Room الحقيقي على قاعدة إصدار ٤ (وبعدها على إصدار ٥) والوصول للإصدار ٦:
 * الترحيلين ٤→٥→٦ بيشتغلوا سوا، والمهام القديمة بتفضل بقيمها وتُقرأ كأنها غير متكررة.
 * لو الترحيل ٥→٦ ما طابقش تعريفات الكيانات، Room بيرمي
 * IllegalStateException ("Migration didn't properly handle ...") والاختبار بيفشل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MigrationUpgradeToLatestTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var dbFile: File
    private var db: MindyDatabase? = null

    @Before
    fun setUp() {
        dbFile = context.getDatabasePath("mindy-v6-test.db").apply { parentFile?.mkdirs() }
        if (dbFile.exists()) dbFile.delete()
    }

    @After
    fun tearDown() {
        db?.close()
        if (dbFile.exists()) dbFile.delete()
    }

    private fun schema(version: Int): JSONObject {
        val stream = javaClass.classLoader!!.getResourceAsStream(
            "com.mindy.app.data.db.MindyDatabase/$version.json"
        ) ?: error("ملف المخطط $version.json مش موجود على مسار الاختبارات")
        return JSONObject(stream.bufferedReader().readText()).getJSONObject("database")
    }

    /** قاعدة إصدار [version] زي ما Room نفسه بينشئها: كل الجداول والفهارس وبصمة الإصدار. */
    private fun createDatabaseAtVersion(version: Int, populate: Boolean) {
        val database = schema(version)
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            val entities = database.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            database.optJSONArray("setupQueries")?.let { setup ->
                for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
            }
            if (populate) {
                sqlite.execSQL(
                    "INSERT INTO `tasks` (`title`,`description`,`dueAt`,`priority`,`category`,`isCompleted`,`createdAt`,`updatedAt`) " +
                        "VALUES ('مهمة قديمة','وصف',9000,2,'عام',0,1000,1000)"
                )
                sqlite.execSQL(
                    "INSERT INTO `tasks` (`title`,`description`,`dueAt`,`priority`,`category`,`isCompleted`,`completedAt`,`createdAt`,`updatedAt`) " +
                        "VALUES ('مهمة مكتملة قديمة','',8000,1,'عام',1,8500,1000,1000)"
                )
                // جلسة تركيز قديمة: موجودة قبل عمود ربط المهمة
                sqlite.execSQL(
                    "INSERT INTO `focus_sessions` (`type`,`label`,`startedAt`,`endedAt`,`plannedSeconds`,`actualSeconds`,`isCompleted`) " +
                        "VALUES ('FOCUS','جلسة قديمة',1000,2500,1500,1500,1)"
                )
            }
            sqlite.version = version
        } finally {
            sqlite.close()
        }
    }

    private fun openRoom(): MindyDatabase =
        Room.databaseBuilder(context, MindyDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*MindyDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

    private fun openAtVersion(version: Int): MindyDatabase {
        createDatabaseAtVersion(version, populate = true)
        val opened = openRoom()
        db = opened
        opened.openHelper.writableDatabase
        return opened
    }

    @Test
    fun v4DatabaseOpensAtV6AndOldTasksKeepTheirValues() = runBlocking {
        val opened = openAtVersion(4)

        assertEquals("الإصدار بعد الترقية", MindyDatabase.VERSION, opened.openHelper.readableDatabase.version)
        assertEquals(MindyDatabase.VERSION, opened.openHelper.readableDatabase.version)

        val tasks = opened.taskDao().all().sortedBy { it.id }
        assertEquals(2, tasks.size)

        val old = tasks.first { it.title == "مهمة قديمة" }
        assertEquals(2, old.priority)
        assertEquals(9000L, old.dueAt)
        assertEquals("المهمة القديمة بلا تكرار", TaskRepeat.NONE, old.repeatRule)
        assertEquals(1, old.repeatEvery)
        assertEquals(0L, old.repeatAnchor)
        assertEquals("مفيش سلسلة للمهمة القديمة", 0L, old.seriesId)
        assertEquals(0, old.occurrenceIndex)
        assertNull(old.eventId)
        assertNull(old.parentTaskId)
        assertNull(old.projectId)

        val completed = tasks.first { it.title == "مهمة مكتملة قديمة" }
        assertTrue(completed.isCompleted)
        assertEquals(8500L, completed.completedAt)
        assertEquals(TaskRepeat.NONE, completed.repeatRule)
    }

    @Test
    fun v5DatabaseOpensAtV6WithTheSameTaskValues() = runBlocking {
        val opened = openAtVersion(5)

        assertEquals(MindyDatabase.VERSION, opened.openHelper.readableDatabase.version)
        val tasks = opened.taskDao().all()
        assertEquals(2, tasks.size)
        assertTrue(tasks.all { it.repeatRule == TaskRepeat.NONE && it.repeatEvery == 1 && it.repeatAnchor == 0L })
    }

    @Test
    fun repeatingTaskAndItsChecklistWorkThroughTheDaosAfterMigration() = runBlocking {
        val opened = openAtVersion(4)

        val id = opened.taskDao().insert(
            TaskEntity(
                title = "فاتورة النت",
                dueAt = 9000L,
                repeatRule = TaskRepeat.MONTHLY,
                repeatEvery = 1,
                repeatAnchor = 1L
            )
        )
        val saved = opened.taskDao().byId(id)
        assertNotNull(saved)
        assertEquals(TaskRepeat.MONTHLY, saved!!.repeatRule)
        assertEquals(1L, saved.repeatAnchor)

        val first = opened.taskChecklistDao().insert(TaskChecklistEntity(taskId = id, text = "راجع المبلغ", position = 0))
        opened.taskChecklistDao().insert(TaskChecklistEntity(taskId = id, text = "حوّل التحويل", position = 1))
        assertEquals(2, opened.taskChecklistDao().forTask(id).size)

        opened.taskChecklistDao().update(opened.taskChecklistDao().forTask(id).first { it.id == first }.copy(isDone = true))
        assertEquals(1, opened.taskChecklistDao().forTask(id).count { it.isDone })

        // حذف المهمة بيشيل بنودها (الحذف بيحصل من الـ ViewModel بنفس الترتيب)
        opened.taskChecklistDao().deleteForTask(id)
        opened.taskDao().delete(saved)
        assertEquals(0, opened.taskChecklistDao().forTask(id).size)
    }

    @Test
    fun goalsTableWorksAfterMigrationAndOldRecordsAreUntouched() = runBlocking {
        val opened = openAtVersion(4)

        val id = opened.goalDao().insert(
            GoalEntity(
                title = "٥ مهام في الأسبوع",
                period = GoalSchema.PERIOD_WEEKLY,
                metric = GoalSchema.METRIC_TASKS,
                target = 5
            )
        )
        val saved = opened.goalDao().all().first { it.id == id }
        assertEquals("٥ مهام في الأسبوع", saved.title)
        assertEquals(GoalSchema.PERIOD_WEEKLY, saved.period)
        assertEquals(5, saved.target)
        assertEquals(0, saved.manualValue)
        assertEquals(0, opened.goalDao().all().count { it.isArchived })

        opened.goalDao().update(saved.copy(manualValue = 2, isArchived = true))
        val updated = opened.goalDao().all().first { it.id == id }
        assertEquals(2, updated.manualValue)
        assertTrue(updated.isArchived)

        // المهام القديمة ما اتلمستش بسبب ترحيل الأهداف
        assertEquals(2, opened.taskDao().all().size)
    }

    @Test
    fun focusSessionCanNameItsTaskAfterMigrationAndOldSessionsStayUnlinked() = runBlocking {
        val opened = openAtVersion(4)

        val oldSessions = opened.focusDao().all()
        assertTrue("الجلسات القديمة بتفضل موجودة", oldSessions.isNotEmpty())
        assertTrue("الجلسات القديمة بلا مهمة", oldSessions.all { it.taskId == null })

        val id = opened.focusDao().insert(
            com.mindy.app.data.db.FocusSessionEntity(
                type = "COUNTDOWN",
                label = "مراجعة",
                startedAt = 1000L,
                endedAt = 2000L,
                plannedSeconds = 1500,
                actualSeconds = 1500,
                isCompleted = true,
                taskId = 42L
            )
        )
        val saved = opened.focusDao().all().first { it.id == id }
        assertEquals(42L, saved.taskId)
        assertEquals("مراجعة", saved.label)
    }
}
