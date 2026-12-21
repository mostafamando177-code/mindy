package com.mindy.app.ui.tools.commands

import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** المهمة زي ما هي في قاعدة البيانات، بالحقول اللي الأوامر بتدور عليها. */
data class TaskRef(
    val id: Long,
    val title: String,
    val isCompleted: Boolean,
    val dueAt: Long?,
    val priority: Int
)

/** حركة مالية موجودة. */
data class TxnRef(
    val id: Long,
    val type: String,
    val amount: Double,
    val category: String,
    val description: String,
    val dateMillis: Long
)

data class NoteRef(val id: Long, val title: String, val content: String, val updatedAt: Long)

data class HabitRef(val id: Long, val name: String, val logsLast7: Int, val targetPerWeek: Int)

data class GoalRef(val id: Long, val title: String, val target: Int, val value: Int)

data class DebtRef(val id: Long, val person: String, val amount: Double, val paid: Double) {
    val remaining: Double get() = (amount - paid).coerceAtLeast(0.0)
}

data class WorkRef(val epochDay: Long, val isRest: Boolean, val isAbsent: Boolean)

/** صورة اللحظة من البيانات: كل قرار على عنصر موجود بيتاخد منها، مش من التخمين. */
data class CommandWorld(
    val tasks: List<TaskRef> = emptyList(),
    val transactions: List<TxnRef> = emptyList(),
    val notes: List<NoteRef> = emptyList(),
    val habits: List<HabitRef> = emptyList(),
    val goals: List<GoalRef> = emptyList(),
    val debts: List<DebtRef> = emptyList(),
    val work: List<WorkRef> = emptyList()
) {
    fun tasksNamed(query: String): List<TaskRef> = matchTokens(query, tasks) { it.title }

    fun notesNamed(query: String): List<NoteRef> = matchTokens(query, notes) { it.title + " " + it.content }

    fun habitsNamed(query: String): List<HabitRef> = matchTokens(query, habits) { it.name }

    fun goalsNamed(query: String): List<GoalRef> = matchTokens(query, goals) { it.title }

    fun workOn(date: LocalDate): WorkRef? = work.firstOrNull { it.epochDay == date.toEpochDay() }

    private inline fun <T> matchTokens(query: String, items: List<T>, text: (T) -> String): List<T> {
        val wanted = ArNormalizer.words(query)
        if (wanted.isEmpty()) return emptyList()
        return items.filter { item ->
            val target = ArNormalizer.words(text(item))
            wanted.all { token -> target.any { it.contains(token) || token.contains(it) } }
        }
    }
}

/** حالة الأمر الواحد بعد التحقق. */
sealed interface OpState {
    data class Ready(val preview: String) : OpState
    data class NeedsInput(val message: String) : OpState
    data class NeedsChoice(val message: String, val options: List<String>) : OpState
    data class Blocked(val message: String) : OpState
}

/** الأمر بعد ما اتربط بعنصر موجود. */
data class PlannedOp(
    val command: ParsedCommand,
    val state: OpState,
    val preview: String,
    val action: CommandAction? = null
) {
    val ready: Boolean get() = state is OpState.Ready
}

/** التنفيذ الفعلي المطلوب. كل عملية بتمس قاعدة البيانات بمرة واحدة. */
sealed interface CommandAction {
    data class SaveWork(val date: LocalDate, val kind: String, val note: String) : CommandAction
    data class DeleteWork(val date: LocalDate) : CommandAction
    data class AddTask(val title: String, val dueAt: Long?, val priority: Int) : CommandAction
    data class CompleteTask(val id: Long) : CommandAction
    data class DeleteTask(val id: Long) : CommandAction
    data class RenameTask(val id: Long, val title: String) : CommandAction
    data class RescheduleTask(val id: Long, val dueAt: Long) : CommandAction
    data class SetPriority(val id: Long, val priority: Int) : CommandAction
    data class AddNote(val text: String) : CommandAction
    data class EditNote(val id: Long, val text: String) : CommandAction
    data class DeleteNote(val id: Long) : CommandAction
    data class AddTransaction(
        val type: String,
        val amount: Double,
        val category: String,
        val description: String,
        val dateMillis: Long
    ) : CommandAction
    data class EditAmount(val id: Long, val amount: Double) : CommandAction
    data class DeleteTransaction(val id: Long) : CommandAction
    data class Categorize(val id: Long, val category: String) : CommandAction
    data class PayDebt(val id: Long, val amount: Double) : CommandAction
    data class AddDebt(val person: String, val amount: Double, val direction: String) : CommandAction
    data class AddGoal(val title: String, val target: Int) : CommandAction
    data class UpdateGoal(val id: Long, val delta: Int) : CommandAction
    data class CompleteGoal(val id: Long) : CommandAction
    data class AddHabit(val name: String) : CommandAction
    data class LogHabit(val id: Long) : CommandAction
    data class Navigate(val route: String, val label: String) : CommandAction
    data class Answer(val text: String) : CommandAction
}

/**
 * محرك الأوامر: فهم → ربط بالبيانات → معاينة → تنفيذ.
 *
 * القاعدة الحاكمة: مفيش تنفيذ على أمر فيه غموض. أي غموض بيوقف العملية وحدها،
 * والأوامر التانية في نفس الرسالة بتكمل.
 */
object CommandEngine {

    private val df = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun plan(raw: String, world: CommandWorld, today: LocalDate, now: LocalTime = LocalTime.now()): List<PlannedOp> {
        val parsed = CommandParser.parse(raw, today, now)
        return parsed.map { resolve(it, world, today) }
    }

    fun resolve(command: ParsedCommand, world: CommandWorld, today: LocalDate): PlannedOp {
        // الغموض اللي اتحل بالتعديل اليدوي مش بيمنع التنفيذ.
        val open = command.issues.filterNot { satisfied(it, command) }
        if (open.isNotEmpty()) {
            return PlannedOp(command, OpState.NeedsInput(open.first().message), open.first().message)
        }
        return when (command.intent) {
            CommandIntent.NAVIGATE -> PlannedOp(
                command,
                OpState.Ready("فتح " + command.text),
                "فتح " + command.text,
                CommandAction.Navigate(command.navRoute, command.text)
            )
            CommandIntent.ATTENDANCE, CommandIntent.ABSENCE, CommandIntent.REST,
            CommandIntent.LATE, CommandIntent.CHECKOUT -> work(command, world, today)
            CommandIntent.WORK_EDIT -> workEdit(command, world, today)
            CommandIntent.WORK_VIEW -> {
                val monthStart = today.withDayOfMonth(1)
                val thisMonth = world.work.filter { it.epochDay >= monthStart.toEpochDay() && it.epochDay <= today.toEpochDay() }
                val attended = thisMonth.count { !it.isRest && !it.isAbsent }
                val rest = thisMonth.count { it.isRest }
                val absent = thisMonth.count { it.isAbsent }
                val text = "حضور الشهر: $attended يوم، راحة: $rest، غياب: $absent."
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.TASK_ADD -> {
                val due = dueMillis(command, today)
                val preview = "مهمة: " + command.text + whenText(command, today) +
                    if (command.priority == 2) " — أولوية عالية" else ""
                PlannedOp(
                    command, OpState.Ready(preview), preview,
                    CommandAction.AddTask(command.text, due, command.priority ?: 1)
                )
            }
            CommandIntent.TASK_COMPLETE, CommandIntent.TASK_DELETE, CommandIntent.TASK_EDIT,
            CommandIntent.TASK_POSTPONE, CommandIntent.TASK_DUE, CommandIntent.TASK_PRIORITY ->
                taskAction(command, world, today)
            CommandIntent.TASK_VIEW_LATE -> {
                val late = world.tasks.filter { !it.isCompleted && it.dueAt != null && it.dueAt < System.currentTimeMillis() }
                val text = if (late.isEmpty()) tr("مفيش مهام متأخرة.")
                else "متأخرة (${late.size}): " + late.take(5).joinToString("، ") { it.title }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.TASK_VIEW_TODAY -> {
                val day = command.moment.date ?: today
                val from = day.toEpochDay() * 86_400_000L
                val to = from + 86_400_000L
                val items = world.tasks.filter { !it.isCompleted && it.dueAt != null && it.dueAt in from until to }
                val text = if (items.isEmpty()) tr("مفيش مهام في ") + dayText(day, today) + "."
                else "مهام " + dayText(day, today) + " (${items.size}): " + items.take(6).joinToString("، ") { it.title }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.TASK_VIEW_WEEK -> {
                val from = today.toEpochDay() * 86_400_000L
                val to = from + 7 * 86_400_000L
                val items = world.tasks.filter { !it.isCompleted && it.dueAt != null && it.dueAt in from until to }
                val text = if (items.isEmpty()) tr("مفيش مهام في الأسبوع الجاي.")
                else "مهام الأسبوع (${items.size}): " + items.take(6).joinToString("، ") { it.title }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.MONEY_EXPENSE, CommandIntent.MONEY_INCOME -> money(command, today)
            CommandIntent.MONEY_DEBT_PAY -> debtPay(command, world)
            CommandIntent.MONEY_LEND, CommandIntent.MONEY_BORROW -> lend(command)
            CommandIntent.MONEY_EDIT_AMOUNT -> editAmount(command, world)
            CommandIntent.MONEY_DELETE -> deleteTransaction(command, world)
            CommandIntent.MONEY_CATEGORIZE -> categorize(command, world)
            CommandIntent.MONEY_TOTAL -> {
                val start = today.withDayOfMonth(1).toEpochDay() * 86_400_000L
                val total = world.transactions.filter { it.type == "EXPENSE" && it.dateMillis >= start }.sumOf { it.amount }
                val text = "إجمالي مصروفات الشهر: " + money(total) + " ج.م"
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.MONEY_BALANCE -> {
                val start = today.withDayOfMonth(1).toEpochDay() * 86_400_000L
                val income = world.transactions.filter { it.type == "INCOME" && it.dateMillis >= start }.sumOf { it.amount }
                val expense = world.transactions.filter { it.type == "EXPENSE" && it.dateMillis >= start }.sumOf { it.amount }
                val text = "دخل الشهر " + money(income) + "، مصروف " + money(expense) +
                    "، الصافي " + money(income - expense) + " ج.م"
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.MONEY_COMPARE -> {
                val start = today.withDayOfMonth(1).toEpochDay() * 86_400_000L
                val prevStart = today.minusMonths(1).withDayOfMonth(1).toEpochDay() * 86_400_000L
                val now = world.transactions.filter { it.type == "EXPENSE" && it.dateMillis >= start }.sumOf { it.amount }
                val prev = world.transactions.filter { it.type == "EXPENSE" && it.dateMillis in prevStart until start }.sumOf { it.amount }
                val diff = now - prev
                val text = "مصروف الشهر " + money(now) + " مقابل " + money(prev) + tr(" الشهر اللي فات (") +
                    (if (diff >= 0) "زيادة " else "نقص ") + money(kotlin.math.abs(diff)) + ")"
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.NOTE_ADD -> {
                val text = "ملاحظة: " + command.text
                PlannedOp(command, OpState.Ready(text), text, CommandAction.AddNote(command.text))
            }
            CommandIntent.NOTE_EDIT, CommandIntent.NOTE_DELETE -> noteAction(command, world)
            CommandIntent.NOTE_SEARCH -> {
                val hits = world.notesNamed(command.text).ifEmpty {
                    world.notes.filter { note ->
                        ArNormalizer.words(command.text).any { w ->
                            ArNormalizer.normalize(note.content).contains(w)
                        }
                    }
                }
                val text = if (hits.isEmpty()) tr("مفيش ملاحظات فيها «") + command.text + "»."
                else "لقيت ${hits.size}: " + hits.take(4).joinToString("، ") { it.title.ifBlank { it.content.take(24) } }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.NOTE_LIST -> {
                val text = if (world.notes.isEmpty()) tr("مفيش ملاحظات محفوظة.")
                else "آخر الملاحظات: " + world.notes.sortedByDescending { it.updatedAt }.take(5)
                    .joinToString("، ") { it.title.ifBlank { it.content.take(24) } }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.GOAL_ADD -> goalAdd(command)
            CommandIntent.GOAL_EDIT, CommandIntent.GOAL_PROGRESS, CommandIntent.GOAL_COMPLETE ->
                goalAction(command, world)
            CommandIntent.HABIT_ADD -> {
                val text = "عادة جديدة: " + command.text
                PlannedOp(command, OpState.Ready(text), text, CommandAction.AddHabit(command.text))
            }
            CommandIntent.HABIT_LOG -> habitLog(command, world)
            CommandIntent.HABIT_RATE -> {
                val text = if (world.habits.isEmpty()) tr("مفيش عادات مسجلة.")
                else world.habits.joinToString("، ") { habit ->
                    val pct = if (habit.targetPerWeek == 0) 0 else (habit.logsLast7 * 100 / habit.targetPerWeek)
                    habit.name + " " + pct + "%"
                }.let { "معدل الالتزام: " + it }
                PlannedOp(command, OpState.Ready(text), text, CommandAction.Answer(text))
            }
            CommandIntent.UNKNOWN -> PlannedOp(
                command,
                OpState.NeedsInput(tr("مفيش أمر واضح.")),
                tr("مفيش أمر واضح.")
            )
        }
    }


    /** هل الغموض ده اتحل؟ (المستخدم عدّل القيمة بنفسه) */
    private fun satisfied(issue: CommandIssue, command: ParsedCommand): Boolean = when (issue.kind) {
        IssueKind.MISSING_AMOUNT -> command.amount != null && command.amount > 0.0
        IssueKind.UNCLEAR_TARGET, IssueKind.NEEDS_CHOICE ->
            command.text.isNotBlank() || command.person.isNotBlank() || command.targetMode == TargetMode.LATEST
        IssueKind.UNCLEAR_DATE -> command.moment.date != null
        IssueKind.OUT_OF_RANGE -> false
        IssueKind.UNCLEAR_KIND -> false
        IssueKind.NO_COMMAND -> false
    }

    // ————— الحضور —————
    private fun work(command: ParsedCommand, world: CommandWorld, today: LocalDate): PlannedOp {
        val date = command.moment.date ?: today
        val existing = world.workOn(date)
        val kind = command.intent.name
        val label = when (command.intent) {
            CommandIntent.ABSENCE -> "غياب"
            CommandIntent.REST -> "راحة"
            CommandIntent.LATE -> "حضور (تأخير)"
            CommandIntent.CHECKOUT -> "انصراف"
            else -> "حضور"
        }
        val preview = trf("%s يوم %s", label, dayText(date, today))
        val clash = when (command.intent) {
            CommandIntent.ATTENDANCE -> existing != null && !existing.isRest && !existing.isAbsent
            CommandIntent.ABSENCE -> existing?.isAbsent == true
            CommandIntent.REST -> existing?.isRest == true
            else -> false
        }
        if (clash) {
            return PlannedOp(command, OpState.Blocked(tr("اليوم ده مسجّل بالفعل. مفيش تكرار.")), tr("اليوم ده مسجّل بالفعل."))
        }
        val note = when (command.intent) {
            CommandIntent.LATE -> "تأخير"
            CommandIntent.CHECKOUT -> "انصراف"
            CommandIntent.REST -> "إجازة"
            else -> ""
        }
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.SaveWork(date, kind, note))
    }

    private fun workEdit(command: ParsedCommand, world: CommandWorld, today: LocalDate): PlannedOp {
        val date = command.moment.date ?: today
        val existing = world.workOn(date)
            ?: return PlannedOp(command, OpState.NeedsInput(tr("مفيش سجل حضور في ") + dayText(date, today) + "."), tr("مفيش سجل"))
        val words = ArNormalizer.words(command.source)
        val delete = words.any { it in setOf("الغي", "امسح", "احذف", "شيل") }
        if (delete) {
            val preview = "حذف سجل " + dayText(date, today)
            return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.DeleteWork(LocalDate.ofEpochDay(existing.epochDay)))
        }
        val kind = when {
            words.any { it == "غياب" || it == "غايب" } -> CommandIntent.ABSENCE
            words.any { it == "راحه" || it == "اجازه" } -> CommandIntent.REST
            else -> null
        } ?: return PlannedOp(
            command,
            OpState.NeedsInput("حدد النوع الجديد للسجل: غياب ولا راحة ولا حضور."),
            "النوع الجديد ناقص"
        )
        val label = if (kind == CommandIntent.REST) "راحة" else "غياب"
        val preview = "تعديل سجل " + dayText(date, today) + " إلى " + label
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.SaveWork(date, kind.name, label))
    }

    // ————— المهام —————
    private fun taskAction(command: ParsedCommand, world: CommandWorld, today: LocalDate): PlannedOp {
        val candidates = when (command.targetMode) {
            TargetMode.LATEST -> world.tasks.filter { !it.isCompleted }.sortedByDescending { it.dueAt ?: Long.MAX_VALUE }.take(1)
            else -> world.tasksNamed(command.text)
        }
        if (candidates.isEmpty()) {
            return PlannedOp(
                command,
                OpState.NeedsInput(tr("مفيش مهمة بالاسم «") + command.text + "»."),
                tr("مفيش مهمة بالاسم ده.")
            )
        }
        if (candidates.size > 1) {
            return PlannedOp(
                command,
                OpState.NeedsChoice(tr("فيه أكتر من مهمة بالاسم ده، اختار:"), candidates.map { it.title }),
                "اختار المهمة"
            )
        }
        val task = candidates.first()
        return when (command.intent) {
            CommandIntent.TASK_COMPLETE -> {
                val preview = "إتمام مهمة: " + task.title
                PlannedOp(command, OpState.Ready(preview), preview, CommandAction.CompleteTask(task.id))
            }
            CommandIntent.TASK_DELETE -> {
                val preview = "حذف مهمة: " + task.title
                PlannedOp(command, OpState.Ready(preview), preview, CommandAction.DeleteTask(task.id))
            }
            CommandIntent.TASK_EDIT -> {
                if (command.text.isBlank()) {
                    PlannedOp(command, OpState.NeedsInput("اكتب الاسم الجديد للمهمة."), "اكتب الاسم الجديد")
                } else {
                    val preview = "تعديل مهمة «" + task.title + "» إلى «" + command.text + "»"
                    PlannedOp(command, OpState.Ready(preview), preview, CommandAction.RenameTask(task.id, command.text))
                }
            }
            CommandIntent.TASK_POSTPONE, CommandIntent.TASK_DUE -> {
                val date = command.moment.date
                if (date == null) {
                    PlannedOp(command, OpState.NeedsInput("التاريخ الجديد إمتى؟"), "التاريخ ناقص")
                } else {
                    val due = dueMillis(command, today)!!
                    val preview = "موعد مهمة «" + task.title + "» → " + whenText(command, today).trim().removePrefix(" — ")
                    PlannedOp(command, OpState.Ready(preview), preview, CommandAction.RescheduleTask(task.id, due))
                }
            }
            CommandIntent.TASK_PRIORITY -> {
                val priority = command.priority
                if (priority == null) {
                    PlannedOp(command, OpState.NeedsInput("الأولوية عالية ولا متوسطة ولا منخفضة؟"), "الأولوية ناقصة")
                } else {
                    val label = when (priority) { 2 -> "عالية"; 0 -> "منخفضة"; else -> "متوسطة" }
                    val preview = "أولوية مهمة «" + task.title + "» → " + label
                    PlannedOp(command, OpState.Ready(preview), preview, CommandAction.SetPriority(task.id, priority))
                }
            }
            else -> PlannedOp(command, OpState.NeedsInput("أمر غير مدعوم."), "أمر غير مدعوم")
        }
    }

    // ————— المال —————
    private fun money(command: ParsedCommand, today: LocalDate): PlannedOp {
        val amount = command.amount ?: return PlannedOp(command, OpState.NeedsInput("المبلغ كام؟"), "المبلغ ناقص")
        val date = command.moment.date ?: today
        val isIncome = command.intent == CommandIntent.MONEY_INCOME
        val type = if (isIncome) "INCOME" else "EXPENSE"
        val category = command.category.ifBlank { "عام" }
        val description = command.text.ifBlank { category }
        val preview = (if (isIncome) "دخل " else "مصروف ") + money(amount) + " ج.م — " + category +
            if (command.text.isBlank()) "" else " — " + command.text
        return PlannedOp(
            command,
            OpState.Ready(preview + " (" + dayText(date, today) + ")"),
            preview,
            CommandAction.AddTransaction(type, amount, category, description, date.toEpochDay() * 86_400_000L)
        )
    }

    private fun debtPay(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val amount = command.amount ?: return PlannedOp(command, OpState.NeedsInput("مبلغ السداد كام؟"), "المبلغ ناقص")
        val open = world.debts.filter { it.remaining > 0 }
        if (open.isEmpty()) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش دين مفتوح مسجّل.")), tr("مفيش دين مفتوح"))
        }
        val named = if (command.text.isBlank()) emptyList()
        else open.filter { debt ->
            val person = ArNormalizer.words(debt.person)
            ArNormalizer.words(command.text).all { w -> person.any { it.contains(w) || w.contains(it) } }
        }
        val target = when {
            named.size == 1 -> named.first()
            named.isEmpty() && open.size == 1 -> open.first()
            else -> null
        }
        if (target == null) {
            return PlannedOp(
                command,
                OpState.NeedsChoice(tr("فيه أكتر من دين، اختار:"), open.map { it.person + " — " + money(it.remaining) }),
                "اختار الدين"
            )
        }
        if (amount > target.remaining + 0.001) {
            return PlannedOp(
                command,
                OpState.Blocked("المبلغ أكبر من المتبقي على " + target.person + " (" + money(target.remaining) + ")."),
                "المبلغ أكبر من المتبقي"
            )
        }
        val preview = "سداد " + money(amount) + " على دين " + target.person
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.PayDebt(target.id, amount))
    }

    private fun lend(command: ParsedCommand): PlannedOp {
        val amount = command.amount ?: return PlannedOp(command, OpState.NeedsInput("المبلغ كام؟"), "المبلغ ناقص")
        if (command.person.isBlank()) {
            return PlannedOp(command, OpState.NeedsInput("سلفة لمين؟"), "اسم الشخص ناقص")
        }
        val direction = if (command.intent == CommandIntent.MONEY_LEND) "LENT" else "BORROWED"
        val label = if (direction == "LENT") "سلفة لـ " else "سلفة من "
        val preview = label + command.person + " — " + money(amount)
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.AddDebt(command.person, amount, direction))
    }

    private fun latestTransaction(command: ParsedCommand, world: CommandWorld): TxnRef? =
        world.transactions.maxByOrNull { it.dateMillis }

    private fun editAmount(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val amount = command.amount ?: return PlannedOp(command, OpState.NeedsInput("المبلغ الجديد كام؟"), "المبلغ ناقص")
        val target = if (command.targetMode == TargetMode.LATEST || command.text.isBlank()) latestTransaction(command, world)
        else world.transactions.filter { txn ->
            val words = ArNormalizer.words(command.text)
            words.isNotEmpty() && words.all { w ->
                ArNormalizer.normalize(txn.description).contains(w) || ArNormalizer.normalize(txn.category).contains(w)
            }
        }.maxByOrNull { it.dateMillis }
        if (target == null) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش معاملة تنطبق على الوصف ده.")), tr("مفيش معاملة"))
        }
        val preview = "تعديل مبلغ " + labelOf(target) + " من " + money(target.amount) + " إلى " + money(amount)
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.EditAmount(target.id, amount))
    }

    private fun deleteTransaction(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val target = if (command.targetMode == TargetMode.LATEST || command.text.isBlank()) latestTransaction(command, world)
        else world.transactions.filter { txn ->
            val words = ArNormalizer.words(command.text)
            words.isNotEmpty() && words.all { w ->
                ArNormalizer.normalize(txn.description).contains(w) || ArNormalizer.normalize(txn.category).contains(w)
            }
        }.maxByOrNull { it.dateMillis }
        if (target == null) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش معاملة تنطبق على الوصف ده.")), tr("مفيش معاملة"))
        }
        val preview = "حذف " + labelOf(target) + " (" + money(target.amount) + ")"
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.DeleteTransaction(target.id))
    }

    private fun categorize(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val category = command.category
        if (category.isBlank()) {
            return PlannedOp(
                command,
                OpState.NeedsInput("التصنيف إيه؟ (أكل، مواصلات، مشتريات، فواتير، صحة، ترفيه، تعليم)"),
                "التصنيف ناقص"
            )
        }
        val target = if (command.targetMode == TargetMode.LATEST) latestTransaction(command, world)
        else world.transactions.filter { txn ->
            val words = ArNormalizer.words(command.text)
            words.isNotEmpty() && words.all { w ->
                ArNormalizer.normalize(txn.description).contains(w) || ArNormalizer.normalize(txn.category).contains(w)
            }
        }.maxByOrNull { it.dateMillis } ?: latestTransaction(command, world)
        if (target == null) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش معاملة تتصنّف.")), tr("مفيش معاملة"))
        }
        val preview = "تصنيف " + labelOf(target) + " → " + category
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.Categorize(target.id, category))
    }

    // ————— الملاحظات —————
    private fun noteAction(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val candidates = when (command.targetMode) {
            TargetMode.LATEST -> world.notes.sortedByDescending { it.updatedAt }.take(1)
            else -> world.notesNamed(command.text)
        }
        if (candidates.isEmpty()) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش ملاحظة بالاسم ده.")), "مفيش ملاحظة")
        }
        if (candidates.size > 1) {
            return PlannedOp(
                command,
                OpState.NeedsChoice(tr("فيه أكتر من ملاحظة، اختار:"), candidates.map { it.title.ifBlank { it.content.take(24) } }),
                "اختار الملاحظة"
            )
        }
        val note = candidates.first()
        return when (command.intent) {
            CommandIntent.NOTE_DELETE -> {
                val preview = "حذف ملاحظة: " + note.title.ifBlank { note.content.take(24) }
                PlannedOp(command, OpState.Ready(preview), preview, CommandAction.DeleteNote(note.id))
            }
            else -> {
                if (command.text.isBlank()) {
                    PlannedOp(command, OpState.NeedsInput("اكتب النص الجديد للملاحظة."), "النص ناقص")
                } else {
                    val preview = "تعديل ملاحظة: " + note.title.ifBlank { note.content.take(24) }
                    PlannedOp(command, OpState.Ready(preview), preview, CommandAction.EditNote(note.id, command.text))
                }
            }
        }
    }

    // ————— الأهداف والعادات —————
    private fun goalAdd(command: ParsedCommand): PlannedOp {
        val target = ArNormalizer.words(command.text)
            .mapNotNull { ArabicTime.numberValue(it) }
            .firstOrNull { it in 1..100000 }
        if (command.text.isBlank()) {
            return PlannedOp(command, OpState.NeedsInput("اكتب اسم الهدف."), "الاسم ناقص")
        }
        if (target == null) {
            return PlannedOp(
                command,
                OpState.NeedsInput("الهدف محتاج رقم، مثال: هدف جديد أقرأ ١٢ كتاب في الشهر."),
                "الرقم ناقص"
            )
        }
        val title = ArNormalizer.words(command.text).filter { ArNormalizer.digitsOnly(it).isEmpty() }
            .joinToString(" ")
        val preview = "هدف جديد: " + title + " — المستهدف " + target
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.AddGoal(title, target))
    }

    private fun goalAction(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val candidates = world.goalsNamed(command.text)
        if (candidates.isEmpty()) {
            return PlannedOp(command, OpState.NeedsInput(tr("مفيش هدف بالاسم ده.")), tr("مفيش هدف"))
        }
        if (candidates.size > 1) {
            return PlannedOp(
                command,
                OpState.NeedsChoice(tr("فيه أكتر من هدف، اختار:"), candidates.map { it.title }),
                "اختار الهدف"
            )
        }
        val goal = candidates.first()
        return when (command.intent) {
            CommandIntent.GOAL_COMPLETE -> {
                val preview = "إتمام هدف: " + goal.title
                PlannedOp(command, OpState.Ready(preview), preview, CommandAction.CompleteGoal(goal.id))
            }
            else -> {
                val delta = ArNormalizer.words(command.text).mapNotNull { ArabicTime.numberValue(it) }.firstOrNull()
                if (delta == null) {
                    PlannedOp(command, OpState.NeedsInput("زوّد كام على الهدف؟"), "الرقم ناقص")
                } else {
                    val preview = "تقدم هدف «" + goal.title + "» +" + delta
                    PlannedOp(command, OpState.Ready(preview), preview, CommandAction.UpdateGoal(goal.id, delta))
                }
            }
        }
    }

    private fun habitLog(command: ParsedCommand, world: CommandWorld): PlannedOp {
        val candidates = world.habitsNamed(command.text)
        if (candidates.isEmpty()) {
            return PlannedOp(
                command,
                OpState.NeedsInput(tr("مفيش عادة اسمها «") + command.text + tr("». لو عايز تعملها جديدة اكتب: عادة جديدة ") + command.text),
                tr("مفيش عادة بالاسم ده")
            )
        }
        if (candidates.size > 1) {
            return PlannedOp(
                command,
                OpState.NeedsChoice(tr("فيه أكتر من عادة، اختار:"), candidates.map { it.name }),
                "اختار العادة"
            )
        }
        val habit = candidates.first()
        val preview = "تسجيل عادة " + habit.name
        return PlannedOp(command, OpState.Ready(preview), preview, CommandAction.LogHabit(habit.id))
    }

    // ————— مساعدات —————
    private fun dueMillis(command: ParsedCommand, today: LocalDate): Long? {
        val date = command.moment.date ?: return null
        val time = command.moment.time
        val millis = date.toEpochDay() * 86_400_000L
        return if (time != null) millis + time.hour * 3_600_000L + time.minute * 60_000L else millis + 9 * 3_600_000L
    }

    private fun whenText(command: ParsedCommand, today: LocalDate): String {
        val date = command.moment.date ?: return ""
        val time = command.moment.time
        val timeText = if (time == null) "" else " الساعة " + String.format("%02d:%02d", time.hour, time.minute)
        return " — " + dayText(date, today) + timeText
    }

    fun dayText(date: LocalDate, today: LocalDate): String = when (date) {
        today -> tr("النهاردة")
        today.minusDays(1) -> tr("امبارح")
        today.plusDays(1) -> tr("بكرة")
        else -> date.format(df)
    }

    fun money(value: Double): String {
        val rounded = kotlin.math.round(value * 100) / 100
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    private fun labelOf(txn: TxnRef): String {
        val kind = if (txn.type == "INCOME") "دخل" else "مصروف"
        val what = txn.description.ifBlank { txn.category }
        return kind + " " + what
    }
}
