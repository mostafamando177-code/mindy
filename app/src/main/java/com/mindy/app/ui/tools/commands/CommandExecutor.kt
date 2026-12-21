package com.mindy.app.ui.tools.commands

import com.mindy.app.AppContainer
import com.mindy.app.ui.i18n.tr
import kotlinx.coroutines.flow.first
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkEntryEntity
import java.time.LocalDate

/**
 * تنفيذ الأوامر على وظائف التطبيق الموجودة نفسها.
 *
 * مفيش منطق عمل جديد هنا: كل عملية بتنادي المستودع أو الداود اللي الشاشات بتستخدمه،
 * فالنتيجة نفس النتيجة لو المستخدم عملها بإيده. ولأن كل عملية بترجع نصاً،
 * اللي بيتعرض في المعاينة هو نفسه اللي بيتسجل.
 */
class CommandExecutor(private val c: AppContainer) {

    suspend fun run(action: CommandAction, today: LocalDate): String = when (action) {
        is CommandAction.SaveWork -> {
            val existing = c.workRepo.byDay(action.date.toEpochDay())
            val rate = existing?.dayRate ?: c.settings.settings.first().workDailyRate
            c.workRepo.save(
                WorkEntryEntity(
                    epochDay = action.date.toEpochDay(),
                    dayRate = rate,
                    note = action.note,
                    isRest = action.kind == CommandIntent.REST.name,
                    isAbsent = action.kind == CommandIntent.ABSENCE.name
                )
            )
            "تم تسجيل " + CommandEngine.dayText(action.date, today)
        }
        is CommandAction.DeleteWork -> {
            val entry = c.workRepo.byDay(action.date.toEpochDay())
            if (entry == null) tr("مفيش سجل في اليوم ده.") else {
                c.workRepo.delete(entry.id)
                "تم حذف سجل " + CommandEngine.dayText(action.date, today)
            }
        }
        is CommandAction.AddTask -> {
            val now = System.currentTimeMillis()
            c.taskRepo.save(
                TaskEntity(
                    title = action.title,
                    dueAt = action.dueAt,
                    priority = action.priority,
                    createdAt = now,
                    updatedAt = now
                )
            )
            "تمت إضافة مهمة: " + action.title
        }
        is CommandAction.CompleteTask -> {
            val task = c.taskRepo.byId(action.id)
            if (task == null) tr("المهمة مش موجودة.") else {
                c.taskRepo.setCompleted(task, true)
                "تم إتمام: " + task.title
            }
        }
        is CommandAction.DeleteTask -> {
            val task = c.taskRepo.byId(action.id)
            if (task == null) tr("المهمة مش موجودة.") else {
                c.taskRepo.delete(task)
                "تم حذف مهمة: " + task.title
            }
        }
        is CommandAction.RenameTask -> {
            val task = c.taskRepo.byId(action.id)
            if (task == null) tr("المهمة مش موجودة.") else {
                c.taskRepo.save(task.copy(title = action.title))
                "تم تعديل المهمة إلى: " + action.title
            }
        }
        is CommandAction.RescheduleTask -> {
            val task = c.taskRepo.byId(action.id)
            if (task == null) tr("المهمة مش موجودة.") else {
                c.taskRepo.save(task.copy(dueAt = action.dueAt))
                "تم تحديد موعد: " + task.title
            }
        }
        is CommandAction.SetPriority -> {
            val task = c.taskRepo.byId(action.id)
            if (task == null) tr("المهمة مش موجودة.") else {
                c.taskRepo.save(task.copy(priority = action.priority))
                "تم تحديد أولوية: " + task.title
            }
        }
        is CommandAction.AddNote -> {
            val now = System.currentTimeMillis()
            c.noteRepo.save(
                NoteEntity(title = action.text.take(40), content = action.text, createdAt = now, updatedAt = now)
            )
            "تمت إضافة ملاحظة."
        }
        is CommandAction.EditNote -> {
            val note = c.noteRepo.byId(action.id)
            if (note == null) tr("الملاحظة مش موجودة.") else {
                c.noteRepo.save(note.copy(content = action.text, title = action.text.take(40), updatedAt = System.currentTimeMillis()))
                "تم تعديل الملاحظة."
            }
        }
        is CommandAction.DeleteNote -> {
            val note = c.noteRepo.byId(action.id)
            if (note == null) tr("الملاحظة مش موجودة.") else {
                c.noteRepo.delete(note)
                "تم حذف الملاحظة."
            }
        }
        is CommandAction.AddTransaction -> {
            c.financeRepo.saveTransaction(
                TransactionEntity(
                    type = action.type,
                    amount = action.amount,
                    category = action.category,
                    description = action.description,
                    date = action.dateMillis,
                    createdAt = System.currentTimeMillis()
                )
            )
            (if (action.type == "INCOME") "تم تسجيل دخل " else "تم تسجيل مصروف ") + CommandEngine.money(action.amount) + " ج.م"
        }
        is CommandAction.EditAmount -> {
            val txn = c.financeRepo.allTransactions().firstOrNull { it.id == action.id }
            if (txn == null) tr("المعاملة مش موجودة.") else {
                c.financeRepo.saveTransaction(txn.copy(amount = action.amount))
                "تم تعديل المبلغ إلى " + CommandEngine.money(action.amount)
            }
        }
        is CommandAction.DeleteTransaction -> {
            val txn = c.financeRepo.allTransactions().firstOrNull { it.id == action.id }
            if (txn == null) tr("المعاملة مش موجودة.") else {
                c.financeRepo.deleteTransaction(txn)
                "تم حذف المعاملة."
            }
        }
        is CommandAction.Categorize -> {
            val txn = c.financeRepo.allTransactions().firstOrNull { it.id == action.id }
            if (txn == null) tr("المعاملة مش موجودة.") else {
                c.financeRepo.saveTransaction(txn.copy(category = action.category))
                "تم التصنيف: " + action.category
            }
        }
        is CommandAction.PayDebt -> when (val result = c.debtLedger.addPayment(action.id, action.amount)) {
            is com.mindy.app.data.repo.DebtLedgerService.Result.Recorded ->
                "تم سداد " + CommandEngine.money(action.amount) + " — المتبقي " + CommandEngine.money(
                    (result.debt.amount - result.debt.paidAmount).coerceAtLeast(0.0)
                )
            is com.mindy.app.data.repo.DebtLedgerService.Result.Rejected ->
                "المبلغ أكبر من المتبقي (" + CommandEngine.money(result.remaining) + ")."
            com.mindy.app.data.repo.DebtLedgerService.Result.NotFound -> tr("الدين مش موجود.")
        }
        is CommandAction.AddDebt -> {
            c.database.debtDao().insert(
                DebtEntity(
                    personName = action.person,
                    direction = action.direction,
                    amount = action.amount,
                    date = System.currentTimeMillis()
                )
            )
            (if (action.direction == "LENT") "تم تسجيل سلفة لـ " else "تم تسجيل سلفة من ") + action.person
        }
        is CommandAction.AddGoal -> {
            c.goalRepo.save(
                GoalEntity(title = action.title, period = "MONTHLY", metric = "MANUAL", target = action.target)
            )
            "تمت إضافة هدف: " + action.title
        }
        is CommandAction.UpdateGoal -> {
            val goal = c.goalRepo.all().firstOrNull { it.id == action.id }
            if (goal == null) tr("الهدف مش موجود.") else {
                c.goalRepo.save(goal.copy(manualValue = (goal.manualValue + action.delta).coerceAtLeast(0)))
                "تم تحديث تقدم: " + goal.title
            }
        }
        is CommandAction.CompleteGoal -> {
            val goal = c.goalRepo.all().firstOrNull { it.id == action.id }
            if (goal == null) tr("الهدف مش موجود.") else {
                c.goalRepo.save(goal.copy(manualValue = goal.target, isArchived = true))
                "تم إتمام هدف: " + goal.title
            }
        }
        is CommandAction.AddHabit -> {
            c.habitRepo.saveHabit(HabitEntity(name = action.name))
            "تمت إضافة عادة: " + action.name
        }
        is CommandAction.LogHabit -> {
            c.habitRepo.logOn(action.id, today.toEpochDay())
            "تم تسجيل العادة."
        }
        is CommandAction.Navigate -> "فتح " + action.label
        is CommandAction.Answer -> action.text
    }

    /** صورة البيانات اللي الأوامر بتقرر على أساسها. */
    suspend fun world(today: LocalDate): CommandWorld {
        val tasks = runCatching { c.taskRepo.all() }.getOrDefault(emptyList()).map {
            TaskRef(it.id, it.title, it.isCompleted, it.dueAt, it.priority)
        }
        val transactions = runCatching { c.financeRepo.allTransactions() }.getOrDefault(emptyList()).map {
            TxnRef(it.id, it.type, it.amount, it.category, it.description, it.date)
        }
        val notes = runCatching { c.noteRepo.all() }.getOrDefault(emptyList()).map {
            NoteRef(it.id, it.title, it.content, it.updatedAt)
        }
        val logs = runCatching { c.habitRepo.allLogs() }.getOrDefault(emptyList())
        val weekStart = today.minusDays(6).toEpochDay()
        val habits = runCatching { c.habitRepo.allHabits() }.getOrDefault(emptyList()).map { habit ->
            HabitRef(
                id = habit.id,
                name = habit.name,
                logsLast7 = logs.count { it.habitId == habit.id && it.epochDay >= weekStart },
                targetPerWeek = habit.targetPerWeek
            )
        }
        val goals = runCatching { c.goalRepo.all() }.getOrDefault(emptyList())
            .filter { !it.isArchived }
            .map { GoalRef(it.id, it.title, it.target, it.manualValue) }
        val debts = runCatching { c.database.debtDao().all() }.getOrDefault(emptyList())
            .filter { !it.isSettled }
            .map { DebtRef(it.id, it.personName, it.amount, it.paidAmount) }
        val workFrom = today.minusDays(400).toEpochDay()
        val work = runCatching { c.workRepo.all() }.getOrDefault(emptyList())
            .filter { it.epochDay >= workFrom }
            .map { WorkRef(it.epochDay, it.isRest, it.isAbsent) }
        return CommandWorld(tasks, transactions, notes, habits, goals, debts, work)
    }
}
