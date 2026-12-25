package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.tx
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard

/** Alt ekran: geri düğmeli başlık + içerik (Midnight). */
@Composable
fun MidnightSubScreen(
  title: String,
  onBack: () -> Unit,
  actions: @Composable RowScope.() -> Unit = {},
  content: @Composable () -> Unit
) {
  Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tx("Geri", "Back"), tint = Midnight.light)
      }
      Text(title, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Midnight.text,
        maxLines = 1, overflow = TextOverflow.Ellipsis)
      actions()
    }
    Box(Modifier.weight(1f)) { content() }
  }
}

/** Başlıklı cam kart bölümü. */
@Composable
fun MidnightSection(
  title: String,
  modifier: Modifier = Modifier,
  trailing: @Composable (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  Column(modifier.fillMaxWidth().glassCard().padding(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
      trailing?.invoke()
    }
    Spacer(Modifier.padding(top = 10.dp))
    content()
  }
}
