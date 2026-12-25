package com.example.ui.screens

import com.example.i18n.t
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.example.ui.theme.glassCard
import com.example.i18n.tx
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.hatimItems
import com.example.data.QuranData
import com.example.data.SurahInfo
import com.example.ui.components.AdBannerComponent

@Composable
fun QuranScreen(
  onSelectSurah: (SurahInfo) -> Unit,
  onNavigateBack: () -> Unit,
  onOpenPage: (Int) -> Unit = {},
  initialTab: Int = 0,
  showBack: Boolean = true,
  onOpenQuranAudio: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  var tab by remember { androidx.compose.runtime.mutableIntStateOf(initialTab) }
  val hatim = com.example.ui.components.rememberHatimState()
  val context = androidx.compose.ui.platform.LocalContext.current
  val bookmark = remember(tab) { com.example.data.HatimStore(context).bookmarkPage }
  val lastPage = remember(tab) { com.example.data.HatimStore(context).lastPage.coerceIn(1, 604) }
  val gold = androidx.compose.ui.graphics.Color(0xFFE9C46A)
  val amiri = remember { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.amiri_bold)) }
  BackHandler { onNavigateBack() }
  var searchQuery by remember { mutableStateOf("") }

  val filteredSurahs = remember(searchQuery) {
    if (searchQuery.isBlank()) QuranData.surahs
    else QuranData.surahs.filter {
      it.nameTurkish.contains(searchQuery, ignoreCase = true) ||
        it.meaningTurkish.contains(searchQuery, ignoreCase = true) ||
        com.example.data.QuranData.meaningOf(it).contains(searchQuery, ignoreCase = true) ||
        it.juzRangeStr.contains(searchQuery, ignoreCase = true) ||
        it.number.toString() == searchQuery.trim()
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("quran_screen")
  ) {
    // Header
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = if (showBack) 8.dp else 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (showBack) {
          IconButton(onClick = onNavigateBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t("Geri"), tint = com.example.ui.theme.Midnight.text)
          }
          Spacer(modifier = Modifier.width(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            painter = painterResource(R.drawable.ic_quran_mushaf),
            contentDescription = null,
            tint = gold,
            modifier = Modifier.size(26.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = t("Kur'an-ı Kerîm"),
              fontSize = 26.sp,
              fontWeight = FontWeight.Bold,
              color = com.example.ui.theme.Midnight.text
            )
            Text(
              text = t("114 Sure • 30 Cüz • Orijinal Sıralama"),
              style = MaterialTheme.typography.bodySmall,
              color = com.example.ui.theme.Midnight.text2
            )
          }
        }
      }
    }

    // Sureler | Hatim Takibi
    item { com.example.ui.components.QuranTabSelector(tab) { tab = it } }
    if (tab == 1) {
      hatimItems(hatim, onOpenPage)
      return@LazyColumn
    }

    // Kaldığınız yerden devam + yer imi
    item {
      Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).glassCard(20.dp, glow = true)
          .clickable { onOpenPage(lastPage) }.padding(16.dp).testTag("quran_resume_card")
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(if (lastPage > 1) t("Kaldığınız yerden devam edin") else t("Okumaya başlayın"),
              fontSize = 16.sp, fontWeight = FontWeight.Bold, color = com.example.ui.theme.Midnight.text)
            Text(tx("Sayfa $lastPage / 604", "Page $lastPage / 604"), fontSize = 13.sp, color = com.example.ui.theme.Midnight.text2)
          }
          Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = com.example.ui.theme.Midnight.light)
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(com.example.ui.theme.Midnight.well)) {
          Box(Modifier.fillMaxWidth(lastPage / 604f).height(6.dp).clip(CircleShape).background(com.example.ui.theme.Midnight.selectedBrush))
        }
        if (bookmark > 0) {
          Spacer(Modifier.height(10.dp))
          ResumeChip(tx("Yer imi • s. $bookmark", "Bookmark • p. $bookmark"), Modifier) { onOpenPage(bookmark) }
        }
      }
    }
    if (onOpenQuranAudio != null) item {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).glassCard(20.dp)
          .clickable(onClick = onOpenQuranAudio).padding(horizontal = 16.dp, vertical = 14.dp).testTag("quran_listen_card"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(painterResource(R.drawable.ic_hub_quran), null, tint = gold, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
          Text(t("Kur'an Dinle"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = com.example.ui.theme.Midnight.text)
          Text(t("Hatim tilaveti, uygulama içinde"), fontSize = 12.sp, color = com.example.ui.theme.Midnight.text2)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = com.example.ui.theme.Midnight.light)
      }
    }

    // Search bar
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(t("Sure, cüz veya anlam ara"), maxLines = 1) },
        leadingIcon = {
          Icon(imageVector = Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = {
          if (searchQuery.isNotBlank()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(imageVector = Icons.Default.Clear, contentDescription = t("Temizle"))
            }
          }
        },
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .testTag("search_surah_input"),
        shape = RoundedCornerShape(14.dp)
      )
    }

    // Surahs count subtitle
    item {
      Text(
        text = if (com.example.i18n.AppLanguage.isEnglish) "Surahs in Quran order (${filteredSurahs.size})" else "Kur'an Sırasına Göre Sureler (${filteredSurahs.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = com.example.ui.theme.Midnight.light,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
      )
    }

    // Surah Items
    items(filteredSurahs) { surah ->
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .glassCard(18.dp)
          .clickable { onSelectSurah(surah) }
          .testTag("surah_item_${surah.number}")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          // Left: Sequence Number & Name
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(com.example.ui.theme.Midnight.well)
                .border(1.dp, com.example.ui.theme.Midnight.border, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "${surah.number}",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = com.example.ui.theme.Midnight.light
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = surah.nameTurkish,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                  color = com.example.ui.theme.Midnight.text
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Cüz indicator badge requested by user
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(com.example.ui.theme.Midnight.well)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                  Text(
                    text = com.example.data.QuranData.juzLabel(surah),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = com.example.ui.theme.Midnight.light
                  )
                }
              }

              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = if (com.example.i18n.AppLanguage.isEnglish) "${com.example.data.QuranData.meaningOf(surah)} • ${surah.totalVerses} verses • ${if (surah.revelationType.startsWith("Mek")) "Meccan" else "Medinan"}"
                  else "${surah.meaningTurkish} • ${surah.totalVerses} Ayet • ${surah.revelationType}",
                fontSize = 11.sp,
                color = com.example.ui.theme.Midnight.text2
              )
            }
          }

          // Right: Arabic Calligraphy
          Text(
            text = surah.nameArabic,
            fontSize = 21.sp,
            fontFamily = amiri,
            color = gold
          )
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun ResumeChip(label: String, modifier: Modifier, onClick: () -> Unit) {
  Text(
    text = label,
    fontSize = 12.sp,
    fontWeight = FontWeight.Bold,
    color = com.example.ui.theme.Midnight.light,
    maxLines = 1,
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(com.example.ui.theme.Midnight.well)
      .clickable { onClick() }
      .padding(horizontal = 12.dp, vertical = 10.dp)
  )
}
