package akin.tesrif.ui.screens

import akin.tesrif.LocalApp
import akin.tesrif.Route
import akin.tesrif.Section
import akin.tesrif.Status
import akin.tesrif.Tab
import akin.tesrif.i18n.LocalStrings
import akin.tesrif.logic.*
import akin.tesrif.model.*
import akin.tesrif.ui.parts.*
import akin.tesrif.ui.theme.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun PlanTab(e: Event) {
  val s = LocalStrings.current; var part by rememberSaveable { mutableStateOf(0) }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(start = Gutter, end = Gutter, bottom = 28.dp), Arrangement.spacedBy(14.dp)) {
    Choices { listOf(s.todos, s.budget, s.tables).forEachIndexed { n, l -> Choice(l, part == n, { part = n }, Modifier.testTag("plan_$n")) } }
    when (part) { 0 -> Todos(e); 1 -> Budget(e); else -> Tables(e) }
  }
}

@Composable
private fun Bar(part: Float, over: Boolean = false) {
  val c = LocalPalette.current
  Box(Modifier.fillMaxWidth().height(8.dp).clip(Shape.pill).background(c.soft)) { Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).fillMaxHeight().clip(Shape.pill).background(if (over) c.nar else c.teal)) }
}

@Composable
private fun Todos(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  val main = parseLocal(e.invite.mainCeremony?.start)?.date; val today = dateOf(nowMillis()); var edit by remember { mutableStateOf<Todo?>(null) }
  fun set(f: (List<Todo>) -> List<Todo>) = app.change(e.code) { it.copy(todos = f(it.todos)) }
  if (e.todos.isNotEmpty()) { Help(s.doneOf(e.todos.count { it.done }, e.todos.size)); Bar(e.todos.count { it.done } / e.todos.size.toFloat()) } else Help(s.todosEmpty)
  if (e.todos.isNotEmpty()) Group {
    e.todos.sortedWith(compareBy({ it.done }, { -(it.before ?: -1) })).forEachIndexed { n, t ->
      if (n > 0) Line()
      Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(54.dp).toggleable(t.done, role = Role.Checkbox) { v -> set { l -> l.map { if (it.id == t.id) it.copy(done = v) else it } } }.semantics { contentDescription = t.text }.testTag("todo"), Alignment.Center) {
          Box(Modifier.size(24.dp).clip(Shape.pill).background(if (t.done) c.teal else c.surface).border(2.dp, if (t.done) c.teal else c.muted, Shape.pill), Alignment.Center) { if (t.done) Icon(Icons.check, null, Modifier.size(15.dp), c.surface) }
        }
        Column(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = s.edit) { edit = t }.padding(top = 9.dp, bottom = 9.dp, end = 14.dp)) {
          Text(t.text, style = type.strong, color = if (t.done) c.muted else c.ink, textDecoration = if (t.done) TextDecoration.LineThrough else null)
          if (!t.done && t.before != null) { val due = main?.let { dueDate(it, t.before) }; val late = due != null && due < today
            Text(if (due == null) s.beforeText(t.before) else if (late) s.late(dateText(due, s.en, weekday = false)) else dateText(due, s.en, weekday = false), style = type.small, color = if (late) c.narText else c.muted) }
        }
      }
    }
  }
  QuietButton(s.newTodo, { edit = Todo("", "") }, Modifier.fillMaxWidth().testTag("new_todo"), Icons.plus)
  if (e.todos.isEmpty()) QuietButton(s.readyTodos, { set { starterTodos(e.invite.type, s.en).map { (t, b) -> Todo(newCode(8), t, before = b) } } }, Modifier.fillMaxWidth())
  edit?.let { t ->
    var text by remember(t.id) { mutableStateOf(t.text) }; var before by remember(t.id) { mutableStateOf(t.before?.toString().orEmpty()) }
    Sheet({ edit = null }, if (t.id.isEmpty()) s.newTodo else s.edit) {
      Field(s.todoText, text, { text = it }, max = 120, tag = "todo_text")
      Field("${s.daysBefore} (${s.optional})", before, { v -> before = v.filter { it.isDigit() } }, max = 3, keyboard = KeyboardType.Number)
      PrimaryButton(s.save, { val n = t.copy(id = t.id.ifEmpty { newCode(8) }, text = text.trim(), before = before.toIntOrNull()); set { l -> if (t.id.isEmpty()) l + n else l.map { if (it.id == t.id) n else it } }; edit = null }, Modifier.fillMaxWidth().testTag("todo_save"), enabled = text.isNotBlank())
      if (t.id.isNotEmpty()) TextAction(s.delete, { set { l -> l.filter { it.id != t.id } }; edit = null }, icon = Icons.trash)
    }
  }
}

fun money(v: Long, unit: String, en: Boolean): String = (if (v < 0) "-" else "") + (if (v < 0) -v else v).toString().reversed().chunked(3).joinToString(if (en) "," else ".").reversed() + " " + unit

@Composable
private fun Budget(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current; val unit = app.user.settings.currency; var edit by remember { mutableStateOf<Expense?>(null) }
  val planned = e.expenses.sumOf { it.planned }; val paid = e.expenses.sumOf { it.paid }; val used = e.expenses.sumOf { maxOf(it.planned, it.paid) }
  fun set(f: (List<Expense>) -> List<Expense>) = app.change(e.code) { it.copy(expenses = f(it.expenses)) }
  Field("${s.totalBudget} ($unit)", if (e.budget == 0L) "" else e.budget.toString(), { v -> app.change(e.code) { it.copy(budget = v.filter { x -> x.isDigit() }.toLongOrNull() ?: 0) } }, max = 11, keyboard = KeyboardType.Number, tag = "budget")
  if (e.budget > 0) { Bar(used / e.budget.toFloat(), used > e.budget); Text((if (used > e.budget) s.over else s.left) + ": " + money(kotlin.math.abs(e.budget - used), unit, s.en), Modifier.testTag("budget_left"), style = type.strong, color = if (used > e.budget) c.narText else c.teal) }
  if (e.expenses.isEmpty()) Help(s.expensesEmpty) else Group {
    e.expenses.forEachIndexed { n, x -> if (n > 0) Line(); LinkRow(null, x.name, "${s.planned}: ${money(x.planned, unit, s.en)} · ${s.paid}: ${money(x.paid, unit, s.en)}", { edit = x }) }
    Line(); Text("${s.planned}: ${money(planned, unit, s.en)}\n${s.paid}: ${money(paid, unit, s.en)}", Modifier.padding(16.dp, 14.dp), style = type.strong, color = c.ink)
  }
  QuietButton(s.newExpense, { edit = Expense("", "") }, Modifier.fillMaxWidth().testTag("new_expense"), Icons.plus)
  edit?.let { x ->
    var name by remember(x.id) { mutableStateOf(x.name) }; var a by remember(x.id) { mutableStateOf(if (x.planned == 0L) "" else x.planned.toString()) }; var b by remember(x.id) { mutableStateOf(if (x.paid == 0L) "" else x.paid.toString()) }
    Sheet({ edit = null }, if (x.id.isEmpty()) s.newExpense else s.edit) {
      Field(s.expenseName, name, { name = it }, max = 60, tag = "expense_name")
      Field("${s.planned} ($unit)", a, { v -> a = v.filter { it.isDigit() } }, max = 11, keyboard = KeyboardType.Number, tag = "expense_planned")
      Field("${s.paid} ($unit)", b, { v -> b = v.filter { it.isDigit() } }, max = 11, keyboard = KeyboardType.Number)
      PrimaryButton(s.save, { val n = Expense(x.id.ifEmpty { newCode(8) }, name.trim(), a.toLongOrNull() ?: 0, b.toLongOrNull() ?: 0); set { l -> if (x.id.isEmpty()) l + n else l.map { if (it.id == x.id) n else it } }; edit = null }, Modifier.fillMaxWidth().testTag("expense_save"), enabled = name.isNotBlank())
      if (x.id.isNotEmpty()) TextAction(s.delete, { set { l -> l.filter { it.id != x.id } }; edit = null }, icon = Icons.trash)
    }
  }
}

@Composable
private fun Tables(e: Event) {
  val app = LocalApp.current; val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current; var edit by remember { mutableStateOf<Table?>(null) }; var seat by remember { mutableStateOf<String?>(null) }
  // Gelmeyeceğini söyleyen yer kaplamaz; yanıt vermeyen beklenen sayısıyla hesaba katılır
  val main = e.invite.mainCeremony?.id.orEmpty(); val people = remember(e.guests, e.replies) { people(e).filter { it.guest != null } }; val expected = people.filter { it.answer(main) != false }
  fun heads(p: Person) = maxOf(1, p.heads)
  if (e.tables.isEmpty()) Help(s.tablesEmpty) else expected.count { it.guest!!.table == null }.let { if (it > 0) Help(s.unseated(it)) }
  e.tables.forEach { t ->
    val here = people.filter { it.guest!!.table == t.id }; val used = here.filter { it.answer(main) != false }.sumOf(::heads)
    Column(Modifier.fillMaxWidth().clip(Shape.panel).background(c.surface).border(1.dp, c.line, Shape.panel).padding(16.dp), Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) { Text(t.name, Modifier.weight(1f), style = type.section, color = c.ink); Text(s.seatsUsed(used, t.seats), style = type.label, color = if (used > t.seats) c.narText else c.teal) }
      Bar(used / t.seats.toFloat(), used > t.seats)
      if (used > t.seats) Help(s.tableFull, color = c.narText)
      if (here.isNotEmpty()) Text(here.joinToString(", ") { p -> p.name + (if (p.answer(main) == false) " (${s.notComing.lowercase()})" else if (heads(p) > 1) " (${heads(p)})" else "") }, style = type.body, color = c.ink)
      Row { TextAction(s.seatGuests, { seat = t.id }, Modifier.testTag("seat")); TextAction(s.edit, { edit = t }, color = c.ink) }
    }
  }
  QuietButton(s.newTable, { edit = Table("", s.tableName(e.tables.size + 1)) }, Modifier.fillMaxWidth().testTag("new_table"), Icons.plus)
  edit?.let { t ->
    var name by remember(t.id) { mutableStateOf(t.name) }; var seats by remember(t.id) { mutableStateOf(t.seats) }
    Sheet({ edit = null }, if (t.id.isEmpty()) s.newTable else s.edit) {
      Field(s.tableNameLabel, name, { name = it }, max = 30); Stepper(s.seats, seats, 1..60, { seats = it })
      PrimaryButton(s.save, { val n = Table(t.id.ifEmpty { newCode(8) }, name.trim(), seats); app.change(e.code) { v -> v.copy(tables = if (t.id.isEmpty()) v.tables + n else v.tables.map { if (it.id == t.id) n else it }) }; edit = null }, Modifier.fillMaxWidth().testTag("table_save"), enabled = name.isNotBlank())
      if (t.id.isNotEmpty()) TextAction(s.delete, { app.change(e.code) { v -> v.copy(tables = v.tables.filter { it.id != t.id }, guests = v.guests.map { if (it.table == t.id) it.copy(table = null) else it }) }; edit = null }, icon = Icons.trash)
    }
  }
  seat?.let { id ->
    val rows = expected.filter { it.guest!!.table == null || it.guest.table == id }.sortedBy { sortKey(it.name) }
    Sheet({ seat = null }, e.tables.find { it.id == id }?.name) {
      if (rows.isEmpty()) Help(s.seatEmpty) else Group { rows.forEachIndexed { n, p -> if (n > 0) Line(); Box(Modifier.padding(horizontal = 16.dp)) { Toggle(p.name + if (heads(p) > 1) " (${heads(p)})" else "", p.guest!!.table == id, { on -> app.guest(e.code, p.guest.token) { it.copy(table = if (on) id else null) } }, Modifier.testTag("seat_person")) } } }
      PrimaryButton(s.done, { seat = null }, Modifier.fillMaxWidth().testTag("seat_done"))
    }
  }
}
