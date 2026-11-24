package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RsvpStatus(val labelTr: String) {
    ATTENDING("Katılıyor"),
    DECLINED("Katılmıyor"),
    PENDING("Yanıt Bekliyor");

    companion object {
        fun fromRaw(raw: String?): RsvpStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MediaType(val labelTr: String) {
    PHOTO("Fotoğraf"),
    VIDEO("Video");

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: PHOTO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val selectedPlan: String = "starter",
    val kvkkAiConsent: Boolean = false,
    val dataRetentionDays: Long = 365L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DavetimEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val eventType: String = "Düğün",
    val hostNames: String = "",
    val eventDate: String = "",
    val eventDateMillis: Long = 0L,
    val startTime: String = "19:00",
    val venueName: String = "",
    val address: String? = null,
    val mapsUrl: String? = null,
    val invitationMessage: String? = null,
    val contactInfo: String? = null,
    val rsvpDeadline: String? = null,
    val templateCategory: String = "Çiçekli",
    val accentColorHex: String = "#C4964C",
    val coverImageUri: String? = null,
    val fontStyleKey: String = "editorial",
    val textPlacement: String = "center",
    val eventProgram: String? = null,
    val shareToken: String = "",
    val albumOpen: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Guest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val fullName: String = "",
    val phone: String? = null,
    val rsvpStatus: String = RsvpStatus.PENDING.name,
    val partySize: Long = 1L,
    val groupTag: String? = null,
    val tableNumber: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrepTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val title: String = "",
    val category: String = "Genel",
    val completed: Boolean = false,
    val dueDateLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val guestName: String? = null,
    val guestMessage: String? = null,
    val mediaType: String = MediaType.PHOTO.name,
    val localFileUri: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val sha256Hash: String? = null,
    val aiCategory: String = "Genel",
    val blurryFlag: Boolean = false,
    val bestShotFlag: Boolean = false,
    val aiSummary: String? = null,
    val organizerApproved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val guestName: String = "",
    val noteText: String? = null,
    val localAudioPath: String = "",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPackage(
    @DocumentId val id: String = "",
    val code: String = "starter",
    val name: String = "Başlangıç",
    val priceLabel: String = "Ücretsiz",
    val features: List<String> = emptyList(),
    val sortOrder: Long = 0L
)

data class InvitationTemplateSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val bgHex: Long,
    val borderHex: Long,
    val accentHex: String,
    val textHex: Long,
    val badgeEmoji: String
)

object DavetimCatalog {
    val eventTypes = listOf(
        "Düğün",
        "Nişan",
        "Söz",
        "Kına gecesi",
        "Nikâh",
        "Doğum günü",
        "Çocuk doğum günü",
        "Baby shower",
        "Cinsiyet partisi",
        "Mezuniyet",
        "Bekârlığa veda",
        "Yıl dönümü",
        "Evlilik teklifi",
        "Diğer özel etkinlikler"
    )

    val templates = listOf(
        InvitationTemplateSpec(
            id = "cicekli",
            name = "Çiçekli",
            subtitle = "Romantik krem & pastel çiçek çelengi",
            bgHex = 0xFFFFFBF6,
            borderHex = 0xFFD9B166,
            accentHex = "#C4964C",
            textHex = 0xFF3B261D,
            badgeEmoji = "🌸"
        ),
        InvitationTemplateSpec(
            id = "gold_luks",
            name = "Gold ve Lüks",
            subtitle = "Şampanya ışıltısı & varak çerçeve",
            bgHex = 0xFF2D1E17,
            borderHex = 0xFFE8C67D,
            accentHex = "#E8C67D",
            textHex = 0xFFFAF1E4,
            badgeEmoji = "✨"
        ),
        InvitationTemplateSpec(
            id = "klasik",
            name = "Klasik Düğün",
            subtitle = "Zamansız fildişi ve zarif serif hatlar",
            bgHex = 0xFFFAF5EE,
            borderHex = 0xFFB88C4A,
            accentHex = "#A47835",
            textHex = 0xFF38261D,
            badgeEmoji = "💍"
        ),
        InvitationTemplateSpec(
            id = "modern",
            name = "Modern Düğün",
            subtitle = "Dengeli tipografi ve sofistike tonlar",
            bgHex = 0xFFF7F4F0,
            borderHex = 0xFF6B5347,
            accentHex = "#6B5347",
            textHex = 0xFF231814,
            badgeEmoji = "🕊️"
        ),
        InvitationTemplateSpec(
            id = "minimalist",
            name = "Minimalist",
            subtitle = "Sade beyaz alan & ince altın çizgi",
            bgHex = 0xFFFFFFFF,
            borderHex = 0xFFD6C3A8,
            accentHex = "#8C6D46",
            textHex = 0xFF2B211C,
            badgeEmoji = "🤍"
        ),
        InvitationTemplateSpec(
            id = "bohem",
            name = "Bohem",
            subtitle = "Doğal toprak, tarçın ve kuru çiçek dokusu",
            bgHex = 0xFFF5ECE3,
            borderHex = 0xFFB77B5B,
            accentHex = "#B77B5B",
            textHex = 0xFF422C22,
            badgeEmoji = "🌾"
        ),
        InvitationTemplateSpec(
            id = "geleneksel",
            name = "Geleneksel & Kına",
            subtitle = "Sıcak yakut, kadife bordo ve altın motif",
            bgHex = 0xFF4A1822,
            borderHex = 0xFFE6C27A,
            accentHex = "#E6C27A",
            textHex = 0xFFFFF4EA,
            badgeEmoji = "🏮"
        ),
        InvitationTemplateSpec(
            id = "nisan",
            name = "Nişan & Söz",
            subtitle = "Pudra gül ve şampanya uyumu",
            bgHex = 0xFFFBF0EE,
            borderHex = 0xFFC98A84,
            accentHex = "#B5716B",
            textHex = 0xFF3E2623,
            badgeEmoji = "💐"
        ),
        InvitationTemplateSpec(
            id = "kutlama",
            name = "Doğum Günü & Bebek",
            subtitle = "Neşeli pastel şeftali ve krem",
            bgHex = 0xFFFFF6EE,
            borderHex = 0xFFE3A66D,
            accentHex = "#D08444",
            textHex = 0xFF3D2A1D,
            badgeEmoji = "🎉"
        ),
        InvitationTemplateSpec(
            id = "mezuniyet",
            name = "Mezuniyet",
            subtitle = "Prestijli lacivert ve altın detay",
            bgHex = 0xFF1A2538,
            borderHex = 0xFFE0BA6B,
            accentHex = "#E0BA6B",
            textHex = 0xFFF6F7FB,
            badgeEmoji = "🎓"
        )
    )

    val defaultPrepTasks = listOf(
        "Salon ve mekân rezervasyonu" to "Mekân",
        "Fotoğrafçı ve video ekibi seçimi" to "Medya",
        "Müzik, DJ veya orkestra planlaması" to "Eğlence",
        "Dijital davetiye ve QR kart gönderimi" to "Davetiye",
        "Gelinlik / damatlık ve kıyafet provası" to "Hazırlık",
        "Misafir listesi ve masa düzeni onayı" to "Misafirler",
        "Organizasyon günü akış planı" to "Program"
    )

    val defaultPackages = listOf(
        SubscriptionPackage(
            id = "starter",
            code = "starter",
            name = "BAŞLANGIÇ",
            priceLabel = "Ücretsiz",
            features = listOf(
                "1 aktif organizasyon ve dijital davetiye",
                "Temel misafir yönetimi ve katılım takibi",
                "Benzersiz QR kod ve basılı kart indirme",
                "Albüm başına sınırlı fotoğraf ve video yükleme",
                "Temel fotoğraf ve video galerisi"
            ),
            sortOrder = 1L
        ),
        SubscriptionPackage(
            id = "premium",
            code = "premium",
            name = "PREMIUM",
            priceLabel = "Yakında / Planlanan",
            features = listOf(
                "Genişletilmiş fotoğraf ve video arşivi",
                "Tüm lüks ve çiçekli davetiye şablonları",
                "Tek dokunuşla ZIP toplu albüm indirme",
                "Gemini AI akıllı fotoğraf sınıflandırma",
                "Sesli anı defteri ve AI organizasyon asistanı"
            ),
            sortOrder = 2L
        ),
        SubscriptionPackage(
            id = "enterprise",
            code = "enterprise",
            name = "ÖZEL ORGANİZASYON",
            priceLabel = "Yakında / Özel Teklif",
            features = listOf(
                "Sınırsız organizasyon (Söz, Nişan, Kına, Düğün)",
                "Genişletilmiş bulut depolama ve uzun süreli arşiv",
                "Özel tasarım davetiye danışmanlığı",
                "Gelişmiş AI davetiye tasarımcısı & akıllı raporlar",
                "Öncelikli organizatör desteği"
            ),
            sortOrder = 3L
        )
    )
}
