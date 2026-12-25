package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GoldRates
import com.example.i18n.tx
import com.example.ui.components.AdBannerComponent
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import com.example.ui.theme.wellBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

/** Dinî ölçüler (Diyanet İşleri Başkanlığı Din İşleri Yüksek Kurulu kararları). */
object ReligiousAmounts {
  /** 2026 Ramazanı → 2027 Ramazanı için açıklanan asgari fitre / günlük fidye (TL). */
  const val FITRE_TL = 240.0
  const val FITRE_YEAR = "2026–2027"
  /** Zekât nisabı: 20 miskal = 80,18 gram altın; oran kırkta bir (%2,5). */
  const val NISAB_GOLD_GRAMS = 80.18
  const val ZAKAT_RATE = 0.025

  /** Darphane ölçüleri: 22 ayar (binde 916,6) ziynet altınlarının içindeki saf altın (gram). */
  const val PURE_22 = 0.9166
  const val PURE_14 = 0.585
  const val QUARTER_GRAMS = 1.754 * PURE_22
  const val HALF_GRAMS = 3.508 * PURE_22
  const val FULL_GRAMS = 7.016 * PURE_22

  fun fitre(people: Int, perPerson: Double = FITRE_TL) = people.coerceAtLeast(0) * perPerson
  fun fidye(days: Int, perDay: Double = FITRE_TL) = days.coerceAtLeast(0) * perDay

  /** @return null: nisaba ulaşmıyor; aksi halde verilecek zekât (TL). */
  fun zakat(netAssetsTl: Double, goldGramPriceTl: Double): Double? {
    if (goldGramPriceTl <= 0) return null
    val nisab = NISAB_GOLD_GRAMS * goldGramPriceTl
    return if (netAssetsTl >= nisab) netAssetsTl * ZAKAT_RATE else null
  }
}

private fun money(v: Double, decimals: Int = 0): String =
  NumberFormat.getNumberInstance(Locale.forLanguageTag("tr")).apply { maximumFractionDigits = decimals; roundingMode = java.math.RoundingMode.HALF_UP }.format(v) + " TL"

/** "5.250,75" (Türkçe) ve "5250.75" (nokta ondalık) yazımlarını da doğru okur; "5.250" binlik ayraç sayılır. */
internal fun parseAmount(s: String): Double {
  val t = s.trim()
  val normalized = when {
    t.contains(',') -> t.replace(".", "").replace(",", ".")
    Regex("""^\d+\.\d{1,2}$""").matches(t) -> t
    else -> t.replace(".", "")
  }
  return normalized.toDoubleOrNull() ?: 0.0
}

private fun clean(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' }.take(15)

@Composable
fun CalculatorsScreen(onNavigateBack: () -> Unit) {
  BackHandler { onNavigateBack() }
  var tab by rememberSaveable { mutableIntStateOf(0) }
  val holder = rememberSaveableStateHolder()
  Column(Modifier.fillMaxSize().imePadding().testTag("calculators_screen")) {
    MidnightSubScreen(tx("Fitre • Fidye • Zekât", "Fitrah • Fidyah • Zakat"), onBack = onNavigateBack) {
      Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).wellBox(16.dp).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(tx("Fitre", "Fitrah"), tx("Fidye", "Fidyah"), tx("Zekât", "Zakat")).forEachIndexed { i, s ->
            val on = tab == i
            Box(
              Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                .background(if (on) Midnight.accent else Color.Transparent)
                .selectable(selected = on, role = Role.Tab) { tab = i }.testTag("calc_tab_$i"),
              contentAlignment = Alignment.Center
            ) { Text(s, color = if (on) Color.White else Midnight.text2, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
          }
        }
        // Sekme değişince yazılan tutarlar kaybolmasın
        holder.SaveableStateProvider(tab) {
          when (tab) {
            0 -> FitreTab()
            1 -> FidyeTab()
            else -> ZakatTab()
          }
        }
      }
    }
  }
}

/** Sonuç üstte sabit durur; alanlar altında kayar, yazarken sonuç hep görünür. */
@Composable
private fun CalcLayout(label: String, value: String, note: String?, fields: @Composable () -> Unit) {
  Column(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).glassCard(18.dp, glow = true).padding(horizontal = 16.dp, vertical = 12.dp)) {
      Text(label, fontSize = 13.sp, color = Midnight.text2)
      Text(value, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = Midnight.light, modifier = Modifier.testTag("calc_result"))
      if (note != null) Text(note, fontSize = 13.sp, lineHeight = 18.sp, color = Midnight.text2)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      fields()
      Text(
        tx("Fitre ve fidye tutarı, Diyanet İşleri Başkanlığı Din İşleri Yüksek Kurulu'nun açıkladığı asgari ölçüdür; imkânı olanın daha fazla vermesi tavsiye edilir. Kesin bilgi için müftülüğe danışınız.",
          "The fitrah and fidyah amounts are the minimums announced by Türkiye's High Board of Religious Affairs; those who can are encouraged to give more. Ask your local mufti for a definitive answer."),
        fontSize = 12.sp, lineHeight = 17.sp, color = Midnight.text2
      )
      AdBannerComponent()
    }
  }
}

@Composable
private fun Info(text: String) = Text(text, color = Midnight.text, fontSize = 14.sp, lineHeight = 20.sp)

/** Solda ad ve TL karşılığı, sağda miktar. */
@Composable
private fun AmountRow(label: String, unit: String, value: String, tag: String, equivalent: Double? = null, onChange: (String) -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Column(Modifier.weight(1f)) {
      Text(label, color = Midnight.text, fontSize = 15.sp, lineHeight = 20.sp)
      if (equivalent != null && equivalent > 0) Text("= " + money(equivalent), color = Midnight.light, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("${tag}_tl"))
    }
    OutlinedTextField(
      value = value, onValueChange = { onChange(clean(it)) }, singleLine = true,
      placeholder = { Text("0", color = Midnight.text2) }, suffix = { Text(unit, color = Midnight.text2, fontSize = 13.sp) },
      shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      modifier = Modifier.width(148.dp).testTag(tag).semantics { contentDescription = label }
    )
  }
}

/** Kişi / gün sayısı: eksi, sayı, artı. */
@Composable
private fun CountRow(label: String, value: String, tag: String, onChange: (String) -> Unit) {
  val n = value.toIntOrNull() ?: 0
  Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(label, color = Midnight.text, fontSize = 15.sp, lineHeight = 20.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { onChange((n - 1).coerceAtLeast(1).toString()) }, modifier = Modifier.testTag("${tag}_minus").semantics { contentDescription = tx("Azalt", "Decrease") }) {
        Text("−", fontSize = 22.sp, color = Midnight.light)
      }
      OutlinedTextField(value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(4)) }, singleLine = true, shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag(tag).semantics { contentDescription = label })
      OutlinedButton(onClick = { onChange((n + 1).coerceAtMost(9999).toString()) }, modifier = Modifier.testTag("${tag}_plus").semantics { contentDescription = tx("Artır", "Increase") }) {
        Text("+", fontSize = 22.sp, color = Midnight.light)
      }
    }
  }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
  Column(Modifier.fillMaxWidth().glassCard(18.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(title, color = Midnight.light, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    content()
  }
}

@Composable
private fun FitreTab() {
  var people by rememberSaveable { mutableStateOf("1") }
  var per by rememberSaveable { mutableStateOf("240") }
  val n = people.toIntOrNull() ?: 0
  CalcLayout(tx("Toplam fitre", "Total fitrah"), money(ReligiousAmounts.fitre(n, parseAmount(per)), 2), tx("$n kişi × ${money(parseAmount(per), 2)}", "$n people × ${money(parseAmount(per), 2)}")) {
    CountRow(tx("Kaç kişi için? (siz ve bakmakla yükümlü olduklarınız)", "For how many people? (you and your dependants)"), people, "fitre_people") { people = it }
    Section(tx("Kişi başı tutar", "Amount per person")) {
      AmountRow(tx("Asgari tutar ${ReligiousAmounts.FITRE_YEAR} için 240 TL. Daha fazla verebilirsiniz.", "The minimum for ${ReligiousAmounts.FITRE_YEAR} is 240 TL. You can give more."), "TL", per, "fitre_per") { per = it }
    }
    Info(tx("Fitre (fıtır sadakası), Ramazan bayramına ulaşan ve temel ihtiyaçları dışında nisap miktarı malı olan Müslümanın kendisi ve bakmakla yükümlü olduğu kişiler için verdiği sadakadır. Bayram namazından önce verilmesi uygundur.",
      "Fitrah is the charity paid before Eid al-Fitr for oneself and one's dependants."))
  }
}

@Composable
private fun FidyeTab() {
  var days by rememberSaveable { mutableStateOf("30") }
  var per by rememberSaveable { mutableStateOf("240") }
  val n = days.toIntOrNull() ?: 0
  CalcLayout(tx("Toplam fidye", "Total fidyah"), money(ReligiousAmounts.fidye(n, parseAmount(per)), 2), tx("$n gün × ${money(parseAmount(per), 2)}", "$n days × ${money(parseAmount(per), 2)}")) {
    CountRow(tx("Kaç gün oruç tutulamadı?", "How many fasting days were missed?"), days, "fidye_days") { days = it }
    Section(tx("Günlük tutar", "Amount per day")) {
      AmountRow(tx("Bir günün fidyesi fitre kadardır: en az 240 TL.", "One day's fidyah equals the fitrah: at least 240 TL."), "TL", per, "fidye_per") { per = it }
    }
    Info(tx("Fidye, yaşlılık veya iyileşme ümidi olmayan bir hastalık nedeniyle oruç tutamayan kişinin, tutamadığı her gün için bir fakiri doyuracak miktarda verdiği bedeldir.",
      "Fidyah is paid for each fasting day missed due to old age or a permanent illness."))
  }
}

@Composable
private fun ZakatTab() {
  val ctx = LocalContext.current
  var rates by remember { mutableStateOf(GoldRates.cached(ctx)) }
  var loading by remember { mutableStateOf(!GoldRates.isFresh(ctx)) }
  var attempt by remember { mutableIntStateOf(0) }
  LaunchedEffect(attempt) {
    if (GoldRates.isFresh(ctx)) { loading = false; return@LaunchedEffect }
    loading = true
    rates = withContext(Dispatchers.IO) { GoldRates.load(ctx) }
    loading = false
  }
  var ownPrice by rememberSaveable { mutableStateOf("") }
  var editPrice by rememberSaveable { mutableStateOf(false) }

  var cash by rememberSaveable { mutableStateOf("") }
  var usd by rememberSaveable { mutableStateOf("") }
  var eur by rememberSaveable { mutableStateOf("") }
  var gram by rememberSaveable { mutableStateOf("") }
  var bracelet by rememberSaveable { mutableStateOf("") }
  var gold14 by rememberSaveable { mutableStateOf("") }
  var quarter by rememberSaveable { mutableStateOf("") }
  var half by rememberSaveable { mutableStateOf("") }
  var full by rememberSaveable { mutableStateOf("") }
  var silver by rememberSaveable { mutableStateOf("") }
  var other by rememberSaveable { mutableStateOf("") }
  var debts by rememberSaveable { mutableStateOf("") }

  val r = rates
  val price = parseAmount(ownPrice).takeIf { it > 0 } ?: r?.goldGram ?: 0.0
  fun gold(amount: String, pureGrams: Double) = parseAmount(amount) * pureGrams * price
  val gramTl = gold(gram, 1.0)
  val braceletTl = gold(bracelet, ReligiousAmounts.PURE_22)
  val gold14Tl = gold(gold14, ReligiousAmounts.PURE_14)
  val quarterTl = gold(quarter, ReligiousAmounts.QUARTER_GRAMS)
  val halfTl = gold(half, ReligiousAmounts.HALF_GRAMS)
  val fullTl = gold(full, ReligiousAmounts.FULL_GRAMS)
  val usdTl = parseAmount(usd) * (r?.usd ?: 0.0)
  val eurTl = parseAmount(eur) * (r?.eur ?: 0.0)
  val silverTl = parseAmount(silver) * (r?.silverGram ?: 0.0)
  val net = parseAmount(cash) + usdTl + eurTl + gramTl + braceletTl + gold14Tl + quarterTl + halfTl + fullTl + silverTl + parseAmount(other) - parseAmount(debts)
  val nisab = ReligiousAmounts.NISAB_GOLD_GRAMS * price
  val zakat = ReligiousAmounts.zakat(net, price)

  val (label, value, note) = when {
    price <= 0 -> Triple(tx("Zekât", "Zakat"), "—",
      if (loading) tx("Güncel altın fiyatı alınıyor…", "Getting today's gold price…") else tx("Altın fiyatı alınamadı.", "The gold price could not be loaded."))
    net <= 0 -> Triple(tx("Verilecek zekât", "Zakat due"), money(0.0), tx("Varlıklarınızı yazın. Zekât sınırı (nisap): ${money(nisab)}", "Enter what you own. Zakat threshold (nisab): ${money(nisab)}"))
    zakat == null -> Triple(tx("Zekât düşmüyor", "No zakat due"), money(0.0), tx("Net varlığınız ${money(net)}. Sınır (nisap): ${money(nisab)}", "Your net wealth is ${money(net)}. Threshold (nisab): ${money(nisab)}"))
    else -> Triple(tx("Verilecek zekât (kırkta bir)", "Zakat due (2.5%)"), money(zakat), tx("Net varlığınız ${money(net)}. Sınır (nisap): ${money(nisab)}", "Your net wealth is ${money(net)}. Threshold (nisab): ${money(nisab)}"))
  }
  CalcLayout(label, value, note) {
    Column(Modifier.fillMaxWidth().wellBox().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            when {
              price > 0 -> tx("1 gram altın: ${money(price)}", "1 gram of gold: ${money(price)}")
              loading -> tx("Altın fiyatı alınıyor…", "Loading the gold price…")
              else -> tx("İnternete bağlanıp tekrar deneyin ya da fiyatı kendiniz yazın.", "Connect to the internet and try again, or enter the price yourself.")
            }, color = Midnight.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("zakat_price"))
          if (parseAmount(ownPrice) > 0) Text(tx("Sizin yazdığınız fiyat", "The price you entered"), color = Midnight.text2, fontSize = 12.sp)
          else if (r != null) Text(r.date.split("-").reversed().joinToString(".") + tx(" fiyatı. Kuyumcu fiyatı biraz farklı olabilir.", " price. A jeweller's price may differ slightly."), color = Midnight.text2, fontSize = 12.sp, lineHeight = 16.sp)
        }
        if (price <= 0 && !loading) TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("zakat_retry")) { Text(tx("Tekrar dene", "Try again"), color = Midnight.light) }
        else if (price > 0) TextButton(onClick = { editPrice = !editPrice; if (!editPrice) ownPrice = "" }, modifier = Modifier.testTag("zakat_edit_price")) {
          Text(if (editPrice) tx("Otomatik", "Automatic") else tx("Değiştir", "Change"), color = Midnight.light)
        }
      }
      if (editPrice || (r == null && !loading)) Box(Modifier.padding(top = 8.dp, end = 8.dp)) {
        AmountRow(tx("1 gram altının fiyatı", "Price of 1 gram of gold"), "TL", ownPrice, "zakat_gold_price") { ownPrice = it }
      }
      // 1 gramın fiyatı yerine toplam tutar yazılırsa nisap çok büyür ve "zekât düşmüyor" çıkar
      if (r != null && parseAmount(ownPrice) > r.goldGram * 3) Text(tx("Bu fiyat çok yüksek görünüyor. Yalnız 1 gram altının fiyatını yazın.", "This price looks too high. Enter the price of just 1 gram."),
        color = Midnight.danger, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp).testTag("zakat_price_warning"))
    }
    Section(tx("Altınlarınız", "Your gold")) {
      AmountRow(tx("Gram altın (24 ayar)", "Gold (24 carat)"), "gr", gram, "zakat_gram", gramTl) { gram = it }
      AmountRow(tx("Bilezik, takı (22 ayar)", "Jewellery (22 carat)"), "gr", bracelet, "zakat_22", braceletTl) { bracelet = it }
      AmountRow(tx("Takı (14 ayar)", "Jewellery (14 carat)"), "gr", gold14, "zakat_14", gold14Tl) { gold14 = it }
      AmountRow(tx("Çeyrek altın", "Quarter gold coin"), tx("adet", "pcs"), quarter, "zakat_quarter", quarterTl) { quarter = it }
      AmountRow(tx("Yarım altın", "Half gold coin"), tx("adet", "pcs"), half, "zakat_half", halfTl) { half = it }
      AmountRow(tx("Tam altın", "Full gold coin"), tx("adet", "pcs"), full, "zakat_full", fullTl) { full = it }
      if (r != null) AmountRow(tx("Gümüş", "Silver"), "gr", silver, "zakat_silver", silverTl) { silver = it }
    }
    Section(tx("Paranız", "Your money")) {
      AmountRow(tx("Nakit ve banka", "Cash and bank"), "TL", cash, "zakat_cash", parseAmount(cash)) { cash = it }
      if (r != null) {
        AmountRow(tx("Dolar", "US dollars"), "$", usd, "zakat_usd", usdTl) { usd = it }
        AmountRow(tx("Euro", "Euros"), "€", eur, "zakat_eur", eurTl) { eur = it }
      }
    }
    Section(tx("Diğer", "Other")) {
      AmountRow(tx("Ticari mal ve alacaklar", "Trade goods and money owed to you"), "TL", other, "zakat_other", parseAmount(other)) { other = it }
      AmountRow(tx("Borçlarınız (düşülür)", "Your debts (deducted)"), "TL", debts, "zakat_debts", parseAmount(debts)) { debts = it }
    }
    Info(tx("Zekât, temel ihtiyaçları ve borçları dışında nisap miktarı (80,18 gram altın değerinde) mala sahip olan ve bu mal üzerinden bir kamerî yıl geçen Müslümanın, malının kırkta birini (%2,5) vermesidir.",
      "Zakat is 2.5% of net wealth above the nisab (value of 80.18 g of gold) held for one lunar year."))
  }
}
