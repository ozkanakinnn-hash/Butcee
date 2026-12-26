package com.example.ui.screens

import com.example.ui.theme.glassCard
import com.example.i18n.t
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.CalendarMonth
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.PrayerTimes
import com.example.data.RamadanMenu
import com.example.data.RamadanMenus
import com.example.ui.components.AdBannerComponent
import com.example.ui.components.FastingTrackerSection
import com.example.ui.components.RamadanRemindersSection
import com.example.ui.components.PrivacyFooter
import java.util.Calendar

@Composable
fun MenusScreen(
  prefs: AppPreferences,
  prayerTimes: PrayerTimes? = null,
  onOpenFastingTracker: () -> Unit = {},
  onOpenRamadanCalendar: () -> Unit = {},
  onOpenToday: () -> Unit = {},
  onOpenRecipes: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  // Yalnızca günün menüsü: Ramazan'da Ramazan'ın günü, diğer aylarda yılın günü
  val ramadanDay = remember { com.example.data.RamadanCalendar.dayOfRamadan() }
  val showIftarMenu = remember {
    ramadanDay != null || prefs.getFastingDates().contains(com.example.data.RamadanCalendar.dateKey(Calendar.getInstance()))
  }
  val selectedDay = remember { ramadanDay ?: Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
  val currentMenu: RamadanMenu = remember(selectedDay) {
    RamadanMenus.getMenuForDay(selectedDay)
  }

  // Fasting Duration & Progress Calculation
  val imsakStr = prayerTimes?.imsak ?: "05:45"
  val aksamStr = prayerTimes?.aksam ?: "18:45"

  val (durationHours, durationMinutes, progressFloat, progressPercentStr, statusMessage) = remember(imsakStr, aksamStr) {
    calculateFastingStats(imsakStr, aksamStr)
  }

  val animatedProgress by animateFloatAsState(
    targetValue = progressFloat,
    label = "fasting_progress_bar"
  )

  val dailyMotivationalQuote = remember(selectedDay) {
    getMotivationalQuoteForDay(selectedDay)
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("ramadan_guide_screen")
  ) {
    // 1. Header
    item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            painter = painterResource(R.drawable.ic_ramadan_guide),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = t("Ramazan Rehberi"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${prefs.province} / ${prefs.district} • " + t("Orucun faydaları, iftar & sahur önerileri ve günün menüsü"),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    // 1b. Ramazan takibi: bugün, 30 günlük takvim, tarifler
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GuideAction(if (ramadanDay != null) com.example.i18n.tx("Bugün\n$ramadanDay. gün", "Today\nDay $ramadanDay") else com.example.i18n.tx("Bugün", "Today"),
          androidx.compose.material.icons.Icons.Filled.Today, Modifier.weight(1f).testTag("guide_today"), onOpenToday)
        GuideAction(com.example.i18n.tx("30 Gün\nTakvim", "30-Day\nCalendar"), androidx.compose.material.icons.Icons.Filled.CalendarMonth, Modifier.weight(1f).testTag("guide_calendar"), onOpenRamadanCalendar)
        GuideAction(com.example.i18n.tx("Tarifler\n& Menü", "Recipes\n& Menu"), androidx.compose.material.icons.Icons.Filled.Restaurant, Modifier.weight(1f).testTag("guide_recipes"), onOpenRecipes)
      }
    }

    // 2. DAILY FASTING STATISTICS & PROGRESS CARD
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Default.Schedule,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp)
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = t("Bugünkü Oruç Süresi"),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = "$durationHours Saat $durationMinutes Dakika",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary
                )
              }
            }

            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF2D5A43))
                .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
              Text(
                text = progressPercentStr,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          // Live Animated Progress Bar
          LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(6.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
          )

          Spacer(modifier = Modifier.height(10.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "İmsak: $imsakStr",
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              text = statusMessage,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary
            )
            Text(
              text = "İftar: $aksamStr",
              fontSize = 11.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    // 2a. ORUÇ TAKİBİ
    item {
      FastingTrackerSection(
        prefs = prefs,
        onOpenFastingTracker = onOpenFastingTracker
      )
    }

    // 2b. SAHUR & İFTAR HATIRLATICILARI
    item {
      RamadanRemindersSection(prefs = prefs)
    }

    // 3. MOTIVATIONAL DAILY SENTENCE (GÜNÜN MOTİVE EDİCİ CÜMLESİ)
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        )
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Text("", fontSize = 18.sp)
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = t("Günün Manevi İlhamı & Motivasyonu"),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "“$dailyMotivationalQuote”",
              fontSize = 12.sp,
              fontStyle = FontStyle.Italic,
              lineHeight = 17.sp,
              color = MaterialTheme.colorScheme.onPrimaryContainer
            )
          }
        }
      }
    }

    // 3b. ORUCUN FAYDALARI (Dini / Tıbbi)
    item { com.example.ui.components.FastingBenefitsSection() }

    // 3c. İFTAR & SAHUR'DA DİKKAT EDİLMESİ GEREKENLER
    item {
      com.example.ui.components.TipsListSection(
        title = t("İftarda Dikkat Edilmesi Gerekenler"),
        emoji = "",
        tips = com.example.data.FastingKnowledge.iftarTips,
        testTag = "iftar_tips_card"
      )
    }
    item {
      com.example.ui.components.TipsListSection(
        title = t("Sahurda Dikkat Edilmesi Gerekenler"),
        emoji = "",
        tips = com.example.data.FastingKnowledge.sahurTips,
        testTag = "sahur_tips_card"
      )
    }

    // 4-5. GÜNÜN İFTAR MENÜ ÖNERİSİ: yalnızca Ramazan'da veya bugün oruç planlandıysa
    // 4. GÜNÜN MENÜSÜ BAŞLIĞI (yalnızca bugünün menüsü)
    if (showIftarMenu) item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp)
      ) {
        Text(
          text = t("Günün İftar Menü Önerisi"),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground
        )
        Text(
          text = if (ramadanDay != null) {
            if (com.example.i18n.AppLanguage.isEnglish) "Iftar menu • Day $ramadanDay of Ramadan" else "İftar menüsü • Ramazan'ın $ramadanDay. günü"
          } else t("Bugün için planladığınız oruca iftar önerisi"),
          fontSize = 11.sp,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold
        )
      }
    }

    // 5. TODAY'S EXCLUSIVE MENU ITEMS (Clean, elegant 4 courses)
    if (showIftarMenu) item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          MenuCourseRow(
            course = com.example.data.Course.SOUP,
            category = "Çorba / Başlangıç",
            dish = currentMenu.soup
          )

          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
          Spacer(modifier = Modifier.height(12.dp))

          MenuCourseRow(
            course = com.example.data.Course.MAIN,
            category = "Ana Yemek",
            dish = currentMenu.mainDish
          )

          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
          Spacer(modifier = Modifier.height(12.dp))

          MenuCourseRow(
            course = com.example.data.Course.SIDE,
            category = "Yan Lezzet & Salata",
            dish = currentMenu.sideDish
          )

          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), thickness = 0.5.dp)
          Spacer(modifier = Modifier.height(12.dp))

          MenuCourseRow(
            course = com.example.data.Course.DESSERT,
            category = "Tatlı & İkram",
            dish = currentMenu.dessert
          )
        }
      }
    }

    // 5b. GÜNÜN SAHUR MENÜ ÖNERİSİ (iftar menüsüyle aynı koşulda)
    if (showIftarMenu) item {
      com.example.ui.components.SahurMenuCard(
        menu = com.example.data.SahurMenus.forDay(selectedDay),
        imsakTime = prayerTimes?.imsak?.let { com.example.data.PrayerTimeUtils.cleanTimeString(it) },
        ramadanDay = ramadanDay
      )
    }

    // 6. HEALTHY IFTAR & SAHUR RECOMMENDATION
    item {
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Lightbulb,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = t("Şifalı İftar & Sahur Önerisi"),
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = getHealthTipForDay(currentMenu.day),
              fontSize = 11.sp,
              lineHeight = 16.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    // 7. AdMob Banner
    item {
      AdBannerComponent()
    }

    // 8. Footer
    item {
      PrivacyFooter()
    }
  }
}

@Composable
private fun MenuCourseRow(
  course: com.example.data.Course,
  category: String,
  dish: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    com.example.ui.screens.RecipeIcon(course, size = 40.dp)
    Spacer(modifier = Modifier.width(14.dp))
    Column {
      Text(
        text = category,
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = dish,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

private data class FastingStats(
  val durationHours: Int,
  val durationMinutes: Int,
  val progressFloat: Float,
  val progressPercentStr: String,
  val statusMessage: String
)

private fun calculateFastingStats(imsakStr: String, aksamStr: String): FastingStats {
  val imsakParts = imsakStr.split(":").mapNotNull { it.toIntOrNull() }
  val aksamParts = aksamStr.split(":").mapNotNull { it.toIntOrNull() }

  val imsakMinutes = if (imsakParts.size == 2) imsakParts[0] * 60 + imsakParts[1] else 5 * 60 + 45
  val aksamMinutes = if (aksamParts.size == 2) aksamParts[0] * 60 + aksamParts[1] else 18 * 60 + 45

  val totalDurationMin = (aksamMinutes - imsakMinutes).coerceAtLeast(60)
  val hours = totalDurationMin / 60
  val mins = totalDurationMin % 60

  val cal = Calendar.getInstance()
  val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

  return when {
    nowMinutes < imsakMinutes -> {
      val minToImsak = imsakMinutes - nowMinutes
      FastingStats(
        durationHours = hours,
        durationMinutes = mins,
        progressFloat = 0f,
        progressPercentStr = "%0",
        statusMessage = "Sahur Vakti • İmsaka ${minToImsak / 60} sa ${minToImsak % 60} dk"
      )
    }
    nowMinutes >= aksamMinutes -> {
      FastingStats(
        durationHours = hours,
        durationMinutes = mins,
        progressFloat = 1.0f,
        progressPercentStr = "%100",
        statusMessage = "Bugünkü Oruç Tamamlandı"
      )
    }
    else -> {
      val passed = (nowMinutes - imsakMinutes).toFloat()
      val fraction = (passed / totalDurationMin).coerceIn(0f, 1f)
      val percent = (fraction * 100).toInt()
      val remaining = aksamMinutes - nowMinutes
      FastingStats(
        durationHours = hours,
        durationMinutes = mins,
        progressFloat = fraction,
        progressPercentStr = com.example.i18n.percent(percent),
        statusMessage = "İftara ${remaining / 60} sa ${remaining % 60} dk kaldı"
      )
    }
  }
}

private fun getMotivationalQuoteForDay(day: Int): String {
  val quotes = listOf(
    "Oruç, bedenin sabrı, ruhun huzurudur. Sabrettiğin her an cennet kapılarından biri olan Reyyân'a bir adımdır.",
    "Açlık nefsin terbiyesi, tokluk ise şükrün kapısıdır. Bugün tuttuğun oruç yarın kalbine nur olsun.",
    "Sabır ile kılınan namaz ve tutulan oruç, kul ile Rabbi arasındaki en samimi sırdır.",
    "Oruç sadece mideyi değil; gözü, dili, kulağı ve kalbi de kötülüklerden koruma kalkanıdır.",
    "Bir tas çorbanın, bir yudum suyun kıymetini öğreten oruç; zengini fakirle, kalbi merhametle buluşturur.",
    "Göz açıp kapayıncaya kadar geçen ömürde, Ramazan'ın her anı ebedi bir kazanç mevsimidir.",
    "İftar vaktinde gökyüzüne açılan eller boş çevrilmez; dualarınız kabul, orucunuz makbul olsun."
  )
  return quotes[(day - 1) % quotes.size]
}

private fun getHealthTipForDay(day: Int): String {
  val tips = listOf(
    "İftarda orucunuzu hurma ve ılık suyla açıp 10-15 dakika bekledikten sonra ana yemeğe geçmeniz sindirimi kolaylaştırır.",
    "Sahurda bol protein (yumurta, peynir) ve lifli gıdalar tüketerek gün boyu tokluk sağlayabilirsiniz.",
    "İftar ile sahur arasında en az 2-2.5 litre su içmeyi ve çay-kahve tüketimini sınırlandırmayı ihmal etmeyiniz.",
    "Sahurda aşırı tuzlu ve baharatlı yiyeceklerden kaçınmak, gün içinde susuzluk hissini önemli ölçüde azaltır.",
    "Yemekleri yavaş yiyip iyice çiğnemek mide kramplarını ve ani tansiyon değişimlerini önler.",
    "İftardan 1-2 saat sonra yapacağınız hafif tempolu 20 dakikalık bir yürüyüş metabolizmayı canlandırır.",
    "Tatlı ihtiyacınızı ağır şerbetliler yerine sütlü tatlılar veya taze meyveyle karşılamak kan şekeri dengesini korur."
  )
  return tips[(day - 1) % tips.size]
}

@Composable
private fun GuideAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
  Column(
    modifier.glassCard(radius = 18.dp).then(Modifier.clickable(onClick = onClick)).padding(vertical = 12.dp, horizontal = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Icon(icon, contentDescription = null, tint = com.example.ui.theme.Midnight.light, modifier = Modifier.size(24.dp))
    Spacer(Modifier.height(4.dp))
    Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = com.example.ui.theme.Midnight.text,
      textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 15.sp)
  }
}
