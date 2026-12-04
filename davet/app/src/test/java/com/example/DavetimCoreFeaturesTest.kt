package com.example

import com.example.data.model.DavetimCatalog
import com.example.data.model.RsvpStatus
import com.example.ui.theme.DavetimThemeCatalog
import com.example.ui.theme.categoryAtmosphereFor
import com.example.util.GuestImportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DavetimCoreFeaturesTest {

    @Test
    fun `eventTypes contains all 16 categories and tailored tasks`() {
        assertEquals(16, DavetimCatalog.eventTypes.size)
        assertTrue("Kurumsal etkinlik" in DavetimCatalog.eventTypes)
        assertTrue("Açılış" in DavetimCatalog.eventTypes)

        DavetimCatalog.eventTypes.forEach { category ->
            val tasks = DavetimCatalog.defaultPrepTasksForCategory(category)
            assertTrue("Expected tasks for $category", tasks.isNotEmpty())
            val preset = DavetimThemeCatalog.defaultPresetForCategory(category)
            assertTrue(preset.accentHex.startsWith("#"))
        }
    }

    @Test
    fun `category showcase covers all 16 event types`() {
        val showcaseTypes = DavetimThemeCatalog.categoryShowcaseSpecs.map { it.eventType }.toSet()
        DavetimCatalog.eventTypes.forEach { cat ->
            assertTrue("Missing showcase spec for $cat", cat in showcaseTypes)
        }
    }

    @Test
    fun `parseBulkLines parses compact and full csv formats and skips header`() {
        val raw = """
            Ad Soyad;Katılım Durumu;Kişi Sayısı;Grup;Masa;Telefon;Not
            Ahmet Yılmaz;Geliyor;3;Aile;1;05320001122;Vegan menü
            Zeynep Kaya;2;Arkadaşlar;4;05441112233
            Mehmet Demir
        """.trimIndent()

        val parsed = GuestImportParser.parseBulkLines(raw)
        assertEquals(3, parsed.size)

        assertEquals("Ahmet Yılmaz", parsed[0].fullName)
        assertEquals(RsvpStatus.ATTENDING, parsed[0].rsvpStatus)
        assertEquals(3L, parsed[0].partySize)
        assertEquals("Aile", parsed[0].groupTag)
        assertEquals("1", parsed[0].tableNumber)
        assertEquals("05320001122", parsed[0].phone)
        assertEquals("Vegan menü", parsed[0].note)

        assertEquals("Zeynep Kaya", parsed[1].fullName)
        assertEquals(RsvpStatus.PENDING, parsed[1].rsvpStatus)
        assertEquals(2L, parsed[1].partySize)
        assertEquals("Arkadaşlar", parsed[1].groupTag)
        assertEquals("4", parsed[1].tableNumber)

        assertEquals("Mehmet Demir", parsed[2].fullName)
        assertEquals(1L, parsed[2].partySize)
    }

    @Test
    fun `categoryAtmosphereFor returns tailored mood labels and distinct accents in light and dark mode`() {
        val cases = listOf(
            "Düğün" to "Şampanya & Romantik Krem",
            "Nişan" to "Pudra, Bordo & Bej",
            "Kına gecesi" to "Kadife Bordo & Altın",
            "Baby shower" to "Bebek Mavisi, Pudra & Krem",
            "Mezuniyet" to "Modern Lacivert & Altın",
            "Doğum günü" to "Pastel & Canlı Mercan"
        )

        val lightAccents = mutableSetOf<Long>()
        val darkAccents = mutableSetOf<Long>()

        cases.forEach { (category, expectedMood) ->
            val light = categoryAtmosphereFor(category, isDark = false)
            val dark = categoryAtmosphereFor(category, isDark = true)

            assertEquals(expectedMood, light.moodLabel)
            assertEquals(expectedMood, dark.moodLabel)
            assertNotEquals(light.softContainer, dark.softContainer)
            lightAccents += light.primaryAccent.value.toLong()
            darkAccents += dark.primaryAccent.value.toLong()
        }

        // Düğün and Doğum günü share EditorialCoralAccent while Nişan, Kına, Baby, Mezuniyet are distinct
        assertTrue(lightAccents.size >= 5)
        assertTrue(darkAccents.size >= 5)

        val fallback = categoryAtmosphereFor(null, isDark = false)
        assertEquals("Romantik Editoryal", fallback.moodLabel)
    }
}
