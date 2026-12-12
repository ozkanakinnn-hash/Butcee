package com.careloop.shared

import com.careloop.shared.i18n.LocalizationManager
import com.careloop.shared.i18n.LocalizedStrings
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ortak koddaki metin biçimlendiricinin, 10 dildeki tüm metinlerde Android'deki String.format ile aynı çıktıyı verdiğini doğrular. */
class LocalizationParityTest {
    private val dir = File("src/commonMain/composeResources/files/locales")

    @Test
    fun allLanguagesFormatLikeJava() {
        val files = dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        assertEquals(10, files.size)
        var checked = 0
        for (f in files) {
            val code = f.nameWithoutExtension
            val locale = if (code == "pt-BR") Locale.forLanguageTag("pt-BR") else Locale.forLanguageTag(code)
            val map = LocalizationManager.parse(f.readText())
            assertTrue(map.size > 300, "$code çok az anahtar: ${map.size}")
            for ((key, raw) in map) {
                if (!raw.contains('%')) continue
                val args: Array<Any> = arrayOf(7, 12, 3)
                val strArgs: Array<Any> = arrayOf("Ayşe", "B", "C")
                for (a in listOf(args, strArgs)) {
                    val expected = runCatching { String.format(locale, raw, *a) }.getOrNull() ?: continue
                    assertEquals(expected, LocalizedStrings.formatPositional(raw, a, code), "$code/$key")
                    checked++
                }
            }
        }
        assertTrue(checked > 100, "kontrol edilen: $checked")
    }
}
