package com.example.data

import android.content.Context
import com.example.i18n.AppLanguage
import com.example.i18n.tx
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// Tarif verisi: assets/recipes.json (iOS ile aynı dosya, çevrimdışı). iOS `Core/Recipes.swift` karşılığı.

enum class Course(val key: String) {
  SOUP("soup"), MAIN("main"), SIDE("side"), DESSERT("dessert");

  val title: String get() = when (this) {
    SOUP -> tx("Çorba", "Soup"); MAIN -> tx("Ana yemek", "Main dish")
    SIDE -> tx("Yan yemek & salata", "Side & salad"); DESSERT -> tx("Tatlı", "Dessert")
  }
  val plural: String get() = when (this) {
    SOUP -> tx("Çorbalar", "Soups"); MAIN -> tx("Ana yemekler", "Main dishes")
    SIDE -> tx("Yan yemekler & salatalar", "Sides & salads"); DESSERT -> tx("Tatlılar", "Desserts")
  }
  companion object { fun of(k: String) = entries.firstOrNull { it.key == k } }
}

/** Diyet tercihleri (kapatılırsa o etiketli yemekler önerilmez). */
enum class DietTag(val key: String) {
  ET("et"), TAVUK("tavuk"), BALIK("balik"), SUT("sut"), YUMURTA("yumurta"), KURUYEMIS("kuruyemis");

  val title: String get() = when (this) {
    ET -> tx("Kırmızı et", "Red meat"); TAVUK -> tx("Tavuk", "Chicken"); BALIK -> tx("Balık", "Fish")
    SUT -> tx("Süt ürünleri", "Dairy"); YUMURTA -> tx("Yumurta", "Egg"); KURUYEMIS -> tx("Kuruyemiş", "Nuts")
  }
  companion object { fun of(k: String) = entries.firstOrNull { it.key == k } }
}

class Ingredient(raw: String) {
  val amount: Double?
  val unit: String
  val name: String

  init {
    val parts = raw.split("|").map { it.trim() }
    if (parts.size >= 3) {
      amount = parse(parts[0]); unit = parts[1]; name = parts.drop(2).joinToString(" ").trim()
    } else {
      amount = null; unit = ""; name = raw.trim()
    }
  }

  /** Porsiyona göre ölçeklenmiş, okunur miktar ("1 ½ su bardağı"). */
  fun text(scale: Double): String {
    val a = amount ?: return name + tx(", kararınca", ", to taste")
    val q = format(a * scale, grams = unit == "gram" || unit == "litre")
    return "$q $unit $name".replace("  ", " ")
  }

  companion object {
    fun parse(s: String): Double? {
      if (s.isEmpty()) return null
      if ("/" in s) {
        val f = s.split("/").mapNotNull { it.toDoubleOrNull() }
        return if (f.size == 2 && f[1] != 0.0) f[0] / f[1] else null
      }
      return s.toDoubleOrNull()
    }

    fun format(v: Double, grams: Boolean): String {
      if (grams) {
        if (v >= 50) return (Math.round(v / 10) * 10).toString()
        return if (v == Math.rint(v)) v.toInt().toString() else String.format(Locale.ROOT, "%.1f", v).replace(".", ",")
      }
      val q = Math.round(v * 4) / 4.0
      val whole = q.toInt()
      val sym = when (q - whole) { 0.25 -> "¼"; 0.5 -> "½"; 0.75 -> "¾"; else -> "" }
      if (whole == 0) return sym.ifEmpty { "¼" }
      return if (sym.isEmpty()) "$whole" else "$whole $sym"
    }
  }
}

data class Recipe(
  val id: String, val name: String, val course: Course, val minutes: Int, val servings: Int,
  val tags: List<String>, val aliases: List<String>, val rawIngredients: List<String>, val steps: List<String>
) {
  val ingredients: List<Ingredient> by lazy { rawIngredients.map(::Ingredient) }
  val dietTags: Set<DietTag> get() = tags.mapNotNull(DietTag::of).toSet()
  val isVegetarian: Boolean get() = dietTags.none { it == DietTag.ET || it == DietTag.TAVUK || it == DietTag.BALIK }
  val displayName: String get() = if (AppLanguage.isEnglish) EnglishContent.dish(name) else name
}

object RecipeBook {
  @Volatile private var cache: List<Recipe>? = null

  fun all(c: Context): List<Recipe> = cache ?: synchronized(this) {
    cache ?: load(c).also { cache = it }
  }

  private fun load(c: Context): List<Recipe> = try {
    val txt = c.applicationContext.assets.open("recipes.json").bufferedReader().use { it.readText() }
    parse(txt)
  } catch (_: Exception) { emptyList() }

  internal fun parse(json: String): List<Recipe> {
    val arr = JSONObject(json).getJSONArray("recipes")
    fun JSONArray.strings() = (0 until length()).map { getString(it) }
    return (0 until arr.length()).mapNotNull { i ->
      val o = arr.getJSONObject(i)
      val course = Course.of(o.getString("course")) ?: return@mapNotNull null
      Recipe(
        o.getString("id"), o.getString("name"), course, o.optInt("minutes"), o.optInt("servings", 4),
        o.optJSONArray("tags")?.strings() ?: emptyList(), o.optJSONArray("aliases")?.strings() ?: emptyList(),
        o.getJSONArray("ingredients").strings(), o.getJSONArray("steps").strings()
      )
    }
  }

  fun recipe(c: Context, id: String): Recipe? = all(c).firstOrNull { it.id == id }
  fun list(c: Context, course: Course): List<Recipe> = all(c).filter { it.course == course }

  fun norm(s: String): String = s.lowercase(Locale.forLanguageTag("tr")).trim()

  /** Menüdeki ada karşılık gelen tarif (yalnız tam ad ya da kayıtlı takma ad; yanlış tarif gösterilmez). */
  fun match(c: Context, dish: String): Recipe? {
    val n = norm(dish)
    return all(c).firstOrNull { r -> (r.aliases + r.name).any { norm(it) == n } }
  }

  /** "Cacık & Şehriyeli Pirinç Pilavı" gibi bileşik adları parçalar. */
  fun parts(dish: String): List<String> = dish.split("&").map { it.trim() }.filter { it.isNotEmpty() }

  /** Ada bakarak kaba etiket tahmini (tarifi olmayan menü yemekleri için diyet kontrolü). */
  fun inferTags(c: Context, dish: String): Set<DietTag> {
    match(c, dish)?.let { return it.dietTags }
    val n = norm(dish)
    val t = mutableSetOf<DietTag>()
    val red = listOf("köfte", "kebab", "kebap", "kıyma", "kuzu", "etli", "et", "gerdan", "güveç", "tandır", "ızgara", "sarma", "dolma", "kilis tava", "hünkar", "çeltik")
    if (red.any { it in n } && "zeytinyağlı" !in n) t += DietTag.ET
    if (listOf("tavuk", "piliç", "tavukgöğsü").any { it in n }) t += DietTag.TAVUK
    if (listOf("somon", "balık", "levrek", "hamsi").any { it in n }) t += DietTag.BALIK
    if (listOf("yoğurt", "süt", "krema", "kaşar", "peynir", "cacık", "haydari", "ayran", "muhallebi", "kazandibi", "sütlaç", "güllaç",
        "trileçe", "magnolia", "cheesecake", "künefe", "beşamel", "beğendi", "lebeniye", "yayla", "tarhana", "kaymak").any { it in n }) t += DietTag.SUT
    if (listOf("fıstık", "ceviz", "fındık", "badem", "baklava", "kadayıf", "katmer").any { it in n }) t += DietTag.KURUYEMIS
    return t
  }
}

/** Kullanıcı verisi: favori, pişirme geçmişi, not (yalnız cihazda, yalnız eklenir). */
object RecipeStore {
  private const val FILE = "recipes_user"
  const val FAVORITES = "recipe_favorites_v1"
  const val HISTORY = "recipe_history_v1"
  const val NOTES = "recipe_notes_v1"
  private val _version = MutableStateFlow(0)
  val version: StateFlow<Int> get() = _version
  internal fun changed() { _version.value++ }
  internal fun p(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

  private fun list(c: Context, k: String): List<String> = try {
    JSONArray(p(c).getString(k, "[]") ?: "[]").let { a -> (0 until a.length()).map { a.getString(it) } }
  } catch (_: Exception) { emptyList() }
  private fun putList(c: Context, k: String, l: List<String>) { p(c).edit().putString(k, JSONArray(l).toString()).apply() }

  fun favorites(c: Context) = list(c, FAVORITES)
  fun isFavorite(c: Context, id: String) = id in favorites(c)
  fun toggleFavorite(c: Context, id: String) {
    val f = favorites(c).toMutableList()
    if (!f.remove(id)) f.add(0, id)
    putList(c, FAVORITES, f); changed()
  }

  /** Pişirme geçmişi: "id|YYYY-MM-DD", en yeni başta, en fazla 200. */
  fun history(c: Context): List<Pair<String, String>> = list(c, HISTORY).mapNotNull {
    val s = it.split("|"); if (s.size == 2) s[0] to s[1] else null
  }
  fun markCooked(c: Context, id: String, key: String = DayKey.today()) {
    val h = list(c, HISTORY).toMutableList()
    val e = "$id|$key"
    if (h.firstOrNull() == e) return
    h.add(0, e)
    putList(c, HISTORY, h.take(200)); changed()
  }
  fun cookedCount(c: Context, id: String) = history(c).count { it.first == id }

  private fun notes(c: Context) = try { JSONObject(p(c).getString(NOTES, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }
  fun note(c: Context, id: String): String = notes(c).optString(id, "")
  fun setNote(c: Context, id: String, text: String) {
    val o = notes(c)
    if (text.isBlank()) o.remove(id) else o.put(id, text.trim())
    p(c).edit().putString(NOTES, o.toString()).apply()
  }
}

/** Günün iftar menüsü: varsayılan menü + diyet uyarlaması + kullanıcının o gün için seçtiği değişiklik. */
object MenuPlanner {
  const val EXCLUDED = "menu_diet_excluded_v1"
  const val OVERRIDES = "menu_overrides_v1"

  data class Dish(val course: Course, val original: String, val name: String, val recipe: Recipe?, val custom: Boolean, val adapted: Boolean)

  fun excluded(c: Context): Set<DietTag> = try {
    JSONArray(RecipeStore.p(c).getString(EXCLUDED, "[]") ?: "[]").let { a -> (0 until a.length()).mapNotNull { DietTag.of(a.getString(it)) }.toSet() }
  } catch (_: Exception) { emptySet() }

  fun setExcluded(c: Context, s: Set<DietTag>) {
    RecipeStore.p(c).edit().putString(EXCLUDED, JSONArray(s.map { it.key }.sorted()).toString()).apply(); RecipeStore.changed()
  }

  fun fits(c: Context, tags: Set<DietTag>) = tags.none { it in excluded(c) }

  private fun overridesAll(c: Context) = try { JSONObject(RecipeStore.p(c).getString(OVERRIDES, "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

  fun overrides(c: Context, key: String): Map<String, String> {
    val o = overridesAll(c).optJSONObject(key) ?: return emptyMap()
    return o.keys().asSequence().associateWith { o.getString(it) }
  }

  fun setOverride(c: Context, recipeId: String?, course: Course, key: String) {
    val all = overridesAll(c)
    val day = all.optJSONObject(key) ?: JSONObject()
    if (recipeId == null) day.remove(course.key) else day.put(course.key, recipeId)
    if (day.length() == 0) all.remove(key) else all.put(key, day)
    RecipeStore.p(c).edit().putString(OVERRIDES, all.toString()).apply(); RecipeStore.changed()
  }

  /** Aynı öğün türünde diyete uyan seçenekler (sıra güne göre döner). */
  fun alternatives(c: Context, course: Course, day: Int, excluding: String? = null): List<Recipe> {
    val list = RecipeBook.list(c, course).filter { fits(c, it.dietTags) && it.id != excluding }
    if (list.isEmpty()) return emptyList()
    val s = ((day - 1) % list.size + list.size) % list.size
    return list.drop(s) + list.take(s)
  }

  /** Ramazan'ın [day]. günü (tarih anahtarı [key]) için iftar menüsü. */
  fun iftar(c: Context, day: Int, key: String): List<Dish> {
    val n = RamadanMenus.menus.size
    val m = RamadanMenus.menus[((day - 1) % n + n) % n]   // Türkçe adlar (tarif eşleşmesi için)
    val base = listOf(Course.SOUP to m.soup, Course.MAIN to m.mainDish, Course.SIDE to m.sideDish, Course.DESSERT to m.dessert)
    val ov = overrides(c, key)
    return base.map { (course, orig) ->
      val oid = ov[course.key]
      val r = oid?.let { RecipeBook.recipe(c, it) }
      if (r != null) return@map Dish(course, orig, r.displayName, r, custom = true, adapted = false)
      val parts = RecipeBook.parts(orig)
      val tags = parts.flatMap { RecipeBook.inferTags(c, it) }.toSet()
      if (!fits(c, tags)) {
        alternatives(c, course, day).firstOrNull()?.let { return@map Dish(course, orig, it.displayName, it, custom = false, adapted = true) }
      }
      val shown = if (AppLanguage.isEnglish) EnglishContent.dish(orig) else orig
      Dish(course, orig, shown, parts.firstNotNullOfOrNull { RecipeBook.match(c, it) }, custom = false, adapted = false)
    }
  }
}
