package akin.tesrif.ui.parts

import akin.tesrif.i18n.LocalStrings
import akin.tesrif.ui.theme.Icons
import akin.tesrif.ui.theme.LocalPalette
import akin.tesrif.ui.theme.LocalType
import akin.tesrif.ui.theme.Shape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Gutter = 20.dp

/** Ekrandaki tek ana eylem. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
  val c = LocalPalette.current
  Button(onClick, modifier.heightIn(min = 54.dp), enabled = enabled, shape = Shape.control, colors = ButtonDefaults.buttonColors(c.nar, c.onNar, c.soft, c.muted), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) { ButtonContent(text, icon) }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = LocalPalette.current.ink, enabled: Boolean = true) {
  val c = LocalPalette.current
  Surface(onClick, modifier.heightIn(min = 50.dp), enabled = enabled, shape = Shape.control, color = c.surface, contentColor = if (enabled) tint else c.muted, border = BorderStroke(1.dp, c.line)) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), Arrangement.Center, Alignment.CenterVertically) { ButtonContent(text, icon) }
  }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?) {
  if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(9.dp)) }
  // Büyük yazı ayarında sözcük bölünmesin: tek satıra sığana kadar küçülür
  val style = LocalType.current.strong
  BasicText(text, style = style.copy(color = LocalContentColor.current, textAlign = TextAlign.Center), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp))
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalPalette.current.narText, icon: ImageVector? = null, enabled: Boolean = true) {
  Row(modifier.heightIn(min = 48.dp).clip(Shape.control).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
    if (icon != null) { Icon(icon, null, Modifier.size(20.dp), color); Spacer(Modifier.width(8.dp)) }
    Text(text, style = LocalType.current.strong, color = if (enabled) color else LocalPalette.current.muted)
  }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = LocalPalette.current.ink, enabled: Boolean = true) {
  IconButton(onClick, modifier.size(48.dp), enabled = enabled) { Icon(icon, label, Modifier.size(23.dp), if (enabled) tint else LocalPalette.current.line) }
}

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val c = LocalPalette.current
  Box(modifier.heightIn(min = 44.dp).clip(Shape.pill).background(if (selected) c.nar else c.soft).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), Alignment.Center) {
    Text(text, style = LocalType.current.strong.copy(fontSize = 15.sp), color = if (selected) c.onNar else c.ink, textAlign = TextAlign.Center)
  }
}
@Composable fun Choices(modifier: Modifier = Modifier, content: @Composable () -> Unit) = FlowRow(modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { content() }

@Composable
fun Empty(title: String, body: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit = {}) {
  val c = LocalPalette.current; val type = LocalType.current
  Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
    Text(title, Modifier.semantics { heading() }, style = type.title, color = c.ink, textAlign = TextAlign.Center)
    Text(body, Modifier.widthIn(max = 380.dp), style = type.body, color = c.muted, textAlign = TextAlign.Center)
    content()
  }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
  Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (onBack != null) IconAction(Icons.back, LocalStrings.current.back, onBack, Modifier.testTag("back"))
    Text(title, Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() }, style = LocalType.current.section, color = LocalPalette.current.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    actions()
  }
}

/** Kaydırılan düzenleme sayfası; klavye açılınca alanlar görünür kalır. */
@Composable
fun Page(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, spacing: Int = 16, content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.imePadding()) {
    TopBar(title, onBack, actions = actions)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = Gutter, end = Gutter, top = 8.dp, bottom = 32.dp), Arrangement.spacedBy(spacing.dp), content = content)
  }
}

@Composable fun Head(text: String, modifier: Modifier = Modifier) = Text(text, modifier.semantics { heading() }, style = LocalType.current.section, color = LocalPalette.current.ink)
@Composable fun Help(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.muted) = Text(text, modifier, style = LocalType.current.small, color = color)

@Composable
fun Field(
  label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, max: Int = 80, lines: Int = 1, hint: String? = null, help: String? = null, error: String? = null,
  keyboard: KeyboardType = KeyboardType.Text, caps: KeyboardCapitalization = KeyboardCapitalization.Sentences, transform: VisualTransformation = VisualTransformation.None, trailing: (@Composable () -> Unit)? = null, tag: String? = null,
) {
  val c = LocalPalette.current; val type = LocalType.current
  Column(modifier, Arrangement.spacedBy(6.dp)) {
    Text(label, style = type.label, color = c.ink)
    OutlinedTextField(value, { onChange(it.take(max)) }, Modifier.fillMaxWidth().semantics { contentDescription = label }.then(if (tag != null) Modifier.testTag(tag) else Modifier), textStyle = type.body.copy(color = c.ink),
      placeholder = hint?.let { { Text(it, style = type.body, color = c.muted.copy(alpha = .75f)) } }, singleLine = lines == 1, minLines = lines, isError = error != null, shape = Shape.control, visualTransformation = transform, trailingIcon = trailing,
      keyboardOptions = KeyboardOptions(capitalization = if (keyboard == KeyboardType.Text) caps else KeyboardCapitalization.None, keyboardType = keyboard, autoCorrectEnabled = if (keyboard == KeyboardType.Text) null else false),
      colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = c.surface, unfocusedContainerColor = c.surface, errorContainerColor = c.surface, focusedBorderColor = c.narText, unfocusedBorderColor = c.line, errorBorderColor = c.narText, cursorColor = c.narText, errorCursorColor = c.narText))
    (error ?: help)?.let { Help(it, color = if (error != null) c.narText else c.muted) }
  }
}

/** Dokununca seçim açan alan (tarih, saat gibi). */
@Composable
fun PickField(label: String, value: String?, hint: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = Icons.calendar) {
  val c = LocalPalette.current; val type = LocalType.current
  Column(modifier, Arrangement.spacedBy(6.dp)) {
    Text(label, style = type.label, color = c.ink)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(Shape.control).background(c.surface).border(1.dp, c.line, Shape.control).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
      if (icon != null) Icon(icon, null, Modifier.size(20.dp), c.muted)
      Text(value ?: hint, style = type.body, color = if (value == null) c.muted else c.ink)
    }
  }
}

@Composable
fun Toggle(title: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, text: String? = null) {
  val c = LocalPalette.current; val type = LocalType.current
  Row(modifier.fillMaxWidth().clip(Shape.control).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, style = type.strong, color = c.ink); if (text != null) Help(text) }
    Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = c.nar, checkedThumbColor = c.onNar, uncheckedTrackColor = c.soft, uncheckedThumbColor = c.muted, uncheckedBorderColor = c.line))
  }
}

/** Ayrıntıya giden satır: simge, ad, özet. [alert] eksik bilgi demektir. */
@Composable
fun LinkRow(icon: ImageVector?, title: String, value: String?, onClick: () -> Unit, modifier: Modifier = Modifier, alert: Boolean = false, chevron: Boolean = true) {
  val c = LocalPalette.current; val type = LocalType.current
  Row(modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    if (icon != null) Icon(icon, null, Modifier.size(23.dp), c.narText)
    Column(Modifier.weight(1f)) {
      Text(title, style = type.strong, color = c.ink)
      if (!value.isNullOrEmpty()) Text(value, style = type.small, color = if (alert) c.narText else c.muted, maxLines = 5, overflow = TextOverflow.Ellipsis)
    }
    if (chevron) Icon(Icons.chevron, null, Modifier.size(20.dp), c.muted)
  }
}
/** Satırları tek yüzeyde toplar. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  val c = LocalPalette.current
  Column(modifier.fillMaxWidth().clip(Shape.panel).background(c.surface).border(1.dp, c.line, Shape.panel), content = content)
}
@Composable fun Line() = Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 1.dp, max = 1.dp).background(LocalPalette.current.line.copy(alpha = .6f)))

@Composable
fun Badge(text: String, color: Color, back: Color, modifier: Modifier = Modifier) = Text(text, modifier.clip(Shape.pill).background(back).padding(horizontal = 11.dp, vertical = 4.dp), style = LocalType.current.label, color = color)

@Composable
fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
  val c = LocalPalette.current; val s = LocalStrings.current
  Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = LocalType.current.strong, color = c.ink)
    IconAction(Icons.minus, "$label: ${s.less1}", { onChange((value - 1).coerceIn(range)) }, enabled = value > range.first)
    Text(value.toString(), Modifier.widthIn(min = 36.dp), style = LocalType.current.section, color = c.ink, textAlign = TextAlign.Center)
    IconAction(Icons.plus, "$label: ${s.more1}", { onChange((value + 1).coerceIn(range)) }, enabled = value < range.last)
  }
}

/** Alt pencere ayrı bir Android penceresidir; kabuk, etiketleri cihaz denemesine açan niteliği buradan verir. */
val LocalSheetModifier = androidx.compose.runtime.staticCompositionLocalOf<Modifier> { Modifier }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
  val c = LocalPalette.current
  ModalBottomSheet(onClose, LocalSheetModifier.current, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg, contentColor = c.ink) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(start = Gutter, end = Gutter, bottom = 24.dp), Arrangement.spacedBy(14.dp)) {
      if (title != null) Head(title)
      content()
    }
  }
}

@Composable
fun Confirm(title: String, text: String, action: String, onYes: () -> Unit, onNo: () -> Unit, extra: @Composable () -> Unit = {}, enabled: Boolean = true) {
  val c = LocalPalette.current; val s = LocalStrings.current
  AlertDialog(onNo, containerColor = c.surface, titleContentColor = c.ink, textContentColor = c.muted, title = { Text(title, style = LocalType.current.section) }, text = { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { Text(text, style = LocalType.current.body); extra() } },
    confirmButton = { TextAction(action, onYes, Modifier.testTag("confirm"), enabled = enabled) }, dismissButton = { TextAction(s.cancel, onNo, color = c.ink) })
}
