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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen() {
  val app = LocalApp.current; val s = LocalStrings.current; val set = app.user.settings; var ask by remember { mutableStateOf(false) }; var sources by remember { mutableStateOf(false) }; var password by remember { mutableStateOf("") }
  val email = app.user.session?.email
  Page(s.settings, app::back) {
    Head(s.account)
    Group { LinkRow(Icons.person, email ?: s.anonymous, if (email == null) s.anonymousText else s.synced, { app.open(Route.Account) }, Modifier.testTag("account")) }
    Head(s.language)
    Choices { listOf(null to s.system, "tr" to "Türkçe", "en" to "English").forEach { (v, l) -> Choice(l, set.language == v, { app.settings { it.copy(language = v) } }, Modifier.testTag("language_$v")) } }
    Head(s.theme)
    Choices { listOf(null to s.system, false to s.light, true to s.dark).forEach { (v, l) -> Choice(l, set.dark == v, { app.settings { it.copy(dark = v) } }, Modifier.testTag("dark_$v")) } }
    Toggle(s.calm, set.reduceMotion, { v -> app.settings { it.copy(reduceMotion = v) } })
    Head(s.currency)
    Choices { listOf("₺", "€", "$", "£", "₼").forEach { v -> Choice(v, set.currency == v, { app.settings { it.copy(currency = v) } }) } }
    Head(s.data)
    Group {
      if (app.events.isNotEmpty()) { LinkRow(Icons.share, s.backupMake, null, app::exportBackup, Modifier.testTag("backup"), chevron = false); Line() }
      LinkRow(Icons.refresh, s.backupRead, null, app::importBackup, Modifier.testTag("restore"), chevron = false); Line()
      LinkRow(Icons.trash, s.deleteAll, null, { password = ""; ask = true }, Modifier.testTag("delete_all"), chevron = false)
    }
    Head(s.about)
    Group {
      listOf(s.support to "/destek", s.privacy to "/gizlilik", s.terms to "/kosullar").forEach { (l, u) -> LinkRow(null, l, null, { app.platform.openUrl(app.site + u) }); Line() }
      LinkRow(null, s.sources, null, { sources = true })
    }
    Help(s.version(app.platform.appVersion))
  }
  if (sources) Sheet({ sources = false }, s.sources) { Text(s.sourcesText, style = LocalType.current.body, color = LocalPalette.current.ink) }
  if (ask) Confirm(s.deleteAllAsk, s.deleteAllText, s.delete, { ask = false; app.deleteEverything(password.ifEmpty { null }) {} }, { ask = false }, enabled = email == null || password.isNotEmpty(),
    extra = { if (email != null) Password(s.passwordAgain, password) { password = it } })
}

@Composable
private fun Password(label: String, value: String, hint: String? = null, set: (String) -> Unit) {
  var see by remember { mutableStateOf(false) }; val s = LocalStrings.current
  Field(label, value, set, hint = hint, keyboard = KeyboardType.Password, transform = if (see) VisualTransformation.None else PasswordVisualTransformation(), trailing = { IconAction(Icons.eye, s.showPassword, { see = !see }) }, tag = "password")
}

@Composable
fun AccountScreen() {
  val app = LocalApp.current; val s = LocalStrings.current; val mail = app.user.session?.email
  // Bu telefonda davet yoksa kişi büyük olasılıkla eski hesabına giriyordur
  var login by rememberSaveable { mutableStateOf(app.events.isEmpty()) }; var email by rememberSaveable { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var ask by remember { mutableStateOf(false) }
  Page(s.account, app::back) {
    if (mail != null) {
      Text(mail, style = LocalType.current.section, color = LocalPalette.current.ink); Help(s.synced)
      QuietButton(s.signOut, { ask = true }, Modifier.fillMaxWidth().testTag("sign_out"), enabled = !app.busy)
    } else {
      Choices { Choice(s.addEmail, !login, { login = false }, Modifier.testTag("mode_add")); Choice(s.signIn, login, { login = true }, Modifier.testTag("mode_login")) }
      Help(if (login) s.signInText else s.addEmailText)
      Field(s.email, email, { email = it.trim() }, max = 120, keyboard = KeyboardType.Email, tag = "email")
      Password(s.password, password, if (login) null else s.passwordHint) { password = it }
      PrimaryButton(if (login) s.signIn else s.addEmail, { if (!login && password.length < 8) app.message = s.fail(akin.tesrif.data.Fail.WEAK_PASSWORD) else if (login) app.signIn(email, password) { app.back() } else app.addEmail(email, password) { app.back() } },
        Modifier.fillMaxWidth().testTag("account_go"), enabled = !app.busy && email.isNotEmpty() && password.isNotEmpty())
      if (login) TextAction(s.forgot, { if (email.isEmpty()) app.message = s.forgotNeedEmail else app.resetPassword(email) }, Modifier.testTag("forgot"))
    }
  }
  if (ask) Confirm(s.signOutAsk, s.signOutText, s.signOut, { ask = false; app.signOut { app.back() } }, { ask = false })
}
