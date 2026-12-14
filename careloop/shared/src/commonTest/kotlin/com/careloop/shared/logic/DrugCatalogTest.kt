package com.careloop.shared.logic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DrugCatalogTest {
    @Test
    fun findsByBrandPrefixIgnoringTurkishLetters() {
        assertEquals("Glifor", DrugCatalog.search("gli").first { it.name == "Glifor" }.name)
        assertTrue(DrugCatalog.search("Lant").any { it.name.startsWith("Lantus") })
        assertTrue(DrugCatalog.search("insulin").any { it.medType == "injection" })
        assertTrue(DrugCatalog.search("a").isEmpty())
    }

    @Test
    fun splitsStrength() {
        assertEquals("500" to "mg", DrugCatalog.splitStrength("500 mg"))
        assertEquals("50/500" to "mg", DrugCatalog.splitStrength("50/500 mg"))
    }

    @Test
    fun insulinsUseUnits() {
        val lantus = DrugCatalog.entries.first { it.name == "Lantus SoloStar" }
        assertTrue(lantus.strengths.isEmpty())
        assertEquals("IU", lantus.defaultUnit)
    }
}
