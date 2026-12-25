package com.example.ui.screens

import android.content.Intent
import com.example.ui.components.AdBannerComponent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Course
import com.example.data.DayKey
import com.example.data.DietTag
import com.example.data.MenuPlanner
import com.example.data.Recipe
import com.example.data.RecipeBook
import com.example.data.RecipeStore
import com.example.i18n.AppLanguage
import com.example.i18n.tx
import com.example.ui.components.MidnightSection
import com.example.ui.components.MidnightSubScreen
import com.example.ui.theme.Midnight
import com.example.ui.theme.glassCard
import java.text.SimpleDateFormat
import java.util.Locale

private val FavPink = Color(0xFFF06BA8)

/** Kategori simgesi (fotoğraf yok; tutarlı çizim simgeleri). */
@Composable
fun RecipeIcon(course: Course, tags: Set<DietTag> = emptySet(), size: Dp = 44.dp) {
  val (icon, a, b) = when (course) {
    Course.SOUP -> Triple(Icons.Filled.SoupKitchen, 0xFFF5A524, 0xFFE2611B)
    Course.SIDE -> Triple(Icons.Filled.Eco, 0xFF34C38F, 0xFF16876A)
    Course.DESSERT -> Triple(Icons.Filled.Cake, 0xFFF06BA8, 0xFFB43E8F)
    Course.MAIN -> when {
      DietTag.BALIK in tags -> Triple(Icons.Filled.SetMeal, 0xFF3FA9F5, 0xFF1D5FC4)
      DietTag.ET in tags || DietTag.TAVUK in tags -> Triple(Icons.Filled.LocalFireDepartment, 0xFFF0624D, 0xFFB8323A)
      else -> Triple(Icons.Filled.Restaurant, 0xFF8BC34A, 0xFF4E8A2B)
    }
  }
  Box(
    Modifier.size(size).clip(RoundedCornerShape(size * 0.3f))
      .background(Brush.linearGradient(listOf(Color(a), Color(b)))),
    contentAlignment = Alignment.Center
  ) { Icon(icon as ImageVector, null, tint = Color.White, modifier = Modifier.size(size * 0.5f)) }
}

private fun dateText(key: String): String = try {
  val loc = if (AppLanguage.isEnglish) Locale.US else Locale.forLanguageTag("tr")
  SimpleDateFormat("d MMMM yyyy", loc).format(DayKey.parse(key).time)
} catch (_: Exception) { key }

// ─────────────── Tarif kitabı ───────────────

@Composable
fun RecipeBookScreen(onBack: () -> Unit, onOpenRecipe: (String) -> Unit) {
  val ctx = LocalContext.current
  val version by RecipeStore.version.collectAsState()
  var tab by remember { mutableIntStateOf(0) }
  var query by remember { mutableStateOf("") }
  var showDiet by remember { mutableStateOf(false) }
  @Suppress("UNUSED_EXPRESSION") version
  val excluded = MenuPlanner.excluded(ctx)

  fun filtered(list: List<Recipe>): List<Recipe> {
    val q = RecipeBook.norm(query)
    if (q.isEmpty()) return list
    return list.filter { r -> RecipeBook.norm(r.displayName).contains(q) || r.rawIngredients.any { RecipeBook.norm(it).contains(q) } }
  }

  MidnightSubScreen(tx("Tarifler", "Recipes"), onBack, actions = {
    IconButton(onClick = { showDiet = true }, modifier = Modifier.testTag("recipe_diet")) {
      Icon(Icons.Filled.Tune, tx("Beslenme tercihleri", "Diet preferences"), tint = Midnight.light)
    }
  }) {
    LazyColumn(Modifier.fillMaxSize().testTag("recipe_book"), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)) {
      item { PillTabs(listOf(tx("Tümü", "All"), tx("Favoriler", "Favorites"), tx("Geçmiş", "History")), tab) { tab = it } }
      item {
        OutlinedTextField(
          value = query, onValueChange = { query = it }, singleLine = true,
          placeholder = { Text(tx("Tarif ya da malzeme ara", "Search recipes or ingredients"), color = Midnight.text2) },
          modifier = Modifier.fillMaxWidth().testTag("recipe_search"),
          shape = RoundedCornerShape(14.dp),
          colors = midnightFieldColors()
        )
      }
      if (excluded.isNotEmpty()) item {
        Text(
          tx("Hariç: ", "Excluded: ") + excluded.sortedBy { it.key }.joinToString(", ") { it.title },
          Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Midnight.well).clickable { showDiet = true }.padding(12.dp),
          fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text
        )
      }
      if (AppLanguage.isEnglish) item { Text("Recipes are written in Turkish.", fontSize = 12.sp, color = Midnight.text2) }
      when (tab) {
        1 -> {
          val list = filtered(RecipeStore.favorites(ctx).mapNotNull { RecipeBook.recipe(ctx, it) })
          if (list.isEmpty()) item { EmptyBox(tx("Henüz favori yok. Tarifteki kalbe dokunarak ekleyin.", "No favorites yet. Tap the heart on a recipe.")) }
          else item { RecipeGroup(list, onOpenRecipe) }
        }
        2 -> {
          val h = RecipeStore.history(ctx).mapNotNull { (id, key) -> RecipeBook.recipe(ctx, id)?.takeIf { filtered(listOf(it)).isNotEmpty() }?.let { it to key } }.take(60)
          if (h.isEmpty()) item { EmptyBox(tx("Pişirdiğiniz tarifler burada listelenir ('Pişirdim' düğmesi).", "Recipes you cook appear here ('I cooked this').")) }
          else item { RecipeGroup(h.map { it.first }, onOpenRecipe, subtitles = h.map { dateText(it.second) }) }
        }
        else -> Course.entries.forEach { c ->
          val list = filtered(RecipeBook.list(ctx, c))
          if (list.isNotEmpty()) {
            item { Text(c.plural, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Midnight.text, modifier = Modifier.padding(top = 4.dp)) }
            item { RecipeGroup(list, onOpenRecipe) }
          }
        }
      }
      item { com.example.ui.components.NativeAdCard() }
      item { AdBannerComponent() }
      item { Spacer(Modifier.height(12.dp)) }
    }
  }
  if (showDiet) DietDialog { showDiet = false }
}

@Composable
fun midnightFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedContainerColor = Midnight.well, unfocusedContainerColor = Midnight.well,
  focusedBorderColor = Midnight.light, unfocusedBorderColor = Midnight.border.copy(alpha = 0.5f),
  focusedTextColor = Midnight.text, unfocusedTextColor = Midnight.text, cursorColor = Midnight.light
)

@Composable
fun PillTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Midnight.well)
      .border(1.dp, Midnight.border.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(3.dp)
  ) {
    items.forEachIndexed { i, s ->
      val on = i == selected
      Box(
        Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
          .then(if (on) Modifier.background(Midnight.selectedBrush) else Modifier)
          .clickable { onSelect(i) }.padding(vertical = 8.dp).testTag("pill_tab_$i"),
        contentAlignment = Alignment.Center
      ) { Text(s, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) Color.White else Midnight.text2) }
    }
  }
}

@Composable
private fun EmptyBox(text: String) {
  Text(text, Modifier.fillMaxWidth().glassCard(radius = 20.dp).padding(24.dp), fontSize = 14.sp, color = Midnight.text2,
    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun RecipeGroup(list: List<Recipe>, onOpen: (String) -> Unit, subtitles: List<String>? = null) {
  val ctx = LocalContext.current
  Column(Modifier.fillMaxWidth().glassCard(radius = 20.dp)) {
    list.forEachIndexed { i, r ->
      if (i > 0) Box(Modifier.padding(start = 70.dp).fillMaxWidth().height(1.dp).background(Midnight.border.copy(alpha = 0.4f)))
      val fits = MenuPlanner.fits(ctx, r.dietTags)
      var meta = tx("${r.minutes} dk", "${r.minutes} min")
      if (r.isVegetarian && r.course == Course.MAIN) meta += tx(" • Etsiz", " • Meatless")
      if (!fits) meta += tx(" • Tercihinize uymuyor", " • Not in your diet")
      Row(
        Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("recipe_${r.id}"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(Modifier.then(if (fits) Modifier else Modifier.background(Color.Transparent))) { RecipeIcon(r.course, r.dietTags) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
          Text(r.displayName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Midnight.text.copy(alpha = if (fits) 1f else 0.5f))
          Text(subtitles?.getOrNull(i) ?: meta, fontSize = 12.sp, color = Midnight.text2)
        }
        if (RecipeStore.isFavorite(ctx, r.id)) Icon(Icons.Filled.Favorite, null, tint = FavPink, modifier = Modifier.size(15.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Midnight.text2)
      }
    }
  }
}

// ─────────────── Tarif detayı ───────────────

@Composable
fun RecipeDetailScreen(id: String, onBack: () -> Unit) {
  val ctx = LocalContext.current
  val recipe = remember(id) { RecipeBook.recipe(ctx, id) }
  if (recipe == null) {
    MidnightSubScreen(tx("Tarif", "Recipe"), onBack) { Text(tx("Tarif bulunamadı", "Recipe not found"), Modifier.padding(16.dp), color = Midnight.text) }
    return
  }
  val version by RecipeStore.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") version
  var servings by remember { mutableIntStateOf(recipe.servings) }
  val have = remember { mutableStateListOf<Int>() }
  val done = remember { mutableStateListOf<Int>() }
  var note by remember { mutableStateOf(RecipeStore.note(ctx, recipe.id)) }
  var cookedFlash by remember { mutableStateOf(false) }
  val scale = servings.toDouble() / maxOf(1, recipe.servings)
  val fav = RecipeStore.isFavorite(ctx, recipe.id)
  val cooked = RecipeStore.cookedCount(ctx, recipe.id)

  MidnightSubScreen(recipe.displayName, onBack, actions = {
    IconButton(onClick = { RecipeStore.toggleFavorite(ctx, recipe.id) }, modifier = Modifier.testTag("recipe_favorite")) {
      Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
        if (fav) tx("Favorilerden çıkar", "Remove favorite") else tx("Favorilere ekle", "Add to favorites"),
        tint = if (fav) FavPink else Midnight.light)
    }
  }) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(Modifier.fillMaxWidth().glassCard().padding(16.dp)) {
        RecipeIcon(recipe.course, recipe.dietTags, 68.dp)
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(recipe.displayName, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Midnight.text)
          Text(recipe.course.title + " • " + tx("${recipe.minutes} dk", "${recipe.minutes} min"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text2)
          if (recipe.dietTags.isNotEmpty()) Text(recipe.dietTags.sortedBy { it.key }.joinToString(" · ") { it.title }, fontSize = 12.sp, color = Midnight.text2)
          if (cooked > 0) Text(tx("$cooked kez pişirdiniz", "Cooked $cooked times"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Midnight.light)
        }
      }
      if (!MenuPlanner.fits(ctx, recipe.dietTags)) {
        Text(tx("Bu tarif beslenme tercihlerinize uymuyor.", "This recipe doesn't match your diet preferences."),
          Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Midnight.well).padding(12.dp),
          fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Midnight.danger)
      }
      // Porsiyon
      Row(Modifier.fillMaxWidth().glassCard(radius = 18.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.People, null, tint = Midnight.light)
        Spacer(Modifier.width(10.dp))
        Text(tx("Porsiyon", "Servings"), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text)
        StepButton("−", servings > 1, "servings_minus") { servings-- }
        Text("$servings", Modifier.width(36.dp).testTag("recipe_servings"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Midnight.text,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepButton("+", servings < 16, "servings_plus") { servings++ }
      }
      MidnightSection(tx("Malzemeler", "Ingredients"), trailing = { Text("${have.size}/${recipe.ingredients.size}", fontSize = 13.sp, color = Midnight.text2) }) {
        recipe.ingredients.forEachIndexed { i, ing ->
          CheckLine(i in have, ing.text(scale)) { if (i in have) have.remove(i) else have.add(i) }
        }
        if (servings != recipe.servings) Text(tx("Miktarlar $servings kişiye göre yaklaşık hesaplandı.", "Amounts are approximated for $servings servings."),
          fontSize = 11.sp, color = Midnight.text2)
      }
      MidnightSection(tx("Hazırlanışı", "Method"), trailing = { Text("${done.size}/${recipe.steps.size}", fontSize = 13.sp, color = Midnight.text2) }) {
        recipe.steps.forEachIndexed { i, s ->
          val d = i in done
          Row(Modifier.fillMaxWidth().clickable { if (d) done.remove(i) else done.add(i) }.padding(vertical = 6.dp)) {
            Box(
              Modifier.size(26.dp).clip(CircleShape).then(if (d) Modifier.background(Midnight.success) else Modifier.background(Midnight.selectedBrush)),
              contentAlignment = Alignment.Center
            ) { Text("${i + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            Spacer(Modifier.width(12.dp))
            Text(s, fontSize = 15.sp, color = Midnight.text.copy(alpha = if (d) 0.5f else 1f),
              textDecoration = if (d) TextDecoration.LineThrough else null)
          }
        }
      }
      MidnightSection(tx("Notum", "My note")) {
        OutlinedTextField(
          value = note, onValueChange = { note = it; RecipeStore.setNote(ctx, recipe.id, it) },
          placeholder = { Text(tx("Ör. tuzu azalttım, 5 dk fazla pişirdim…", "e.g. less salt, cooked 5 min longer…"), color = Midnight.text2) },
          modifier = Modifier.fillMaxWidth().testTag("recipe_note"), minLines = 2, shape = RoundedCornerShape(12.dp), colors = midnightFieldColors()
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
          Modifier.weight(1f).clip(CircleShape).background(Midnight.selectedBrush)
            .clickable { RecipeStore.markCooked(ctx, recipe.id); cookedFlash = true }
            .padding(vertical = 13.dp).testTag("recipe_cooked"),
          horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(if (cookedFlash) Icons.Filled.Check else Icons.Filled.Restaurant, null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(if (cookedFlash) tx("Kaydedildi", "Saved") else tx("Pişirdim", "I cooked this"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Box(
          Modifier.size(50.dp, 46.dp).clip(CircleShape).background(Midnight.well).clickable {
            val text = shareText(recipe, servings)
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
          },
          contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.Share, tx("Paylaş", "Share"), tint = Midnight.light) }
      }
      AdBannerComponent()
      Spacer(Modifier.height(8.dp))
    }
  }
}

private fun shareText(r: Recipe, servings: Int): String {
  val scale = servings.toDouble() / maxOf(1, r.servings)
  return buildString {
    append("${r.displayName} (${tx("$servings kişilik","$servings servings")})\n\n")
    append(tx("Malzemeler", "Ingredients")).append(":\n")
    append(r.ingredients.joinToString("\n") { "• " + it.text(scale) })
    append("\n\n").append(tx("Hazırlanışı", "Method")).append(":\n")
    append(r.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
    append("\n\nEzan & Vakit")
  }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
  Box(
    Modifier.size(36.dp).clip(CircleShape).background(Midnight.well).clickable(enabled = enabled, onClick = onClick).testTag(tag),
    contentAlignment = Alignment.Center
  ) { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (enabled) Midnight.light else Midnight.text2.copy(alpha = 0.4f)) }
}

@Composable
fun CheckLine(on: Boolean, text: String, enabled: Boolean = true, trailing: String = "", tag: String? = null, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp)
      .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(if (on) Icons.Filled.CheckCircle else Icons.Outlined.Circle, null,
      tint = if (on) Midnight.accent else Midnight.text2.copy(alpha = if (enabled) 0.9f else 0.35f), modifier = Modifier.size(22.dp))
    Spacer(Modifier.width(10.dp))
    Text(text, Modifier.weight(1f), fontSize = 15.sp, color = Midnight.text.copy(alpha = if (!enabled) 0.5f else if (on && trailing.isEmpty()) 0.6f else 1f))
    if (trailing.isNotEmpty()) Text(trailing, fontSize = 13.sp, color = Midnight.text2)
  }
}

// ─────────────── Beslenme tercihleri ───────────────

@Composable
fun DietDialog(onDismiss: () -> Unit) {
  val ctx = LocalContext.current
  var excluded by remember { mutableStateOf(MenuPlanner.excluded(ctx)) }
  AlertDialog(
    onDismissRequest = onDismiss, containerColor = Midnight.card,
    title = { Text(tx("Beslenme Tercihleri", "Diet Preferences"), fontWeight = FontWeight.Bold, color = Midnight.text) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(tx("Menüde yer alsın", "Include in menus"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Midnight.text2)
        DietTag.entries.forEach { t ->
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(t.title, Modifier.weight(1f), fontSize = 15.sp, color = Midnight.text)
            Switch(
              checked = t !in excluded,
              onCheckedChange = { on -> excluded = if (on) excluded - t else excluded + t; MenuPlanner.setExcluded(ctx, excluded) },
              modifier = Modifier.testTag("diet_${t.key}"),
              colors = SwitchDefaults.colors(checkedTrackColor = Midnight.accent, checkedThumbColor = Color.White)
            )
          }
        }
        Spacer(Modifier.height(6.dp))
        Text(tx("Kapattığınız malzemeleri içeren yemekler günlük iftar menüsünde benzer bir tarifle değiştirilir. Tercihler yalnız bu cihazda saklanır.",
          "Dishes with ingredients you turn off are replaced with a similar recipe in the daily iftar menu. Preferences stay on this device."),
          fontSize = 12.sp, color = Midnight.text2)
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(tx("Tamam", "Done"), color = Midnight.light) } }
  )
}

// ─────────────── İftar menüsü (değiştirilebilir, tariflere bağlı) ───────────────

@Composable
fun IftarMenuEditor(day: Int, dateKey: String, onOpenRecipe: (String) -> Unit) {
  val ctx = LocalContext.current
  val version by RecipeStore.version.collectAsState()
  @Suppress("UNUSED_EXPRESSION") version
  val dishes = MenuPlanner.iftar(ctx, day, dateKey)
  var swap by remember { mutableStateOf<Course?>(null) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    dishes.forEach { d ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
          Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(enabled = d.recipe != null) { d.recipe?.let { onOpenRecipe(it.id) } }
            .padding(vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          RecipeIcon(d.course, d.recipe?.dietTags ?: RecipeBook.inferTags(ctx, d.original), 38.dp)
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(d.course.title.uppercase(Locale.forLanguageTag("tr")), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Midnight.light)
            Text(d.name + (if (d.adapted) " ✱" else "") + (if (d.custom) " •" else ""), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text)
          }
          if (d.recipe != null) Text(tx("Tarif", "Recipe"),
            Modifier.border(1.dp, Midnight.light.copy(alpha = 0.6f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Midnight.light)
        }
        Spacer(Modifier.width(8.dp))
        Box(
          Modifier.size(36.dp).clip(CircleShape).background(Midnight.well).clickable { swap = d.course }.testTag("menu_swap_${d.course.key}"),
          contentAlignment = Alignment.Center
        ) { Icon(Icons.Filled.SwapHoriz, tx("Değiştir", "Swap"), tint = Midnight.light, modifier = Modifier.size(18.dp)) }
      }
    }
    if (dishes.any { it.adapted }) Text(tx("✱ Beslenme tercihinize göre uyarlandı.", "✱ Adapted to your diet preferences."), fontSize = 11.sp, color = Midnight.text2)
  }
  swap?.let { c ->
    val current = dishes.firstOrNull { it.course == c }
    AlertDialog(
      onDismissRequest = { swap = null }, containerColor = Midnight.card,
      title = { Text(c.title, fontWeight = FontWeight.Bold, color = Midnight.text) },
      text = {
        LazyColumn(Modifier.height(380.dp)) {
          if (current?.custom == true) item {
            Text(tx("Önerilen menüye dön", "Back to suggested menu"),
              Modifier.fillMaxWidth().clickable { MenuPlanner.setOverride(ctx, null, c, dateKey); swap = null }.padding(vertical = 10.dp),
              fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Midnight.light)
          }
          items(MenuPlanner.alternatives(ctx, c, day, excluding = current?.recipe?.id)) { r ->
            Row(
              Modifier.fillMaxWidth().clickable { MenuPlanner.setOverride(ctx, r.id, c, dateKey); swap = null }.padding(vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              RecipeIcon(r.course, r.dietTags, 36.dp)
              Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1f)) {
                Text(r.displayName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Midnight.text)
                Text(tx("${r.minutes} dk", "${r.minutes} min"), fontSize = 12.sp, color = Midnight.text2)
              }
              if (RecipeStore.isFavorite(ctx, r.id)) Icon(Icons.Filled.Favorite, null, tint = FavPink, modifier = Modifier.size(16.dp))
            }
          }
          item {
            Text(tx("Yalnız beslenme tercihlerinize uyan tarifler listelenir.", "Only recipes matching your diet preferences are listed."),
              fontSize = 11.sp, color = Midnight.text2, modifier = Modifier.padding(top = 8.dp))
          }
        }
      },
      confirmButton = { TextButton(onClick = { swap = null }) { Text(tx("Vazgeç", "Cancel"), color = Midnight.light) } }
    )
  }
}
