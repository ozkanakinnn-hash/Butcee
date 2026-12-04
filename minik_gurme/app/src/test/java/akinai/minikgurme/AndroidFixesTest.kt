package akinai.minikgurme

import akinai.minikgurme.data.guide.FoodDirectoryData
import akinai.minikgurme.data.guide.PediatricRecipesData
import akinai.minikgurme.data.local.AppDatabase
import akinai.minikgurme.data.local.PlatformContext
import akinai.minikgurme.data.local.closeAll
import akinai.minikgurme.data.local.getDatabase
import akinai.minikgurme.data.repository.FeedingRepository
import akinai.minikgurme.ui.screens.WeeklyPlan
import akinai.minikgurme.ui.viewmodel.FeedingViewModel
import akinai.minikgurme.util.DateKit
import akinai.minikgurme.util.FoodMatcher
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 2.2.4 Android hata düzeltmelerinin testleri (100 Gıda tiki, öğün → 100 Gıda, tarif çeşitliliği, haftalık plan). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AndroidFixesTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val prefs get() = ctx.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    @Before
    fun reset() {
        TestResources.init()
        AppDatabase.closeAll()
        ctx.databaseList().filter { it.startsWith("minik_gurme_db") || it.startsWith("fix_test") }.forEach { ctx.deleteDatabase(it) }
        prefs.edit().clear().commit()
        ctx.getSharedPreferences("community", Context.MODE_PRIVATE).edit().clear().commit()
        akinai.minikgurme.community.Community.backend = FakeCommunityBackend()
    }

    /**
     * Hata: "Bebek ekle"den vazgeçince (veya bebek silinince) Android etkinliği yeniden başlıyor, eski ViewModel
     * kapatılmış veritabanına bağlı kalıyordu → 100 Gıda tiki yeşile dönmüyordu.
     */
    @Test
    fun triedCheckboxWorksAfterCancellingNewBaby() {
        prefs.edit().putBoolean(MainActivity.KEY_ONBOARDED, true).putBoolean("plus_debug_override", true).commit()
        ActivityScenario.launch<MainActivity>(Intent(ctx, MainActivity::class.java).putExtra("lang", "tr")).use {
            compose.waitForIdle()
            compose.onNodeWithTag("top_settings").performClick(); compose.waitForIdle()
            compose.onNodeWithTag("settings_add_baby").performScrollTo().performClick(); compose.waitForIdle()
            compose.onNodeWithTag("onb_cancel").performClick(); compose.waitForIdle()
            compose.onNodeWithTag("nav_foods100").performClick(); compose.waitForIdle()
            compose.onNodeWithTag("checkbox_havuc").performScrollTo().performClick(); compose.waitForIdle()
            compose.onNodeWithTag("checkbox_havuc").assertIsOn()
        }
    }

    private fun newViewModel(): Pair<FeedingViewModel, AppDatabase> {
        PlatformContext.init(ctx)
        val db = AppDatabase.getDatabase("fix_test_db")
        val vm = FeedingViewModel(
            FeedingRepository(db.mealDao(), db.feedingDiaryDao(), db.growthRecordDao(), db.allergenTestDao(),
                db.babyProfileDao(), db.triedFoodDao(), db.favoriteRecipeDao(), db.shoppingItemDao())
        )
        return vm to db
    }

    private fun <T> awaitValue(timeoutMs: Long = 5000, read: suspend () -> T?): T? {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            runBlocking { read() }?.let { return it }
            Thread.sleep(20)
        }
        return null
    }

    @Test
    fun mealMarksFoodsTriedWithoutOverwritingReaction() {
        val (vm, db) = newViewModel()
        runBlocking {
            db.triedFoodDao().insertOrUpdateTriedFood(
                akinai.minikgurme.data.model.TriedFood(foodId = "avokado", foodName = "Avokado", reaction = "neutral")
            )
        }
        vm.addMeal(mealType = "Sabah", foodItems = "Havuç, avokado ezmesi", texture = "Püre", reaction = "Sevdi", notes = "")
        val carrot = awaitValue { db.triedFoodDao().getTriedFoodById("havuc") }
        assertTrue(carrot != null && carrot.isTried)
        assertEquals("loved", carrot!!.reaction)
        assertEquals("neutral", runBlocking { db.triedFoodDao().getTriedFoodById("avokado") }!!.reaction)
    }

    @Test
    fun recipeGoesToTodayWithoutAssumedReaction() {
        val (vm, db) = newViewModel()
        vm.shiftDate(-3) // kullanıcı başka güne bakıyor
        val recipe = PediatricRecipesData.allRecipes.first { it.id == "tatli_patates_kiyma" }
        vm.addRecipeToMeals(recipe)
        val meal = awaitValue { db.mealDao().getMealsForDate(DateKit.todayIso()).first().firstOrNull() }
        assertTrue("Tarif bugüne eklenmeli", meal != null)
        assertEquals("", meal!!.reaction)
        assertTrue(awaitValue { db.triedFoodDao().getTriedFoodById("tatli_patates") } != null)
        assertTrue(runBlocking { db.triedFoodDao().getTriedFoodById("patates") } == null)
    }

    @Test
    fun foodMatcherHandlesTurkishSuffixesAndLongestMatch() {
        assertEquals(listOf("havuc"), FoodMatcher.match("havuç"))
        assertEquals(listOf("dana_kiyma", "tatli_patates"), FoodMatcher.match("Kıymalı Tatlı Patates Püresi"))
        assertEquals(listOf("bal_kabagi", "irmik"), FoodMatcher.match("Balkabaklı & İrmikli İpeksi Bebek Çorbası"))
        assertEquals(listOf("avokado", "muz"), FoodMatcher.match("Avokadolu & Muzlu İpeksi İlk Kaşık Püresi"))
        assertEquals(listOf("kabak_cekirdegi"), FoodMatcher.match("kabak çekirdeği tozu"))
        assertEquals(listOf("yogurt"), FoodMatcher.match("Organik ev yoğurdu"))
        assertTrue(FoodMatcher.match("mercimek ve et").isEmpty())
        val ids = FoodDirectoryData.allFoods.map { it.id }.toSet()
        assertEquals("Her besinin eşleştirme kökü olmalı", ids, FoodMatcher.aliasIds())
    }

    @Test
    fun youngBabiesHaveEnoughRecipesAndPlanDoesNotRepeat() {
        for (age in 6..8) {
            val pool = WeeklyPlan.suitable(age)
            assertTrue("$age ay için en az 12 tarif olmalı (${pool.size})", pool.size >= 12)
        }
        val plan = WeeklyPlan.autoFill(emptyMap(), 6, seed = 3)
        assertEquals(21, plan.size)
        for (d in 0 until 7) {
            val day = WeeklyPlan.SLOTS.indices.map { plan[WeeklyPlan.slotKey(d, it)] }
            assertEquals("Aynı gün tekrar: $day", 3, day.toSet().size)
            if (d > 0) for (s in WeeklyPlan.SLOTS.indices)
                assertFalse("Art arda aynı öğün", plan[WeeklyPlan.slotKey(d, s)] == plan[WeeklyPlan.slotKey(d - 1, s)])
        }
        assertTrue("Haftada en az 10 farklı tarif", plan.values.toSet().size >= 10)
    }
}
