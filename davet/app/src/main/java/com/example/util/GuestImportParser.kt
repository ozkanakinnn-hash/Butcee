package com.example.util

import com.example.data.model.RsvpStatus
import java.util.Locale

data class GuestImportEntry(
    val fullName: String,
    val rsvpStatus: RsvpStatus = RsvpStatus.PENDING,
    val partySize: Long = 1L,
    val groupTag: String? = null,
    val tableNumber: String? = null,
    val phone: String? = null,
    val note: String? = null
)

object GuestImportParser {

    fun parseBulkLines(rawText: String): List<GuestImportEntry> {
        if (rawText.isBlank()) return emptyList()
        val trLocale = Locale("tr", "TR")
        val lines = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<GuestImportEntry>()
        lines.forEachIndexed { index, line ->
            val delimiter = when {
                line.contains(';') -> ';'
                line.contains('\t') -> '\t'
                line.contains(',') -> ','
                else -> null
            }
            val cols = if (delimiter != null) {
                line.split(delimiter).map { it.trim().trim('"') }
            } else {
                listOf(line.trim().trim('"'))
            }

            val firstCol = cols.firstOrNull().orEmpty()
            if (firstCol.isBlank()) return@forEachIndexed

            // Skip header line if present
            val firstLower = firstCol.lowercase(trLocale)
            if (index == 0 && (
                    firstLower == "ad soyad" ||
                        firstLower == "isim" ||
                        firstLower == "misafir" ||
                        firstLower == "fullname" ||
                        firstLower == "full name" ||
                        firstLower == "name"
                    )
            ) {
                return@forEachIndexed
            }

            if (cols.size == 1) {
                result.add(GuestImportEntry(fullName = firstCol))
                return@forEachIndexed
            }

            val secondCol = cols.getOrNull(1).orEmpty()
            val detectedStatus = parseStatusOrNull(secondCol, trLocale)
            if (detectedStatus != null) {
                // Full export format: Ad Soyad;Katılım Durumu;Kişi Sayısı;Grup;Masa;Telefon;Not
                val size = cols.getOrNull(2)?.toLongOrNull()?.coerceIn(1L, 20L) ?: 1L
                val group = cols.getOrNull(3)?.takeIf { it.isNotBlank() }
                val table = cols.getOrNull(4)?.takeIf { it.isNotBlank() }
                val phone = cols.getOrNull(5)?.takeIf { it.isNotBlank() }
                val note = cols.getOrNull(6)?.takeIf { it.isNotBlank() }
                result.add(
                    GuestImportEntry(
                        fullName = firstCol,
                        rsvpStatus = detectedStatus,
                        partySize = size,
                        groupTag = group,
                        tableNumber = table,
                        phone = phone,
                        note = note
                    )
                )
            } else {
                // Compact format: Ad Soyad;Kişi;Grup;Masa;Telefon;Not  OR Ad Soyad;Grup;Masa;Telefon
                val secondAsInt = secondCol.toLongOrNull()
                if (secondAsInt != null) {
                    val size = secondAsInt.coerceIn(1L, 20L)
                    val group = cols.getOrNull(2)?.takeIf { it.isNotBlank() }
                    val table = cols.getOrNull(3)?.takeIf { it.isNotBlank() }
                    val phone = cols.getOrNull(4)?.takeIf { it.isNotBlank() }
                    val note = cols.getOrNull(5)?.takeIf { it.isNotBlank() }
                    result.add(
                        GuestImportEntry(
                            fullName = firstCol,
                            rsvpStatus = RsvpStatus.PENDING,
                            partySize = size,
                            groupTag = group,
                            tableNumber = table,
                            phone = phone,
                            note = note
                        )
                    )
                } else {
                    val group = secondCol.takeIf { it.isNotBlank() }
                    val table = cols.getOrNull(2)?.takeIf { it.isNotBlank() }
                    val phone = cols.getOrNull(3)?.takeIf { it.isNotBlank() }
                    val note = cols.getOrNull(4)?.takeIf { it.isNotBlank() }
                    result.add(
                        GuestImportEntry(
                            fullName = firstCol,
                            rsvpStatus = RsvpStatus.PENDING,
                            partySize = 1L,
                            groupTag = group,
                            tableNumber = table,
                            phone = phone,
                            note = note
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseStatusOrNull(raw: String, locale: Locale): RsvpStatus? {
        return when (raw.trim().lowercase(locale)) {
            "geliyor", "katılıyor", "attending" -> RsvpStatus.ATTENDING
            "gelmiyor", "katılmıyor", "katılamıyor", "declined" -> RsvpStatus.DECLINED
            "bekliyor", "pending" -> RsvpStatus.PENDING
            else -> null
        }
    }
}
