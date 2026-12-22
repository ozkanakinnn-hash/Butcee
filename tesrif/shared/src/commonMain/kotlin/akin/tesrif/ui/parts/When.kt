package akin.tesrif.ui.parts

import akin.tesrif.i18n.LocalStrings
import akin.tesrif.logic.dateText
import akin.tesrif.ui.theme.Icons
import akin.tesrif.ui.theme.LocalPalette
import akin.tesrif.ui.theme.LocalType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Takvim, uygulamanın dilinde ve Pazartesi ile başlar. */
@Composable
fun DateSheet(title: String, value: LocalDate?, today: LocalDate, onPick: (LocalDate?) -> Unit, onClose: () -> Unit, clear: String? = null) {
  val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  var month by remember { mutableStateOf((value ?: today).let { LocalDate(it.year, it.month, 1) }) }
  Sheet(onClose, title) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      IconAction(Icons.prev, s.prevMonth, { month = month.minus(1, DateTimeUnit.MONTH) })
      Text(dateText(month, s.en, weekday = false).substringAfter(' '), Modifier.weight(1f), style = type.strong, color = c.ink, textAlign = TextAlign.Center)
      IconAction(Icons.chevron, s.nextMonth, { month = month.plus(1, DateTimeUnit.MONTH) }, Modifier.testTag("next_month"))
    }
    Column {
      Row { (if (s.en) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su") else listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")).forEach { Text(it, Modifier.weight(1f).clearAndSetSemantics { }, style = type.label, color = c.muted, textAlign = TextAlign.Center) } }
      val first = month.minus(month.dayOfWeek.ordinal, DateTimeUnit.DAY)
      for (w in 0 until 6) {
        val days = (0 until 7).map { first.plus(w * 7 + it, DateTimeUnit.DAY) }
        if (days.none { it.month == month.month }) continue
        Row(Modifier.padding(top = 4.dp)) {
          for (d in days) Box(Modifier.weight(1f).height(46.dp), Alignment.Center) {
            if (d.month == month.month) {
              val on = d == value
              Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) c.nar else c.bg).then(if (d == today) Modifier.border(1.dp, c.narText, CircleShape) else Modifier)
                .selectable(on, role = Role.Button) { onPick(d); onClose() }.testTag("day_${d.day}").semantics { contentDescription = dateText(d, s.en) }, Alignment.Center) {
                Text(d.day.toString(), Modifier.clearAndSetSemantics { }, style = type.strong, color = if (on) c.onNar else if (d < today) c.muted else c.ink)
              }
            }
          }
        }
      }
    }
    if (clear != null && value != null) TextAction(clear, { onPick(null); onClose() })
  }
}

/** Saat ve dakikaya birer dokunuş; ara dakikalar için artır/azalt. */
@Composable
fun TimeSheet(title: String, value: LocalTime?, onPick: (LocalTime?) -> Unit, onClose: () -> Unit, clear: String? = null) {
  val s = LocalStrings.current; val c = LocalPalette.current; val type = LocalType.current
  var h by remember { mutableStateOf(value?.hour ?: 19) }; var m by remember { mutableStateOf(value?.minute ?: 0) }
  @Composable fun cell(text: String, on: Boolean, tag: String, modifier: Modifier, go: () -> Unit) = Box(modifier.height(46.dp).padding(3.dp).clip(akin.tesrif.ui.theme.Shape.card).background(if (on) c.nar else c.soft).selectable(on, role = Role.RadioButton, onClick = go).testTag(tag), Alignment.Center) { Text(text, style = type.strong, color = if (on) c.onNar else c.ink) }
  Sheet(onClose, title) {
    Text(s.hour, style = type.label, color = c.muted)
    Column { for (r in 0 until 4) Row { for (i in 0 until 6) { val v = r * 6 + i; cell(v.toString().padStart(2, '0'), v == h, "hour_$v", Modifier.weight(1f)) { h = v } } } }
    Text(s.minute, style = type.label, color = c.muted)
    Column { for (r in 0 until 2) Row { for (i in 0 until 6) { val v = (r * 6 + i) * 5; cell(v.toString().padStart(2, '0'), v == m, "minute_$v", Modifier.weight(1f)) { m = v } } } }
    PrimaryButton(s.done, { onPick(LocalTime(h, m)); onClose() }, Modifier.fillMaxWidth().testTag("time_done"))
    if (clear != null) TextAction(clear, { onPick(null); onClose() })
  }
}
